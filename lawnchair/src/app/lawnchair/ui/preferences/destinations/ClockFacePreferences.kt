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
import android.graphics.Outline
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.HdrAuto
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.lawnchair.clockface.ClockFaceConfig
import app.lawnchair.clockface.ClockFaceContract
import app.lawnchair.clockface.plugin.ClockFaceView
import app.lawnchair.ui.ModalBottomSheetContent
import app.lawnchair.ui.preferences.components.colorpreference.pickers.CustomColorPicker
import app.lawnchair.ui.preferences.components.controls.ClickablePreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.ListPreferenceEntry
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.getSteps
import app.lawnchair.ui.preferences.components.controls.snapSliderValue
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.util.bottomSheetHandler
import com.android.launcher3.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private data class ClockFaceSettings(
    val face: String = ClockFaceContract.DEFAULT_FACE,
    val color: Int = ClockFaceContract.COLOR_DEFAULT,
    val font: String = ClockFaceContract.FONT_DEFAULT,
    val fontElongation: Float = ClockFaceContract.DEFAULT_FONT_ELONGATION,
    val scale: Float = ClockFaceContract.DEFAULT_SCALE,
    val offsetX: Float = ClockFaceContract.DEFAULT_OFFSET,
    val offsetY: Float = ClockFaceContract.DEFAULT_OFFSET,
    val gradientEnabled: Boolean = ClockFaceContract.DEFAULT_GRADIENT_ENABLED,
    val gradientStart: Int = ClockFaceContract.DEFAULT_GRADIENT_START,
    val gradientEnd: Int = ClockFaceContract.DEFAULT_GRADIENT_END,
    val gradientAngle: Int = ClockFaceContract.DEFAULT_GRADIENT_ANGLE,
    val showDate: Boolean = ClockFaceContract.DEFAULT_SHOW_DATE,
    val dateScale: Float = ClockFaceContract.DEFAULT_DATE_SCALE,
    val dateOffsetX: Float = ClockFaceContract.DEFAULT_DATE_OFFSET,
    val dateOffsetY: Float = ClockFaceContract.DEFAULT_DATE_OFFSET,
) {
    fun toConfig(): ClockFaceConfig = ClockFaceConfig(
        face,
        color,
        font,
        fontElongation,
        scale,
        offsetX,
        offsetY,
        gradientEnabled,
        gradientStart,
        gradientEnd,
        gradientAngle,
        showDate,
        dateScale,
        dateOffsetX,
        dateOffsetY,
    )
}

