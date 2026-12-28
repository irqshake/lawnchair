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

import androidx.annotation.StringRes
import com.android.launcher3.R

enum class AppClosingAnimation(
    val value: String,
    @StringRes val labelRes: Int,
    val overlayDurationMs: Long,
) {
    DEFAULT(
        "default",
        R.string.app_closing_animation_default,
        overlayDurationMs = 420L,
    ),
    SETTLE(
        "settle",
        R.string.app_closing_animation_settle,
        overlayDurationMs = 480L,
    ),
    GLIDE(
        "glide",
        R.string.app_closing_animation_glide,
        overlayDurationMs = 340L,
    ),
    DRIFT(
        "drift",
        R.string.app_closing_animation_drift,
        overlayDurationMs = 380L,
    ),
    FADE(
        "fade",
        R.string.app_closing_animation_fade,
        overlayDurationMs = 240L,
    ),
    CASCADE(
        "cascade",
        R.string.app_closing_animation_cascade,
        overlayDurationMs = 460L,
    ),
    IRIS(
        "iris",
        R.string.app_closing_animation_iris,
        overlayDurationMs = 520L,
    ),
    MAGNET(
        "magnet",
        R.string.app_closing_animation_magnet,
        overlayDurationMs = 320L,
    ),
    RIPPLE(
        "ripple",
        R.string.app_closing_animation_ripple,
        overlayDurationMs = 340L,
    ),
    ;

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
