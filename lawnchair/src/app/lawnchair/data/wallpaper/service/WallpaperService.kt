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

package app.lawnchair.data.wallpaper.service

import android.app.WallpaperManager
import android.content.Context
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import app.lawnchair.data.AppDatabase
import app.lawnchair.data.wallpaper.Wallpaper
import app.lawnchair.util.bitmapToByteArray
import com.android.launcher3.util.MainThreadInitializedObject
import com.android.launcher3.util.SafeCloseable
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class WallpaperService(val context: Context) : SafeCloseable {

    val dao = AppDatabase.Companion.INSTANCE.get(context).wallpaperDao()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    suspend fun saveWallpaper(wallpaperManager: WallpaperManager) {
        mutex.withLock {
            saveWallpaperLocked(wallpaperManager)
        }
    }

    /**
     * Records the current wallpaper in the background if no wallpaper is stored yet.
     */
    fun saveWallpaperIfEmpty(wallpaperManager: WallpaperManager) {
        scope.launch {
            mutex.withLock {
                if (dao.getTopWallpapers().isEmpty()) {
                    saveWallpaperLocked(wallpaperManager)
                }
            }
        }
    }

    private suspend fun saveWallpaperLocked(wallpaperManager: WallpaperManager) {
        try {
            val byteArray = withContext(Dispatchers.IO) {
                val wallpaperDrawable = wallpaperManager.drawable ?: return@withContext null
                bitmapToByteArray(wallpaperDrawable.toBitmap())
            } ?: return

            saveWallpaperBytes(byteArray)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("WallpaperChange", "Error detecting wallpaper change: ${e.message}", e)
        }
    }

    private fun calculateChecksum(imageData: ByteArray): String {
        return MessageDigest.getInstance("MD5")
            .digest(imageData)
            .joinToString("") { "%02x".format(it) }
    }

    private suspend fun saveWallpaperBytes(imageData: ByteArray) {
        val timestamp = System.currentTimeMillis()

        val checksum = calculateChecksum(imageData)

        val existingWallpapers = dao.getTopWallpapers()

        if (existingWallpapers.any { it.checksum == checksum }) {
            Log.d("WallpaperService", "Wallpaper already exists with checksum: $checksum")
            return
        }

        if (existingWallpapers.size >= MAX_WALLPAPERS) {
            val oldestWallpaper = existingWallpapers.last()
            dao.deleteWallpaper(oldestWallpaper.id)
            deleteWallpaperFile(oldestWallpaper.imagePath)
        }

        val imagePath = saveImageToAppStorage(imageData, checksum)
        val wallpaper = Wallpaper(
            imagePath = imagePath,
            rank = 0,
            timestamp = timestamp,
            checksum = checksum,
        )
        dao.insert(wallpaper)
        updateRanks()
    }

    suspend fun updateWallpaperRank(selectedWallpaper: Wallpaper) {
        mutex.withLock {
            val currentTime = System.currentTimeMillis()

            dao.updateWallpaper(selectedWallpaper.id, rank = 0, timestamp = currentTime)
            updateRanks()
        }
    }

    private suspend fun updateRanks() {
        // Keep the stored ranks consistent with the display order (newest first).
        dao.getTopWallpapers().forEachIndexed { index, wallpaper ->
            if (wallpaper.rank != index) {
                dao.setRank(wallpaper.id, index)
            }
        }
    }

    fun getTopWallpapers(): List<Wallpaper> = runBlocking {
        dao.getTopWallpapers()
    }

    private fun deleteWallpaperFile(imagePath: String) {
        val file = File(imagePath)
        if (file.exists() && !file.delete()) {
            Log.w("WallpaperService", "Failed to delete wallpaper file: $imagePath")
        }
    }

    private fun saveImageToAppStorage(imageData: ByteArray, checksum: String): String {
        val storageDir = File(context.filesDir, "wallpapers")
        if (!storageDir.exists()) {
            storageDir.mkdirs()
        }

        val imageFile = File(storageDir, "wallpaper_$checksum.png")

        if (!imageFile.exists()) {
            FileOutputStream(imageFile).use { fos ->
                fos.write(imageData)
            }
        }

        return imageFile.absolutePath
    }

    override fun close() {
        scope.cancel()
    }

    companion object {
        private const val MAX_WALLPAPERS = 4

        @JvmField
        val INSTANCE = MainThreadInitializedObject(::WallpaperService)
    }
}
