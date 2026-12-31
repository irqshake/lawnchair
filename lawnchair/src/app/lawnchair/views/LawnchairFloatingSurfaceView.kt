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
 */

package app.lawnchair.views

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.util.Log
import android.util.Pair
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewTreeObserver.OnGlobalLayoutListener
import androidx.core.graphics.createBitmap
import app.lawnchair.AppClosingAnimation
import app.lawnchair.LawnchairLauncher
import app.lawnchair.launcher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.util.cached
import com.android.app.animation.Interpolators
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.CellLayout
import com.android.launcher3.GestureNavContract
import com.android.launcher3.Insettable
import com.android.launcher3.LauncherAnimUtils
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.util.Executors
import com.android.launcher3.util.window.RefreshRateTracker
import com.android.launcher3.views.FloatingIconView.getLocationBoundsForView
import com.android.launcher3.views.FloatingIconViewCompanion.setPropertiesVisible
import java.util.function.Consumer
import kotlin.math.roundToInt

class LawnchairFloatingSurfaceView @JvmOverloads constructor(
    context: Context?,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractFloatingView(context, attrs, defStyleAttr),
    OnGlobalLayoutListener,
    Insettable,
    SurfaceHolder.Callback2 {
    private val mTmpPosition = RectF()

    private val mLauncher: LawnchairLauncher = context!!.launcher
    private val mIconPosition = RectF()
    private val mDeviceProfile = mLauncher.deviceProfile

    private val mIconBounds: Rect = Rect()
    private val mRemoveViewRunnable = Runnable { this.removeViewFromParent() }

    private val mSurfaceView: SurfaceView = SurfaceView(context)

    private var mIcon: View? = null
    private var mIconBitmap: Bitmap? = null
    private var mContract: GestureNavContract? = null

    init {
        mSurfaceView.setLayerType(LAYER_TYPE_HARDWARE, null)
        mSurfaceView.setZOrderOnTop(true)

        mSurfaceView.holder.setFormat(PixelFormat.TRANSLUCENT)
        mSurfaceView.holder.addCallback(this)

        mIsOpen = true
        addView(mSurfaceView)
    }

    override fun handleClose(animate: Boolean) {
        setCurrentIconVisible(true)
        mLauncher.viewCache.recycleView(R.layout.floating_surface_view, this)
        mContract = null
        mIcon = null
        mIsOpen = false

        // Remove after some time, to avoid flickering
        Executors.MAIN_EXECUTOR.handler.postDelayed(
            mRemoveViewRunnable,
            RefreshRateTracker.getSingleFrameMs(mLauncher).toLong(),
        )
    }

    private fun removeViewFromParent() {
        // Drop the reference and let the garbage collector reclaim the bitmap once it is no
        // longer in use by the surface; recycling it here risks crashes on the render thread.
        mIconBitmap = null
        mLauncher.dragLayer.removeViewInLayout(this)
    }

    private fun removeViewImmediate() {
        // Cancel any pending remove
        Executors.MAIN_EXECUTOR.handler.removeCallbacks(mRemoveViewRunnable)
        if (isAttachedToWindow) {
            removeViewFromParent()
        }
    }

    override fun isOfType(type: Int): Boolean {
        return (type and TYPE_ICON_SURFACE) != 0
    }

    override fun onControllerInterceptTouchEvent(ev: MotionEvent?): Boolean {
        close(false)
        removeViewImmediate()
        return false
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        getViewTreeObserver().addOnGlobalLayoutListener(this)
        updateIconLocation()
    }

    fun getLauncherContentAnimator(
        startDelay: Int,
        style: AppClosingAnimation,
    ): Pair<AnimatorSet?, Runnable?> {
        val launcherAnimator = AnimatorSet()
        val endListener: Runnable?

        val scales = floatArrayOf(mDeviceProfile.workspaceContentScale, 1f)
        val duration = style.spec.durationMs.coerceAtLeast(1L)

        mLauncher.pauseExpensiveViewUpdates()

        val viewsToAnimate: MutableList<View?> = ArrayList<View?>()
        val workspace = mLauncher.workspace
        workspace.forEachVisiblePage(
            Consumer { view: View? -> viewsToAnimate.add((view as CellLayout).shortcutsAndWidgets) },
        )
        viewsToAnimate.add(mLauncher.hotseat)

        val previousLayerTypes = IntArray(viewsToAnimate.size)
        viewsToAnimate.forEachIndexed { index, view ->
            if (view != null) {
                previousLayerTypes[index] = view.layerType
                if (view.layerType != LAYER_TYPE_HARDWARE) {
                    view.setLayerType(LAYER_TYPE_HARDWARE, null)
                }
                val scaleAnim =
                    ObjectAnimator.ofFloat<View?>(view, LauncherAnimUtils.SCALE_PROPERTY, *scales)
                        .setDuration(duration)
                scaleAnim.interpolator = Interpolators.DECELERATE_1_5
                launcherAnimator.play(scaleAnim)
            }
        }

        endListener = Runnable {
            viewsToAnimate.forEachIndexed { index, view ->
                if (view != null) {
                    LauncherAnimUtils.SCALE_PROPERTY.set(view, 1f)
                    if (previousLayerTypes[index] != LAYER_TYPE_HARDWARE) {
                        view.setLayerType(previousLayerTypes[index], null)
                    }
                }
            }
            mLauncher.resumeExpensiveViewUpdates()
        }

        launcherAnimator.setStartDelay(startDelay.toLong())
        return Pair<AnimatorSet?, Runnable?>(launcherAnimator, endListener)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        getViewTreeObserver().removeOnGlobalLayoutListener(this)
        setCurrentIconVisible(true)
    }

    override fun onGlobalLayout() {
        updateIconLocation()
    }

    fun getIcon(): View? {
        val contract = mContract ?: return null
        return mLauncher.getFirstMatchForAppClose(
            null, /* StableViewInfo */
            contract.componentName.packageName,
            contract.user,
            false, /* supportsAllAppsState */
        )
    }

    override fun setInsets(insets: Rect?) {}

    private fun updateIconLocation() {
        if (mContract == null) {
            return
        }

        synchronized(this) {
            val icon = getIcon()

            val iconChanged = mIcon !== icon
            if (iconChanged) {
                setCurrentIconVisible(true)
                mIcon = icon
                setCurrentIconVisible(false)
            }

            if (icon != null) {
                getLocationBoundsForView(mLauncher, icon, false, mTmpPosition, mIconBounds)
                if (mTmpPosition != mIconPosition) {
                    mIconPosition.set(mTmpPosition)
                    updateSurfaceViewLayout()
                }
            }

            sendIconInfo()

            if (mIcon != null && iconChanged && !mIconBounds.isEmpty) {
                val currentBitmap = mIconBitmap
                if (currentBitmap == null ||
                    currentBitmap.width != mIconBounds.width() ||
                    currentBitmap.height != mIconBounds.height()
                ) {
                    mIconBitmap = createBitmap(
                        mIconBounds.width(),
                        mIconBounds.height(),
                        Bitmap.Config.ARGB_8888,
                    )
                }
                postInvalidateIconDrawing()
            }
        }
    }

    private fun postInvalidateIconDrawing() {
        synchronized(this) {
            post {
                if (mIcon == null) return@post
                drawIconOnBitmap()
                drawOnSurface()
            }
        }
    }

    private fun updateSurfaceViewLayout() {
        post {
            val lp = mSurfaceView.layoutParams as LayoutParams
            lp.width = mIconPosition.width().roundToInt()
            lp.height = mIconPosition.height().roundToInt()
            lp.leftMargin = mIconPosition.left.roundToInt()
            lp.topMargin = mIconPosition.top.roundToInt()
        }
    }

    private fun drawIconOnBitmap() {
        val icon = mIcon ?: return
        val bitmap = mIconBitmap ?: return
        if (!mIconBounds.isEmpty) {
            setCurrentIconVisible(true)
            try {
                val c = Canvas(bitmap)
                c.translate(-mIconBounds.left.toFloat(), -mIconBounds.top.toFloat())
                icon.draw(c)
            } catch (t: Throwable) {
                Log.e(this.javaClass.name, "drawIconOnBitmap: ", t)
            }
            setCurrentIconVisible(false)
        }
    }

    private fun sendIconInfo() {
        val contract = mContract ?: return
        if (Utilities.ATLEAST_Q) {
            contract.sendEndPosition(mIconPosition, mLauncher, mSurfaceView.surfaceControl)
        }
    }

    override fun surfaceCreated(surfaceHolder: SurfaceHolder) {
        drawOnSurface()
        sendIconInfo()
    }

    override fun surfaceChanged(
        surfaceHolder: SurfaceHolder,
        format: Int,
        width: Int,
        height: Int,
    ) {
        updateIconLocation()
    }

    override fun surfaceDestroyed(surfaceHolder: SurfaceHolder) {}

    override fun surfaceRedrawNeeded(surfaceHolder: SurfaceHolder) {
        drawOnSurface()
    }

    private fun drawOnSurface() {
        val surfaceHolder = mSurfaceView.holder
        if (!surfaceHolder.surface.isValid || mIconBitmap == null) return

        synchronized(this) {
            val bitmap = mIconBitmap ?: return
            val c = surfaceHolder.lockHardwareCanvas()
            if (c != null) {
                try {
                    c.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                    c.drawBitmap(bitmap, 0f, 0f, null)
                } finally {
                    surfaceHolder.unlockCanvasAndPost(c)
                }
            }
        }
    }

    private fun setCurrentIconVisible(isVisible: Boolean) {
        if (mIcon != null) {
            setPropertiesVisible(mIcon, isVisible)
        }
    }

    companion object {
        /**
         * Shows the surfaceView for the provided contract
         */
        fun show(launcher: LawnchairLauncher, contract: GestureNavContract?) {
            val view: LawnchairFloatingSurfaceView =
                launcher.viewCache.getView<LawnchairFloatingSurfaceView?>(
                    R.layout.floating_surface_view,
                    launcher,
                    launcher.dragLayer,
                )
            view.mContract = contract
            view.mIsOpen = true

            val anim = AnimatorSet()
            val startDelay = RefreshRateTracker.getSingleFrameMs(launcher)
            val style = PreferenceManager2.getInstance(launcher).appClosingAnimation.cached()
            val launcherContentAnimator: Pair<AnimatorSet?, Runnable?> =
                view.getLauncherContentAnimator(startDelay, style)
            anim.playTogether(launcherContentAnimator.first)
            anim.addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    launcherContentAnimator.second?.run()
                }
            })

            view.removeViewImmediate()
            launcher.dragLayer.addView(view)
            // Register with StateManager so any subsequent state change cancels this animation
            // instead of letting it overwrite the new state's workspace properties.
            launcher.stateManager.setCurrentAnimation(anim, LauncherState.NORMAL)
            anim.start()
            view.getIcon()?.let {
                launcher.showFullScreenOverlay(endView = it) {}
            }
        }
    }
}
