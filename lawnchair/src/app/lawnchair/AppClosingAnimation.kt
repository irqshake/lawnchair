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

package app.lawnchair

import android.view.animation.Interpolator
import android.view.animation.PathInterpolator
import androidx.annotation.StringRes
import com.android.app.animation.Interpolators
import com.android.launcher3.R
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

private val SMOOTH_EASE = PathInterpolator(0.22f, 1f, 0.36f, 1f)
private val SETTLE_EASE = PathInterpolator(0.18f, 0.95f, 0.22f, 1f)
private val GLIDE_EASE = PathInterpolator(0.25f, 0.82f, 0.25f, 1f)
private val CASCADE_EASE = PathInterpolator(0.16f, 0.86f, 0.28f, 1f)
private val SNAP_EASE = PathInterpolator(0.55f, 0f, 0.15f, 1f)
private val SOFT_EASE = PathInterpolator(0.3f, 0.1f, 0.25f, 1f)
private val FADE_OUT_EASE = PathInterpolator(0.4f, 0f, 0.75f, 1f)

/**
 * Shared timing and spring tuning for a closing style. Quickstep springs, lightweight/fallback
 * transitions, the GNC overlay and the launcher content reveal all read from this single spec so
 * they stay in sync.
 */
class ClosingAnimationSpec(
    val durationMs: Long,
    val stiffnessScale: Float = 1f,
    val dampingScale: Float = 1f,
    val scaleStiffnessFactor: Float = 1f,
    val scaleDampingFactor: Float = 1f,
    val velocityScaleX: Float = 1f,
    val velocityScaleY: Float = 1f,
    val easing: Interpolator = SMOOTH_EASE,
    val fadeOutEasing: Interpolator = SOFT_EASE,
    val windowAlphaStart: Float = 0f,
    val windowAlphaEnd: Float = 0.88f,
    val overlayFadeStart: Float = 0.76f,
)

