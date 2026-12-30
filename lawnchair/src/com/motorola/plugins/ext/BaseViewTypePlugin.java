package com.motorola.plugins.ext;

import android.animation.Animator;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.motorola.plugin.sdk.channel.IRemoteChannel;
import com.motorola.plugins.ViewTypePlugin;

public abstract class BaseViewTypePlugin extends BasePlugin implements ViewTypePlugin {
    protected IIntentDelegate mIntentDelegate;

    @Override
    public void onCreate(Context hostContext, Context pluginContext, IRemoteChannel channel) {
        super.onCreate(hostContext, pluginContext, channel);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
    }

    @Override
    public Animator onCreateAnimator(int transit, boolean enter, int nextAnim) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
    }

    @Override
    public void onDestroyView() {
    }

    @Override
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode) {
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode) {
    }

    @Override
    public void onPluginHidden() {
    }

    @Override
    public void onPluginShown() {
    }

    @Override
    public void onRequestRefresh(boolean force, OnRefreshCallback callback) {
        if (callback != null) {
            callback.onRefresh(0L, true);
        }
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
    }

    @Override
    public void onViewStateRestored(Bundle savedInstanceState) {
    }

    @Override
    public void setIntentDelegate(IIntentDelegate delegate) {
        mIntentDelegate = delegate;
    }

    @Override
    public boolean startActivity(Intent intent) {
        return startActivity(intent, null);
    }

    @Override
    public boolean startActivity(Intent intent, Bundle options) {
        if (mIntentDelegate != null) {
            return mIntentDelegate.startActivity(intent, options);
        }
        getContext().startActivity(intent, options);
        return true;
    }

    @Override
    public abstract View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState);

    @Override
    public abstract void onViewCreated(View view, Bundle savedInstanceState);
}
