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
import android.os.Build
import android.util.Log
import com.hoko.blur.HokoBlur
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Stores a pre-blurred copy of the static system wallpaper on disk so the launcher does not have
 * to blur it again on every start or recreation.
 */
internal class BlurredWallpaperCache(private val context: Context) {

    private val cacheDir = File(context.filesDir, "blurred_wallpaper")

    fun buildKey(wallpaperId: Int, width: Int, height: Int, radius: Int): String {
        // Bump CACHE_VERSION whenever the blur algorithm or rendering changes.
        return "$CACHE_VERSION:$wallpaperId:${width}x$height:$radius"
    }

    fun load(key: String): Bitmap? {
        val file = cacheFile(key)
        if (!file.isFile) {
            return null
        }
        return try {
            BitmapFactory.decodeFile(file.absolutePath)?.also {
                file.setLastModified(System.currentTimeMillis())
            }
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

        val drawableWidth = wallpaper.intrinsicWidth
        val drawableHeight = wallpaper.intrinsicHeight
        val hasIntrinsicSize = drawableWidth > 0 && drawableHeight > 0
        val cacheWidth: Int
        val cacheHeight: Int
        val sourceWidth: Float
        val sourceHeight: Float
        val sourceTop: Float
        if (hasIntrinsicSize) {
            // Mirror the system's static wallpaper window: scale the cropped wallpaper
            // uniformly to cover the viewport, keep its full width for parallax, and
            // center-crop any vertical overflow.
            val coverScale = max(
                width.toFloat() / drawableWidth,
                height.toFloat() / drawableHeight,
            )
            cacheWidth = (drawableWidth * coverScale)
                .roundToInt()
                .coerceAtLeast(width)
            cacheHeight = height
            sourceWidth = drawableWidth.toFloat()
            sourceHeight = min(drawableHeight.toFloat(), height / coverScale)
            sourceTop = max(0f, (drawableHeight - sourceHeight) / 2f)
        } else {
            cacheWidth = width
            cacheHeight = height
            sourceWidth = width.toFloat()
            sourceHeight = height.toFloat()
            sourceTop = 0f
        }

        val originalBitmap = try {
            Bitmap.createBitmap(cacheWidth, cacheHeight, Bitmap.Config.ARGB_8888)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to allocate wallpaper bitmap", t)
            return null
        }

        try {
            val canvas = Canvas(originalBitmap)
            canvas.scale(cacheWidth / sourceWidth, cacheHeight / sourceHeight)
            canvas.translate(0f, -sourceTop)
            if (hasIntrinsicSize) {
                wallpaper.setBounds(0, 0, drawableWidth, drawableHeight)
            } else {
                wallpaper.setBounds(0, 0, cacheWidth, cacheHeight)
            }
            wallpaper.draw(canvas)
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
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                if (!bitmap.compress(format, WEBP_QUALITY, out)) {
                    throw IOException("Failed to compress blurred wallpaper")
                }
            }
            replaceFile(temp, target)
            target.setLastModified(System.currentTimeMillis())
            pruneCache(target)
        } finally {
            if (temp.exists()) {
                temp.delete()
            }
        }
    }

    private fun pruneCache(keep: File) {
        val files = cacheDir.listFiles()?.toMutableList() ?: return
        files.forEach { file ->
            if (file.name.endsWith(".tmp")) {
                file.delete()
            }
        }
        val cachedFiles = files
            .filter { it.isFile && !it.name.endsWith(".tmp") && it != keep }
            .sortedBy { it.lastModified() }
        val maxOtherFiles = (MAX_CACHE_FILES - 1).coerceAtLeast(0)
        if (cachedFiles.size <= maxOtherFiles) {
            return
        }
        cachedFiles.take(cachedFiles.size - maxOtherFiles).forEach { file ->
            file.delete()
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
        return File(cacheDir, "$name.webp")
    }

    companion object {
        private const val TAG = "BlurredWallpaperCache"
        private const val CACHE_VERSION = "v5"
        private const val MAX_CACHE_FILES = 6
        private const val WEBP_QUALITY = 95
    }
}
