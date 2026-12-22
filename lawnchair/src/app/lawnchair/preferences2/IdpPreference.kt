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

package app.lawnchair.preferences2

import androidx.compose.runtime.Composable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.launcher3.InvariantDeviceProfile
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking

class IdpPreference(
    val defaultSelector: InvariantDeviceProfile.GridOption.() -> Int,
    val key: Preferences.Key<Int>,
    private val preferencesDataStore: DataStore<Preferences>,
    val onSet: (Int) -> Unit = {},
) {
    private val cachedValues = ConcurrentHashMap<InvariantDeviceProfile.GridOption, Int>()
    private val observedGridOptions = ConcurrentHashMap.newKeySet<InvariantDeviceProfile.GridOption>()

    fun get(gridOption: InvariantDeviceProfile.GridOption) = preferencesDataStore.data.map { preferences ->
        val value = preferences[key]
        if (value == null || value == -1) {
            defaultSelector(gridOption)
        } else {
            value
        }
    }

    suspend fun set(value: Int, gridOption: InvariantDeviceProfile.GridOption) {
        preferencesDataStore.edit { mutablePreferences ->
            val defaultValue = defaultSelector(gridOption)
            if (value == defaultValue) {
                mutablePreferences.remove(key)
            } else {
                mutablePreferences[key] = value
            }
        }
        onSet(value)
    }

    fun getCached(gridOption: InvariantDeviceProfile.GridOption): Int {
        cachedValues[gridOption]?.let { return it }

        val initial = runBlocking { get(gridOption = gridOption).first() }
        val stored = cachedValues.putIfAbsent(gridOption, initial)
        if (stored != null) {
            return stored
        }

        if (observedGridOptions.add(gridOption)) {
            get(gridOption = gridOption)
                .onEach { value -> cachedValues[gridOption] = value }
                .catch { /* Keep the last known value if the store cannot be read. */ }
                .launchIn(scope)
        }
        return initial
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    }
}

fun IdpPreference.firstBlocking(gridOption: InvariantDeviceProfile.GridOption) = getCached(gridOption = gridOption)

@Composable
fun IdpPreference.state(
    gridOption: InvariantDeviceProfile.GridOption,
    initial: Int? = null,
) = get(gridOption = gridOption).collectAsStateWithLifecycle(initialValue = initial)
