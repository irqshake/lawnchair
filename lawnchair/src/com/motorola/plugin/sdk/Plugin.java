package com.motorola.plugin.sdk;

import android.content.Context;

import com.motorola.plugin.sdk.channel.IRemoteChannel;

public interface Plugin {
    default void onCreate(Context hostContext, Context pluginContext, IRemoteChannel channel) {
    }

    default void onDestroy() {
    }
}
