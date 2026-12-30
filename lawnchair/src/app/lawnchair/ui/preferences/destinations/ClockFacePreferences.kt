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

package app.lawnchair.ui.preferences.destinations

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.clockface.ClockFaceContract
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ClockFacePreferences() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableStateOf(ClockFaceContract.DEFAULT_FACE) }

    LaunchedEffect(Unit) {
        selected = withContext(Dispatchers.IO) { readSelectedFace(context) }
    }

    val labelResources = mapOf(
        ClockFaceContract.FACE_STACKED to R.string.clock_face_face_stacked,
        ClockFaceContract.FACE_INLINE to R.string.clock_face_face_inline,
        ClockFaceContract.FACE_SERIF to R.string.clock_face_face_serif,
        ClockFaceContract.FACE_OUTLINE to R.string.clock_face_face_outline,
        ClockFaceContract.FACE_ANALOG to R.string.clock_face_face_analog,
    )
    val entries = ClockFaceContract.FACE_IDS.map { faceId ->
        val labelRes = labelResources[faceId] ?: R.string.clock_face_face_stacked
        ListPreferenceEntry(
            value = faceId,
            label = { stringResource(labelRes) },
        )
    }

    PreferenceLayout(
        label = stringResource(id = R.string.clock_face_title),
    ) {
        PreferenceGroup {
            ListPreference(
                entries = entries,
                value = selected,
                onValueChange = { face ->
                    selected = face
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            writeSelectedFace(context, face)
                        }
                    }
                },
                label = stringResource(id = R.string.clock_face_face_label),
                description = stringResource(id = R.string.clock_face_description),
            )
        }
    }
}

private fun readSelectedFace(context: Context): String {
    var cursor: Cursor? = null
    return try {
        cursor = context.contentResolver.query(
            ClockFaceContract.getSelectionUri(context),
            arrayOf(ClockFaceContract.COLUMN_FACE),
            null,
            null,
            null,
        )
        val face = if (cursor != null && cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(ClockFaceContract.COLUMN_FACE)
            if (index >= 0) cursor.getString(index) else null
        } else {
            null
        }
        ClockFaceContract.normalize(face)
    } catch (e: Exception) {
        Log.w("ClockFacePreferences", "Unable to read clock face", e)
        ClockFaceContract.DEFAULT_FACE
    } finally {
        cursor?.close()
    }
}

private fun writeSelectedFace(context: Context, face: String) {
    try {
        val values = ContentValues().apply {
            put(ClockFaceContract.COLUMN_FACE, ClockFaceContract.normalize(face))
        }
        context.contentResolver.update(
            ClockFaceContract.getSelectionUri(context),
            values,
            null,
            null,
        )
    } catch (e: Exception) {
        Log.w("ClockFacePreferences", "Unable to write clock face", e)
    }
}
