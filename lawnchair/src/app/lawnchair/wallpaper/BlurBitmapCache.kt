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

/**
 * In-memory cache of blurred wallpaper bitmaps shared between the home, app drawer, and recents
 * surfaces. Each bitmap is stored once per cache key, so surfaces with the same blur radius share
 * the same allocation.
 */
internal class BlurBitmapCache {

    private class Entry(val bitmap: Bitmap) {
        var refs = 0
    }

    private val entries = HashMap<String, Entry>()

    fun get(key: String): Bitmap? = entries[key]?.bitmap?.takeUnless { it.isRecycled }

    fun put(key: String, bitmap: Bitmap): Bitmap {
        val existing = entries[key]
        if (existing != null && !existing.bitmap.isRecycled) {
            if (existing.bitmap !== bitmap) {
                bitmap.recycle()
            }
            return existing.bitmap
        }
        entries[key] = Entry(bitmap)
        return bitmap
    }

    fun retain(key: String): Bitmap? {
        val entry = entries[key] ?: return null
        if (entry.bitmap.isRecycled) {
            return null
        }
        entry.refs++
        return entry.bitmap
    }

    fun release(key: String) {
        val entry = entries[key] ?: return
        if (entry.refs > 0) {
            entry.refs--
        }
    }

    fun prune(keepKeys: Set<String>) {
        val iterator = entries.entries.iterator()
        while (iterator.hasNext()) {
            val (key, entry) = iterator.next()
            if (entry.refs == 0 && key !in keepKeys) {
                iterator.remove()
                if (!entry.bitmap.isRecycled) {
                    entry.bitmap.recycle()
                }
            }
        }
    }
}