@Composable
fun ClockFacePreferences() {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(ClockFaceSettings()) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        settings = withContext(Dispatchers.IO) { readClockFaceSettings(context) }
        loaded = true
    }

    LaunchedEffect(settings, loaded) {
        if (!loaded) return@LaunchedEffect
        delay(120)
        withContext(Dispatchers.IO) { writeClockFaceSettings(context, settings) }
    }

    val faceLabels = mapOf(
        ClockFaceContract.FACE_STACKED to R.string.clock_face_face_stacked,
        ClockFaceContract.FACE_INLINE to R.string.clock_face_face_inline,
        ClockFaceContract.FACE_ANALOG to R.string.clock_face_face_analog,
    )
    val faceEntries = ClockFaceContract.FACE_IDS.map { faceId ->
        val labelRes = faceLabels[faceId] ?: R.string.clock_face_face_stacked
        ListPreferenceEntry(
            value = faceId,
            label = { stringResource(labelRes) },
        )
    }

    val fontLabels = mapOf(
        ClockFaceContract.FONT_DEFAULT to R.string.clock_face_font_default,
        ClockFaceContract.FONT_THIN to R.string.clock_face_font_thin,
        ClockFaceContract.FONT_LIGHT to R.string.clock_face_font_light,
        ClockFaceContract.FONT_REGULAR to R.string.clock_face_font_regular,
        ClockFaceContract.FONT_MEDIUM to R.string.clock_face_font_medium,
        ClockFaceContract.FONT_BOLD to R.string.clock_face_font_bold,
        ClockFaceContract.FONT_BLACK to R.string.clock_face_font_black,
        ClockFaceContract.FONT_CONDENSED to R.string.clock_face_font_condensed,
        ClockFaceContract.FONT_CONDENSED_BOLD to R.string.clock_face_font_condensed_bold,
        ClockFaceContract.FONT_ELONGATED to R.string.clock_face_font_elongated,
        ClockFaceContract.FONT_SERIF to R.string.clock_face_font_serif,
        ClockFaceContract.FONT_SERIF_BOLD to R.string.clock_face_font_serif_bold,
        ClockFaceContract.FONT_SERIF_ITALIC to R.string.clock_face_font_serif_italic,
        ClockFaceContract.FONT_MONO to R.string.clock_face_font_mono,
        ClockFaceContract.FONT_CASUAL to R.string.clock_face_font_casual,
        ClockFaceContract.FONT_CURSIVE to R.string.clock_face_font_cursive,
    )
    val fontEntries = ClockFaceContract.FONT_IDS.map { fontId ->
        val labelRes = fontLabels[fontId] ?: R.string.clock_face_font_default
        ListPreferenceEntry(
            value = fontId,
            label = { stringResource(labelRes) },
        )
    }

    PreferenceLayout(
        label = stringResource(id = R.string.clock_face_title),
    ) {
        ClockFacePreview(
            settings = settings,
            onSettingsChange = { settings = it },
        )

        PreferenceGroup {
            ListPreference(
                entries = faceEntries,
                value = settings.face,
                onValueChange = { face ->
                    settings = settings.copy(face = face)
                },
                label = stringResource(id = R.string.clock_face_face_label),
                description = stringResource(id = R.string.clock_face_description),
            )
        }

        PreferenceGroup(heading = stringResource(id = R.string.clock_face_style_heading)) {
            ListPreference(
                entries = fontEntries,
                value = settings.font,
                onValueChange = { font ->
                    settings = settings.copy(font = font)
                },
                label = stringResource(id = R.string.clock_face_font_label),
            )
            if (settings.font == ClockFaceContract.FONT_ELONGATED) {
                ClockSliderPreference(
                    label = stringResource(id = R.string.clock_face_font_elongation_label),
                    value = settings.fontElongation,
                    valueRange = ClockFaceContract.MIN_FONT_ELONGATION..ClockFaceContract.MAX_FONT_ELONGATION,
                    step = 0.05f,
                    showAsPercentage = true,
                    onValueChange = { value ->
                        settings = settings.copy(fontElongation = value)
                    },
                )
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.clock_face_color_heading)) {
            SwitchPreference(
                checked = settings.gradientEnabled,
                onCheckedChange = { enabled ->
                    settings = settings.copy(gradientEnabled = enabled)
                },
                label = stringResource(id = R.string.clock_face_gradient_label),
                description = stringResource(id = R.string.clock_face_gradient_description),
            )
            if (settings.gradientEnabled) {
                ClockColorPreference(
                    label = stringResource(id = R.string.clock_face_gradient_start),
                    color = settings.gradientStart,
                    defaultColor = ClockFaceContract.DEFAULT_GRADIENT_START,
                    allowDefault = false,
                    onColorChange = { color ->
                        settings = settings.copy(gradientStart = color)
                    },
                )
                ClockColorPreference(
                    label = stringResource(id = R.string.clock_face_gradient_end),
                    color = settings.gradientEnd,
                    defaultColor = ClockFaceContract.DEFAULT_GRADIENT_END,
                    allowDefault = false,
                    onColorChange = { color ->
                        settings = settings.copy(gradientEnd = color)
                    },
                )
                ClockSliderPreference(
                    label = stringResource(id = R.string.clock_face_gradient_angle),
                    supportingText = stringResource(
                        id = R.string.clock_face_gradient_angle_description,
                    ),
                    value = settings.gradientAngle.toFloat(),
                    valueRange = 0f..345f,
                    step = 15f,
                    showUnit = "°",
                    onValueChange = { value ->
                        settings = settings.copy(gradientAngle = value.roundToInt())
                    },
                )
            } else {
                ClockColorPreference(
                    label = stringResource(id = R.string.clock_face_color_label),
                    color = settings.color,
                    defaultColor = ClockFaceContract.colorFor(settings.face),
                    allowDefault = true,
                    onColorChange = { color ->
                        settings = settings.copy(color = color)
                    },
                )
            }
        }

        PreferenceGroup(heading = stringResource(id = R.string.clock_face_size_position_heading)) {
            ClockSliderPreference(
                label = stringResource(id = R.string.clock_face_size_label),
                value = settings.scale,
                valueRange = ClockFaceContract.MIN_SCALE..ClockFaceContract.MAX_SCALE,
                step = 0.05f,
                showAsPercentage = true,
                onValueChange = { value ->
                    settings = settings.copy(scale = value)
                },
            )
            ClockSliderPreference(
                label = stringResource(id = R.string.clock_face_position_x_label),
                value = settings.offsetX,
                valueRange = ClockFaceContract.MIN_OFFSET..ClockFaceContract.MAX_OFFSET,
                step = 0.05f,
                showAsPercentage = true,
                onValueChange = { value ->
                    settings = settings.copy(offsetX = value)
                },
            )
            ClockSliderPreference(
                label = stringResource(id = R.string.clock_face_position_y_label),
                value = settings.offsetY,
                valueRange = ClockFaceContract.MIN_OFFSET..ClockFaceContract.MAX_OFFSET,
                step = 0.05f,
                showAsPercentage = true,
                onValueChange = { value ->
                    settings = settings.copy(offsetY = value)
                },
            )
            ClickablePreference(
                label = stringResource(id = R.string.clock_face_reset_position),
                subtitle = stringResource(id = R.string.clock_face_reset_position_description),
                onClick = {
                    settings = settings.copy(
                        scale = ClockFaceContract.DEFAULT_SCALE,
                        offsetX = ClockFaceContract.DEFAULT_OFFSET,
                        offsetY = ClockFaceContract.DEFAULT_OFFSET,
                    )
                },
            )
        }

        PreferenceGroup(heading = stringResource(id = R.string.clock_face_date_heading)) {
            SwitchPreference(
                checked = settings.showDate,
                onCheckedChange = { showDate ->
                    settings = settings.copy(showDate = showDate)
                },
                label = stringResource(id = R.string.clock_face_show_date_label),
                description = stringResource(id = R.string.clock_face_show_date_description),
            )
            if (settings.showDate) {
                ClockSliderPreference(
                    label = stringResource(id = R.string.clock_face_date_size_label),
                    value = settings.dateScale,
                    valueRange = ClockFaceContract.MIN_DATE_SCALE..ClockFaceContract.MAX_DATE_SCALE,
                    step = 0.05f,
                    showAsPercentage = true,
                    onValueChange = { value ->
                        settings = settings.copy(dateScale = value)
                    },
                )
                ClockSliderPreference(
                    label = stringResource(id = R.string.clock_face_date_position_x_label),
                    value = settings.dateOffsetX,
                    valueRange = ClockFaceContract.MIN_OFFSET..ClockFaceContract.MAX_OFFSET,
                    step = 0.05f,
                    showAsPercentage = true,
                    onValueChange = { value ->
                        settings = settings.copy(dateOffsetX = value)
                    },
                )
                ClockSliderPreference(
                    label = stringResource(id = R.string.clock_face_date_position_y_label),
                    value = settings.dateOffsetY,
                    valueRange = ClockFaceContract.MIN_OFFSET..ClockFaceContract.MAX_OFFSET,
                    step = 0.05f,
                    showAsPercentage = true,
                    onValueChange = { value ->
                        settings = settings.copy(dateOffsetY = value)
                    },
                )
                ClickablePreference(
                    label = stringResource(id = R.string.clock_face_reset_date),
                    subtitle = stringResource(id = R.string.clock_face_reset_date_description),
                    onClick = {
                        settings = settings.copy(
                            dateScale = ClockFaceContract.DEFAULT_DATE_SCALE,
                            dateOffsetX = ClockFaceContract.DEFAULT_DATE_OFFSET,
                            dateOffsetY = ClockFaceContract.DEFAULT_DATE_OFFSET,
                        )
                    },
                )
            }
        }
    }
}

