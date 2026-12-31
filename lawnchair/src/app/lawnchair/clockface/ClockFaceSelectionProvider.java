package app.lawnchair.clockface;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

/** Stores the lockscreen clock configuration and exposes it to SystemUI. */
public class ClockFaceSelectionProvider extends ContentProvider {
    private static final int MATCH_SELECTION = 1;
    private static final int MATCH_SELECTION_ID = 2;

    private static final String[] QUERY_COLUMNS = {
        ClockFaceContract.COLUMN_FACE,
        ClockFaceContract.COLUMN_COLOR,
        ClockFaceContract.COLUMN_CUSTOM_COLOR,
        ClockFaceContract.COLUMN_FONT,
        ClockFaceContract.COLUMN_FONT_ELONGATION,
        ClockFaceContract.COLUMN_SCALE,
        ClockFaceContract.COLUMN_OFFSET_X,
        ClockFaceContract.COLUMN_OFFSET_Y,
        ClockFaceContract.COLUMN_GRADIENT_ENABLED,
        ClockFaceContract.COLUMN_GRADIENT_START,
        ClockFaceContract.COLUMN_GRADIENT_END,
        ClockFaceContract.COLUMN_GRADIENT_ANGLE,
        ClockFaceContract.COLUMN_SHOW_DATE,
        ClockFaceContract.COLUMN_DATE_SCALE,
        ClockFaceContract.COLUMN_DATE_OFFSET_X,
        ClockFaceContract.COLUMN_DATE_OFFSET_Y,
    };

    private final UriMatcher mMatcher = new UriMatcher(UriMatcher.NO_MATCH);
    private SharedPreferences mPreferences;
    private String mAuthority;

    @Override
    public boolean onCreate() {
        Context context = getContext();
        if (context == null) {
            return false;
        }
        mAuthority = context.getPackageName() + ".clockface";
        mMatcher.addURI(mAuthority, "selection", MATCH_SELECTION);
        mMatcher.addURI(mAuthority, "selection/*", MATCH_SELECTION_ID);
        Context storage = context.createDeviceProtectedStorageContext();
        mPreferences = storage.getSharedPreferences(ClockFaceContract.PREF_NAME, Context.MODE_PRIVATE);
        return true;
    }

    private String getSelectedFace() {
        return readConfig().face;
    }

    private ClockFaceConfig readConfig() {
        String face = getStringPref(
                ClockFaceContract.PREF_SELECTED_FACE, ClockFaceContract.DEFAULT_FACE);
        int color = getIntPref(ClockFaceContract.PREF_COLOR, ClockFaceContract.COLOR_DEFAULT);
        String font = getStringPref(ClockFaceContract.PREF_FONT, ClockFaceContract.FONT_DEFAULT);
        float fontElongation = getFloatPref(
                ClockFaceContract.PREF_FONT_ELONGATION,
                ClockFaceContract.DEFAULT_FONT_ELONGATION);
        float scale = getFloatPref(
                ClockFaceContract.PREF_SCALE, ClockFaceContract.DEFAULT_SCALE);
        float offsetX = getFloatPref(
                ClockFaceContract.PREF_OFFSET_X, ClockFaceContract.DEFAULT_OFFSET);
        float offsetY = getFloatPref(
                ClockFaceContract.PREF_OFFSET_Y, ClockFaceContract.DEFAULT_OFFSET);
        boolean gradientEnabled = getBooleanPref(
                ClockFaceContract.PREF_GRADIENT_ENABLED,
                ClockFaceContract.DEFAULT_GRADIENT_ENABLED);
        int gradientStart = getIntPref(
                ClockFaceContract.PREF_GRADIENT_START,
                ClockFaceContract.DEFAULT_GRADIENT_START);
        int gradientEnd = getIntPref(
                ClockFaceContract.PREF_GRADIENT_END,
                ClockFaceContract.DEFAULT_GRADIENT_END);
        int gradientAngle = getIntPref(
                ClockFaceContract.PREF_GRADIENT_ANGLE,
                ClockFaceContract.DEFAULT_GRADIENT_ANGLE);
        boolean showDate = getBooleanPref(
                ClockFaceContract.PREF_SHOW_DATE,
                ClockFaceContract.DEFAULT_SHOW_DATE);
        float dateScale = getFloatPref(
                ClockFaceContract.PREF_DATE_SCALE,
                ClockFaceContract.DEFAULT_DATE_SCALE);
        float dateOffsetX = getFloatPref(
                ClockFaceContract.PREF_DATE_OFFSET_X,
                ClockFaceContract.DEFAULT_DATE_OFFSET);
        float dateOffsetY = getFloatPref(
                ClockFaceContract.PREF_DATE_OFFSET_Y,
                ClockFaceContract.DEFAULT_DATE_OFFSET);
        return new ClockFaceConfig(face, color, font, fontElongation, scale, offsetX, offsetY,
                gradientEnabled, gradientStart, gradientEnd, gradientAngle,
                showDate, dateScale, dateOffsetX, dateOffsetY);
    }

