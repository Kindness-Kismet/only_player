package one.only.player.feature.videopicker.composables

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
internal fun rememberIdleVisibleItemKeys(state: LazyGridState): State<Set<Any>> = rememberIdleVisibleItemKeys(state) {
    with(state.layoutInfo) {
        val end = viewportEndOffset - afterContentPadding
        buildSet {
            visibleItemsInfo.forEach { item ->
                if (item.offset.y >= 0 && item.offset.y + item.size.height <= end) add(item.key)
            }
        }
    }
}

@Composable
internal fun rememberIdleVisibleItemKeys(state: LazyListState): State<Set<Any>> = rememberIdleVisibleItemKeys(state) {
    with(state.layoutInfo) {
        val end = viewportEndOffset - afterContentPadding
        buildSet {
            visibleItemsInfo.forEach { item ->
                if (item.offset >= 0 && item.offset + item.size <= end) add(item.key)
            }
        }
    }
}

@Composable
private fun rememberIdleVisibleItemKeys(
    state: ScrollableState,
    visibleKeys: () -> Set<Any>,
): State<Set<Any>> {
    val lifecycleState = LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    return remember(state, lifecycleState) {
        derivedStateOf(structuralEqualityPolicy()) {
            if (state.isScrollInProgress || lifecycleState.value != Lifecycle.State.RESUMED) {
                emptySet()
            } else {
                visibleKeys()
            }
        }
    }
}
