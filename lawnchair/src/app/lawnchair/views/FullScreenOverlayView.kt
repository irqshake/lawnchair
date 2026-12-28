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
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import app.lawnchair.AppClosingAnimation
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.theme.color.tokens.ColorTokens
import app.lawnchair.util.cached
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class FullScreenOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ColorTokens.ColorBackground.resolveColor(context)
        style = Paint.Style.FILL
    }

    private var endX = 0f
    private var endY = 0f
    private var cornerRadius = 0f
    private var currentAnimator: Animator? = null

    init {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        setBackgroundColor(Color.TRANSPARENT)
        setWillNotDraw(false)
    }

    fun pointyEndView(view: View) {
        val location = IntArray(2)
        view.getLocationOnScreen(location)
        endX = location[0] + view.width / 2f
        endY = location[1] + view.height / 2f
    }

    override fun onDraw(canvas: Canvas) {
        val widthF = width.toFloat()
        val heightF = height.toFloat()
        if (cornerRadius <= 0f) {
            canvas.drawRect(0f, 0f, widthF, heightF, paint)
        } else {
            canvas.drawRoundRect(0f, 0f, widthF, heightF, cornerRadius, cornerRadius, paint)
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
        if (!isAttachedToWindow) {
            post {
                if (isAttachedToWindow) {
                    startClosingAnimation(style, onEnd)
                }
            }
            return
        }
        if (endX == 0f && endY == 0f) {
            endX = width / 2f
            endY = height / 2f
        }

        resetState()
        val duration = style.overlayDurationMs.coerceAtLeast(160L)
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duration
            interpolator = LinearInterpolator()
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

    private fun resetState() {
        alpha = 1f
        scaleX = 1f
        scaleY = 1f
        translationX = 0f
        translationY = 0f
        if (cornerRadius != 0f) {
            cornerRadius = 0f
            invalidate()
        }
    }

    private fun applyState(style: AppClosingAnimation, progress: Float) {
        val dx = endX - width / 2f
        val dy = endY - height / 2f
        var targetScale = 1f
        var targetTranslationX = 0f
        var targetTranslationY = 0f
        var targetAlpha = 1f
        var radiusProgress = 0f

        when (style) {
            AppClosingAnimation.DEFAULT,
            AppClosingAnimation.SETTLE,
            AppClosingAnimation.GLIDE,
            AppClosingAnimation.CASCADE,
            AppClosingAnimation.IRIS,
            AppClosingAnimation.MAGNET,
            -> {
                val eased = when (style) {
                    AppClosingAnimation.SETTLE, AppClosingAnimation.IRIS ->
                        SETTLE_EASE.getInterpolation(progress)

                    AppClosingAnimation.GLIDE -> GLIDE_EASE.getInterpolation(progress)
                    AppClosingAnimation.CASCADE -> CASCADE_EASE.getInterpolation(progress)
                    AppClosingAnimation.MAGNET -> SNAP_EASE.getInterpolation(progress)
                    else -> SMOOTH_EASE.getInterpolation(progress)
                }
                targetScale = 1f - eased
                targetTranslationX = dx * eased
                targetTranslationY = dy * eased
                radiusProgress = when (style) {
                    AppClosingAnimation.IRIS -> sqrt(eased.coerceIn(0f, 1f))
                    AppClosingAnimation.SETTLE -> 1f - (1f - eased) * (1f - eased)
                    AppClosingAnimation.CASCADE -> eased * eased * (3f - 2f * eased)
                    AppClosingAnimation.MAGNET -> {
                        val inv = 1f - eased
                        1f - inv * inv * inv
                    }

                    else -> eased
                }
                targetAlpha = when (style) {
                    AppClosingAnimation.GLIDE -> fadeAfter(progress, 0.58f)
                    AppClosingAnimation.MAGNET -> fadeAfter(progress, 0.64f)
                    AppClosingAnimation.IRIS -> fadeAfter(progress, 0.86f)
                    AppClosingAnimation.SETTLE -> fadeAfter(progress, 0.82f)
                    AppClosingAnimation.CASCADE -> fadeAfter(progress, 0.74f)
                    else -> fadeAfter(progress, 0.76f)
                }
                if (style == AppClosingAnimation.CASCADE) {
                    // Give cascading windows a gentle arc instead of a straight linear slide.
                    targetTranslationY += height * 0.035f * sin(eased * Math.PI).toFloat()
                }
            }

            AppClosingAnimation.DRIFT -> {
                val eased = SOFT_EASE.getInterpolation(progress)
                targetScale = 1f - 0.08f * eased
                targetTranslationX = dx * 0.28f * eased
                targetTranslationY = height * 0.14f * eased
                radiusProgress = 0.55f * eased
                targetAlpha = 1f - eased
            }

            AppClosingAnimation.FADE -> {
                val eased = SMOOTH_EASE.getInterpolation(progress)
                targetScale = 1f - 0.05f * eased
                radiusProgress = 0.35f * eased
                targetAlpha = 1f - FADE_OUT_EASE.getInterpolation(progress)
            }

            AppClosingAnimation.RIPPLE -> {
                val eased = SMOOTH_EASE.getInterpolation(progress)
                targetScale = 1f + 0.14f * eased
                radiusProgress = 0.55f * eased
                targetAlpha = 1f - progress * progress * (3f - 2f * progress)
            }
        }

        scaleX = targetScale.coerceAtLeast(0.01f)
        scaleY = targetScale.coerceAtLeast(0.01f)
        translationX = targetTranslationX
        translationY = targetTranslationY
        alpha = targetAlpha.coerceIn(0f, 1f)

        val newRadius = width / 2f * radiusProgress
        if (abs(newRadius - cornerRadius) > 0.5f) {
            cornerRadius = newRadius
            invalidate()
        }
    }

    private fun fadeAfter(progress: Float, start: Float): Float {
        if (progress <= start) return 1f
        return 1f - SOFT_EASE.getInterpolation((progress - start) / (1f - start))
    }

    companion object {
        private val SMOOTH_EASE = PathInterpolator(0.22f, 1f, 0.36f, 1f)
        private val SETTLE_EASE = PathInterpolator(0.18f, 0.95f, 0.22f, 1f)
        private val GLIDE_EASE = PathInterpolator(0.25f, 0.82f, 0.25f, 1f)
        private val CASCADE_EASE = PathInterpolator(0.16f, 0.86f, 0.28f, 1f)
        private val SNAP_EASE = PathInterpolator(0.55f, 0f, 0.15f, 1f)
        private val SOFT_EASE = PathInterpolator(0.3f, 0.1f, 0.25f, 1f)
        private val FADE_OUT_EASE = PathInterpolator(0.4f, 0f, 0.75f, 1f)
    }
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
