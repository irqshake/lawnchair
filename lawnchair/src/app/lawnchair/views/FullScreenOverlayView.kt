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
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import app.lawnchair.AppClosingAnimation
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.theme.color.tokens.ColorTokens
import app.lawnchair.util.cached
import com.android.launcher3.Launcher
import com.android.launcher3.views.FloatingIconView
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class FullScreenOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorTokens.ColorBackground.resolveColor(context)
        style = Paint.Style.FILL
    }

    private val drawRect = RectF()
    private val targetRect = RectF()
    private val tempRect = RectF()
    private val tempViewBounds = Rect()
    private val screenLocation = IntArray(2)
    private val overlayLocation = IntArray(2)

    private var endView: View? = null
    private var cornerRadius = 0f
    private var drawAlpha = 1f
    private var currentAnimator: Animator? = null

    init {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.TRANSPARENT)
        setWillNotDraw(false)
    }

    fun pointyEndView(view: View) {
        endView = view
        targetRect.setEmpty()
    }

    override fun onDraw(canvas: Canvas) {
        if (drawAlpha <= 0f || drawRect.width() <= 0f || drawRect.height() <= 0f) return
        paint.alpha = (drawAlpha.coerceIn(0f, 1f) * 255f).roundToInt()
        val radius = min(cornerRadius, min(drawRect.width(), drawRect.height()) / 2f)
        if (radius <= 0f) {
            canvas.drawRect(drawRect, paint)
        } else {
            canvas.drawRoundRect(drawRect, radius, radius, paint)
        }
    }

    override fun onDetachedFromWindow() {
        currentAnimator?.cancel()
        currentAnimator = null
        super.onDetachedFromWindow()
    }

    fun startClosingAnimation(
        style: AppClosingAnimation,
        onEnd: (() -> Unit)? = null,
    ) {
        if (!isAttachedToWindow || width <= 0 || height <= 0) {
            if (isAttachedToWindow) {
                addOnLayoutChangeListener(
                    object : View.OnLayoutChangeListener {
                        override fun onLayoutChange(
                            v: View,
                            left: Int,
                            top: Int,
                            right: Int,
                            bottom: Int,
                            oldLeft: Int,
                            oldTop: Int,
                            oldRight: Int,
                            oldBottom: Int,
                        ) {
                            if (width > 0 && height > 0) {
                                removeOnLayoutChangeListener(this)
                                startClosingAnimation(style, onEnd)
                            }
                        }
                    },
                )
            } else {
                post {
                    if (isAttachedToWindow) {
                        startClosingAnimation(style, onEnd)
                    }
                }
            }
            return
        }

        resolveTargetRect()
        resetState()
        val duration = style.overlayDurationMs.coerceAtLeast(120L)
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duration
            addUpdateListener { animation ->
                applyState(style, animation.animatedValue as Float)
            }
            addListener(object : AnimatorListenerAdapter() {
                private var finished = false

                override fun onAnimationEnd(animation: Animator) {
                    if (finished) return
                    finished = true
                    currentAnimator = null
                    (parent as? ViewGroup)?.removeView(this@FullScreenOverlayView)
                    onEnd?.invoke()
                }
            })
        }
        currentAnimator = animator
        animator.start()
    }

    private fun resolveTargetRect() {
        val widthF = width.toFloat()
        val heightF = height.toFloat()
        val fallbackRadius = 24f * resources.displayMetrics.density
        targetRect.set(
            widthF / 2f - fallbackRadius,
            heightF / 2f - fallbackRadius,
            widthF / 2f + fallbackRadius,
            heightF / 2f + fallbackRadius,
        )

        val view = endView ?: return
        val launcher = Launcher.getLauncher(context)
        if (launcher != null) {
            try {
                FloatingIconView.getLocationBoundsForView(
                    launcher,
                    view,
                    false /* isOpening */,
                    tempRect,
                    tempViewBounds,
                )
                if (tempRect.width() > 0f && tempRect.height() > 0f) {
                    launcher.dragLayer.getLocationOnScreen(screenLocation)
                    getLocationOnScreen(overlayLocation)
                    val offsetX = screenLocation[0] - overlayLocation[0]
                    val offsetY = screenLocation[1] - overlayLocation[1]
                    targetRect.set(
                        tempRect.left + offsetX,
                        tempRect.top + offsetY,
                        tempRect.right + offsetX,
                        tempRect.bottom + offsetY,
                    )
                    return
                }
            } catch (_: Throwable) {
                // Fall back to the entire view bounds.
            }
        }

        view.getLocationOnScreen(screenLocation)
        getLocationOnScreen(overlayLocation)
        val left = screenLocation[0] - overlayLocation[0]
        val top = screenLocation[1] - overlayLocation[1]
        targetRect.set(
            left.toFloat(),
            top.toFloat(),
            (left + view.width).toFloat(),
            (top + view.height).toFloat(),
        )
    }

    private fun resetState() {
        scaleX = 1f
        scaleY = 1f
        translationX = 0f
        translationY = 0f
        alpha = 1f
        drawRect.set(0f, 0f, width.toFloat(), height.toFloat())
        cornerRadius = 0f
        drawAlpha = 1f
        paint.alpha = 255
        invalidate()
    }

    private fun applyState(style: AppClosingAnimation, progress: Float) {
        val widthF = width.toFloat()
        val heightF = height.toFloat()
        val centerX = widthF / 2f
        val centerY = heightF / 2f
        val spec = style.spec

        when (style) {
            AppClosingAnimation.DEFAULT,
            AppClosingAnimation.SETTLE,
            AppClosingAnimation.GLIDE,
            AppClosingAnimation.CASCADE,
            AppClosingAnimation.IRIS,
            AppClosingAnimation.MAGNET,
            -> {
                val eased = spec.easing.getInterpolation(progress).coerceIn(0f, 1f)
                drawRect.set(
                    lerp(0f, targetRect.left, eased),
                    lerp(0f, targetRect.top, eased),
                    lerp(widthF, targetRect.right, eased),
                    lerp(heightF, targetRect.bottom, eased),
                )
                if (style == AppClosingAnimation.CASCADE) {
                    drawRect.offset(0f, heightF * 0.035f * sin(eased * Math.PI).toFloat())
                }
                cornerRadius = min(drawRect.width(), drawRect.height()) / 2f *
                    style.radiusProgress(eased)
                drawAlpha = fadeAfter(style, progress)
            }

            AppClosingAnimation.DRIFT -> {
                val eased = spec.easing.getInterpolation(progress).coerceIn(0f, 1f)
                val scale = 1f - 0.08f * eased
                drawRect.set(
                    centerX - widthF * scale / 2f,
                    centerY - heightF * scale / 2f,
                    centerX + widthF * scale / 2f,
                    centerY + heightF * scale / 2f,
                )
                drawRect.offset(
                    (targetRect.centerX() - centerX) * 0.28f * eased,
                    heightF * 0.14f * eased,
                )
                cornerRadius = min(widthF, heightF) / 2f * 0.55f * eased
                drawAlpha = 1f - eased
            }

            AppClosingAnimation.FADE,
            AppClosingAnimation.RIPPLE,
            -> {
                val scale = style.lightweightScale(progress)
                val eased = style.lightweightEasedProgress(progress).coerceIn(0f, 1f)
                drawRect.set(
                    centerX - widthF * scale / 2f,
                    centerY - heightF * scale / 2f,
                    centerX + widthF * scale / 2f,
                    centerY + heightF * scale / 2f,
                )
                val radiusFraction =
                    if (style == AppClosingAnimation.RIPPLE) 0.55f else 0.35f
                cornerRadius = min(widthF, heightF) / 2f * radiusFraction * eased
                drawAlpha = style.lightweightAlpha(progress)
            }
        }
        invalidate()
    }

    private fun fadeAfter(style: AppClosingAnimation, progress: Float): Float {
        val start = style.spec.overlayFadeStart.coerceIn(0f, 1f)
        if (progress <= start) return 1f
        val remaining = (1f - start).coerceAtLeast(0.0001f)
        val fraction = ((progress - start) / remaining).coerceIn(0f, 1f)
        return 1f - style.spec.fadeOutEasing.getInterpolation(fraction).coerceIn(0f, 1f)
    }

    private fun lerp(start: Float, end: Float, fraction: Float): Float =
        start + (end - start) * fraction
}

fun Activity.showFullScreenOverlay(
    rootView: ViewGroup? = null,
    endView: View,
    onOverlayReady: () -> Unit,
) {
    val pref2 = PreferenceManager2.getInstance(this)
    val style = pref2.appClosingAnimation.cached()
    val overlayView = FullScreenOverlayView(this)
    val targetRootView = rootView ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)
    overlayView.pointyEndView(endView)
    targetRootView?.addView(overlayView)
    overlayView.startClosingAnimation(style, onOverlayReady)
}
