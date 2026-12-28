package com.android.launcher3;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Utility class to filter out components from various lists
 */
public class AppFilter {

    private static final String KEY_HIDE_LAUNCHER_ICON_IN_DRAWER = "pref_hideLauncherIconInDrawer";

    private final Set<ComponentName> mFilteredComponents;
    private final ComponentName mLauncherComponent;
    private final SharedPreferences mPrefs;

    public AppFilter(Context context) {
        mFilteredComponents = Arrays.stream(
                context.getResources().getStringArray(R.array.filtered_components))
                .map(ComponentName::unflattenFromString)
                .collect(Collectors.toSet());
        mLauncherComponent = ComponentName.unflattenFromString(
                context.getString(R.string.launcher_component));
        mPrefs = Utilities.getPrefs(context);
    }

    public boolean shouldShowApp(ComponentName app) {
        if (mFilteredComponents.contains(app)) {
            return false;
        }
        return !(app.equals(mLauncherComponent)
                && mPrefs.getBoolean(KEY_HIDE_LAUNCHER_ICON_IN_DRAWER, true));
    }
}
