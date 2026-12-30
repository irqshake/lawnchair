/*
 * Copyright (C) 2023 The Android Open Source Project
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
package com.android.launcher3.graphics;

import static com.android.launcher3.LauncherPrefs.THEMED_ICONS;
import static com.android.launcher3.util.Executors.UI_HELPER_EXECUTOR;
import static com.android.launcher3.util.Themes.isThemedIconEnabled;

import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.IBinder.DeathRecipient;
import android.os.Message;
import android.os.Messenger;
import android.os.Process;
import android.provider.Settings;
import android.util.ArrayMap;
import android.util.Log;
import android.util.Pair;

import app.lawnchair.preferences.PreferenceManager;

import com.android.launcher3.InvariantDeviceProfile;
import com.android.launcher3.InvariantDeviceProfile.GridOption;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherAppState;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.util.Executors;
import com.android.launcher3.views.OptionsPopupView;

import java.util.List;

/**
 * Exposes various launcher grid options and allows the caller to change them.
 * APIs:
 *      /list_options: List the various available grip options, has following columns
 *          name: name of the grid
 *          rows: number of rows in the grid
 *          cols: number of columns in the grid
 *          preview_count: number of previews available for this grid option. The preview uri
 *                         looks like /preview/<grid-name>/<preview index starting with 0>
 *          is_default: true if this grid is currently active
 *
 *     /preview: Opens a file stream for the grid preview
 *
 *     /default_grid: Call update to set the current grid, with values
 *          name: name of the grid to apply
 */
public class GridCustomizationsProvider extends ContentProvider {

    private static final String TAG = "GridCustomizationsProvider";

    private static final String KEY_NAME = "name";
    private static final String KEY_ROWS = "rows";
    private static final String KEY_COLS = "cols";
    private static final String KEY_PREVIEW_COUNT = "preview_count";
    private static final String KEY_IS_DEFAULT = "is_default";

    private static final String KEY_LIST_OPTIONS = "/list_options";
    private static final String KEY_DEFAULT_GRID = "/default_grid";
    private static final String KEY_RELOAD_ICON = "/reload_icon";

    private static final String METHOD_GET_PREVIEW = "get_preview";
    private static final String METHOD_GET_HOME_SCREEN_ROWS_COLUMNS = "get_home_screen_rows_columns";
    private static final String METHOD_START_SETTINGS = "start_settings";
    private static final String METHOD_OPEN_WIDGETS = "open_widgets";
    private static final String METHOD_SCROLL_LEFT = "launcher_scroll_left";
    private static final String METHOD_SCROLL_RIGHT = "launcher_scroll_right";

    private static final String GET_ICON_THEMED = "/get_icon_themed";
    private static final String SET_ICON_THEMED = "/set_icon_themed";
    private static final String ICON_THEMED = "/icon_themed";
    private static final String BOOLEAN_VALUE = "boolean_value";

    private static final String PREF_ICON_PACK_PACKAGE = "pref_iconPackPackage";
    private static final String SECURE_PREF_ICON_PACK = "pref_icon_pack";
    private static final String SYSTEM_ICON_PACK = "system";
    private static final String MOTO_PERSONALIZE_PACKAGE = "com.motorola.personalize";
    private static final String WIDGET_PICKER_ACTIVITY = "com.android.launcher3.WidgetPickerActivity";

    private static final String KEY_SURFACE_PACKAGE = "surface_package";
    private static final String KEY_CALLBACK = "callback";
    public static final String KEY_HIDE_BOTTOM_ROW = "hide_bottom_row";

    private static final int MESSAGE_ID_UPDATE_PREVIEW = 1337;

    /**
     * Here we use the IBinder and the screen ID as the key of the active previews.
     */
    private final ArrayMap<Pair<IBinder, Integer>, PreviewLifecycleObserver> mActivePreviews =
            new ArrayMap<>();

    private SharedPreferences.OnSharedPreferenceChangeListener mIconPackPrefsListener;

