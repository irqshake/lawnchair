package app.lawnchair.clockface.plugin;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;

import app.lawnchair.clockface.ClockFaceConfig;
import app.lawnchair.clockface.ClockFaceContract;

import com.motorola.plugin.sdk.annotations.Requires;
import com.motorola.plugin.sdk.channel.IRemoteChannel;
import com.motorola.plugins.LockScreenClockFacePlugin;
import com.motorola.plugins.ext.BaseViewTypePlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Clock-face implementation loaded into SystemUI's process by Motorola's plugin framework.
 * Keep this class and its runtime dependencies free of launcher/Compose/DataStore classes.
 */
@Requires(target = LockScreenClockFacePlugin.class, version = LockScreenClockFacePlugin.VERSION)
public class ClockFacePlugin extends BaseViewTypePlugin implements LockScreenClockFacePlugin {
    private static final String TAG = "ClockFacePlugin";
    private static final int[] HOST_ATTACH_RETRY_DELAYS_MS = {0, 100, 300, 700, 1500, 3000, 5000};

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private LockScreenClockFaceCallback mCallback;
    private ClockFaceView mView;
    private ContentObserverHandle mObserver;
    private int mStyle = STYLE_LOCKED_LOCK_SCREEN;
    private ClockFaceConfig mConfig = ClockFaceConfig.defaults();

    @Override
    public void onCreate(Context hostContext, Context pluginContext, IRemoteChannel channel) {
        super.onCreate(hostContext, pluginContext, channel);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        if (container != null) {
            container.removeAllViews();
            disableAncestorClipping(container, 4);
        }
        mConfig = queryConfig();
        ClockFaceView view = new ClockFaceView(getContext(), mConfig);
        view.setClockStyle(mStyle);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        view.setLayoutParams(params);
        mView = view;
        registerObserver();
        return view;
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        if (view instanceof ClockFaceView) {
            mView = (ClockFaceView) view;
            mConfig = queryConfig();
            mView.setConfig(mConfig);
            mView.setClockStyle(mStyle);
        }
        disableAncestorClipping(view, 4);
        registerObserver();
        dispatchAttributes();
        requestHostAttachRefresh(view);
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
        refreshConfigFromProvider();
        View view = mView;
        if (view != null) {
            disableAncestorClipping(view, 4);
            requestHostAttachRefresh(view);
        }
    }

    /**
     * SystemUI keeps a single connection listener on MotoClockFaceProvider, shared with its clock
     * repository. If the repository registers after the keyguard controller did, the controller
     * can miss the plugin-connected callback and keep showing the stock clock. Once the plugin is
     * connected, nudge the controller through the provider's existing keyguard listener so it
     * attaches the Moto clock container containing our view.
     */
    private void requestHostAttachRefresh(final View target) {
        for (int delay : HOST_ATTACH_RETRY_DELAYS_MS) {
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (mView == null || mView != target) {
                        return;
                    }
                    disableAncestorClipping(target, 4);
                    if (isHostContainerAttached(target)) {
                        return;
                    }
                    tryForceHostClockRefresh();
                }
            }, delay);
        }
    }

    private static void disableAncestorClipping(View view, int maxDepth) {
        if (view == null) {
            return;
        }
        ViewParent parent = view.getParent();
        int depth = 0;
        while (parent instanceof ViewGroup && depth < maxDepth) {
            ViewGroup group = (ViewGroup) parent;
            group.setClipChildren(false);
            group.setClipToPadding(false);
            parent = group.getParent();
            depth++;
        }
    }

    private static boolean isHostContainerAttached(View target) {
        ViewParent container = target.getParent();
        return container instanceof View && ((View) container).getParent() != null;
    }

    private void tryForceHostClockRefresh() {
        Object callback = mCallback;
        if (callback == null) {
            return;
        }
        try {
            Object wrapper = readField(callback, "this$0");
            if (wrapper == null) {
                return;
            }
            Object provider = readField(wrapper, "clockFaceCallback");
            if (provider == null) {
                return;
            }
            Object connected = readField(provider, "pluginConnected");
            if (!Boolean.TRUE.equals(connected)) {
                return;
            }
            Object listener = readField(provider, "listener");
            if (listener == null) {
                return;
            }
            Method method = listener.getClass().getMethod(
                    "onClockFaceConnectionChanged", boolean.class);
            method.invoke(listener, Boolean.TRUE);
            Log.d(TAG, "Requested host keyguard clock refresh");
        } catch (Throwable t) {
            Log.w(TAG, "Unable to request host keyguard clock refresh", t);
        }
    }

    private static Object readField(Object target, String name) {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException e) {
                type = type.getSuperclass();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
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

    private void refreshConfigFromProvider() {
        ClockFaceConfig config = queryConfig();
        if (!config.equals(mConfig)) {
            mConfig = config;
            if (mView != null) {
                mView.setConfig(config);
            }
            dispatchAttributes();
        }
    }

    private ClockFaceConfig queryConfig() {
        Context context = getContext();
        if (context == null) {
            return mConfig != null ? mConfig : ClockFaceConfig.defaults();
        }
        Cursor cursor = null;
        try {
            cursor = context.getContentResolver().query(
                    selectionUri(context),
                    null,
                    null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                return ClockFaceConfig.fromCursor(cursor);
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return mConfig != null ? mConfig : ClockFaceConfig.defaults();
    }

    private void dispatchAttributes() {
        LockScreenClockFaceCallback callback = mCallback;
        if (callback == null) {
            return;
        }
        Bundle attributes = new Bundle();
        attributes.putString("clock_face_time", mConfig.face);
        attributes.putInt("clock_face_color", mConfig.getReportedColor());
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
            refreshConfigFromProvider();
        }

        @Override
        public void onChange(boolean selfChange, Uri uri) {
            refreshConfigFromProvider();
        }
    }
}