private const val CLOCK_HOST_TOP_FRACTION = 0.068f

private class ClockPreviewHost(context: Context) : FrameLayout(context) {
    private val mScreen: FrameLayout
    val clock: ClockFaceView

    init {
        val metrics = resources.displayMetrics
        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        setClipChildren(true)
        setClipToPadding(true)
        setClipToOutline(true)
        val cornerRadius = 26f * metrics.density
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, cornerRadius)
            }
        }
        mScreen = FrameLayout(context).apply {
            clipChildren = true
            clipToPadding = true
        }
        addView(mScreen, FrameLayout.LayoutParams(screenWidth, screenHeight))
        clock = ClockFaceView(context, ClockFaceConfig.defaults())
        clock.isClickable = false
        clock.isFocusable = false
        clock.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER_HORIZONTAL or Gravity.TOP,
        ).apply {
            topMargin = (screenHeight * CLOCK_HOST_TOP_FRACTION).roundToInt()
        }
        mScreen.addView(clock)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        val screenWidth = mScreen.width
        if (screenWidth <= 0 || width <= 0) return
        val scale = width.toFloat() / screenWidth
        mScreen.pivotX = 0f
        mScreen.pivotY = 0f
        mScreen.scaleX = scale
        mScreen.scaleY = scale
    }
}