    @Override
    public boolean onCreate() {
        Context context = getContext();
        if (context != null) {
            mIconPackPrefsListener = (sharedPreferences, key) -> {
                if (PREF_ICON_PACK_PACKAGE.equals(key)) {
                    syncIconPackToSecure(sharedPreferences.getString(key, ""));
                }
            };
            LauncherPrefs.getPrefs(context)
                    .registerOnSharedPreferenceChangeListener(mIconPackPrefsListener);
        }
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
            String[] selectionArgs, String sortOrder) {
        switch (uri.getPath()) {
            case KEY_LIST_OPTIONS: {
                MatrixCursor cursor = new MatrixCursor(new String[]{
                        KEY_NAME, KEY_ROWS, KEY_COLS, KEY_PREVIEW_COUNT, KEY_IS_DEFAULT});
                InvariantDeviceProfile idp = InvariantDeviceProfile.INSTANCE.get(getContext());
                for (GridOption gridOption : InvariantDeviceProfile.parseAllGridOptions(getContext())) {
                    cursor.newRow()
                            .add(KEY_NAME, gridOption.name)
                            .add(KEY_ROWS, gridOption.numRows)
                            .add(KEY_COLS, gridOption.numColumns)
                            .add(KEY_PREVIEW_COUNT, 1)
                            .add(KEY_IS_DEFAULT, idp.numColumns == gridOption.numColumns
                                    && idp.numRows == gridOption.numRows);
                }
                return cursor;
            }
            case GET_ICON_THEMED:
            case ICON_THEMED: {
                MatrixCursor cursor = new MatrixCursor(new String[]{BOOLEAN_VALUE});
                cursor.newRow().add(BOOLEAN_VALUE, isThemedIconEnabled(getContext()) ? 1 : 0);
                return cursor;
            }
            default:
                return null;
        }
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.dir/launcher_grid";
    }

    @Override
    public Uri insert(Uri uri, ContentValues initialValues) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        switch (uri.getPath()) {
            case KEY_DEFAULT_GRID: {
                if (values == null) {
                    return 0;
                }
                String gridName = resolveGridName(values.getAsString(KEY_NAME));
                if (gridName == null) {
                    return 0;
                }
                InvariantDeviceProfile idp = InvariantDeviceProfile.INSTANCE.get(getContext());
                idp.setCurrentGrid(getContext(), gridName);
                getContext().getContentResolver().notifyChange(uri, null);
                return 1;
            }
            case KEY_RELOAD_ICON: {
                syncIconPackFromSecure();
                return 1;
            }
            case ICON_THEMED:
            case SET_ICON_THEMED: {
                if (values == null) {
                    return 0;
                }
                LauncherPrefs.get(getContext())
                        .put(THEMED_ICONS, values.getAsBoolean(BOOLEAN_VALUE));
                getContext().getContentResolver().notifyChange(uri, null);
                return 1;
            }
            default:
                return 0;
        }
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if (!isCallerAllowed()) {
            return null;
        }

