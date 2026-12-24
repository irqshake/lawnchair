/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modifications Copyright 2026 irqshake.
 * Modified 2026-12-24: performance and thread-handling changes.
 */

package app.lawnchair.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.view.View
import app.lawnchair.preferences.PreferenceChangeListener
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.util.FileAccessManager
import app.lawnchair.util.FileAccessState
import com.android.launcher3.uioverrides.states.AllAppsState
import com.android.launcher3.uioverrides.states.OverviewState
import com.android.quickstep.RecentsActivity
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Applies the pre-blurred system wallpaper to the launcher root view and keeps the cached copy in
 * sync with wallpaper and surface changes.
 */
class WallpaperBlurController(
    context: Context,
    private val view: View,
    private val prefs: PreferenceManager,
) {

    private enum class BlurSurface {
        HOME,
        APP_DRAWER,
        RECENTS,
    }

    private val appContext = context.applicationContext
    private val isRecentsActivity = context is RecentsActivity
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val wallpaperManager = WallpaperManager.getInstance(appContext)
    private val wallpaperManagerCompat = WallpaperManagerCompat.INSTANCE.get(appContext)
    private val fileAccessManager = FileAccessManager.getInstance(appContext)
    private val cache = BlurredWallpaperCache(appContext)

    private val wallpaperChangeListener = object : WallpaperManagerCompat.OnColorsChangedListener {
        override fun onColorsChanged() {
            if (view.windowVisibility == View.VISIBLE) {
                refresh()
            }
        }
    }

    private val preferenceChangeListener = PreferenceChangeListener {
        scope.launch {
            if (view.windowVisibility == View.VISIBLE) {
                refresh()
            }
        }
    }

    private var listenerRegistered = false
    private var currentSurface = if (isRecentsActivity) {
        BlurSurface.RECENTS
    } else {
        BlurSurface.HOME
    }
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var parallaxOffset = 0f
    private var appliedKey: String? = null
    private var pendingKey: String? = null
    private var pendingJob: Job? = null
    private var stateJob: Job? = null
    private var stateRequestId = 0L
    private var pendingStateRefresh = false
    private var requestId = 0L

    fun onActivityStateChanged(state: Any?) {
        val surface = resolveSurface(state)
        if (surface == currentSurface) {
            return
        }
        currentSurface = surface
        if (view.windowVisibility == View.VISIBLE) {
            refresh()
        }
    }

    fun setViewport(width: Int, height: Int) {
        if (width <= 0 || height <= 0) {
            return
        }
        if (width == viewportWidth && height == viewportHeight) {
            return
        }
        viewportWidth = width
        viewportHeight = height
        refresh()
    }

    fun setParallaxOffset(offset: Float) {
        val clampedOffset = if (offset.isFinite()) {
            offset.coerceIn(0f, 1f)
        } else {
            0f
        }
        if (parallaxOffset == clampedOffset) {
            return
        }
        parallaxOffset = clampedOffset
        (view.background as? ParallaxBitmapDrawable)?.setParallaxOffset(clampedOffset)
    }

    fun onAttached() {
        if (!listenerRegistered) {
            wallpaperManagerCompat.addOnChangeListener(wallpaperChangeListener)
            prefs.enableWallpaperBlur.addListener(preferenceChangeListener)
            prefs.wallpaperBlur.addListener(preferenceChangeListener)
            prefs.enableAppDrawerBlur.addListener(preferenceChangeListener)
            prefs.appDrawerBlur.addListener(preferenceChangeListener)
            prefs.enableRecentsBlur.addListener(preferenceChangeListener)
            prefs.recentsBlur.addListener(preferenceChangeListener)
            listenerRegistered = true
        }
        refresh()
    }

    fun onDetached() {
        if (listenerRegistered) {
            wallpaperManagerCompat.removeOnChangeListener(wallpaperChangeListener)
            prefs.enableWallpaperBlur.removeListener(preferenceChangeListener)
            prefs.wallpaperBlur.removeListener(preferenceChangeListener)
            prefs.enableAppDrawerBlur.removeListener(preferenceChangeListener)
            prefs.appDrawerBlur.removeListener(preferenceChangeListener)
            prefs.enableRecentsBlur.removeListener(preferenceChangeListener)
            prefs.recentsBlur.removeListener(preferenceChangeListener)
            listenerRegistered = false
        }
        cancelPending()
    }

    fun onVisibilityChanged(visible: Boolean) {
        if (visible) {
            refresh()
        }
    }

    fun refresh() {
        val surface = currentSurface
        if (!isBlurEnabled(surface)) {
            cancelPending()
            clearBackground()
            return
        }
        if (viewportWidth <= 0 || viewportHeight <= 0) {
            return
        }
        if (stateJob?.isActive == true) {
            pendingStateRefresh = true
            return
        }

        val stateRequest = ++stateRequestId
        val requestedSurface = surface
        stateJob = scope.launch {
            try {
                val state = try {
                    withContext(Dispatchers.IO) { resolveWallpaperState() }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to resolve wallpaper state", t)
                    return@launch
                }
                if (stateRequest != stateRequestId || pendingStateRefresh) {
                    return@launch
                }
                if (requestedSurface != currentSurface) {
                    pendingStateRefresh = true
                    return@launch
                }
                handleResolvedState(requestedSurface, state)
            } finally {
                if (stateRequest == stateRequestId) {
                    stateJob = null
                    if (pendingStateRefresh) {
                        pendingStateRefresh = false
                        refresh()
                    }
                }
            }
        }
    }

    private fun resolveWallpaperState(): ResolvedWallpaperState {
        fileAccessManager.refresh()

        val wallpaperInfo = try {
            wallpaperManager.wallpaperInfo
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to read wallpaper info", t)
            null
        }
        // Live wallpapers cannot be captured as a static blurred image; show them untouched.
        if (wallpaperInfo != null) {
            return ResolvedWallpaperState(isLiveWallpaper = true, wallpaperId = null)
        }

        val wallpaperId = try {
            wallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to read wallpaper id", t)
            null
        }
        return ResolvedWallpaperState(isLiveWallpaper = false, wallpaperId = wallpaperId)
    }

    private fun handleResolvedState(surface: BlurSurface, state: ResolvedWallpaperState) {
        if (!isBlurEnabled(surface)) {
            cancelBitmap()
            clearBackground()
            return
        }
        if (state.isLiveWallpaper) {
            cancelBitmap()
            clearBackground()
            return
        }
        val wallpaperId = state.wallpaperId ?: return
        val width = viewportWidth
        val height = viewportHeight
        if (width <= 0 || height <= 0) {
            return
        }
        val radius = blurRadius(surface)
        val key = cache.buildKey(wallpaperId, width, height, radius)

        if (key == appliedKey && view.background is ParallaxBitmapDrawable) {
            return
        }
        if (key == pendingKey && pendingJob?.isActive == true) {
            return
        }

        cancelBitmap()
        if (appliedKey != key) {
            clearBackground()
        }

        pendingKey = key
        val request = ++requestId
        pendingJob = scope.launch {
            try {
                var bitmap = withContext(Dispatchers.IO) { cache.load(key) }
                if (bitmap == null) {
                    if (fileAccessManager.wallpaperAccessState.value != FileAccessState.Full) {
                        Log.d(TAG, "Wallpaper access denied; showing system wallpaper unblurred")
                        return@launch
                    }
                    bitmap = withContext(blurDispatcher) {
                        if (wallpaperManager.wallpaperInfo != null) {
                            null
                        } else {
                            cache.generateAndSave(
                                key,
                                width,
                                height,
                                radius,
                                wallpaperManager,
                            )
                        }
                    }
                }
                if (bitmap != null) {
                    if (requestId == request && pendingKey == key) {
                        applyBitmap(key, bitmap)
                    } else {
                        bitmap.recycle()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to prepare blurred wallpaper", t)
            } finally {
                if (requestId == request) {
                    pendingKey = null
                    pendingJob = null
                }
            }
        }
    }

    private data class ResolvedWallpaperState(
        val isLiveWallpaper: Boolean,
        val wallpaperId: Int?,
    )

    private fun resolveSurface(state: Any?): BlurSurface = when {
        isRecentsActivity -> BlurSurface.RECENTS
        state is AllAppsState -> BlurSurface.APP_DRAWER
        state is OverviewState -> BlurSurface.RECENTS
        else -> BlurSurface.HOME
    }

    private fun isBlurEnabled(surface: BlurSurface): Boolean = when (surface) {
        BlurSurface.HOME -> prefs.enableWallpaperBlur.get()
        BlurSurface.APP_DRAWER -> prefs.enableAppDrawerBlur.get()
        BlurSurface.RECENTS -> prefs.enableRecentsBlur.get()
    }

    private fun blurRadius(surface: BlurSurface): Int = when (surface) {
        BlurSurface.HOME -> prefs.wallpaperBlur.get()
        BlurSurface.APP_DRAWER -> prefs.appDrawerBlur.get()
        BlurSurface.RECENTS -> prefs.recentsBlur.get()
    }

    private fun applyBitmap(key: String, bitmap: Bitmap) {
        val drawable = ParallaxBitmapDrawable(bitmap).apply {
            setParallaxOffset(parallaxOffset)
        }
        val oldBackground = view.background
        view.background = drawable
        (oldBackground as? ParallaxBitmapDrawable)?.recycleBitmap()
        appliedKey = key
    }

    private fun clearBackground() {
        if (appliedKey != null || view.background is ParallaxBitmapDrawable) {
            val oldBackground = view.background
            view.background = null
            (oldBackground as? ParallaxBitmapDrawable)?.recycleBitmap()
        }
        appliedKey = null
    }

    private fun cancelBitmap() {
        requestId++
        pendingJob?.cancel()
        pendingJob = null
        pendingKey = null
    }

    private fun cancelPending() {
        stateRequestId++
        pendingStateRefresh = false
        stateJob?.cancel()
        stateJob = null
        cancelBitmap()
    }

    companion object {
        private const val TAG = "WallpaperBlurController"

        // HokoBlur's OpenGL implementation keeps per-thread EGL state, so all blur work must run
        // on the same dedicated background thread.
        private val blurDispatcher = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "wallpaper-blur").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY - 1
            }
        }.asCoroutineDispatcher()
    }
}
