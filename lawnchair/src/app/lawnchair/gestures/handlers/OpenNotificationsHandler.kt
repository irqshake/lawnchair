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

package app.lawnchair.gestures.handlers

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import app.lawnchair.LawnchairLauncher
import java.lang.reflect.InvocationTargetException

class OpenNotificationsHandler(context: Context) : GestureHandler(context) {

    @SuppressLint("WrongConstant")
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        try {
            Class.forName("android.app.StatusBarManager")
                .getMethod("expandNotificationsPanel")
                .apply { isAccessible = true }
                .invoke(context.getSystemService("statusbar"))
        } catch (e: IllegalAccessException) {
            Log.w(TAG, "Unable to expand notification panel", e)
        } catch (e: InvocationTargetException) {
            Log.w(TAG, "Unable to expand notification panel", e)
        } catch (e: NoSuchMethodException) {
            Log.w(TAG, "Unable to expand notification panel", e)
        } catch (e: ClassNotFoundException) {
            Log.w(TAG, "Unable to expand notification panel", e)
        }
    }

    companion object {
        private const val TAG = "OpenNotificationsHandler"
    }
}
