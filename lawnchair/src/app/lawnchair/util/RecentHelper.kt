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

package app.lawnchair.util

import android.content.Context
import android.os.Process
import android.os.UserHandle
import android.util.Log
import app.lawnchair.LawnchairLauncher
import app.lawnchair.launcher
import com.android.launcher3.BuildConfig
import com.android.quickstep.views.RecentsView
import com.android.systemui.shared.recents.model.Task
import com.android.systemui.shared.system.ActivityManagerWrapper

object RecentHelper {

    fun clearAllTaskStacks(context: Context) {
        try {
            val launcher = context.launcher
            val recentsView = launcher.getOverviewPanel<RecentsView<LawnchairLauncher, *>>()
            val taskViewCount = recentsView.getTaskViewCount()
            val currentUserId = Process.myUserHandle().identifier
            for (i in 0..taskViewCount) {
                try {
                    val rawTasks = ActivityManagerWrapper.getInstance()
                        .getRecentTasks(i, currentUserId)
                    for (recentTaskInfo in rawTasks) {
                        var packageName = recentTaskInfo.baseIntent.component?.packageName
                        val taskKey = Task.TaskKey(recentTaskInfo)
                        val taskId = taskKey.id
                        packageName = packageName?.replace("unknown", "")
                        if (!packageName.isNullOrEmpty()) {
                            packageName += "#" + UserHandle.getUserId(taskId)
                            val taskLockState = taskKey.baseIntent.component?.let {
                                TaskUtilLockState.getTaskLockState(
                                    context,
                                    it,
                                    taskKey,
                                )
                            }
                            if (!isAppLocked(packageName, context) &&
                                !packageName.contains(BuildConfig.APPLICATION_ID) &&
                                !taskLockState!!
                            ) {
                                ActivityManagerWrapper.getInstance().removeTask(taskId)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w("RecentHelper", "Unable to clear recent tasks", e)
                }
            }
        } catch (exception: Exception) {
            ActivityManagerWrapper.getInstance().removeAllRecentTasks()
        }
    }

    fun isAppLocked(packageName: String, context: Context): Boolean {
        val pref = context.getSharedPreferences(
            LawnchairLockedStateController.TASK_LOCK_STATE,
            Context.MODE_PRIVATE,
        )

        val lockedApps = pref.getStringSet(
            LawnchairLockedStateController.TASK_LOCK_LIST_KEY_WITH_USERID,
            emptySet(),
        )

        return lockedApps?.any { it.contains(packageName) } ?: false
    }
}
