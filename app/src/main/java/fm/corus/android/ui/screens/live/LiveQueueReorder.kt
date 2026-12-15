package fm.corus.android.ui.screens.live

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import fm.corus.android.localization.CorusStrings
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import fm.corus.android.R
import fm.corus.android.ui.theme.CorusColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal data class LiveQueueDrag(val from: Int, val to: Int) {
    fun shiftFor(index: Int): Int = when {
        index > from && index <= to -> -1
        index < from && index >= to -> 1
        else -> 0
    }
}

internal fun liveQueueRowKeys(queue: List<LiveTrack>): List<String> {
    // There is no per-entry ID. When a duplicate disappears, invalidate that
    // song's keys so a drag cannot transfer to another copy of the recording.
    val totals = queue.groupingBy { it.song.source.raw to it.id }.eachCount()
    val occurrences = mutableMapOf<Pair<String, String>, Int>()
    return queue.map { track ->
        val source = track.song.source.raw
        val song = source to track.id
        val count = occurrences.getOrDefault(song, 0)
        occurrences[song] = count + 1
        "queue:$source:${totals.getValue(song)}:$count:${track.id}"
    }
}

@Composable
internal fun LiveQueueReorderRow(
    index: Int,
    count: Int,
    rowHeight: Dp,
    move: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    dragPreview: MutableState<LiveQueueDrag?>,
    scrollState: LazyListState? = null,
    content: @Composable (handle: @Composable () -> Unit) -> Unit,
) {
    var offset by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var rowTop by remember { mutableFloatStateOf(0f) }
    var startTop by remember { mutableFloatStateOf(0f) }
    var scrollDistance by remember { mutableFloatStateOf(0f) }
    val pinnable = LocalPinnableContainer.current
    // Dispose the pin before LazyColumn disposes its item and releases all outstanding
    // pins. Pointer cancellation can run later, after that handle is already invalid.
    if (dragging && scrollState != null) {
        DisposableEffect(pinnable) {
            val pin = pinnable?.pin()
            onDispose { pin?.release() }
        }
    }
    val scope = rememberCoroutineScope()
    // LazyColumn keys own the gesture. A playback advance can change both indices
    // and list size without removing the song under the finger.
    val currentIndex by rememberUpdatedState(index)
    val currentCount by rememberUpdatedState(count)
    val latestMove by rememberUpdatedState(move)
    val canReorder = enabled && count > 1
    val stride = with(LocalDensity.current) { rowHeight.toPx() }
    val edgeSize = with(LocalDensity.current) { 36.dp.toPx() }
    val maxScrollSpeed = with(LocalDensity.current) { 540.dp.toPx() }
    val drag = dragPreview.value
    if (dragging && drag != null && (drag.from != index || drag.to >= count)) {
        SideEffect {
            if (dragging && dragPreview.value == drag) {
                dragPreview.value = LiveQueueDrag(index, (index + drag.to - drag.from).coerceIn(0, count - 1))
            }
        }
    }
    val shift by animateIntAsState(
        targetValue = ((drag?.shiftFor(index) ?: 0) * stride).roundToInt(),
        animationSpec = if (drag == null) snap() else tween(140),
        label = "Queue row shift",
    )
    val moveUp = stringResource(R.string.edit_profile_tab_move_up)
    val moveDown = stringResource(R.string.edit_profile_tab_move_down)
    Box(
        modifier.fillMaxWidth().zIndex(if (dragging) 1f else 0f)
            .then(if (scrollState == null) Modifier else Modifier.onPlaced { rowTop = it.positionInRoot().y })
            .offset {
                val previewShift = if (dragging || dragPreview.value == null) 0 else shift
                // A pinned item can be placed right outside the viewport, even if its
                // original slot is many rows away. Keep drawing it under the finger.
                val correction = if (dragging && scrollState != null) startTop - scrollDistance - rowTop else 0f
                IntOffset(0, (offset + correction).roundToInt() + previewShift)
            }
            .then(if (dragging) Modifier.shadow(8.dp).background(CorusColors.SheetBackground) else Modifier)
            .semantics {
                if (canReorder) customActions = buildList {
                    if (index > 0) add(CustomAccessibilityAction(moveUp) { latestMove(index - 1); true })
                    if (index < count - 1) add(CustomAccessibilityAction(moveDown) { latestMove(index + 1); true })
                }
            },
    ) {
        content {
            Box(
                Modifier.size(40.dp, 48.dp).pointerInput(stride, canReorder, dragPreview, scrollState, pinnable) {
                    if (!canReorder) return@pointerInput
                    var settleJob: Job? = null
                    var scrollJob: Job? = null
                    var fingerY = 0f
                    var firstDragEvent = false
                    var travel = 0f
                    fun destination() = (currentIndex + (offset / stride).roundToInt()).coerceIn(0, currentCount - 1)
                    fun updatePreview() {
                        offset = (travel + scrollDistance).coerceIn(-currentIndex * stride, (currentCount - 1 - currentIndex) * stride)
                        dragPreview.value = LiveQueueDrag(currentIndex, destination())
                    }
                    fun finishDrag() {
                        scrollJob?.cancel()
                        scrollJob = null
                        if (dragging) dragPreview.value = null
                        dragging = false
                        offset = 0f
                    }
                    try {
                        detectVerticalDragGestures(
                            onDragStart = { start ->
                                if (dragPreview.value == null) {
                                    startTop = rowTop
                                    scrollDistance = 0f
                                    travel = 0f
                                    dragging = true
                                    dragPreview.value = LiveQueueDrag(currentIndex, currentIndex)
                                    if (scrollState != null) {
                                        val itemTop = scrollState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == currentIndex }?.offset
                                        if (itemTop != null) {
                                            fingerY = itemTop + (stride - 48.dp.toPx()) / 2 + start.y
                                            firstDragEvent = true
                                            scrollJob = scope.launch {
                                                var lastFrame = withFrameNanos { it }
                                                while (true) {
                                                    val frame = withFrameNanos { it }
                                                    val seconds = ((frame - lastFrame) / 1_000_000_000f).coerceAtMost(.05f)
                                                    lastFrame = frame
                                                    val layout = scrollState.layoutInfo
                                                    val top = layout.viewportStartOffset
                                                    val bottom = layout.viewportEndOffset
                                                    val edge = minOf(edgeSize, (bottom - top) / 2f)
                                                    if (edge <= 0f) continue
                                                    val towardTop = ((top + edge - fingerY) / edge).coerceIn(0f, 1f)
                                                    val towardBottom = ((fingerY - bottom + edge) / edge).coerceIn(0f, 1f)
                                                    val step = (towardBottom - towardTop) * maxScrollSpeed * seconds
                                                    if ((step < 0 && scrollState.canScrollBackward) ||
                                                        (step > 0 && scrollState.canScrollForward)
                                                    ) {
                                                        val consumed = scrollState.scrollBy(step)
                                                        if (consumed != 0f) {
                                                            scrollDistance += consumed
                                                            updatePreview()
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onDragCancel = {
                                if (settleJob?.isActive != true) finishDrag()
                            },
                            onDragEnd = {
                                if (!dragging || settleJob?.isActive == true) return@detectVerticalDragGestures
                                scrollJob?.cancel()
                                val slots = destination() - currentIndex
                                settleJob = scope.launch {
                                    animate(offset, slots * stride, animationSpec = tween(160)) { value, _ ->
                                        offset = value
                                    }
                                    // Switch from preview offsets to the new list order in one frame.
                                    Snapshot.withMutableSnapshot {
                                        val target = (currentIndex + slots).coerceIn(0, currentCount - 1)
                                        if (target != currentIndex) latestMove(target)
                                        finishDrag()
                                    }
                                }
                            },
                        ) { change, delta ->
                            if (!dragging || settleJob?.isActive == true) return@detectVerticalDragGestures
                            change.consume()
                            travel += delta
                            // The first delta is touch slop overflow; start.y already includes it.
                            if (!firstDragEvent) fingerY += delta
                            firstDragEvent = false
                            updatePreview()
                        }
                    } finally {
                        settleJob?.cancel()
                        finishDrag()
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Menu, if (canReorder) stringResource(R.string.live_reorder_song) else null,
                    tint = CorusColors.Tertiary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
internal fun LiveQueueActionsMenu(index: Int, enabled: Boolean = true, moveToTop: () -> Unit, remove: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        LiveIconButton(
            Icons.Default.MoreHoriz, stringResource(CorusStrings.live_queue_song_actions),
            { expanded = true }, enabled = enabled, touchSize = 44.dp, glyphSize = 18.dp,
        )
        DropdownMenu(expanded && enabled, { expanded = false }, containerColor = CorusColors.CardBackground) {
            if (index > 0) DropdownMenuItem(
                text = { Text(stringResource(CorusStrings.live_queue_move_to_top), color = CorusColors.Text) },
                leadingIcon = { Icon(Icons.Default.VerticalAlignTop, null, tint = CorusColors.Text) },
                onClick = { expanded = false; moveToTop() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(CorusStrings.live_queue_remove), color = CorusColors.Error) },
                leadingIcon = { Icon(Icons.Default.Close, null, tint = CorusColors.Error) },
                onClick = { expanded = false; remove() },
            )
        }
    }
}

// Only deletions animate placement; reordering keeps its existing behavior.
@Composable
internal fun rememberLiveQueueRemoval(queue: List<LiveTrack>): Boolean {
    val keys = liveQueueRowKeys(queue)
    val previous = remember { arrayOf(keys) }
    return remember(keys) {
        val old = previous[0]
        previous[0] = keys
        keys.size < old.size && old.filter { it in keys } == keys
    }
}


@Composable
internal fun rememberLiveQueueScroll(queueKeys: List<String>): LazyListState {
    val scroll = rememberLazyListState()
    val previousKeys = remember { arrayOf(queueKeys) }
    if (previousKeys[0] != queueKeys) {
        val wasAtTop = scroll.firstVisibleItemIndex == 0 && scroll.firstVisibleItemScrollOffset == 0
        SideEffect {
            // LazyColumn normally follows the old first song's key into slot 2.
            // When the viewport was at the top, retain slot 1 instead. Leave
            // ordinary key anchoring intact for someone scrolled farther down.
            if (wasAtTop) scroll.requestScrollToItem(0)
            previousKeys[0] = queueKeys
        }
    }
    return scroll
}
