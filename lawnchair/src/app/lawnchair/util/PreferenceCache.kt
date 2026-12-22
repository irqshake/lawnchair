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

import android.util.Log
import com.patrykmichalik.opto.core.firstBlocking
import com.patrykmichalik.opto.domain.Preference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps a synchronous, in-memory copy of a preference value so that hot paths
 * (scrolling, layout, drawing) do not have to block on the preference store.
 *
 * The first read of a preference blocks once to obtain the persisted value and
 * starts observing subsequent changes on the main thread.
 */
object PreferenceCache {
    private const val TAG = "PreferenceCache"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val values = ConcurrentHashMap<Preference<*, *, *>, Any>()
    private val nullValue = Any()

    @JvmStatic
    @Suppress("UNCHECKED_CAST")
    fun <C, S, K> get(preference: Preference<C, S, K>): C {
        val cached = values[preference]
        if (cached != null) {
            return (if (cached === nullValue) null else cached) as C
        }

        val initial = preference.firstBlocking()
        val stored = values.putIfAbsent(preference, initial ?: nullValue)
        if (stored != null) {
            return (if (stored === nullValue) null else stored) as C
        }

        preference.get()
            .onEach { value -> values[preference] = (value as Any?) ?: nullValue }
            .catch { e -> Log.w(TAG, "Unable to observe preference updates", e) }
            .launchIn(scope)

        return initial
    }
}

fun <C, S, K> Preference<C, S, K>.cached(): C = PreferenceCache.get(this)
