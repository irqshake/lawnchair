package com.motorola.plugins;

import android.animation.Animator;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.motorola.plugin.sdk.Plugin;

public interface ViewTypePlugin extends Plugin {
    Context getContext();

    Context getHostContext();

    void onConfigurationChanged(Configuration newConfig);

    Animator onCreateAnimator(int transit, boolean enter, int nextAnim);

    View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState);

    void onDestroyView();

    void onMultiWindowModeChanged(boolean isInMultiWindowMode);

    void onPictureInPictureModeChanged(boolean isInPictureInPictureMode);

    void onPluginHidden();

    void onPluginShown();

    void onRequestRefresh(boolean force, OnRefreshCallback callback);

    void onSaveInstanceState(Bundle outState);

    void onViewCreated(View view, Bundle savedInstanceState);

    void onViewStateRestored(Bundle savedInstanceState);

    void setIntentDelegate(IIntentDelegate delegate);

    boolean startActivity(Intent intent);

    boolean startActivity(Intent intent, Bundle options);

    interface OnRefreshCallback {
        void onRefresh(long delay, boolean animate);
    }

    interface IIntentDelegate {
        boolean startActivity(Intent intent, Bundle options);
    }
}
