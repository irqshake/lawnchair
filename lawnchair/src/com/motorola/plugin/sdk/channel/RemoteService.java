package com.motorola.plugin.sdk.channel;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.RemoteCallbackList;
import android.os.RemoteException;
import android.util.Log;

import com.motorola.plugin.sdk.annotations.ProvidesInterface;

import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

@ProvidesInterface(version = 0xc1d)
public abstract class RemoteService extends Service {
    public static final String ACTION_PLUGIN_DISCOVERY = "com.motorola.plugin.action.PLUGIN_DISCOVERY";
    public static final String EXTRA_BUNDLE_DATA = "com.motorola.plugin.extra.EXTRA_BUNDLE_DATA";
    public static final String EXTRA_METHOD = "com.motorola.plugin.extra.METHOD";
    public static final String EXTRA_NOTIFY_URIS = "com.motorola.plugin.extra.NOTIFY_URIS";
    public static final String EXTRA_RECEIPT = "com.motorola.plugin.extra.RECEIPT";
    public static final String EXTRA_SEQUENCE = "com.motorola.plugin.extra.SEQUENCE";
    public static final String META_DATA_KEY_PROVIDER = "com.motorola.plugin.provider";
    public static final String METHOD_CLEAR_CACHE = "com.motorola.plugin.extra.METHOD_CLEAR_CACHE";
    public static final String METHOD_CLEAR_DATA = "com.motorola.plugin.extra.METHOD_CLEAR_DATA";
    public static final String METHOD_NOTIFY_DATASET_CHANGE = "com.motorola.plugin.extra.METHOD_NOTIFY_DATASET_CHANGE";
    public static final String METHOD_SEND_EXTRA_DATA = "com.motorola.plugin.extra.METHOD_SEND_EXTRA_DATA";
    public static final String PLUGIN_CHANNEL_BIND_PERMISSION = "com.motorola.myscreen.permission.ACCESS_MYSCREEN";
    public static final String TAG = "RemoteService";

    private Handler mHandler;
    private RemoteCallbackList<IRemoteCallback> mRemoteCallbackList;

