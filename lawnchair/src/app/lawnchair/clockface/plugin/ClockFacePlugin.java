package app.lawnchair.clockface.plugin;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import app.lawnchair.clockface.ClockFaceContract;

import com.motorola.plugin.sdk.annotations.Requires;
import com.motorola.plugin.sdk.channel.IRemoteChannel;
import com.motorola.plugins.LockScreenClockFacePlugin;
import com.motorola.plugins.ext.BaseViewTypePlugin;

/**
 * Clock-face implementation loaded into SystemUI's process by Motorola's plugin framework.
 * Keep this class and its runtime dependencies free of launcher/Compose/DataStore classes.
 */
@Requires(target = LockScreenClockFacePlugin.class, version = LockScreenClockFacePlugin.VERSION)
public class ClockFacePlugin extends BaseViewTypePlugin implements LockScreenClockFacePlugin {
    private LockScreenClockFaceCallback mCallback;
    private ClockFaceView mView;
    private ContentObserverHandle mObserver;
    private int mStyle = STYLE_LOCKED_LOCK_SCREEN;
    private String mFace = ClockFaceContract.DEFAULT_FACE;

    @Override
    public void onCreate(Context hostContext, Context pluginContext, IRemoteChannel channel) {
        super.onCreate(hostContext, pluginContext, channel);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        if (container != null) {
            container.removeAllViews();
        }
        mFace = queryFace();
        ClockFaceView view = new ClockFaceView(getContext(), mFace);
        view.setClockStyle(mStyle);
        mView = view;
        registerObserver();
        return view;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        if (view instanceof ClockFaceView) {
            mView = (ClockFaceView) view;
            mView.setClockStyle(mStyle);
        }
        registerObserver();
        dispatchAttributes();
    }

    @Override
    public void onTimeTick() {
        if (mView != null) {
            mView.updateTime();
        }
    }

    @Override
    public void setCallback(LockScreenClockFaceCallback callback) {
        mCallback = callback;
        dispatchAttributes();
    }

    @Override
    public void setCurrentClockFaceStyle(int style) {
        mStyle = style;
        if (mView != null) {
            mView.setClockStyle(style);
        }
    }

    @Override
    public void onPluginShown() {
        super.onPluginShown();
        registerObserver();
        refreshFaceFromProvider();
    }

    @Override
    public void onPluginHidden() {
        super.onPluginHidden();
        unregisterObserver();
    }

    @Override
    public void onDestroyView() {
        unregisterObserver();
        if (mView != null) {
            mView.release();
            mView = null;
        }
    }

    @Override
    public void onDestroy() {
        unregisterObserver();
        super.onDestroy();
    }

    private void registerObserver() {
        Context context = getContext();
        if (context == null || mObserver != null) {
            return;
        }
        ContentResolver resolver = context.getContentResolver();
        if (resolver == null) {
            return;
        }
        Handler handler = new Handler(Looper.getMainLooper());
        ContentObserverHandle observer = new ContentObserverHandle(handler);
        try {
            resolver.registerContentObserver(selectionUri(context), false, observer);
            mObserver = observer;
        } catch (Exception ignored) {
        }
    }

    private void unregisterObserver() {
        ContentObserverHandle observer = mObserver;
        mObserver = null;
        Context context = getContext();
        if (observer != null && context != null) {
            try {
                context.getContentResolver().unregisterContentObserver(observer);
            } catch (Exception ignored) {
            }
        }
    }

    private void refreshFaceFromProvider() {
        String face = queryFace();
        if (!face.equals(mFace)) {
            mFace = face;
            if (mView != null) {
                mView.setFace(face);
            }
            dispatchAttributes();
        }
    }

    private String queryFace() {
        Context context = getContext();
        if (context == null) {
            return ClockFaceContract.DEFAULT_FACE;
        }
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    selectionUri(context),
                    new String[] { ClockFaceContract.COLUMN_FACE },
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(ClockFaceContract.COLUMN_FACE);
                if (index >= 0) {
                    return ClockFaceContract.normalize(cursor.getString(index));
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return mFace != null ? mFace : ClockFaceContract.DEFAULT_FACE;
    }

    private void dispatchAttributes() {
        LockScreenClockFaceCallback callback = mCallback;
        if (callback == null) {
            return;
        }
        Bundle attributes = new Bundle();
        attributes.putString("clock_face_time", mFace);
        attributes.putInt("clock_face_color", ClockFaceContract.colorFor(mFace));
        callback.onAttributesChanged(attributes);
    }

    private static Uri selectionUri(Context context) {
        String packageName = context != null ? context.getPackageName() : "com.flux.launcher3";
        return Uri.parse("content://" + packageName + ".clockface/selection");
    }

    private final class ContentObserverHandle extends android.database.ContentObserver {
        ContentObserverHandle(Handler handler) {
            super(handler);
        }

        @Override
        public void onChange(boolean selfChange) {
            refreshFaceFromProvider();
        }

        @Override
        public void onChange(boolean selfChange, Uri uri) {
            refreshFaceFromProvider();
        }
    }
}
