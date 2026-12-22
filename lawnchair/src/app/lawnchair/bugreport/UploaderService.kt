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

package app.lawnchair.bugreport

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.lawnchair.util.requireSystemService
import com.android.launcher3.R
import com.android.launcher3.Utilities
import java.util.LinkedList
import java.util.Queue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus

class UploaderService : Service() {

    private var job: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO) + CoroutineName("UploaderService")
    private val uploadQueue: Queue<BugReport> = LinkedList()

    override fun onBind(intent: Intent): IBinder {
        TODO("not implemented")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_REDELIVER_INTENT
        uploadQueue.offer(intent.getParcelableExtra("report"))
        if (job == null) {
            job = scope.launch {
                startUpload()
                stopSelf()
            }
        }
        return START_STICKY
    }

    private suspend fun startUpload() {
        while (uploadQueue.isNotEmpty()) {
            var report = uploadQueue.poll()!!
            try {
                report = report.copy(link = UploaderUtils.upload(report))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("UploaderService", "failed to upload bug report", e)
                report = report.copy(uploadError = true)
            } finally {
                sendBroadcast(
                    Intent(this, BugReportReceiver::class.java)
                        .setAction(BugReportReceiver.UPLOAD_COMPLETE_ACTION)
                        .putExtra("report", report),
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        Log.d("DUS", "onCreate")

        val notificationManager: NotificationManager = requireSystemService()
        notificationManager.createNotificationChannel(
            NotificationChannel(
                BugReportReceiver.STATUS_CHANNEL_ID,
                getString(R.string.status_channel_name),
                NotificationManager.IMPORTANCE_NONE,
            ),
        )

        val notification = NotificationCompat.Builder(this, BugReportReceiver.STATUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bug_notification)
            .setContentTitle(getString(R.string.dogbin_uploading))
            .setColor(ContextCompat.getColor(this, R.color.bugNotificationColor))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()

        if (Utilities.ATLEAST_U) {
            startForeground(101, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(101, notification)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        job?.cancel()
    }
}
