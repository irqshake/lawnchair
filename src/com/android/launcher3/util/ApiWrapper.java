/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher3.util;

import static com.android.launcher3.LauncherConstants.ActivityCodes.REQUEST_HOME_ROLE;
import static com.android.launcher3.util.MainThreadInitializedObject.forOverride;

import android.app.ActivityOptions;
import android.app.Person;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.LauncherUserInfo;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Process;
import android.os.UserHandle;
import android.os.UserManager;
import android.util.ArrayMap;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.android.launcher3.BuildConfig;
import com.android.launcher3.Launcher;
import com.android.launcher3.R;
import com.android.launcher3.Utilities;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A wrapper for the hidden API calls
 */
public class ApiWrapper implements ResourceBasedOverride, SafeCloseable {

    public static final MainThreadInitializedObject<ApiWrapper> INSTANCE =
            forOverride(ApiWrapper.class, R.string.api_wrapper_class);

    protected final Context mContext;

    public ApiWrapper(Context context) {
        mContext = context;
    }

    /**
     * Returns the list of persons associated with the provided shortcut info
     */
    public Person[] getPersons(ShortcutInfo si) {
        return Utilities.EMPTY_PERSON_ARRAY;
    }

    public Map<String, LauncherActivityInfo> getActivityOverrides() {
        return Collections.emptyMap();
    }

    /**
     * Creates an ActivityOptions to play fade-out animation on closing targets
     */
    public ActivityOptions createFadeOutAnimOptions() {
        return ActivityOptions.makeCustomAnimation(mContext, 0, android.R.anim.fade_out);
    }

    /**
     * Returns a map of all users on the device to their corresponding UI properties
     */
    public Map<UserHandle, UserIconInfo> queryAllUsers() {
        UserManager um = mContext.getSystemService(UserManager.class);
        Map<UserHandle, UserIconInfo> users = new ArrayMap<>();
        List<UserHandle> usersActual = um.getUserProfiles();
        LauncherApps launcherApps = mContext.getSystemService(LauncherApps.class);
        List<UserHandle> accessibleUsers = null;
        if (launcherApps != null) {
            try {
                accessibleUsers = launcherApps.getProfiles();
            } catch (Throwable t) {
                // Ignore and fall back to the profiles from UserManager.
            }
        }
        if (usersActual != null) {
            for (UserHandle user : usersActual) {
                if (!isUserAccessible(user, accessibleUsers)) {
                    continue;
                }
                long serial = um.getSerialNumberForUser(user);

                // Simple check to check if the provided user is work profile
                // TODO: Migrate to a better platform API
                boolean isWork = isWorkProfile(mContext, user);

                String userType = null;
                UserIconInfo info = new UserIconInfo(
                        user,
                        isWork ? UserIconInfo.TYPE_WORK : UserIconInfo.TYPE_MAIN,
                        serial);

                try {
                    if (Utilities.ATLEAST_U && launcherApps != null
                            && canQueryLauncherUserInfo(user, um)) {
                        LauncherUserInfo userInfo = launcherApps.getLauncherUserInfo(user);
                        if (userInfo != null) {
                            userType = userInfo.getUserType();
                            info = new UserIconInfo(
                                    user,
                                    getUserType(userType),
                                    serial
                            );
                        }
                    }
                } catch (Throwable t) {
                    // Ignore
                }

                if (shouldIncludeUser(user, info, userType, accessibleUsers)) {
                    users.put(user, info);
                }
            }
        }
        return users;
    }

    private static int getUserType(String userType) {
        if (UserManager.USER_TYPE_PROFILE_MANAGED.equals(userType)) {
            return UserIconInfo.TYPE_WORK;
        } else if (UserManager.USER_TYPE_PROFILE_CLONE.equals(userType)) {
            return UserIconInfo.TYPE_CLONED;
        } else if (UserManager.USER_TYPE_PROFILE_PRIVATE.equals(userType)) {
            return UserIconInfo.TYPE_PRIVATE;
        }
        return UserIconInfo.TYPE_MAIN;
    }

