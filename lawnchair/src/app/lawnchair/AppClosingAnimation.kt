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
    val overlaySupported: Boolean,
    val overlayDurationMs: Long,
) {
    DEFAULT(
        "default",
        R.string.app_closing_animation_default,
        overlaySupported = true,
        overlayDurationMs = 420L,
    ),
    SETTLE(
        "settle",
        R.string.app_closing_animation_settle,
        overlaySupported = true,
        overlayDurationMs = 460L,
    ),
    GLIDE(
        "glide",
        R.string.app_closing_animation_glide,
        overlaySupported = true,
        overlayDurationMs = 360L,
    ),
    DRIFT(
        "drift",
        R.string.app_closing_animation_drift,
        overlaySupported = true,
        overlayDurationMs = 360L,
    ),
    FADE(
        "fade",
        R.string.app_closing_animation_fade,
        overlaySupported = true,
        overlayDurationMs = 260L,
    ),
    FEATHER(
        "feather",
        R.string.app_closing_animation_feather,
        overlaySupported = true,
        overlayDurationMs = 220L,
    ),
    POCKET(
        "pocket",
        R.string.app_closing_animation_pocket,
        overlaySupported = true,
        overlayDurationMs = 340L,
    ),
    CASCADE(
        "cascade",
        R.string.app_closing_animation_cascade,
        overlaySupported = false,
        overlayDurationMs = 420L,
    ),
    IRIS(
        "iris",
        R.string.app_closing_animation_iris,
        overlaySupported = true,
        overlayDurationMs = 460L,
    ),
    MAGNET(
        "magnet",
        R.string.app_closing_animation_magnet,
        overlaySupported = true,
        overlayDurationMs = 340L,
    ),
    RIPPLE(
        "ripple",
        R.string.app_closing_animation_ripple,
        overlaySupported = true,
        overlayDurationMs = 360L,
    ),
    SYSTEM_DEFAULT(
        "system_default",
        R.string.app_closing_animation_system_default,
        overlaySupported = true,
        overlayDurationMs = 0L,
    ),
    ;

    /**
     * Whether this style needs Lawnchair to be the system recents provider for full
     * window-level rendering. All other styles can also run through the GestureNavContract
     * launcher overlay when recents are unavailable.
     */
    val requiresRecents: Boolean
        get() = !overlaySupported

    companion object {
        /**
         * Parses both current style values and legacy overlay values so existing settings keep
         * working after the upgrade.
         */
        fun fromValue(value: String): AppClosingAnimation = when (value) {
            "none" -> SYSTEM_DEFAULT
            "suck_in" -> DEFAULT
            "fade_in" -> FADE
            else -> entries.find { it.value == value } ?: DEFAULT
        }
    }
}
