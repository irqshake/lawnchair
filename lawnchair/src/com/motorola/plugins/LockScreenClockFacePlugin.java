package com.motorola.plugins;

import android.os.Bundle;

import com.motorola.plugin.sdk.annotations.ProvidesInterface;

@ProvidesInterface(action = LockScreenClockFacePlugin.ACTION, version = LockScreenClockFacePlugin.VERSION)
public interface LockScreenClockFacePlugin extends ViewTypePlugin {
    String ACTION = "com.motorola.plugin.action.LOCK_SCREEN_CLOCK_FACE";
    String ATTR_CLOCK_COLOR = "clock_color";
    int STYLE_LOCKED = 1;
    int STYLE_LOCKED_LOCK_SCREEN = 2;
    int VERSION = 3;

    void onTimeTick();

    void setCallback(LockScreenClockFaceCallback callback);

    void setCurrentClockFaceStyle(int style);

    interface LockScreenClockFaceCallback {
        void onAttributesChanged(Bundle attributes);
    }
}
