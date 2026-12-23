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

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlin.math.max

/**
 * Draws an oversized blurred wallpaper bitmap, shifted horizontally to mirror the system
 * wallpaper parallax offset.
 */
internal class ParallaxBitmapDrawable(
    private val bitmap: Bitmap,
) : Drawable() {

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private val sourceRect = Rect(0, 0, bitmap.width, bitmap.height)
    private val destinationRect = RectF()
    private var parallaxOffset = 0f

    fun setParallaxOffset(offset: Float) {
        val clampedOffset = offset.coerceIn(0f, 1f)
        if (parallaxOffset != clampedOffset) {
            parallaxOffset = clampedOffset
            invalidateSelf()
        }
    }

    fun recycleBitmap() {
        if (!bitmap.isRecycled) {
            bitmap.recycle()
        }
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty || bitmap.isRecycled) {
            return
        }
        val scale = bounds.height().toFloat() / bitmap.height
        val destinationWidth = bitmap.width * scale
        val destinationHeight = bounds.height().toFloat()
        val travel = max(0f, destinationWidth - bounds.width())
        val left = bounds.left - parallaxOffset * travel
        destinationRect.set(
            left,
            bounds.top.toFloat(),
            left + destinationWidth,
            bounds.top + destinationHeight,
        )
        canvas.drawBitmap(bitmap, sourceRect, destinationRect, paint)
    }

    override fun getIntrinsicWidth(): Int = bitmap.width

    override fun getIntrinsicHeight(): Int = bitmap.height

    override fun setAlpha(alpha: Int) {
        if (paint.alpha != alpha) {
            paint.alpha = alpha
            invalidateSelf()
        }
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        if (paint.colorFilter != colorFilter) {
            paint.colorFilter = colorFilter
            invalidateSelf()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
