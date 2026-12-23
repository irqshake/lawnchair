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

enum class AppOpeningAnimation(
    val value: String,
    @StringRes val labelRes: Int,
) {
    DEFAULT("default", R.string.app_opening_animation_default),
    FAST("fast", R.string.app_opening_animation_fast),
    FADE("fade", R.string.app_opening_animation_fade),
    SCALE_UP("scale_up", R.string.app_opening_animation_scale_up),
    SILKY("silky", R.string.app_opening_animation_silky),
    FLUID("fluid", R.string.app_opening_animation_fluid),
    BLOOM("bloom", R.string.app_opening_animation_bloom),
    RISE("rise", R.string.app_opening_animation_rise),
    POP("pop", R.string.app_opening_animation_pop),
    SYSTEM_DEFAULT("system_default", R.string.app_opening_animation_system_default),
    ;

    /**
     * Whether this animation needs Lawnchair to be the system recents provider. The platform
     * ignores custom window animation resources for task launches from other launchers, so only
     * [DEFAULT], [SCALE_UP] and [SYSTEM_DEFAULT] are honored without that role.
     */
    val requiresRecents: Boolean
        get() = this !in platformSupported

    companion object {
        val platformSupported = setOf(DEFAULT, SCALE_UP, SYSTEM_DEFAULT)

        fun fromValue(value: String): AppOpeningAnimation = entries.find { it.value == value } ?: DEFAULT
    }
}