enum class AppClosingAnimation(
    val value: String,
    @StringRes val labelRes: Int,
    val spec: ClosingAnimationSpec,
) {
    DEFAULT(
        "default",
        R.string.app_closing_animation_default,
        ClosingAnimationSpec(
            durationMs = 420L,
            easing = SMOOTH_EASE,
        ),
    ),
    SETTLE(
        "settle",
        R.string.app_closing_animation_settle,
        ClosingAnimationSpec(
            durationMs = 480L,
            stiffnessScale = 0.90f,
            dampingScale = 1.22f,
            scaleStiffnessFactor = 0.94f,
            scaleDampingFactor = 1.18f,
            velocityScaleY = 0.62f,
            easing = SETTLE_EASE,
            windowAlphaStart = 0.14f,
            windowAlphaEnd = 0.94f,
            overlayFadeStart = 0.82f,
        ),
    ),
    GLIDE(
        "glide",
        R.string.app_closing_animation_glide,
        ClosingAnimationSpec(
            durationMs = 340L,
            stiffnessScale = 1.28f,
            dampingScale = 1.18f,
            scaleStiffnessFactor = 1.32f,
            scaleDampingFactor = 1.14f,
            velocityScaleY = 1.08f,
            easing = GLIDE_EASE,
            windowAlphaStart = 0.04f,
            windowAlphaEnd = 0.88f,
            overlayFadeStart = 0.58f,
        ),
    ),
    DRIFT(
        "drift",
        R.string.app_closing_animation_drift,
        ClosingAnimationSpec(
            durationMs = 380L,
            stiffnessScale = 0.80f,
            dampingScale = 1.08f,
            scaleStiffnessFactor = 0.84f,
            scaleDampingFactor = 1.02f,
            velocityScaleY = 0.20f,
            easing = SOFT_EASE,
            windowAlphaStart = 0.10f,
            windowAlphaEnd = 0.95f,
            overlayFadeStart = 0f,
        ),
    ),
    FADE(
        "fade",
        R.string.app_closing_animation_fade,
        ClosingAnimationSpec(
            durationMs = 240L,
            easing = SMOOTH_EASE,
            fadeOutEasing = FADE_OUT_EASE,
        ),
    ),
    CASCADE(
        "cascade",
        R.string.app_closing_animation_cascade,
        ClosingAnimationSpec(
            durationMs = 460L,
            stiffnessScale = 1.05f,
            dampingScale = 1.12f,
            scaleStiffnessFactor = 1.12f,
            scaleDampingFactor = 1.06f,
            velocityScaleY = 0.82f,
            easing = CASCADE_EASE,
            windowAlphaStart = 0.08f,
            windowAlphaEnd = 0.90f,
            overlayFadeStart = 0.74f,
        ),
    ),
    IRIS(
        "iris",
        R.string.app_closing_animation_iris,
        ClosingAnimationSpec(
            durationMs = 520L,
            stiffnessScale = 1.12f,
            dampingScale = 1.16f,
            scaleStiffnessFactor = 1.02f,
            scaleDampingFactor = 1.20f,
            velocityScaleY = 0.95f,
            easing = SETTLE_EASE,
            windowAlphaStart = 0f,
            windowAlphaEnd = 0.95f,
            overlayFadeStart = 0.86f,
        ),
    ),
    MAGNET(
        "magnet",
        R.string.app_closing_animation_magnet,
        ClosingAnimationSpec(
            durationMs = 320L,
            stiffnessScale = 1.85f,
            dampingScale = 1.28f,
            scaleStiffnessFactor = 1.80f,
            scaleDampingFactor = 1.24f,
            velocityScaleY = 1.28f,
            easing = SNAP_EASE,
            windowAlphaStart = 0.04f,
            windowAlphaEnd = 0.86f,
            overlayFadeStart = 0.64f,
        ),
    ),
    RIPPLE(
        "ripple",
        R.string.app_closing_animation_ripple,
        ClosingAnimationSpec(
            durationMs = 340L,
            easing = SMOOTH_EASE,
        ),
    ),
    ;

    val overlayDurationMs: Long
        get() = spec.durationMs

    val isLightweight: Boolean
        get() = this == FADE || this == RIPPLE

    /** Corner-radius curve shared by the Quickstep spring runner and the fallback overlay. */
    fun radiusProgress(progress: Float): Float {
        val clamped = progress.coerceIn(0f, 1f)
        return when (this) {
            IRIS -> sqrt(clamped)
            SETTLE -> 1f - (1f - clamped) * (1f - clamped)
            CASCADE, DRIFT -> clamped * clamped * (3f - 2f * clamped)
            MAGNET -> {
                val inverse = 1f - clamped
                1f - inverse * inverse * inverse
            }
            else -> clamped
        }
    }

    fun lightweightEasedProgress(progress: Float): Float =
        if (this == RIPPLE) {
            Interpolators.DECELERATE_1_5.getInterpolation(progress)
        } else {
            Interpolators.DECELERATE_1_7.getInterpolation(progress)
        }

    fun lightweightScale(progress: Float): Float {
        val endScale = if (this == RIPPLE) 1.12f else 0.94f
        return 1f + (endScale - 1f) * lightweightEasedProgress(progress)
    }

    fun lightweightAlpha(progress: Float): Float =
        if (this == RIPPLE) {
            1f - min(1f, progress.coerceAtLeast(0f).pow(1.35f))
        } else {
            1f - Interpolators.ACCELERATE_1_5.getInterpolation(progress)
        }

    fun lightweightShadowFactor(progress: Float): Float =
        0.55f * (1f - lightweightEasedProgress(progress))

    companion object {
        /**
         * Parses both current style values and removed style values so existing settings keep
         * working after the upgrade.
         */
        fun fromValue(value: String): AppClosingAnimation = when (value) {
            "none", "system_default", "suck_in" -> DEFAULT
            "fade_in", "feather" -> FADE
            "pocket" -> GLIDE
            else -> entries.find { it.value == value } ?: DEFAULT
        }
    }
}