@Composable
private fun ClockFacePreview(
    settings: ClockFaceSettings,
    onSettingsChange: (ClockFaceSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val metrics = remember { context.resources.displayMetrics }
    val screenWidthDp = metrics.widthPixels / metrics.density
    val screenHeightDp = metrics.heightPixels / metrics.density
    val previewWidth = 210.dp
    val previewScale = 210f / screenWidthDp
    val previewHeight = (screenHeightDp * previewScale).dp
    val previewSize = remember { mutableStateOf(IntSize.Zero) }
    val currentSettings by rememberUpdatedState(settings)
    val currentOnSettingsChange by rememberUpdatedState(onSettingsChange)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(previewWidth)
                .height(previewHeight)
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF182848),
                            Color(0xFF2B5876),
                            Color(0xFF4E4376),
                            Color(0xFF1B1B2F),
                        ),
                    ),
                )
                .onSizeChanged { previewSize.value = it }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val size = previewSize.value
                        if (size.width <= 0 || size.height <= 0) return@detectTransformGestures
                        val current = currentSettings
                        val newScale = (current.scale * zoom).coerceIn(
                            ClockFaceContract.MIN_SCALE,
                            ClockFaceContract.MAX_SCALE,
                        )
                        val newOffsetX = (current.offsetX + pan.x / size.width).coerceIn(
                            ClockFaceContract.MIN_OFFSET,
                            ClockFaceContract.MAX_OFFSET,
                        )
                        val newOffsetY = (current.offsetY + pan.y / size.height).coerceIn(
                            ClockFaceContract.MIN_OFFSET,
                            ClockFaceContract.MAX_OFFSET,
                        )
                        currentOnSettingsChange(
                            current.copy(
                                scale = newScale,
                                offsetX = newOffsetX,
                                offsetY = newOffsetY,
                            ),
                        )
                    }
                },
        ) {
            AndroidView(
                factory = { ctx ->
                    ClockPreviewHost(ctx).apply {
                        clock.setConfig(settings.toConfig())
                    }
                },
                update = { host ->
                    host.clock.setConfig(settings.toConfig())
                },
                modifier = Modifier.matchParentSize(),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(id = R.string.clock_face_preview_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ClockColorPreference(
    label: String,
    color: Int,
    defaultColor: Int,
    allowDefault: Boolean,
    onColorChange: (Int) -> Unit,
) {
    val bottomSheetHandler = bottomSheetHandler
    val effectiveColor = if (color == ClockFaceContract.COLOR_DEFAULT) defaultColor else color
    val description = if (allowDefault && color == ClockFaceContract.COLOR_DEFAULT) {
        stringResource(id = R.string.clock_face_color_default)
    } else {
        colorToHex(effectiveColor)
    }
    PreferenceTemplate(
        title = { Text(text = label) },
        description = { Text(text = description) },
        endWidget = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(effectiveColor))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
            ) {
                if (color == ClockFaceContract.COLOR_DEFAULT) {
                    Icon(
                        imageVector = Icons.Rounded.HdrAuto,
                        contentDescription = null,
                        tint = if (Color(effectiveColor).luminance() > 0.5f) {
                            Color.Black
                        } else {
                            Color.White
                        },
                    )
                }
            }
        },
        modifier = Modifier.clickable {
            bottomSheetHandler.show {
                ClockColorSheet(
                    title = label,
                    initialColor = color,
                    defaultColor = defaultColor,
                    allowDefault = allowDefault,
                    onColorChange = onColorChange,
                    onDismiss = { bottomSheetHandler.hide() },
                )
            }
        },
    )
}

