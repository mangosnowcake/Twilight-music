package com.twilight.music.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.unit.dp

/**
 * Drag-to-reorder for a LazyColumn. Only items whose key passes [isMovable] take part
 * (so headers above the songs stay put).
 *
 * Usage: give each movable item a stable key, put [Modifier.dragHandle] on its grab bar, and offset the
 * item being dragged by [offsetOf] (e.g. in graphicsLayer.translationY).
 */
@Stable
class ReorderState internal constructor(
    private val listState: LazyListState,
    private val isMovable: (Any) -> Boolean,
    private val edgeScrollZonePx: Float,
) {
    internal var onMove: (fromKey: Any, toKey: Any) -> Unit = { _, _ -> }
    internal var onDrop: (draggedKey: Any) -> Unit = {}

    /** Key of the item currently held, or null. */
    var draggingKey by mutableStateOf<Any?>(null)
        private set

    private var dragOffset by mutableFloatStateOf(0f)

    /** How far the held item should be drawn from its slot. */
    fun offsetOf(key: Any): Float = if (key == draggingKey) dragOffset else 0f

    internal fun start(key: Any) {
        draggingKey = key
        dragOffset = 0f
    }

    internal fun drag(deltaY: Float) {
        val key = draggingKey ?: return
        dragOffset += deltaY
        val items = listState.layoutInfo.visibleItemsInfo
        val current = items.firstOrNull { it.key == key } ?: return

        // Swap with the neighbour once the held item's middle passes over it.
        val middle = current.offset + dragOffset + current.size / 2f
        val target = items.firstOrNull { other ->
            other.key != key && isMovable(other.key) && middle > other.offset && middle < other.offset + other.size
        }
        if (target != null) {
            onMove(key, target.key)
            // The held item jumps to the target's slot; shift the drag so it stays under the finger.
            dragOffset -= target.offset - current.offset
        }

        autoScroll(current)
    }

    /** Scroll the list while the held item is near the top or bottom edge. */
    private fun autoScroll(current: LazyListItemInfo) {
        val info = listState.layoutInfo
        val top = current.offset + dragOffset
        val bottom = top + current.size
        val step = when {
            top < info.viewportStartOffset + edgeScrollZonePx -> -edgeScrollZonePx / 6f
            bottom > info.viewportEndOffset - edgeScrollZonePx -> edgeScrollZonePx / 6f
            else -> 0f
        }
        if (step != 0f) {
            val scrolled = listState.dispatchRawDelta(step)
            dragOffset += scrolled
        }
    }

    internal fun end() {
        draggingKey?.let(onDrop)
        draggingKey = null
        dragOffset = 0f
    }
}

@Composable
fun rememberReorderState(
    listState: LazyListState,
    isMovable: (Any) -> Boolean,
    onMove: (fromKey: Any, toKey: Any) -> Unit,
    /** Called when the finger lifts, with the key of the item that was dragged. */
    onDrop: (draggedKey: Any) -> Unit,
): ReorderState {
    val zone = with(LocalDensity.current) { 64.dp.toPx() }
    val state = remember(listState) { ReorderState(listState, isMovable, zone) }
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onDrop)
    state.onMove = { a, b -> move(a, b) }
    state.onDrop = { key -> drop(key) }
    return state
}

/**
 * Call inside each movable item. While the item is held, it stays alive even if the list scrolls it out
 * of view; otherwise the list would drop it mid-drag and the finger's movement would go to whatever is
 * underneath (such as the sheet the list sits in).
 */
@Composable
fun KeepAliveWhileHeld(held: Boolean) {
    val pinnable = LocalPinnableContainer.current
    DisposableEffect(held, pinnable) {
        val handle = if (held) pinnable?.pin() else null
        onDispose { handle?.release() }
    }
}

/** Makes this element (the ≡ grab bar) start dragging the item with [key]. */
fun Modifier.dragHandle(state: ReorderState, key: Any): Modifier =
    pointerInput(state, key) {
        detectDragGestures(
            onDragStart = { state.start(key) },
            onDrag = { change, amount ->
                change.consume()
                state.drag(amount.y)
            },
            onDragEnd = { state.end() },
            onDragCancel = { state.end() },
        )
    }
