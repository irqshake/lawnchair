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

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import app.lawnchair.data.wallpaper.Wallpaper

@Dao
interface WallpaperDao {
    @Insert
    suspend fun insert(wallpaper: Wallpaper)

    @Query("SELECT * FROM wallpapers ORDER BY timestamp DESC LIMIT 4")
    suspend fun getTopWallpapers(): List<Wallpaper>

    @Query("UPDATE wallpapers SET rank = :rank WHERE id = :id")
    suspend fun setRank(id: Long, rank: Int)

    @Query("UPDATE wallpapers SET rank = :rank, timestamp = :timestamp WHERE id = :id")
    suspend fun updateWallpaper(id: Long, rank: Int, timestamp: Long)

    @Query("DELETE FROM wallpapers WHERE id = :id")
    suspend fun deleteWallpaper(id: Long)

    @RawQuery
    suspend fun checkpoint(supportSQLiteQuery: SupportSQLiteQuery): Int
}
