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
import app.lawnchair.views.LawnchairScrimView
import com.android.launcher3.R
import com.android.launcher3.uioverrides.states.AllAppsState
import com.android.launcher3.uioverrides.states.BackgroundAppState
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
 * Applies the pre-blurred system wallpaper to the launcher root view (home) or to the scrim used by
 * the app drawer and recents, and keeps the cached copies in sync with wallpaper and surface
 * changes.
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

    private class BlurTarget {
        var appliedKey: String? = null
        var appliedDrawable: ParallaxBitmapDrawable? = null
        var pendingKey: String? = null
        var pendingJob: Job? = null
        var requestId = 0L
    }

    private val appContext = context.applicationContext
    private val isRecentsActivity = context is RecentsActivity
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val wallpaperManager = WallpaperManager.getInstance(appContext)
    private val wallpaperManagerCompat = WallpaperManagerCompat.INSTANCE.get(appContext)
    private val fileAccessManager = FileAccessManager.getInstance(appContext)
    private val cache = BlurredWallpaperCache(appContext)
    private val rootTarget = BlurTarget()
    private val scrimTarget = BlurTarget()

    private val wallpaperChangeListener = object : WallpaperManagerCompat.OnColorsChangedListener {
        override fun onColorsChanged() {
            if (view.windowVisibility == View.VISIBLE) {
                requestRefresh()
            }
        }
    }

    private val preferenceChangeListener = PreferenceChangeListener {
        scope.launch {
            if (view.windowVisibility == View.VISIBLE) {
                requestRefresh()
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
    private var stateJob: Job? = null
    private var stateRequestId = 0L
    private var pendingStateRefresh = false

    private val scrimView: LawnchairScrimView?
        get() = view.findViewById<View>(R.id.scrim_view) as? LawnchairScrimView

    fun onActivityStateChanged(state: Any?) {
        val surface = resolveSurface(state)
        if (surface == currentSurface) {
            return
        }
        currentSurface = surface
        if (view.windowVisibility == View.VISIBLE) {
            requestRefresh()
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
        requestRefresh()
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
        rootTarget.appliedDrawable?.setParallaxOffset(clampedOffset)
        scrimTarget.appliedDrawable?.setParallaxOffset(clampedOffset)
    }

    fun preload() {
        registerListeners()
        refresh()
    }

    fun onAttached() {
        registerListeners()
        refresh()
    }

    private fun registerListeners() {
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
        // A persistent preload is already running. Avoid cancelling it just because the view
        // became attached/visible or the activity resumed.
        if (stateJob?.isActive == true) {
            return
        }
        refreshInternal()
    }

    private fun requestRefresh() {
        if (stateJob?.isActive == true) {
            pendingStateRefresh = true
            return
        }
        refreshInternal()
    }

    private fun refreshInternal() {
        val surface = currentSurface
        // Keep the home blur on the root view as the backdrop; app drawer and recents blur are
        // rendered by the scrim instead.
        val rootEnabled = !isRecentsActivity && isBlurEnabled(BlurSurface.HOME)
        val scrimSurface = scrimSurfaceFor(surface)
        val scrimEnabled = scrimSurface != null &&
            isBlurEnabled(scrimSurface) &&
            scrimView != null

        if (!rootEnabled) {
            cancelTarget(rootTarget)
            clearTarget(rootTarget)
        }
        if (!scrimEnabled) {
            cancelTarget(scrimTarget)
            clearTarget(scrimTarget)
        }
        if (!rootEnabled && !scrimEnabled) {
            cancelPending()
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
        if (!isRecentsActivity) {
            reconcileTarget(rootTarget, BlurSurface.HOME, state)
        }
        val scrimSurface = scrimSurfaceFor(surface)
        if (scrimSurface != null) {
            reconcileTarget(scrimTarget, scrimSurface, state)
        } else {
            cancelTarget(scrimTarget)
            clearTarget(scrimTarget)
        }
    }

    private fun scrimSurfaceFor(surface: BlurSurface): BlurSurface? = when (surface) {
        BlurSurface.APP_DRAWER -> BlurSurface.APP_DRAWER
        BlurSurface.RECENTS -> BlurSurface.RECENTS
        BlurSurface.HOME -> null
    }

    private fun reconcileTarget(
        target: BlurTarget,
        surface: BlurSurface,
        state: ResolvedWallpaperState,
    ) {
        if (target === scrimTarget && scrimView == null) {
            cancelTarget(target)
            clearTarget(target)
            return
        }
        if (!isBlurEnabled(surface) || state.isLiveWallpaper) {
            cancelTarget(target)
            clearTarget(target)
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

        if (key == target.appliedKey && isInstalled(target)) {
            return
        }
        if (key == target.pendingKey && target.pendingJob?.isActive == true) {
            return
        }

        cancelTarget(target)

        target.pendingKey = key
        val request = ++target.requestId
        target.pendingJob = scope.launch {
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
                            // Another target may have generated the same key while waiting here.
                            cache.load(key) ?: cache.generateAndSave(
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
                    if (target.requestId == request && target.pendingKey == key) {
                        applyBitmap(target, key, bitmap)
                    } else {
                        bitmap.recycle()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to prepare blurred wallpaper", t)
            } finally {
                if (target.requestId == request) {
                    target.pendingKey = null
                    target.pendingJob = null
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
        isRecentsBlurSurfaceState(state) -> BlurSurface.RECENTS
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

    private fun isInstalled(target: BlurTarget): Boolean {
        val drawable = target.appliedDrawable ?: return false
        return if (target === rootTarget) {
            view.background === drawable
        } else {
            scrimView?.getBlurDrawable() === drawable
        }
    }

    private fun applyBitmap(target: BlurTarget, key: String, bitmap: Bitmap) {
        val drawable = ParallaxBitmapDrawable(bitmap).apply {
            setParallaxOffset(parallaxOffset)
        }
        val oldDrawable = target.appliedDrawable
        if (target === rootTarget) {
            val oldBackground = view.background
            view.background = drawable
            (oldBackground as? ParallaxBitmapDrawable)?.recycleBitmap()
        } else {
            val scrim = scrimView
            if (scrim == null) {
                drawable.recycleBitmap()
                return
            }
            scrim.setBlurDrawable(drawable)
        }
        oldDrawable?.recycleBitmap()
        target.appliedDrawable = drawable
        target.appliedKey = key
    }

    private fun clearTarget(target: BlurTarget) {
        val oldDrawable = target.appliedDrawable
        target.appliedDrawable = null
        target.appliedKey = null
        if (target === rootTarget) {
            val oldBackground = view.background
            if (oldBackground is ParallaxBitmapDrawable) {
                view.background = null
                oldBackground.recycleBitmap()
            }
        } else {
            val scrim = scrimView
            if (scrim != null) {
                val installed = scrim.getBlurDrawable()
                if (installed != null) {
                    scrim.setBlurDrawable(null)
                    installed.recycleBitmap()
                }
            }
        }
        oldDrawable?.recycleBitmap()
    }

    private fun cancelTarget(target: BlurTarget) {
        target.requestId++
        target.pendingJob?.cancel()
        target.pendingJob = null
        target.pendingKey = null
    }

    private fun cancelPending() {
        stateRequestId++
        pendingStateRefresh = false
        stateJob?.cancel()
        stateJob = null
        cancelTarget(rootTarget)
        cancelTarget(scrimTarget)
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

/**
 * States that show the interactive recents screen with the scrim-rendered blur background.
 * Background app and quick-switch states still extend OverviewState, but the launcher is behind an
 * app there and must not use the recents background.
 */
internal fun isRecentsBlurSurfaceState(state: Any?): Boolean =
    state is OverviewState && state !is BackgroundAppState
