package app.lawnchair.clockface;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.Objects;

/** Immutable clock-face configuration shared by the provider, settings UI and plugin. */
public final class ClockFaceConfig {
    public final String face;
    public final int color;
    public final String font;
    public final float fontElongation;
    public final float scale;
    public final float offsetX;
    public final float offsetY;
    public final boolean gradientEnabled;
    public final int gradientStart;
    public final int gradientEnd;
    public final int gradientAngle;
    public final boolean showDate;
    public final float dateScale;
    public final float dateOffsetX;
    public final float dateOffsetY;

    public ClockFaceConfig(
            String face,
            int color,
            String font,
            float fontElongation,
            float scale,
            float offsetX,
            float offsetY,
            boolean gradientEnabled,
            int gradientStart,
            int gradientEnd,
            int gradientAngle,
            boolean showDate,
            float dateScale,
            float dateOffsetX,
            float dateOffsetY) {
        this.face = ClockFaceContract.normalize(face);
        this.color = ClockFaceContract.normalizeSolidColor(color);
        this.font = ClockFaceContract.normalizeFont(font);
        this.fontElongation = ClockFaceContract.clampFontElongation(fontElongation);
        this.scale = ClockFaceContract.clampScale(scale);
        this.offsetX = ClockFaceContract.clampOffset(offsetX);
        this.offsetY = ClockFaceContract.clampOffset(offsetY);
        this.gradientEnabled = gradientEnabled;
        this.gradientStart = ClockFaceContract.normalizeGradientColor(
                gradientStart, ClockFaceContract.DEFAULT_GRADIENT_START);
        this.gradientEnd = ClockFaceContract.normalizeGradientColor(
                gradientEnd, ClockFaceContract.DEFAULT_GRADIENT_END);
        this.gradientAngle = ClockFaceContract.normalizeGradientAngle(gradientAngle);
        this.showDate = showDate;
        this.dateScale = ClockFaceContract.clampDateScale(dateScale);
        this.dateOffsetX = ClockFaceContract.clampDateOffset(dateOffsetX);
        this.dateOffsetY = ClockFaceContract.clampDateOffset(dateOffsetY);
    }

    public static ClockFaceConfig defaults() {
        return new ClockFaceConfig(
                ClockFaceContract.DEFAULT_FACE,
                ClockFaceContract.COLOR_DEFAULT,
                ClockFaceContract.FONT_DEFAULT,
                ClockFaceContract.DEFAULT_FONT_ELONGATION,
                ClockFaceContract.DEFAULT_SCALE,
                ClockFaceContract.DEFAULT_OFFSET,
                ClockFaceContract.DEFAULT_OFFSET,
                ClockFaceContract.DEFAULT_GRADIENT_ENABLED,
                ClockFaceContract.DEFAULT_GRADIENT_START,
                ClockFaceContract.DEFAULT_GRADIENT_END,
                ClockFaceContract.DEFAULT_GRADIENT_ANGLE,
                ClockFaceContract.DEFAULT_SHOW_DATE,
                ClockFaceContract.DEFAULT_DATE_SCALE,
                ClockFaceContract.DEFAULT_DATE_OFFSET,
                ClockFaceContract.DEFAULT_DATE_OFFSET);
    }

    public int getEffectiveColor() {
        return ClockFaceContract.resolveColor(face, color);
    }

    public int getReportedColor() {
        if (gradientEnabled) {
            return gradientStart;
        }
        return getEffectiveColor();
    }

    public static ClockFaceConfig fromCursor(Cursor cursor) {
        if (cursor == null) {
            return defaults();
        }
        return new ClockFaceConfig(
                getString(cursor, ClockFaceContract.COLUMN_FACE, ClockFaceContract.DEFAULT_FACE),
                getInt(cursor, ClockFaceContract.COLUMN_CUSTOM_COLOR, ClockFaceContract.COLOR_DEFAULT),
                getString(cursor, ClockFaceContract.COLUMN_FONT, ClockFaceContract.FONT_DEFAULT),
                getFloat(cursor, ClockFaceContract.COLUMN_FONT_ELONGATION,
                        ClockFaceContract.DEFAULT_FONT_ELONGATION),
                getFloat(cursor, ClockFaceContract.COLUMN_SCALE, ClockFaceContract.DEFAULT_SCALE),
                getFloat(cursor, ClockFaceContract.COLUMN_OFFSET_X,
                        ClockFaceContract.DEFAULT_OFFSET),
                getFloat(cursor, ClockFaceContract.COLUMN_OFFSET_Y,
                        ClockFaceContract.DEFAULT_OFFSET),
                getInt(cursor, ClockFaceContract.COLUMN_GRADIENT_ENABLED, 0) != 0,
                getInt(cursor, ClockFaceContract.COLUMN_GRADIENT_START,
                        ClockFaceContract.DEFAULT_GRADIENT_START),
                getInt(cursor, ClockFaceContract.COLUMN_GRADIENT_END,
                        ClockFaceContract.DEFAULT_GRADIENT_END),
                getInt(cursor, ClockFaceContract.COLUMN_GRADIENT_ANGLE,
                        ClockFaceContract.DEFAULT_GRADIENT_ANGLE),
                getInt(cursor, ClockFaceContract.COLUMN_SHOW_DATE,
                        ClockFaceContract.DEFAULT_SHOW_DATE ? 1 : 0) != 0,
                getFloat(cursor, ClockFaceContract.COLUMN_DATE_SCALE,
                        ClockFaceContract.DEFAULT_DATE_SCALE),
                getFloat(cursor, ClockFaceContract.COLUMN_DATE_OFFSET_X,
                        ClockFaceContract.DEFAULT_DATE_OFFSET),
                getFloat(cursor, ClockFaceContract.COLUMN_DATE_OFFSET_Y,
                        ClockFaceContract.DEFAULT_DATE_OFFSET));
    }

