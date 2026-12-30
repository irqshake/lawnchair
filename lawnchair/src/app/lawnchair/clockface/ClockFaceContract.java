package app.lawnchair.clockface;

import android.content.Context;
import android.net.Uri;

/** Shared contract between launcher settings and the SystemUI clock-face plugin. */
public final class ClockFaceContract {
    public static final String COLUMN_FACE = "face";
    public static final String COLUMN_COLOR = "color";

    public static final String PREF_NAME = "clock_face_selection";
    public static final String PREF_SELECTED_FACE = "selected_face";

    public static final String FACE_STACKED = "stacked";
    public static final String FACE_INLINE = "inline";
    public static final String FACE_SERIF = "serif";
    public static final String FACE_OUTLINE = "outline";
    public static final String FACE_ANALOG = "analog";

    public static final String DEFAULT_FACE = FACE_STACKED;

    public static final String[] FACE_IDS = {
        FACE_STACKED,
        FACE_INLINE,
        FACE_SERIF,
        FACE_OUTLINE,
        FACE_ANALOG,
    };

    public static final int[] FACE_COLORS = {
        0xFFFFFFFF,
        0xFFFFFFFF,
        0xFFF6E7C1,
        0xFFDFF3FF,
        0xFFFFFFFF,
    };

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
}