@Composable
private fun ClockColorSheet(
    title: String,
    initialColor: Int,
    defaultColor: Int,
    allowDefault: Boolean,
    onColorChange: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickedColor by remember { mutableStateOf(initialColor) }
    val presets = remember { ClockFaceContract.COLOR_PRESETS.toList() }
    var tab by remember {
        val startsInCustom = initialColor != ClockFaceContract.COLOR_DEFAULT &&
            !presets.contains(initialColor)
        mutableIntStateOf(if (startsInCustom) 1 else 0)
    }
    val displayedColor = if (pickedColor == ClockFaceContract.COLOR_DEFAULT) {
        defaultColor
    } else {
        pickedColor
    }

    ModalBottomSheetContent(
        title = { Text(text = title) },
        buttons = {
            OutlinedButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.clock_face_done))
            }
        },
        content = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (allowDefault) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                pickedColor = ClockFaceContract.COLOR_DEFAULT
                                onColorChange(ClockFaceContract.COLOR_DEFAULT)
                            },
                        ) {
                            Icon(
                                imageVector = if (pickedColor == ClockFaceContract.COLOR_DEFAULT) {
                                    Icons.Rounded.Done
                                } else {
                                    Icons.Rounded.HdrAuto
                                },
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(id = R.string.clock_face_color_default))
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text(text = stringResource(id = R.string.clock_face_color_presets)) },
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        label = { Text(text = stringResource(id = R.string.clock_face_color_custom)) },
                    )
                }
                if (tab == 0) {
                    ClockColorSwatches(
                        selectedColor = pickedColor,
                        onColorSelected = { selected ->
                            pickedColor = selected
                            onColorChange(selected)
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 260.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        CustomColorPicker(
                            selectedColor = displayedColor,
                            onSelect = { selected ->
                                pickedColor = selected
                                onColorChange(selected)
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ClockColorSwatches(
    selectedColor: Int,
    onColorSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val presets = remember { ClockFaceContract.COLOR_PRESETS.toList() }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        presets.chunked(6).forEach { rowColors ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowColors.forEach { preset ->
                    val selected = selectedColor == preset
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(preset))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape,
                            )
                            .clickable { onColorSelected(preset) },
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Done,
                                contentDescription = null,
                                tint = if (Color(preset).luminance() > 0.5f) {
                                    Color.Black
                                } else {
                                    Color.White
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockSliderPreference(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    onValueChange: (Float) -> Unit,
) {
    PreferenceTemplate(
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = label,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                Text(
                    text = formatSliderValue(value, showAsPercentage, showUnit),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        description = {
            Column {
                if (supportingText != null) {
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                Slider(
                    value = value,
                    onValueChange = { newValue ->
                        onValueChange(snapSliderValue(valueRange.start, newValue, step))
                    },
                    valueRange = valueRange,
                    steps = getSteps(valueRange, step),
                    modifier = Modifier
                        .padding(top = 2.dp, bottom = 12.dp)
                        .padding(horizontal = 10.dp)
                        .height(24.dp),
                )
            }
        },
        modifier = modifier,
        applyPaddings = false,
    )
}

private fun formatSliderValue(value: Float, showAsPercentage: Boolean, showUnit: String): String {
    return if (showAsPercentage) {
        "${(value * 100f).roundToInt()}%$showUnit"
    } else {
        "${value.roundToInt()}$showUnit"
    }
}

private fun colorToHex(color: Int): String {
    return String.format(Locale.US, "#%06X", color and 0xFFFFFF)
}

private fun readClockFaceSettings(context: Context): ClockFaceSettings {
    var cursor: Cursor? = null
    return try {
        cursor = context.contentResolver.query(
            ClockFaceContract.getSelectionUri(context),
            null,
            null,
            null,
            null,
        )
        if (cursor != null && cursor.moveToFirst()) {
            val config = ClockFaceConfig.fromCursor(cursor)
            ClockFaceSettings(
                face = config.face,
                color = config.color,
                font = config.font,
                fontElongation = config.fontElongation,
                scale = config.scale,
                offsetX = config.offsetX,
                offsetY = config.offsetY,
                gradientEnabled = config.gradientEnabled,
                gradientStart = config.gradientStart,
                gradientEnd = config.gradientEnd,
                gradientAngle = config.gradientAngle,
                showDate = config.showDate,
                dateScale = config.dateScale,
                dateOffsetX = config.dateOffsetX,
                dateOffsetY = config.dateOffsetY,
            )
        } else {
            ClockFaceSettings()
        }
    } catch (e: Exception) {
        Log.w("ClockFacePreferences", "Unable to read clock face settings", e)
        ClockFaceSettings()
    } finally {
        cursor?.close()
    }
}

private fun writeClockFaceSettings(context: Context, settings: ClockFaceSettings) {
    try {
        val values: ContentValues = settings.toConfig().toContentValues()
        context.contentResolver.update(
            ClockFaceContract.getSelectionUri(context),
            values,
            null,
            null,
        )
    } catch (e: Exception) {
        Log.w("ClockFacePreferences", "Unable to write clock face settings", e)
    }
}