    public ContentValues toContentValues() {
        ContentValues values = new ContentValues();
        values.put(ClockFaceContract.COLUMN_FACE, face);
        values.put(ClockFaceContract.COLUMN_COLOR, getEffectiveColor());
        values.put(ClockFaceContract.COLUMN_CUSTOM_COLOR, color);
        values.put(ClockFaceContract.COLUMN_FONT, font);
        values.put(ClockFaceContract.COLUMN_FONT_ELONGATION, fontElongation);
        values.put(ClockFaceContract.COLUMN_SCALE, scale);
        values.put(ClockFaceContract.COLUMN_OFFSET_X, offsetX);
        values.put(ClockFaceContract.COLUMN_OFFSET_Y, offsetY);
        values.put(ClockFaceContract.COLUMN_GRADIENT_ENABLED, gradientEnabled ? 1 : 0);
        values.put(ClockFaceContract.COLUMN_GRADIENT_START, gradientStart);
        values.put(ClockFaceContract.COLUMN_GRADIENT_END, gradientEnd);
        values.put(ClockFaceContract.COLUMN_GRADIENT_ANGLE, gradientAngle);
        values.put(ClockFaceContract.COLUMN_SHOW_DATE, showDate ? 1 : 0);
        values.put(ClockFaceContract.COLUMN_DATE_SCALE, dateScale);
        values.put(ClockFaceContract.COLUMN_DATE_OFFSET_X, dateOffsetX);
        values.put(ClockFaceContract.COLUMN_DATE_OFFSET_Y, dateOffsetY);
        return values;
    }

    private static int getColumnIndex(Cursor cursor, String name) {
        return cursor.getColumnIndex(name);
    }

    private static String getString(Cursor cursor, String name, String fallback) {
        int index = getColumnIndex(cursor, name);
        if (index < 0 || cursor.isNull(index)) {
            return fallback;
        }
        try {
            return cursor.getString(index);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int getInt(Cursor cursor, String name, int fallback) {
        int index = getColumnIndex(cursor, name);
        if (index < 0 || cursor.isNull(index)) {
            return fallback;
        }
        try {
            return cursor.getInt(index);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float getFloat(Cursor cursor, String name, float fallback) {
        int index = getColumnIndex(cursor, name);
        if (index < 0 || cursor.isNull(index)) {
            return fallback;
        }
        try {
            return cursor.getFloat(index);
        } catch (Exception e) {
            return fallback;
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ClockFaceConfig)) {
            return false;
        }
        ClockFaceConfig that = (ClockFaceConfig) other;
        return color == that.color
                && Float.compare(fontElongation, that.fontElongation) == 0
                && Float.compare(scale, that.scale) == 0
                && Float.compare(offsetX, that.offsetX) == 0
                && Float.compare(offsetY, that.offsetY) == 0
                && gradientEnabled == that.gradientEnabled
                && gradientStart == that.gradientStart
                && gradientEnd == that.gradientEnd
                && gradientAngle == that.gradientAngle
                && showDate == that.showDate
                && Float.compare(dateScale, that.dateScale) == 0
                && Float.compare(dateOffsetX, that.dateOffsetX) == 0
                && Float.compare(dateOffsetY, that.dateOffsetY) == 0
                && face.equals(that.face)
                && font.equals(that.font);
    }

    @Override
    public int hashCode() {
        return Objects.hash(face, color, font, fontElongation, scale, offsetX, offsetY,
                gradientEnabled, gradientStart, gradientEnd, gradientAngle,
                showDate, dateScale, dateOffsetX, dateOffsetY);
    }

    @Override
    public String toString() {
        return "ClockFaceConfig{face=" + face + ", color=" + color + ", font=" + font
                + ", fontElongation=" + fontElongation
                + ", scale=" + scale + ", offsetX=" + offsetX + ", offsetY=" + offsetY
                + ", gradientEnabled=" + gradientEnabled + ", gradientStart=" + gradientStart
                + ", gradientEnd=" + gradientEnd + ", gradientAngle=" + gradientAngle
                + ", showDate=" + showDate + ", dateScale=" + dateScale
                + ", dateOffsetX=" + dateOffsetX + ", dateOffsetY=" + dateOffsetY + "}";
    }
}