    public static boolean isWorkProfile(Context context, UserHandle user) {
        NoopDrawable d = new NoopDrawable();
        return d != context.getPackageManager().getUserBadgedIcon(d, user);
    }

    /**
     * Returns whether the launcher can safely query LauncherUserInfo for the given profile.
     * Locked profiles (for example an OEM vault profile) reject this query with a warning from
     * UserManagerService, so skip them until they become unlocked.
     */
    public static boolean canQueryLauncherUserInfo(UserHandle user, UserManager userManager) {
        return user.equals(Process.myUserHandle()) || userManager.isUserUnlocked(user);
    }

    /**
     * Returns whether the given profile is accessible to the launcher for the current user.
     */
    public static boolean isUserAccessible(UserHandle user,
            @Nullable List<UserHandle> accessibleUsers) {
        if (user.equals(Process.myUserHandle())) {
            return true;
        }
        return accessibleUsers == null || accessibleUsers.isEmpty()
                || accessibleUsers.contains(user);
    }

    /**
     * Returns whether the given profile should be queried and shown by the launcher.
     * Hidden/disabled profiles (for example an OEM vault profile) are not accessible through
     * LauncherApps and should not be queried.
     */
    public static boolean shouldIncludeUser(UserHandle user, UserIconInfo info,
            @Nullable String userType, @Nullable List<UserHandle> accessibleUsers) {
        if (!isUserAccessible(user, accessibleUsers)) {
            return false;
        }
        if (user.equals(Process.myUserHandle())) {
            return true;
        }
        if (userType != null) {
            return info.isWork() || info.isCloned() || info.isPrivate();
        }
        if (Utilities.ATLEAST_U) {
            // On Android 14+, an unknown profile type means the profile is inaccessible.
            return false;
        }
        // Pre-Android 14 fallback: only work profiles can be distinguished via the user badge.
        return info.isWork();
    }

    /**
     * Returns the list of the system packages that are installed at user creation.
     * An empty list denotes that all system packages are installed for that user at creation.
     */
    public List<String> getPreInstalledSystemPackages(UserHandle user) {
        return Collections.emptyList();
    }

    /**
     * Returns an intent which can be used to start the App Market activity (Installer
     * Activity).
     */
    public Intent getAppMarketActivityIntent(String packageName, UserHandle user) {
        return new Intent(Intent.ACTION_VIEW)
                .setData(new Uri.Builder()
                        .scheme("market")
                        .authority("details")
                        .appendQueryParameter("id", packageName)
                        .build())
                .putExtra(Intent.EXTRA_REFERRER, new Uri.Builder().scheme("android-app")
                        .authority(BuildConfig.APPLICATION_ID).build());
    }

    /**
     * Returns an intent which can be used to open Private Space Settings.
     */
    @Nullable
    public Intent getPrivateSpaceSettingsIntent() {
        return null;
    }

    /**
     * Checks if an activity is flagged as non-resizeable.
     */
    public boolean isNonResizeableActivity(LauncherActivityInfo lai) {
        // Overridden in quickstep
        return false;
    }

    /**
     * Starts an Activity which can be used to set this Launcher as the HOME app, via a consent
     * screen. In case the consent screen cannot be shown, or the user does not set current Launcher
     * as HOME app, a toast asking the user to do the latter is shown.
     */
    public void assignDefaultHomeRole(Context context) {
        RoleManager roleManager = null;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            roleManager = context.getSystemService(RoleManager.class);
            if (roleManager != null && roleManager.isRoleAvailable (RoleManager.ROLE_HOME)
                    && !roleManager.isRoleHeld (RoleManager.ROLE_HOME)) {
                Intent roleRequestIntent = roleManager.createRequestRoleIntent (
                        RoleManager.ROLE_HOME);
                Launcher launcher = Launcher.getLauncher (context);
                launcher.startActivityForResult (roleRequestIntent , REQUEST_HOME_ROLE);
            }
        }
    }

    @Override
    public void close() { }

    private static class NoopDrawable extends ColorDrawable {
        @Override
        public int getIntrinsicHeight() {
            return 1;
        }

        @Override
        public int getIntrinsicWidth() {
            return 1;
        }
    }
}