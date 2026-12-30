package com.motorola.plugin.sdk.channel;

import com.motorola.plugin.sdk.channel.ClientId;
import com.motorola.plugin.sdk.channel.IRemoteCallback;
import com.motorola.plugin.sdk.channel.RemoteChannelRequestInfo;

interface IRemoteChannelTransfer {
    void onConnect(in ClientId clientId, in IRemoteCallback callback);
    void transferRequest(in RemoteChannelRequestInfo requestInfo, int sequence, in IRemoteCallback callback);
    void onDisconnect(in ClientId clientId);
}
