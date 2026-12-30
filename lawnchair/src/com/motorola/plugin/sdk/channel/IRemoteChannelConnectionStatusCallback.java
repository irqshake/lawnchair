package com.motorola.plugin.sdk.channel;

public interface IRemoteChannelConnectionStatusCallback {
    void onRemoteChannelReconnected();

    default void onRemoteChannelDisconnected() {
    }
}
