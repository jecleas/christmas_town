package com.lexi.christmastown

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * Dragging things around a screen with your finger. Put [board] on the screen's outer box and [draggable] on each thing;
 * [at] is where the finger is, in dp from the top left of the board (this keeps working when the whole stage is scaled).
 */
class DragBoard<T : Any> {
    var root: LayoutCoordinates? = null
    /** What's in your hand right now. */
    var held by mutableStateOf<T?>(null)
    var at by mutableStateOf(Offset.Zero)
}

fun Modifier.board(b: DragBoard<*>) = onGloballyPositioned { b.root = it }

/**
 * Pick this up and drag it. With [upDownOnly] it is picked up by pulling up or down, so a sideways swipe still scrolls the shelf.
 * [onMove] runs while dragging and [onDrop] when you let go; a plain tap runs [onTap].
 */
@Composable
fun <T : Any> Modifier.draggable(b: DragBoard<T>, thing: T, upDownOnly: Boolean = false, enabled: Boolean = true, onTap: () -> Unit = {}, onMove: (Offset) -> Unit = {}, onDrop: (Offset) -> Unit = {}): Modifier {
    var me by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val now by rememberUpdatedState(thing); val on by rememberUpdatedState(enabled)
    val tap by rememberUpdatedState(onTap); val move by rememberUpdatedState(onMove); val drop by rememberUpdatedState(onDrop)
    return this.onGloballyPositioned { me = it }.pointerInput(b, upDownOnly) {
        fun onBoard(p: Offset): Offset {
            val r = b.root; val m = me
            return if (r == null || m == null || !r.isAttached || !m.isAttached) b.at else r.localPositionOf(m, p) / density
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (!on || b.held != null) return@awaitEachGesture
            val start = if (upDownOnly) awaitVerticalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() } else awaitTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
            if (start == null) {
                val end = currentEvent.changes.firstOrNull { it.id == down.id }
                if (end != null && end.changedToUp()) tap()
                return@awaitEachGesture
            }
            b.at = onBoard(start.position); b.held = now
            try {
                val finished = drag(start.id) { c -> c.consume(); b.at = onBoard(c.position); move(b.at) }
                b.held = null
                if (finished) drop(b.at)
            } finally { b.held = null }
        }
    }
}

/** Puts something centred on a spot of the board. */
fun Modifier.centredAt(p: Offset, w: Float, h: Float = w) = offset((p.x - w / 2).dp, (p.y - h / 2).dp)
