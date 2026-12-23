package app.lawnchair.preferences2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lawnchair.util.firstBlocking
import app.lawnchair.util.subscribeBlocking
import com.patrykmichalik.opto.domain.Preference
import kotlinx.coroutines.CoroutineScope

@Composable
fun <C, S> Preference<C, S, *>.asState(): State<C> {
    val preference = this
    val flow = remember(preference) { preference.get() }
    val initialValue = remember(flow) { flow.firstBlocking() }
    return flow.collectAsStateWithLifecycle(initialValue = initialValue)
}

fun <C, S> Preference<C, S, *>.subscribeBlocking(
    scope: CoroutineScope,
    block: (C) -> Unit,
) {
    get().subscribeBlocking(scope, block)
}
