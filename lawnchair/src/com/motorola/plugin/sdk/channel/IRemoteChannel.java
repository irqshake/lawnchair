package com.motorola.plugin.sdk.channel;

import android.os.Bundle;

public interface IRemoteChannel {
    String EXTRA_METHOD = "com.motorola.plugin.extra.METHOD";

    IDataSetChangedRegistry getDataSetChangedRegistry();

    boolean isClosed();

    void requestClearPluginData(boolean clearData);

    void subscribeConnectStatus(IRemoteChannelConnectionStatusCallback callback);

    void unsubscribeConnectStatus(IRemoteChannelConnectionStatusCallback callback);

    void transfer(Bundle request, IOnRemoteError onError, IOnRemoteResponse onResponse);

    default void transfer(Bundle request, IOnRemoteResponse onResponse) {
        transfer(request, null, onResponse);
    }

    default void transfer(Bundle request, IOnRemoteChannelTransferCallback callback) {
        transfer(request, callback, callback);
    }

    default void transfer(String method, IOnRemoteResponse onResponse) {
        Bundle request = new Bundle();
        request.putString(EXTRA_METHOD, method);
        transfer(request, onResponse);
    }

    default void transfer(String method, IOnRemoteChannelTransferCallback callback) {
        Bundle request = new Bundle();
        request.putString(EXTRA_METHOD, method);
        transfer(request, callback);
    }

    @FunctionalInterface
    interface IOnRemoteResponse {
        void onRemoteResponse(Bundle response);
    }

    @FunctionalInterface
    interface IOnRemoteError {
        void onRemoteError(Throwable error);
    }

    interface IOnRemoteChannelTransferCallback extends IOnRemoteResponse, IOnRemoteError {
    }
}