        switch (method) {
            case METHOD_GET_HOME_SCREEN_ROWS_COLUMNS:
                return getHomeScreenRowsColumns();
            case METHOD_GET_PREVIEW:
                return getPreview(extras);
            case METHOD_START_SETTINGS:
                startSettings();
                return Bundle.EMPTY;
            case METHOD_OPEN_WIDGETS:
                openWidgets();
                return Bundle.EMPTY;
            case METHOD_SCROLL_LEFT:
                scrollWorkspace(true);
                return Bundle.EMPTY;
            case METHOD_SCROLL_RIGHT:
                scrollWorkspace(false);
                return Bundle.EMPTY;
            default:
                return null;
        }
    }

    private boolean isCallerAllowed() {
        Context context = getContext();
        if (context == null) {
            return false;
        }
        int callingUid = Binder.getCallingUid();
        if (callingUid == Process.myUid()) {
            return true;
        }
        if (context.checkPermission(android.Manifest.permission.BIND_WALLPAPER,
                Binder.getCallingPid(), callingUid) == PackageManager.PERMISSION_GRANTED) {
            return true;
        }
        String[] packages = context.getPackageManager().getPackagesForUid(callingUid);
        if (packages == null) {
            return false;
        }
        String ownPackage = context.getPackageName();
        for (String packageName : packages) {
            if (MOTO_PERSONALIZE_PACKAGE.equals(packageName)
                    || "com.android.launcher3".equals(packageName)
                    || ownPackage.equals(packageName)) {
                return true;
            }
        }
        return false;
    }

    private Bundle getHomeScreenRowsColumns() {
        InvariantDeviceProfile idp = InvariantDeviceProfile.INSTANCE.get(getContext());
        Bundle result = new Bundle();
        result.putInt("columns", idp.numColumns);
        result.putInt("rows", idp.numRows);
        result.putBoolean("readonly", false);
        return result;
    }

    /**
     * Resolves a grid name from either Lawnchair's COLS_by_ROWS format or Motorola Personalize's
     * ROWS_by_COLS format.
     */
    private String resolveGridName(String requestedName) {
        if (requestedName == null) {
            return null;
        }
        List<GridOption> options = InvariantDeviceProfile.parseAllGridOptions(getContext());
        for (GridOption option : options) {
            if (option.name.equals(requestedName)) {
                return option.name;
            }
        }
        int infix = requestedName.indexOf("_by_");
        if (infix > 0 && infix + 4 < requestedName.length()) {
            String swapped = requestedName.substring(infix + 4) + "_by_"
                    + requestedName.substring(0, infix);
            for (GridOption option : options) {
                if (option.name.equals(swapped)) {
                    return option.name;
                }
            }
        }
        return null;
    }

    private void syncIconPackFromSecure() {
        Context context = getContext();
        if (context == null) {
            return;
        }
        String secureValue = Settings.Secure.getString(
                context.getContentResolver(), SECURE_PREF_ICON_PACK);
        String iconPack = (secureValue == null || secureValue.isEmpty()
                || SYSTEM_ICON_PACK.equals(secureValue)) ? "" : secureValue;
        PreferenceManager preferenceManager = PreferenceManager.getInstance(context);
        if (!iconPack.equals(preferenceManager.getIconPackPackage().get())) {
            preferenceManager.getIconPackPackage().set(iconPack);
        }
    }

    private void syncIconPackToSecure(String iconPack) {
        Context context = getContext();
        if (context == null) {
            return;
        }
        String secureValue = (iconPack == null || iconPack.isEmpty())
                ? SYSTEM_ICON_PACK : iconPack;
        try {
            String current = Settings.Secure.getString(
                    context.getContentResolver(), SECURE_PREF_ICON_PACK);
            if (!secureValue.equals(current)) {
                Settings.Secure.putString(
                        context.getContentResolver(), SECURE_PREF_ICON_PACK, secureValue);
            }
        } catch (SecurityException e) {
            Log.w(TAG, "Unable to sync icon pack to secure settings", e);
        }
    }

    private void startSettings() {
        Context context = getContext();
        if (context == null) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_APPLICATION_PREFERENCES)
                .setPackage(context.getPackageName())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        try {
            context.startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "Unable to start launcher settings", e);
        }
    }

    private void openWidgets() {
        Executors.MAIN_EXECUTOR.execute(() -> {
            Context context = getContext();
            if (context == null) {
                return;
            }
            LauncherAppState appState = LauncherAppState.getInstanceNoCreate();
            Launcher launcher = appState == null ? null : appState.getLauncher();
            if (launcher != null) {
                OptionsPopupView.openWidgets(launcher);
                return;
            }
            Intent intent = new Intent(Intent.ACTION_PICK)
                    .setComponent(new ComponentName(
                            context.getPackageName(), WIDGET_PICKER_ACTIVITY))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                context.startActivity(intent);
            } catch (Exception e) {
                Log.e(TAG, "Unable to open widget picker", e);
            }
        });
    }

    private void scrollWorkspace(boolean left) {
        Executors.MAIN_EXECUTOR.execute(() -> {
            LauncherAppState appState = LauncherAppState.getInstanceNoCreate();
            Launcher launcher = appState == null ? null : appState.getLauncher();
            if (launcher == null || launcher.getWorkspace() == null) {
                return;
            }
            if (left) {
                launcher.getWorkspace().scrollLeft();
            } else {
                launcher.getWorkspace().scrollRight();
            }
        });
    }

    private synchronized Bundle getPreview(Bundle request) {
        PreviewLifecycleObserver observer = null;
        try {
            Bundle requestCopy = new Bundle();
            if (request != null) {
                requestCopy.putAll(request);
            }
            String gridName = requestCopy.getString(KEY_NAME);
            if (gridName != null) {
                String resolvedGridName = resolveGridName(gridName);
                if (resolvedGridName != null) {
                    requestCopy.putString(KEY_NAME, resolvedGridName);
                } else {
                    requestCopy.remove(KEY_NAME);
                }
            }
            PreviewSurfaceRenderer renderer = new PreviewSurfaceRenderer(getContext(), requestCopy);

            observer = new PreviewLifecycleObserver(renderer);
            // Destroy previous
            destroyObserver(mActivePreviews.get(observer.getIdentifier()));
            mActivePreviews.put(observer.getIdentifier(), observer);

            renderer.loadAsync();
            renderer.getHostToken().linkToDeath(observer, 0);

            Bundle result = new Bundle();
            result.putParcelable(KEY_SURFACE_PACKAGE, renderer.getSurfacePackage());

            Messenger messenger =
                    new Messenger(new Handler(UI_HELPER_EXECUTOR.getLooper(), observer));
            Message msg = Message.obtain();
            msg.replyTo = messenger;
            result.putParcelable(KEY_CALLBACK, msg);
            return result;
        } catch (Exception e) {
            Log.e(TAG, "Unable to generate preview", e);
            if (observer != null) {
                destroyObserver(observer);
            }
            return null;
        }
    }

    private synchronized void destroyObserver(PreviewLifecycleObserver observer) {
        if (observer == null || observer.destroyed) {
            return;
        }
        observer.destroyed = true;
        observer.renderer.getHostToken().unlinkToDeath(observer, 0);
        Executors.MAIN_EXECUTOR.execute(observer.renderer::destroy);
        PreviewLifecycleObserver cached = mActivePreviews.get(observer.getIdentifier());
        if (cached == observer) {
            mActivePreviews.remove(observer.getIdentifier());
        }
    }

    private class PreviewLifecycleObserver implements Handler.Callback, DeathRecipient {

        public final PreviewSurfaceRenderer renderer;
        public boolean destroyed = false;

        PreviewLifecycleObserver(PreviewSurfaceRenderer renderer) {
            this.renderer = renderer;
        }

        @Override
        public boolean handleMessage(Message message) {
            if (destroyed) {
                return true;
            }
            if (message.what == MESSAGE_ID_UPDATE_PREVIEW) {
                renderer.hideBottomRow(message.getData().getBoolean(KEY_HIDE_BOTTOM_ROW));
            } else {
                destroyObserver(this);
            }
            return true;
        }

        @Override
        public void binderDied() {
            destroyObserver(this);
        }

        /**
         * Returns a key that should make the PreviewSurfaceRenderer unique and if two of them have
         * the same key they will be treated as the same PreviewSurfaceRenderer. Primary this is
         * used to prevent memory leaks by removing the old PreviewSurfaceRenderer.
         */
        public Pair<IBinder, Integer> getIdentifier() {
            return new Pair<>(renderer.getHostToken(), renderer.getDisplayId());
        }
    }
}
