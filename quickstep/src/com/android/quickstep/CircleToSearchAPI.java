/*
 * Copyright (C) 2024 The Android Open Source Project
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
package com.android.quickstep;

import android.app.contextualsearch.ContextualSearchManager;
import android.content.Context;
import android.provider.Settings;
import android.util.Log;

import com.android.launcher3.Utilities;

/** Helper for starting Android's Contextual Search (Circle to Search) flow. */
public class CircleToSearchAPI {
    private static final String TAG = "CircleToSearchAPI";

    public static boolean startCts(Context context, int entryPoint,
            RecentsAnimationDeviceState deviceState) {
        if (!Utilities.ATLEAST_V || !isCtsEnable(context) || deviceState == null) {
            return false;
        }
        if (!deviceState.canTriggerCircleToSearch()) {
            Log.d(TAG, "startCts, cannot trigger cts.");
            return false;
        }
        ContextualSearchManager csManager =
                context.getSystemService(ContextualSearchManager.class);
        if (csManager == null) {
            Log.d(TAG, "startCts, CSS system service is null.");
            return false;
        }
        try {
            csManager.startContextualSearch(entryPoint);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Failed to startCts.", e);
            return false;
        }
    }

    public static boolean isCtsEnable(Context context) {
        if (!Utilities.ATLEAST_V) {
            return false;
        }
        boolean isCtsSupport = Utilities.isCircleToSearchSupport(context);
        boolean isCtsOpen = Settings.Secure.getInt(context.getContentResolver(),
                Utilities.SECURE_CONTEXTUAL_SEARCH_ENABLED, 1) == 1;
        Log.d(TAG, "isCtsEnable, isCtsSupport : " + isCtsSupport
                + ", isCtsOpen : " + isCtsOpen);
        return isCtsSupport && isCtsOpen;
    }
}
