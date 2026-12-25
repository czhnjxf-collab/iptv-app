package com.iptv.player.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/**
 * Real drag & drop reordering state.
 *
 * The dragged item follows the finger; the other items slide one slot out of the way so the
 * user sees the exact place the item will land. Nothing is written until the finger is lifted,
 * then [onDrop] is called with (fromIndex, toIndex).
 */
class DragReorderState {
    var fromIndex by mutableStateOf(-1)
        private set
    var targetIndex by mutableStateOf(-1)
        private set
    var offsetX by mutableStateOf(0f)
        private set
    var offsetY by mutableStateOf(0f)
        private set

    var itemW by mutableStateOf(0f)
        private set
    var itemH by mutableStateOf(0f)
        private set
    var cols by mutableStateOf(1)
        private set
    var gapX by mutableStateOf(0f)
        private set
    var gapY by mutableStateOf(0f)
        private set
    var horizontal by mutableStateOf(false)
        private set

    fun dragging(): Boolean = fromIndex >= 0
    fun isDragged(index: Int): Boolean = fromIndex == index
    fun target(): Int = targetIndex

    /** Remember the cell size from the first laid-out (non-dragged) item. */
    fun measure(w: Float, h: Float) {
        if (fromIndex >= 0) return
        if (w > 0f) itemW = w
        if (h > 0f) itemH = h
    }

    fun start(index: Int, columns: Int, gx: Float, gy: Float, horiz: Boolean) {
        fromIndex = index
        targetIndex = index
        offsetX = 0f
        offsetY = 0f
        cols = columns.coerceAtLeast(1)
        gapX = gx
        gapY = gy
        horizontal = horiz
    }

    fun drag(dx: Float, dy: Float, count: Int) {
        if (fromIndex < 0) return
        offsetX += dx
        offsetY += dy
        if (count <= 0) return
        val sx = (itemW + gapX).coerceAtLeast(1f)
        val sy = (itemH + gapY).coerceAtLeast(1f)
        val baseX = if (horizontal) fromIndex * sx else (fromIndex % cols) * sx
        val baseY = if (horizontal) 0f else (fromIndex / cols) * sy
        val idx = if (horizontal) {
            ((baseX + offsetX) / sx).roundToInt()
        } else {
            val c = ((baseX + offsetX) / sx).roundToInt()
            val r = ((baseY + offsetY) / sy).roundToInt()
            r * cols + c
        }
        targetIndex = idx.coerceIn(0, count - 1)
    }

    fun cancel() {
        fromIndex = -1
        targetIndex = -1
        offsetX = 0f
        offsetY = 0f
    }

    private fun posOf(i: Int): Pair<Float, Float> =
        if (horizontal) (i * (itemW + gapX)) to 0f
        else ((i % cols) * (itemW + gapX)) to ((i / cols) * (itemH + gapY))

    /** Pixel shift for an item that has to move one slot aside while something is dragged. */
    fun shiftFor(index: Int): IntOffset {
        if (fromIndex < 0 || targetIndex < 0) return IntOffset.Zero
        if (index == fromIndex || targetIndex == fromIndex) return IntOffset.Zero
        val dir = if (targetIndex > fromIndex) 1 else -1
        val inRange = if (dir > 0) index > fromIndex && index <= targetIndex
        else index >= targetIndex && index < fromIndex
        if (!inRange) return IntOffset.Zero
        val (x1, y1) = posOf(index + dir)
        val (x2, y2) = posOf(index)
        return IntOffset((x1 - x2).roundToInt(), (y1 - y2).roundToInt())
    }

    /** Offset of the dragged item itself. */
    fun dragOffset(): IntOffset = IntOffset(offsetX.roundToInt(), offsetY.roundToInt())
}

@Composable
fun rememberDragReorderState(): DragReorderState = remember { DragReorderState() }

/**
 * Drag & drop modifier: long-press lifts the item (with a light haptic), the finger moves it,
 * the other items slide aside, and lifting the finger persists the new order through [onDrop].
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.dragReorder(
    state: DragReorderState,
    index: Int,
    count: Int,
    haptics: HapticFeedback?,
    cols: Int = 1,
    gapX: Float = 0f,
    gapY: Float = 0f,
    horizontal: Boolean = false,
    onDrop: (Int, Int) -> Unit,
): Modifier = this
    .onGloballyPositioned { state.measure(it.size.width.toFloat(), it.size.height.toFloat()) }
    .zIndex(if (state.isDragged(index)) 20f else 0f)
    .offset {
        if (state.isDragged(index)) state.dragOffset() else state.shiftFor(index)
    }
    .graphicsLayer {
        if (state.isDragged(index)) {
            scaleX = 1.04f
            scaleY = 1.04f
            alpha = 0.96f
            shadowElevation = 18f
        }
    }
    .pointerInput(index, count) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                state.start(index, cols, gapX, gapY, horizontal)
                haptics?.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            onDrag = { change, amount ->
                change.consume()
                state.drag(amount.x, amount.y, count)
            },
            onDragEnd = {
                val to = state.target()
                val from = index
                state.cancel()
                if (to >= 0 && to != from) onDrop(from, to)
            },
            onDragCancel = { state.cancel() },
        )
    }
