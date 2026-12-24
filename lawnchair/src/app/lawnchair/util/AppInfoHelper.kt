// Modified 2026-12-24 by irqshake: performance and thread-handling changes.
// Licensed under the Apache License, Version 2.0; see LICENSE.txt.

package app.lawnchair.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import com.android.launcher3.util.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "AppInfoHelper"
private const val KEY_PHONE = "phone"
private const val KEY_MESSAGE = "message"

class AppInfoHelper(context: Context) {
    private val appContext = context.applicationContext

    fun getDefaultPhoneAppInfo(callback: (AppInfo?) -> Unit) {
        loadDefaultAppInfo(KEY_PHONE, Intent(Intent.ACTION_DIAL), callback)
    }

    fun getDefaultMessageAppInfo(callback: (AppInfo?) -> Unit) {
        val messageIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"))
        loadDefaultAppInfo(KEY_MESSAGE, messageIntent, callback)
    }

    private fun loadDefaultAppInfo(
        key: String,
        intent: Intent,
        callback: (AppInfo?) -> Unit,
    ) {
        DefaultAppCache.ensureRegistered(appContext)
        var cached: CachedAppInfo? = null
        var resolution: PendingResolution? = null
        var isWaiting = false
        synchronized(DefaultAppCache.lock) {
            if (DefaultAppCache.cache.containsKey(key)) {
                cached = DefaultAppCache.cache[key]
            } else {
                val existing = DefaultAppCache.pending[key]
                if (existing != null && existing.generation == DefaultAppCache.cacheGeneration) {
                    // A resolution for this key is already in flight; it will notify all waiters.
                    existing.callbacks.add(callback)
                    isWaiting = true
                } else {
                    val newResolution = PendingResolution(
                        generation = DefaultAppCache.cacheGeneration,
                        callbacks = mutableListOf(callback),
                    )
                    resolution = newResolution
                    DefaultAppCache.pending[key] = newResolution
                }
            }
        }
        val pendingResolution = resolution
        when {
            pendingResolution != null -> DefaultAppCache.dispatchResolution(
                key,
                intent,
                appContext,
                pendingResolution,
            )
            isWaiting -> Unit
            else -> runOnMainThread { callback(cached?.toAppInfo()) }
        }
    }
}

private fun resolveDefaultAppInfo(context: Context, intent: Intent): CachedAppInfo? {
    val packageManager = context.packageManager
    val resolveInfo = try {
        packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to resolve default app", t)
        return null
    }
    if (resolveInfo == null) {
        Log.e(TAG, "No default app found for the given intent.")
        return null
    }
    return try {
        val appName = resolveInfo.loadLabel(packageManager).toString()
        val appIcon = resolveInfo.loadIcon(packageManager)
        CachedAppInfo(
            appName = appName,
            packageName = resolveInfo.activityInfo.packageName,
            iconState = appIcon.constantState,
            fallbackIcon = appIcon,
        )
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to load default app info", t)
        null
    }
}

private data class CachedAppInfo(
    val appName: String,
    val packageName: String,
    val iconState: Drawable.ConstantState?,
    val fallbackIcon: Drawable?,
) {
    fun toAppInfo(): AppInfo {
        val icon = iconState?.newDrawable()?.mutate()
            ?: fallbackIcon?.constantState?.newDrawable()?.mutate()
            ?: fallbackIcon
        return AppInfo(appName, icon, packageName)
    }
}

private class PendingResolution(
    val generation: Long,
    val callbacks: MutableList<(AppInfo?) -> Unit>,
)

private object DefaultAppCache {
    private const val ACTION_PACKAGE_PREFERRED_CHANGED =
        "android.intent.action.PACKAGE_PREFERRED_CHANGED"
    private const val ACTION_DEFAULT_DIALER_CHANGED =
        "android.telecom.action.DEFAULT_DIALER_CHANGED"
    private const val ACTION_DEFAULT_SMS_PACKAGE_CHANGED =
        "android.provider.action.DEFAULT_SMS_PACKAGE_CHANGED"

    val lock = Any()
    val cache = HashMap<String, CachedAppInfo?>()
    val pending = HashMap<String, PendingResolution>()
    private val registered = AtomicBoolean(false)
    var cacheGeneration = 0L

    fun ensureRegistered(context: Context) {
        if (!registered.compareAndSet(false, true)) {
            return
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                synchronized(lock) {
                    cacheGeneration++
                    cache.clear()
                }
            }
        }
        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(ACTION_PACKAGE_PREFERRED_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            packageFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // These default-app broadcasts may not carry a package URI, so they need their own filter
        // without a data scheme.
        val defaultAppFilter = IntentFilter().apply {
            addAction(ACTION_PACKAGE_PREFERRED_CHANGED)
            addAction(ACTION_DEFAULT_DIALER_CHANGED)
            addAction(ACTION_DEFAULT_SMS_PACKAGE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            defaultAppFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    fun dispatchResolution(
        key: String,
        intent: Intent,
        appContext: Context,
        resolution: PendingResolution,
    ) {
        Executors.MODEL_EXECUTOR.execute {
            val result = resolveDefaultAppInfo(appContext, intent)
            val callbacks = synchronized(lock) {
                if (pending[key] === resolution) {
                    pending.remove(key)
                    if (resolution.generation == cacheGeneration) {
                        cache[key] = result
                    }
                }
                resolution.callbacks.toList()
            }
            callbacks.forEach { callback ->
                runOnMainThread { callback(result?.toAppInfo()) }
            }
        }
    }
}

data class AppInfo(
    val appName: String,
    val appIcon: Drawable?,
    val packageName: String,
)
