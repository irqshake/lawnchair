package com.motorola.plugins.ext;

import android.content.Context;

import com.motorola.plugin.sdk.Plugin;
import com.motorola.plugin.sdk.channel.IRemoteChannel;

public abstract class BasePlugin implements Plugin {
    private IRemoteChannel myChannel;
    private Context myHostContext;
    private Context myPluginContext;

    @Override
    public void onCreate(Context hostContext, Context pluginContext, IRemoteChannel channel) {
        Plugin.super.onCreate(hostContext, pluginContext, channel);
        myHostContext = hostContext;
        myPluginContext = pluginContext;
        myChannel = channel;
    }

    public IRemoteChannel getChannel() {
        return myChannel;
    }

    public Context getContext() {
        return myPluginContext;
    }

    public Context getHostContext() {
        return myHostContext;
    }
}
