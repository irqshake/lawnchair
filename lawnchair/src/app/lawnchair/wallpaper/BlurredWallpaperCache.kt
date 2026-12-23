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

package app.lawnchair.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import com.hoko.blur.HokoBlur
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/**
 * Stores a pre-blurred copy of the static system wallpaper on disk so the launcher does not have
 * to blur it again on every start or recreation.
 */
internal class BlurredWallpaperCache(private val context: Context) {

    private val cacheDir = File(context.filesDir, "blurred_wallpaper")

    fun buildKey(wallpaperId: Int, width: Int, height: Int, radius: Int): String {
        // Bump CACHE_VERSION whenever the blur algorithm or overlay changes.
        return "$CACHE_VERSION:$wallpaperId:${width}x$height:$radius:$OVERLAY_ALPHA"
    }

    fun load(key: String): Bitmap? {
        val file = cacheFile(key)
        if (!file.isFile) {
            return null
        }
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to decode blurred wallpaper cache", t)
            null
        }
    }

    fun generateAndSave(
        key: String,
        width: Int,
        height: Int,
        radius: Int,
        wallpaperManager: WallpaperManager,
    ): Bitmap? {
        val wallpaper = try {
            wallpaperManager.drawable
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to read system wallpaper", t)
            null
        } ?: return null

        val originalBitmap = try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to allocate wallpaper bitmap", t)
            return null
        }

        try {
            val canvas = Canvas(originalBitmap)
            wallpaper.setBounds(0, 0, width, height)
            wallpaper.draw(canvas)

            val paint = Paint()
            paint.color = Color.WHITE
            paint.alpha = (OVERLAY_ALPHA * 255).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        } catch (t: Throwable) {
            originalBitmap.recycle()
            Log.e(TAG, "Failed to rasterize wallpaper", t)
            return null
        }

        val blurredBitmap: Bitmap? = try {
            HokoBlur.with(context)
                .forceCopy(false)
                .scheme(HokoBlur.SCHEME_OPENGL)
                .sampleFactor(1.0f)
                .radius(radius)
                .blur(originalBitmap)
        } catch (t: Throwable) {
            originalBitmap.recycle()
            Log.e(TAG, "Failed to blur wallpaper", t)
            return null
        }

        if (blurredBitmap == null) {
            originalBitmap.recycle()
            return null
        }
        if (blurredBitmap !== originalBitmap) {
            originalBitmap.recycle()
        }
        if (blurredBitmap.isRecycled) {
            return null
        }

        try {
            save(key, blurredBitmap)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to save blurred wallpaper cache", t)
        }
        return blurredBitmap
    }

    private fun save(key: String, bitmap: Bitmap) {
        if (!cacheDir.exists() && !cacheDir.mkdirs()) {
            throw IOException("Failed to create cache directory: ${cacheDir.absolutePath}")
        }
        val target = cacheFile(key)
        val temp = File(cacheDir, "${target.name}.tmp")
        try {
            FileOutputStream(temp).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IOException("Failed to compress blurred wallpaper")
                }
            }
            replaceFile(temp, target)
            cacheDir.listFiles()?.forEach { file ->
                if (file != target) {
                    file.delete()
                }
            }
        } finally {
            if (temp.exists()) {
                temp.delete()
            }
        }
    }

    private fun replaceFile(source: File, destination: File) {
        if (source.renameTo(destination)) {
            return
        }
        if (destination.exists() && !destination.delete()) {
            throw IOException("Failed to replace ${destination.absolutePath}")
        }
        if (!source.renameTo(destination)) {
            throw IOException("Failed to move ${source.absolutePath} to ${destination.absolutePath}")
        }
    }

    private fun cacheFile(key: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val name = digest.take(16).joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
        return File(cacheDir, "$name.png")
    }

    companion object {
        private const val TAG = "BlurredWallpaperCache"
        private const val CACHE_VERSION = "v1"
        private const val OVERLAY_ALPHA = 0.2f
    }
}