    @Override
    public void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        mHandler = new ServiceHandler(this);
        mRemoteCallbackList = new RemoteCallbackList<IRemoteCallback>() {
            @Override
            public void onCallbackDied(IRemoteCallback callback, Object cookie) {
                Message message = mHandler.obtainMessage(MSG_REMOTE_DISCONNECT,
                        cookie != null ? cookie : callback);
                message.arg1 = 1;
                message.sendToTarget();
            }
        };
    }

    @Override
    public void onDestroy() {
        mRemoteCallbackList.kill();
        super.onDestroy();
    }

    @Override
    public final IBinder onBind(Intent intent) {
        return new IRemoteChannelTransfer.Stub() {
            @Override
            public void onConnect(ClientId clientId, IRemoteCallback callback) throws RemoteException {
                checkClientPackage(clientId, "Connect");
                Message message = mHandler.obtainMessage(MSG_REMOTE_CONNECT);
                message.obj = new ArgumentPair(clientId, callback);
                message.sendToTarget();
            }

            @Override
            public void transferRequest(RemoteChannelRequestInfo requestInfo, int sequence,
                    IRemoteCallback callback) throws RemoteException {
                try {
                    int uid = Binder.getCallingUid();
                    int expectedUid = getPackageManager().getPackageUid(
                            requestInfo.callingClientId.packageName, 0);
                    if (expectedUid != uid) {
                        throw new SecurityException("Calling uid " + requestInfo.callingClientId
                                + " did not match the uid");
                    }
                } catch (PackageManager.NameNotFoundException e) {
                    throw new SecurityException("Error uid for package "
                            + requestInfo.callingClientId, e);
                }
                Message message = mHandler.obtainMessage(MSG_REMOTE_CALL);
                ArgumentTriple args = new ArgumentTriple(requestInfo, callback);
                args.integer = sequence;
                message.obj = args;
                message.sendToTarget();
            }

            @Override
            public void onDisconnect(ClientId clientId) throws RemoteException {
                checkClientPackage(clientId, "Disconnect");
                Message message = mHandler.obtainMessage(MSG_REMOTE_DISCONNECT, clientId);
                message.arg1 = 0;
                message.sendToTarget();
            }
        };
    }

    private void checkClientPackage(ClientId clientId, String operation) {
        int uid = Binder.getCallingUid();
        String[] packages = getPackageManager().getPackagesForUid(uid);
        String message;
        if (packages == null) {
            message = "Connect from unknown uid " + uid;
        } else if (Arrays.binarySearch(packages, clientId.packageName) < 0) {
            message = "Connect from unmatched client uid " + uid;
        } else {
            return;
        }
        if ("Disconnect".equals(operation)) {
            message = message.replace("Connect", "Disconnect");
        }
        throw new SecurityException("[" + clientId + "] " + message);
    }

    private void handleRemoteConnect(ClientId clientId, IRemoteCallback callback) {
        if (callback != null) {
            mRemoteCallbackList.register(callback, clientId);
        }
        onConnected(clientId);
    }

    private void handleRemoteDisconnect(ClientId clientId, boolean death) {
        if (clientId == null) {
            return;
        }
        if (!death) {
            List<IRemoteCallback> callbacks = new ArrayList<>();
            int count = mRemoteCallbackList.beginBroadcast();
            try {
                for (int i = 0; i < count; i++) {
                    Object cookie = mRemoteCallbackList.getBroadcastCookie(i);
                    if (cookie == clientId) {
                        callbacks.add(mRemoteCallbackList.getBroadcastItem(i));
                    }
                }
            } finally {
                mRemoteCallbackList.finishBroadcast();
            }
            for (IRemoteCallback callback : callbacks) {
                mRemoteCallbackList.unregister(callback);
            }
        }
        onDisconnected(clientId);
    }

    private void handleRemoteRequest(RemoteChannelRequestInfo info,
            RemoteAppResolutionCallback callback) {
        Bundle bundle = info.bundle != null ? info.bundle : new Bundle();
        String method = bundle.getString(EXTRA_METHOD, "");
        if (METHOD_CLEAR_CACHE.equals(method) || METHOD_CLEAR_DATA.equals(method)) {
            boolean clearCache = METHOD_CLEAR_CACHE.equals(method);
            boolean result = onRequestClearPluginData(info.callingClientId, info.pluginId, clearCache);
            Bundle reply = new Bundle();
            reply.putBoolean(EXTRA_RECEIPT, result);
            callback.onReplyToRemoteApp(reply);
            return;
        }
        onRemoteRequest(info, callback);
    }

    private void handleNotifyDataChanged(Uri[] uris, Bundle extra) {
        final Uri[] resultUris = uris;
        final Bundle resultExtra = extra;
        broadcastSafely(mRemoteCallbackList, (callback, cookie) -> {
            Bundle data = new Bundle();
            data.putString(EXTRA_METHOD, METHOD_NOTIFY_DATASET_CHANGE);
            data.putParcelableArrayList(EXTRA_NOTIFY_URIS,
                    new ArrayList<Uri>(Arrays.asList(resultUris)));
            if (resultExtra != null) {
                data.putBundle(EXTRA_BUNDLE_DATA, resultExtra);
            }
            callback.sendResult(data);
        });
    }

    private void handleSendExtraDataToRemoteClient(ClientId clientId, Bundle extra) {
        final ClientId target = clientId;
        final Bundle resultExtra = extra;
        broadcastSafely(mRemoteCallbackList, (callback, cookie) -> {
            if (target == null || target == cookie) {
                Bundle data = new Bundle();
                data.putString(EXTRA_METHOD, METHOD_SEND_EXTRA_DATA);
                data.putBundle(EXTRA_BUNDLE_DATA, resultExtra);
                callback.sendResult(data);
            }
        });
    }

    private void broadcastSafely(RemoteCallbackList<IRemoteCallback> list,
            ThrowingBiConsumer<IRemoteCallback, Object> consumer) {
        int count = list.beginBroadcast();
        try {
            for (int i = 0; i < count; i++) {
                Object cookie = list.getBroadcastCookie(i);
                try {
                    IRemoteCallback callback = list.getBroadcastItem(i);
                    consumer.accept(callback, cookie);
                } catch (Exception e) {
                    Log.w(TAG, "[" + cookie + "] Error invoking a remote callback", e);
                }
            }
        } finally {
            list.finishBroadcast();
        }
    }

    private void forEach(RemoteCallbackList<IRemoteCallback> list,
            BiConsumer<IRemoteCallback, Object> consumer) {
        int count = list.getRegisteredCallbackCount();
        for (int i = 0; i < count; i++) {
            consumer.accept(list.getRegisteredCallbackItem(i),
                    list.getRegisteredCallbackCookie(i));
        }
    }

    public void notifyDataChanged(Uri... uris) {
        notifyDataChanged(uris, null);
    }

    public void notifyDataChanged(Uri[] uris, Bundle extra) {
        if (uris != null && uris.length != 0) {
            Message message = mHandler.obtainMessage(MSG_NOTIFY_DATASET_CHANGE);
            message.obj = new ArgumentPair(uris, extra);
            message.sendToTarget();
        }
    }

    public void sendExtraDataToClient(ClientId clientId, Bundle extra) {
        Message message = mHandler.obtainMessage(MSG_REQUEST_SEND_EXTRA_DATA);
        message.obj = new ArgumentPair(clientId, extra);
        message.sendToTarget();
    }

    public void onConnected(ClientId clientId) {
        if (clientId != null) {
            onConnected(clientId.uniqueId);
        }
    }

    public void onConnected(String clientId) {
    }

    public void onDisconnected(ClientId clientId) {
        if (clientId != null) {
            onDisconnected(clientId.uniqueId);
        }
    }

    public void onDisconnected(String clientId) {
    }

    public boolean onRequestClearPluginData(ClientId callingClientId, ClientId pluginId,
            boolean clearCache) {
        return false;
    }

    public abstract void onRemoteRequest(RemoteChannelRequestInfo info,
            RemoteAppResolutionCallback callback);

    @Override
    public void dump(FileDescriptor fd, PrintWriter writer, String[] args) {
        writer.println("RemoteService:[3101]");
        if (mRemoteCallbackList != null) {
            writer.println("  observers:");
            forEach(mRemoteCallbackList, (callback, cookie) -> {
                writer.println("  " + cookie);
                writer.println("    " + callback);
            });
        }
    }

    private static final int MSG_REMOTE_CONNECT = 0;
    private static final int MSG_REMOTE_CALL = 1;
    private static final int MSG_REMOTE_DISCONNECT = 2;
    private static final int MSG_NOTIFY_DATASET_CHANGE = 3;
    private static final int MSG_REQUEST_SEND_EXTRA_DATA = 4;

    private static final class ArgumentPair {
        final Object first;
        final Object second;

        ArgumentPair(Object first, Object second) {
            this.first = first;
            this.second = second;
        }
    }

    private static final class ArgumentTriple {
        final Object first;
        final Object second;
        final Object third;
        int integer;

        ArgumentTriple(Object first, Object second, Object third) {
            this.first = first;
            this.second = second;
            this.third = third;
        }

        ArgumentTriple(Object first, Object second) {
            this(first, second, null);
        }
    }

    private static final class ServiceHandler extends Handler {
        private final RemoteService service;

        ServiceHandler(RemoteService service) {
            super(Looper.getMainLooper());
            this.service = service;
        }

        @Override
        public void handleMessage(Message message) {
            switch (message.what) {
                case MSG_REMOTE_CONNECT: {
                    if (message.obj instanceof ArgumentPair) {
                        ArgumentPair args = (ArgumentPair) message.obj;
                        service.handleRemoteConnect((ClientId) args.first,
                                (IRemoteCallback) args.second);
                    } else if (message.obj instanceof ArgumentTriple) {
                        ArgumentTriple args = (ArgumentTriple) message.obj;
                        service.handleRemoteConnect((ClientId) args.first,
                                (IRemoteCallback) args.second);
                    }
                    break;
                }
                case MSG_REMOTE_CALL: {
                    ArgumentTriple args = (ArgumentTriple) message.obj;
                    service.handleRemoteRequest((RemoteChannelRequestInfo) args.first,
                            new RemoteAppResolutionCallback(args.integer,
                                    (IRemoteCallback) args.second));
                    break;
                }
                case MSG_REMOTE_DISCONNECT: {
                    Object obj = message.obj;
                    service.handleRemoteDisconnect((ClientId) obj, message.arg1 != 0);
                    break;
                }
                case MSG_NOTIFY_DATASET_CHANGE: {
                    ArgumentPair args = (ArgumentPair) message.obj;
                    service.handleNotifyDataChanged((Uri[]) args.first, (Bundle) args.second);
                    break;
                }
                case MSG_REQUEST_SEND_EXTRA_DATA: {
                    ArgumentPair args = (ArgumentPair) message.obj;
                    service.handleSendExtraDataToRemoteClient((ClientId) args.first,
                            (Bundle) args.second);
                    break;
                }
                default:
                    break;
            }
        }
    }

    public static class RemoteAppResolutionCallback {
        private final int sequence;
        private final IRemoteCallback callback;

        public RemoteAppResolutionCallback(int sequence, IRemoteCallback callback) {
            this.sequence = sequence;
            this.callback = callback;
        }

        public void onReplyToRemoteApp(Bundle data) {
            if (data == null) {
                data = new Bundle();
            }
            data.putInt(EXTRA_SEQUENCE, sequence);
            if (callback == null) {
                return;
            }
            try {
                callback.sendResult(data);
            } catch (RemoteException e) {
                Log.w(TAG, "[" + sequence + "] Error reply to client", e);
            }
        }
    }
}
