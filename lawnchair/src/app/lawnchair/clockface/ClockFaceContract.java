package app.lawnchair.clockface;

import android.content.Context;
import android.net.Uri;

/** Shared contract between launcher settings and the SystemUI clock-face plugin. */
public final class ClockFaceContract {
    public static final String COLUMN_FACE = "face";
    public static final String COLUMN_COLOR = "color";
    public static final String COLUMN_CUSTOM_COLOR = "custom_color";
    public static final String COLUMN_FONT = "font";
    public static final String COLUMN_FONT_ELONGATION = "font_elongation";
    public static final String COLUMN_SCALE = "scale";
    public static final String COLUMN_OFFSET_X = "offset_x";
    public static final String COLUMN_OFFSET_Y = "offset_y";
    public static final String COLUMN_GRADIENT_ENABLED = "gradient_enabled";
    public static final String COLUMN_GRADIENT_START = "gradient_start";
    public static final String COLUMN_GRADIENT_END = "gradient_end";
    public static final String COLUMN_GRADIENT_ANGLE = "gradient_angle";
    public static final String COLUMN_SHOW_DATE = "show_date";
    public static final String COLUMN_DATE_SCALE = "date_scale";
    public static final String COLUMN_DATE_OFFSET_X = "date_offset_x";
    public static final String COLUMN_DATE_OFFSET_Y = "date_offset_y";

    public static final String PREF_NAME = "clock_face_selection";
    public static final String PREF_SELECTED_FACE = "selected_face";
    public static final String PREF_COLOR = "clock_color";
    public static final String PREF_FONT = "clock_font";
    public static final String PREF_FONT_ELONGATION = "clock_font_elongation";
    public static final String PREF_SCALE = "clock_scale";
    public static final String PREF_OFFSET_X = "clock_offset_x";
    public static final String PREF_OFFSET_Y = "clock_offset_y";
    public static final String PREF_GRADIENT_ENABLED = "clock_gradient_enabled";
    public static final String PREF_GRADIENT_START = "clock_gradient_start";
    public static final String PREF_GRADIENT_END = "clock_gradient_end";
    public static final String PREF_GRADIENT_ANGLE = "clock_gradient_angle";
    public static final String PREF_SHOW_DATE = "clock_show_date";
    public static final String PREF_DATE_SCALE = "clock_date_scale";
    public static final String PREF_DATE_OFFSET_X = "clock_date_offset_x";
    public static final String PREF_DATE_OFFSET_Y = "clock_date_offset_y";

    public static final int COLOR_DEFAULT = Integer.MIN_VALUE;

    public static final String FACE_STACKED = "stacked";
    public static final String FACE_INLINE = "inline";
    public static final String FACE_ANALOG = "analog";

    public static final String DEFAULT_FACE = FACE_STACKED;

    public static final String[] FACE_IDS = {
        FACE_STACKED,
        FACE_INLINE,
        FACE_ANALOG,
    };

    public static final int[] FACE_COLORS = {
        0xFFFFFFFF,
        0xFFFFFFFF,
        0xFFFFFFFF,
    };

    public static final int[] COLOR_PRESETS = {
        0xFFFFFFFF,
        0xFFF6E7C1,
        0xFFDFF3FF,
        0xFFFFD180,
        0xFFFFAB91,
        0xFFFF8A80,
        0xFFFF80AB,
        0xFFEA80FC,
        0xFFB388FF,
        0xFF8C9EFF,
        0xFF82B1FF,
        0xFF80D8FF,
        0xFF84FFFF,
        0xFFA7FFEB,
        0xFF69F0AE,
        0xFFB2FF59,
        0xFFFFF59D,
        0xFFCFD8DC,
    };

    public static final String FONT_DEFAULT = "default";
    public static final String FONT_THIN = "thin";
    public static final String FONT_LIGHT = "light";
    public static final String FONT_REGULAR = "regular";
    public static final String FONT_MEDIUM = "medium";
    public static final String FONT_BOLD = "bold";
    public static final String FONT_BLACK = "black";
    public static final String FONT_CONDENSED = "condensed";
    public static final String FONT_CONDENSED_BOLD = "condensed_bold";
    public static final String FONT_ELONGATED = "elongated";
    public static final String FONT_SERIF = "serif";
    public static final String FONT_SERIF_BOLD = "serif_bold";
    public static final String FONT_SERIF_ITALIC = "serif_italic";
    public static final String FONT_MONO = "mono";
    public static final String FONT_CASUAL = "casual";
    public static final String FONT_CURSIVE = "cursive";

