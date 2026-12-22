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

enum class RecentsStyle(
    val value: String,
    @StringRes val labelRes: Int,
    @StringRes val descriptionRes: Int,
) {
    DEFAULT(
        "default",
        R.string.recents_style_default,
        R.string.recents_style_default_desc,
    ),
    STACKED(
        "stacked",
        R.string.recents_style_stacked,
        R.string.recents_style_stacked_desc,
    ),
    ORBIT(
        "orbit",
        R.string.recents_style_orbit,
        R.string.recents_style_orbit_desc,
    ),
    FANNED_DECK(
        "fanned_deck",
        R.string.recents_style_fanned_deck,
        R.string.recents_style_fanned_deck_desc,
    ),
    SPOTLIGHT(
        "spotlight",
        R.string.recents_style_spotlight,
        R.string.recents_style_spotlight_desc,
    ),
    ;

    companion object {
        fun fromValue(value: String): RecentsStyle = entries.find { it.value == value } ?: DEFAULT
    }
}
