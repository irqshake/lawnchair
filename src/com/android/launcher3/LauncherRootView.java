/*
 * Copyright 2026, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher3;

import static com.android.launcher3.config.FeatureFlags.SEPARATE_RECENTS_ACTIVITY;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewDebug;
import android.view.WindowInsets;

import com.android.launcher3.DeviceProfile;
import com.android.launcher3.graphics.SysUiScrim;
import com.android.launcher3.statemanager.StateManager;
import com.android.launcher3.statemanager.StatefulActivity;
import com.android.launcher3.util.window.WindowManagerProxy;

import java.util.Collections;
import java.util.List;

import app.lawnchair.preferences.PreferenceManager;
import app.lawnchair.preferences2.PreferenceManager2;
import app.lawnchair.util.PreferenceCache;
import app.lawnchair.views.LawnchairScrimView;
import app.lawnchair.wallpaper.WallpaperBlurController;

public class LauncherRootView extends InsettableFrameLayout {

    private final Rect mTempRect = new Rect();

    private final StatefulActivity mActivity;

    @ViewDebug.ExportedProperty(category = "launcher")
    private static final List<Rect> SYSTEM_GESTURE_EXCLUSION_RECT = Collections.singletonList(new Rect());

    private WindowStateListener mWindowStateListener;
    @ViewDebug.ExportedProperty(category = "launcher")
    private boolean mDisallowBackGesture;
    @ViewDebug.ExportedProperty(category = "launcher")
    private boolean mForceHideBackArrow;

    private final SysUiScrim mSysUiScrim;
    private final boolean mEnableTaskbarOnPhone;
    private final WallpaperBlurController mWallpaperBlurController;
    private final StateManager.StateListener mStateListener;
    private boolean mRecentsBlurRevealActive;

    public LauncherRootView(Context context, AttributeSet attrs) {
        super(context, attrs);
        mActivity = StatefulActivity.fromContext(context);
        mSysUiScrim = new SysUiScrim(this);

        PreferenceManager pref = PreferenceManager.getInstance(context);
        PreferenceManager2 prefs2 = PreferenceManager2.getInstance(context);

        mEnableTaskbarOnPhone = PreferenceCache.get(prefs2.getEnableTaskbarOnPhone());

        mWallpaperBlurController = new WallpaperBlurController(context, this, pref);
        mStateListener = new StateManager.StateListener() {
            @Override
            public void onStateTransitionStart(Object toState) {
                mWallpaperBlurController.onActivityStateChanged(toState);
            }

            @Override
            public void onStateTransitionComplete(Object finalState) {
                mWallpaperBlurController.onActivityStateSettled(finalState);
            }
        };
        DeviceProfile display = mActivity.getDeviceProfile();
        mWallpaperBlurController.setViewport(display.widthPx, display.heightPx);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        // Begin preparing blur drawables while the launcher is still being created instead of
        // waiting for the window to attach or the app drawer transition to start.
        mWallpaperBlurController.preload();
    }

    public void refreshWallpaperBlur() {
        mWallpaperBlurController.refresh();
    }

    public void setWallpaperBlurParallax(float offset) {
        mWallpaperBlurController.setParallaxOffset(offset);
    }

    public void setRecentsBlurRevealActive(boolean active) {
        if (mRecentsBlurRevealActive == active) {
            return;
        }
        mRecentsBlurRevealActive = active;
        mWallpaperBlurController.onRecentsBlurRevealChanged(active);
        View scrim = findViewById(R.id.scrim_view);
        if (scrim instanceof LawnchairScrimView) {
            ((LawnchairScrimView) scrim).onRecentsBlurRevealChanged();
        }
    }

    public boolean isRecentsBlurRevealActive() {
        return mRecentsBlurRevealActive;
    }

    private void handleSystemWindowInsets(Rect insets) {
        // Update device profile before notifying the children.
        mActivity.getDeviceProfile().updateInsets(insets);
        boolean resetState = !insets.equals(mInsets);
        setInsets(insets);

        if (resetState) {
            mActivity.getStateManager().reapplyState(true /* cancelCurrentAnimation */);
        }
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        mActivity.handleConfigurationChanged(mActivity.getResources().getConfiguration());

        insets = WindowManagerProxy.INSTANCE.get(getContext())
                .normalizeWindowInsets(getContext(), insets, mTempRect);
        handleSystemWindowInsets(mTempRect);
        return insets;
    }

    @Override
    public void setInsets(Rect insets) {
        // If the insets haven't changed, this is a no-op. Avoid unnecessary layout
        // caused by
        // modifying child layout params.
        if (!insets.equals(mInsets)) {
            super.setInsets(insets);
            mSysUiScrim.onInsetsChanged(insets);
        }
    }

    public void dispatchInsets() {
        mActivity.getDeviceProfile().updateInsets(mInsets);
        super.setInsets(mInsets);
    }

    public void setWindowStateListener(WindowStateListener listener) {
        mWindowStateListener = listener;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        StateManager stateManager = mActivity.getStateManager();
        if (stateManager != null) {
            stateManager.addStateListener(mStateListener);
            mWallpaperBlurController.onActivityStateChanged(stateManager.getState());
        }
        mWallpaperBlurController.onAttached();
    }

    @Override
    protected void onDetachedFromWindow() {
        StateManager stateManager = mActivity.getStateManager();
        if (stateManager != null) {
            stateManager.removeStateListener(mStateListener);
        }
        mWallpaperBlurController.onDetached();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mWallpaperBlurController.setViewport(w, h);
    }

    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (mWindowStateListener != null) {
            mWindowStateListener.onWindowFocusChanged(hasWindowFocus);
        }
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        mWallpaperBlurController.onVisibilityChanged(visibility == View.VISIBLE);
        if (mWindowStateListener != null) {
            mWindowStateListener.onWindowVisibilityChanged(visibility);
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        mSysUiScrim.draw(canvas);
        super.dispatchDraw(canvas);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        mSysUiScrim.setSize(r - l, b - t);
    }

    public void setForceHideBackArrow(boolean forceHideBackArrow) {
        this.mForceHideBackArrow = forceHideBackArrow;
        setDisallowBackGesture(mDisallowBackGesture);
    }

    public void setDisallowBackGesture(boolean disallowBackGesture) {
        if (SEPARATE_RECENTS_ACTIVITY.get()) {
            return;
        }
        mDisallowBackGesture = disallowBackGesture;
        if (Utilities.ATLEAST_Q) {
            setSystemGestureExclusionRects((mForceHideBackArrow || mDisallowBackGesture)
                    ? SYSTEM_GESTURE_EXCLUSION_RECT
                    : Collections.emptyList());
        }
    }

    public SysUiScrim getSysUiScrim() {
        return mSysUiScrim;
    }

    public interface WindowStateListener {

        void onWindowFocusChanged(boolean hasFocus);

        void onWindowVisibilityChanged(int visibility);
    }
}