    public static final String[] FONT_IDS = {
        FONT_DEFAULT,
        FONT_THIN,
        FONT_LIGHT,
        FONT_REGULAR,
        FONT_MEDIUM,
        FONT_BOLD,
        FONT_BLACK,
        FONT_CONDENSED,
        FONT_CONDENSED_BOLD,
        FONT_ELONGATED,
        FONT_SERIF,
        FONT_SERIF_BOLD,
        FONT_SERIF_ITALIC,
        FONT_MONO,
        FONT_CASUAL,
        FONT_CURSIVE,
    };

    public static final float DEFAULT_SCALE = 1.0f;
    public static final float MIN_SCALE = 0.5f;
    public static final float MAX_SCALE = 2.5f;
    public static final float DEFAULT_FONT_ELONGATION = 1.5f;
    public static final float MIN_FONT_ELONGATION = 1.0f;
    public static final float MAX_FONT_ELONGATION = 4.0f;
    public static final float DEFAULT_OFFSET = 0.0f;
    public static final float MIN_OFFSET = -0.5f;
    public static final float MAX_OFFSET = 0.5f;

    public static final boolean DEFAULT_GRADIENT_ENABLED = false;
    public static final int DEFAULT_GRADIENT_START = 0xFFFFFFFF;
    public static final int DEFAULT_GRADIENT_END = 0xFF80D8FF;
    public static final int DEFAULT_GRADIENT_ANGLE = 90;
    public static final boolean DEFAULT_SHOW_DATE = true;
    public static final float DEFAULT_DATE_SCALE = 1.0f;
    public static final float MIN_DATE_SCALE = 0.5f;
    public static final float MAX_DATE_SCALE = 2.5f;
    public static final float DEFAULT_DATE_OFFSET = 0.0f;

    private ClockFaceContract() {
    }

    public static Uri getSelectionUri(Context context) {
        return Uri.parse("content://" + context.getPackageName() + ".clockface/selection");
    }

    public static int indexOf(String faceId) {
        if (faceId != null) {
            for (int i = 0; i < FACE_IDS.length; i++) {
                if (FACE_IDS[i].equals(faceId)) {
                    return i;
                }
            }
        }
        return -1;
    }

    public static String normalize(String faceId) {
        return indexOf(faceId) >= 0 ? faceId : DEFAULT_FACE;
    }

    public static int colorFor(String faceId) {
        int index = indexOf(faceId);
        if (index < 0) {
            index = indexOf(DEFAULT_FACE);
        }
        return FACE_COLORS[index];
    }

    public static int normalizeSolidColor(int color) {
        if (color == COLOR_DEFAULT) {
            return COLOR_DEFAULT;
        }
        return color | 0xFF000000;
    }

    public static int normalizeGradientColor(int color, int fallback) {
        if (color == COLOR_DEFAULT) {
            return fallback | 0xFF000000;
        }
        return color | 0xFF000000;
    }

    public static int resolveColor(String faceId, int customColor) {
        int normalized = normalizeSolidColor(customColor);
        return normalized == COLOR_DEFAULT ? colorFor(faceId) : normalized;
    }

    public static int indexOfFont(String fontId) {
        if (fontId != null) {
            for (int i = 0; i < FONT_IDS.length; i++) {
                if (FONT_IDS[i].equals(fontId)) {
                    return i;
                }
            }
        }
        return -1;
    }

    public static String normalizeFont(String fontId) {
        if ("stretch".equals(fontId)) {
            return FONT_ELONGATED;
        }
        return indexOfFont(fontId) >= 0 ? fontId : FONT_DEFAULT;
    }

    public static float clampFontElongation(float elongation) {
        if (Float.isNaN(elongation) || Float.isInfinite(elongation)) {
            return DEFAULT_FONT_ELONGATION;
        }
        return Math.max(MIN_FONT_ELONGATION, Math.min(MAX_FONT_ELONGATION, elongation));
    }

    public static float clampScale(float scale) {
        if (Float.isNaN(scale) || Float.isInfinite(scale)) {
            return DEFAULT_SCALE;
        }
        return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
    }

    public static float clampOffset(float offset) {
        if (Float.isNaN(offset) || Float.isInfinite(offset)) {
            return DEFAULT_OFFSET;
        }
        return Math.max(MIN_OFFSET, Math.min(MAX_OFFSET, offset));
    }

    public static float clampDateScale(float scale) {
        if (Float.isNaN(scale) || Float.isInfinite(scale)) {
            return DEFAULT_DATE_SCALE;
        }
        return Math.max(MIN_DATE_SCALE, Math.min(MAX_DATE_SCALE, scale));
    }

    public static float clampDateOffset(float offset) {
        if (Float.isNaN(offset) || Float.isInfinite(offset)) {
            return DEFAULT_DATE_OFFSET;
        }
        return Math.max(MIN_OFFSET, Math.min(MAX_OFFSET, offset));
    }

    public static int normalizeGradientAngle(int angle) {
        int normalized = angle % 360;
        if (normalized < 0) {
            normalized += 360;
        }
        return normalized;
    }
}