    private String getStringPref(String key, String fallback) {
        try {
            String value = mPreferences.getString(key, fallback);
            return value != null ? value : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private int getIntPref(String key, int fallback) {
        try {
            return mPreferences.getInt(key, fallback);
        } catch (Exception e) {
            return fallback;
        }
    }

    private float getFloatPref(String key, float fallback) {
        try {
            return mPreferences.getFloat(key, fallback);
        } catch (Exception e) {
            return fallback;
        }
    }

    private boolean getBooleanPref(String key, boolean fallback) {
        try {
            return mPreferences.getBoolean(key, fallback);
        } catch (Exception e) {
            return fallback;
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
            String sortOrder) {
        int match = mMatcher.match(uri);
        if (match != MATCH_SELECTION && match != MATCH_SELECTION_ID) {
            return null;
        }
        ClockFaceConfig config = readConfig();
        MatrixCursor cursor = new MatrixCursor(QUERY_COLUMNS);
        if (match == MATCH_SELECTION_ID) {
            String requested = uri.getLastPathSegment();
            if (requested != null && !requested.equals(config.face)) {
                return cursor;
            }
        }
        cursor.newRow()
                .add(ClockFaceContract.COLUMN_FACE, config.face)
                .add(ClockFaceContract.COLUMN_COLOR, config.getEffectiveColor())
                .add(ClockFaceContract.COLUMN_CUSTOM_COLOR, config.color)
                .add(ClockFaceContract.COLUMN_FONT, config.font)
                .add(ClockFaceContract.COLUMN_FONT_ELONGATION, config.fontElongation)
                .add(ClockFaceContract.COLUMN_SCALE, config.scale)
                .add(ClockFaceContract.COLUMN_OFFSET_X, config.offsetX)
                .add(ClockFaceContract.COLUMN_OFFSET_Y, config.offsetY)
                .add(ClockFaceContract.COLUMN_GRADIENT_ENABLED, config.gradientEnabled ? 1 : 0)
                .add(ClockFaceContract.COLUMN_GRADIENT_START, config.gradientStart)
                .add(ClockFaceContract.COLUMN_GRADIENT_END, config.gradientEnd)
                .add(ClockFaceContract.COLUMN_GRADIENT_ANGLE, config.gradientAngle)
                .add(ClockFaceContract.COLUMN_SHOW_DATE, config.showDate ? 1 : 0)
                .add(ClockFaceContract.COLUMN_DATE_SCALE, config.dateScale)
                .add(ClockFaceContract.COLUMN_DATE_OFFSET_X, config.dateOffsetX)
                .add(ClockFaceContract.COLUMN_DATE_OFFSET_Y, config.dateOffsetY);
        if (getContext() != null) {
            cursor.setNotificationUri(getContext().getContentResolver(), getSelectionUri());
        }
        return cursor;
    }

    @Override
    public String getType(Uri uri) {
        int match = mMatcher.match(uri);
        if (match == MATCH_SELECTION) {
            return "vnd.android.cursor.dir/vnd.clockface.selection";
        }
        if (match == MATCH_SELECTION_ID) {
            return "vnd.android.cursor.item/vnd.clockface.selection";
        }
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        if (!isWriterCaller()) {
            return 0;
        }
        int match = mMatcher.match(uri);
        if (match != MATCH_SELECTION && match != MATCH_SELECTION_ID) {
            return 0;
        }
        return writeConfig(values);
    }

    private boolean isWriterCaller() {
        return Binder.getCallingUid() == Process.myUid();
    }

    private int writeConfig(ContentValues values) {
        if (values == null) {
            return 0;
        }
        ClockFaceConfig current = readConfig();
        String face = current.face;
        int color = current.color;
        String font = current.font;
        float fontElongation = current.fontElongation;
        float scale = current.scale;
        float offsetX = current.offsetX;
        float offsetY = current.offsetY;
        boolean gradientEnabled = current.gradientEnabled;
        int gradientStart = current.gradientStart;
        int gradientEnd = current.gradientEnd;
        int gradientAngle = current.gradientAngle;
        boolean showDate = current.showDate;
        float dateScale = current.dateScale;
        float dateOffsetX = current.dateOffsetX;
        float dateOffsetY = current.dateOffsetY;

        if (values.containsKey(ClockFaceContract.COLUMN_FACE)) {
            face = values.getAsString(ClockFaceContract.COLUMN_FACE);
        }
        if (values.containsKey(ClockFaceContract.COLUMN_CUSTOM_COLOR)) {
            Integer value = values.getAsInteger(ClockFaceContract.COLUMN_CUSTOM_COLOR);
            if (value != null) {
                color = value;
            }
        } else if (values.containsKey(ClockFaceContract.COLUMN_COLOR)) {
            Integer value = values.getAsInteger(ClockFaceContract.COLUMN_COLOR);
            if (value != null) {
                color = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_FONT)) {
            font = values.getAsString(ClockFaceContract.COLUMN_FONT);
        }
        if (values.containsKey(ClockFaceContract.COLUMN_FONT_ELONGATION)) {
            Float value = values.getAsFloat(ClockFaceContract.COLUMN_FONT_ELONGATION);
            if (value != null) {
                fontElongation = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_SCALE)) {
            Float value = values.getAsFloat(ClockFaceContract.COLUMN_SCALE);
            if (value != null) {
                scale = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_OFFSET_X)) {
            Float value = values.getAsFloat(ClockFaceContract.COLUMN_OFFSET_X);
            if (value != null) {
                offsetX = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_OFFSET_Y)) {
            Float value = values.getAsFloat(ClockFaceContract.COLUMN_OFFSET_Y);
            if (value != null) {
                offsetY = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_GRADIENT_ENABLED)) {
            Object value = values.get(ClockFaceContract.COLUMN_GRADIENT_ENABLED);
            if (value instanceof Boolean) {
                gradientEnabled = (Boolean) value;
            } else if (value instanceof Number) {
                gradientEnabled = ((Number) value).intValue() != 0;
            } else if (value instanceof String) {
                String text = (String) value;
                gradientEnabled = "1".equals(text) || "true".equalsIgnoreCase(text);
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_GRADIENT_START)) {
            Integer value = values.getAsInteger(ClockFaceContract.COLUMN_GRADIENT_START);
            if (value != null) {
                gradientStart = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_GRADIENT_END)) {
            Integer value = values.getAsInteger(ClockFaceContract.COLUMN_GRADIENT_END);
            if (value != null) {
                gradientEnd = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_GRADIENT_ANGLE)) {
            Integer value = values.getAsInteger(ClockFaceContract.COLUMN_GRADIENT_ANGLE);
            if (value != null) {
                gradientAngle = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_SHOW_DATE)) {
            Object value = values.get(ClockFaceContract.COLUMN_SHOW_DATE);
            if (value instanceof Boolean) {
                showDate = (Boolean) value;
            } else if (value instanceof Number) {
                showDate = ((Number) value).intValue() != 0;
            } else if (value instanceof String) {
                String text = (String) value;
                showDate = "1".equals(text) || "true".equalsIgnoreCase(text);
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_DATE_SCALE)) {
            Float value = values.getAsFloat(ClockFaceContract.COLUMN_DATE_SCALE);
            if (value != null) {
                dateScale = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_DATE_OFFSET_X)) {
            Float value = values.getAsFloat(ClockFaceContract.COLUMN_DATE_OFFSET_X);
            if (value != null) {
                dateOffsetX = value;
            }
        }
        if (values.containsKey(ClockFaceContract.COLUMN_DATE_OFFSET_Y)) {
            Float value = values.getAsFloat(ClockFaceContract.COLUMN_DATE_OFFSET_Y);
            if (value != null) {
                dateOffsetY = value;
            }
        }

        ClockFaceConfig next = new ClockFaceConfig(face, color, font, fontElongation, scale,
                offsetX, offsetY, gradientEnabled, gradientStart, gradientEnd, gradientAngle,
                showDate, dateScale, dateOffsetX, dateOffsetY);
        mPreferences.edit()
                .putString(ClockFaceContract.PREF_SELECTED_FACE, next.face)
                .putInt(ClockFaceContract.PREF_COLOR, next.color)
                .putString(ClockFaceContract.PREF_FONT, next.font)
                .putFloat(ClockFaceContract.PREF_FONT_ELONGATION, next.fontElongation)
                .putFloat(ClockFaceContract.PREF_SCALE, next.scale)
                .putFloat(ClockFaceContract.PREF_OFFSET_X, next.offsetX)
                .putFloat(ClockFaceContract.PREF_OFFSET_Y, next.offsetY)
                .putBoolean(ClockFaceContract.PREF_GRADIENT_ENABLED, next.gradientEnabled)
                .putInt(ClockFaceContract.PREF_GRADIENT_START, next.gradientStart)
                .putInt(ClockFaceContract.PREF_GRADIENT_END, next.gradientEnd)
                .putInt(ClockFaceContract.PREF_GRADIENT_ANGLE, next.gradientAngle)
                .putBoolean(ClockFaceContract.PREF_SHOW_DATE, next.showDate)
                .putFloat(ClockFaceContract.PREF_DATE_SCALE, next.dateScale)
                .putFloat(ClockFaceContract.PREF_DATE_OFFSET_X, next.dateOffsetX)
                .putFloat(ClockFaceContract.PREF_DATE_OFFSET_Y, next.dateOffsetY)
                .apply();
        if (!next.equals(current) && getContext() != null) {
            getContext().getContentResolver().notifyChange(getSelectionUri(), null);
        }
        return 1;
    }

    private Uri getSelectionUri() {
        return Uri.parse("content://" + mAuthority + "/selection");
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("get_face".equals(method) || "get_config".equals(method)) {
            ClockFaceConfig config = readConfig();
            Bundle result = new Bundle();
            result.putString(ClockFaceContract.COLUMN_FACE, config.face);
            result.putInt(ClockFaceContract.COLUMN_COLOR, config.getEffectiveColor());
            result.putInt(ClockFaceContract.COLUMN_CUSTOM_COLOR, config.color);
            result.putString(ClockFaceContract.COLUMN_FONT, config.font);
            result.putFloat(ClockFaceContract.COLUMN_FONT_ELONGATION, config.fontElongation);
            result.putFloat(ClockFaceContract.COLUMN_SCALE, config.scale);
            result.putFloat(ClockFaceContract.COLUMN_OFFSET_X, config.offsetX);
            result.putFloat(ClockFaceContract.COLUMN_OFFSET_Y, config.offsetY);
            result.putBoolean(ClockFaceContract.COLUMN_GRADIENT_ENABLED, config.gradientEnabled);
            result.putInt(ClockFaceContract.COLUMN_GRADIENT_START, config.gradientStart);
            result.putInt(ClockFaceContract.COLUMN_GRADIENT_END, config.gradientEnd);
            result.putInt(ClockFaceContract.COLUMN_GRADIENT_ANGLE, config.gradientAngle);
            result.putBoolean(ClockFaceContract.COLUMN_SHOW_DATE, config.showDate);
            result.putFloat(ClockFaceContract.COLUMN_DATE_SCALE, config.dateScale);
            result.putFloat(ClockFaceContract.COLUMN_DATE_OFFSET_X, config.dateOffsetX);
            result.putFloat(ClockFaceContract.COLUMN_DATE_OFFSET_Y, config.dateOffsetY);
            return result;
        }
        if ("set_face".equals(method) && arg != null) {
            if (!isWriterCaller()) {
                Bundle result = new Bundle();
                result.putBoolean("updated", false);
                return result;
            }
            ContentValues values = new ContentValues();
            values.put(ClockFaceContract.COLUMN_FACE, arg);
            int updated = writeConfig(values);
            Bundle result = new Bundle();
            result.putBoolean("updated", updated > 0);
            return result;
        }
        return super.call(method, arg, extras);
    }
}
