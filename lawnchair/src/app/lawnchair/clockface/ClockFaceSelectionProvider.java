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

/** Stores the selected lockscreen clock face and exposes it to SystemUI. */
public class ClockFaceSelectionProvider extends ContentProvider {
    private static final int MATCH_SELECTION = 1;
    private static final int MATCH_SELECTION_ID = 2;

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
        String face = mPreferences.getString(ClockFaceContract.PREF_SELECTED_FACE,
                ClockFaceContract.DEFAULT_FACE);
        return ClockFaceContract.normalize(face);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
            String sortOrder) {
        int match = mMatcher.match(uri);
        if (match != MATCH_SELECTION && match != MATCH_SELECTION_ID) {
            return null;
        }
        String face = getSelectedFace();
        MatrixCursor cursor = new MatrixCursor(new String[] {
            ClockFaceContract.COLUMN_FACE,
            ClockFaceContract.COLUMN_COLOR,
        });
        if (match == MATCH_SELECTION_ID) {
            String requested = uri.getLastPathSegment();
            if (requested != null && !requested.equals(face)) {
                return cursor;
            }
        }
        cursor.newRow()
                .add(ClockFaceContract.COLUMN_FACE, face)
                .add(ClockFaceContract.COLUMN_COLOR, ClockFaceContract.colorFor(face));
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
        return writeFace(values);
    }

    private boolean isWriterCaller() {
        return Binder.getCallingUid() == Process.myUid();
    }

    private int writeFace(ContentValues values) {
        if (values == null) {
            return 0;
        }
        String face = values.getAsString(ClockFaceContract.COLUMN_FACE);
        if (face == null) {
            return 0;
        }
        face = ClockFaceContract.normalize(face);
        mPreferences.edit().putString(ClockFaceContract.PREF_SELECTED_FACE, face).apply();
        if (getContext() != null) {
            getContext().getContentResolver().notifyChange(getSelectionUri(), null);
        }
        return 1;
    }

    private Uri getSelectionUri() {
        return Uri.parse("content://" + mAuthority + "/selection");
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("get_face".equals(method)) {
            Bundle result = new Bundle();
            String face = getSelectedFace();
            result.putString(ClockFaceContract.COLUMN_FACE, face);
            result.putInt(ClockFaceContract.COLUMN_COLOR, ClockFaceContract.colorFor(face));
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
            int updated = writeFace(values);
            Bundle result = new Bundle();
            result.putBoolean("updated", updated > 0);
            return result;
        }
        return super.call(method, arg, extras);
    }
}
