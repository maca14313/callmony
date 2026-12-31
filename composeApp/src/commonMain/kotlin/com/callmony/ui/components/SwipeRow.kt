package com.callmony.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.callmony.ui.kit.MdiIcon
import kotlinx.coroutines.launch

/* SwipeRow — port of src/components/SwipeRow.tsx.
   v1.6.14 FIX: the drag detector used to be detectDragGestures, which
   passes touch slop in ANY direction — the first onDrag callback then
   consumed every event (change.consume() ran unconditionally), so a
   VERTICAL swipe over a call card was eaten by the row and the Recents
   LazyColumn could never scroll. detectHorizontalDragGestures only
   claims horizontal motion: vertical drags fall through to the list,
   horizontal swipes still reveal the action buttons. */

data class SwipeAction(
    val label: String,
    val icon: String,
    val color: Color,
    val onPress: () -> Unit,
)

@Composable
fun SwipeRow(
    key: Any?,
    left: List<SwipeAction> = emptyList(),
    right: List<SwipeAction> = emptyList(),
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    row: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val x = remember(key) { Animatable(0f) }
    var openSide by remember(key) { mutableStateOf(0) } // -1 left-open, 1 right-open, 0 closed
    val actionW = 76f
    val density = androidx.compose.ui.platform.LocalDensity.current
    val maxLeft = if (left.isNotEmpty()) actionW * left.size * density.density else 0f
    val maxRight = if (right.isNotEmpty()) actionW * right.size * density.density else 0f

    // another row was swiped open: this one closes
    val openKey = SwipeBus.openKey
    LaunchedEffect(openKey) {
        if (openKey != key && openSide != 0) {
            openSide = 0
            x.animateTo(0f, tween(160))
        }
    }

    // which side is uncovered; derived, so a drag only recomposes on a change
    val shown by remember(key) { derivedStateOf { if (x.value > 0f) 1 else if (x.value < 0f) -1 else 0 } }

    fun close() {
        openSide = 0
        SwipeBus.openKey = null
        scope.launch { x.animateTo(0f, tween(160)) }
    }

    Box(modifier.fillMaxWidth()) {
        // the actions sit behind the row, each side pinned to its own edge and
        // composed only while that side is showing
        if (shown != 0) Box(Modifier.matchParentSize()) {
            val side = if (shown > 0) left else right
            Row(
                Modifier
                    .align(if (shown > 0) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                    .width((actionW * side.size).dp)
                    .fillMaxHeight(),
            ) {
                side.forEach { a ->
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 3.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(a.color)
                            .clickable { a.onPress(); close() }
                            .testTag("swipeAction:${a.icon}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        MdiIcon(a.icon, 20, Color.White)
                        Text(
                            a.label, fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
        Box(
            Modifier
                .graphicsLayer { translationX = x.value }
                .pointerInput(maxLeft, maxRight) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val v = x.value
                            val target = when {
                                v > 40 * density.density && maxLeft > 0 -> maxLeft
                                v < -40 * density.density && maxRight > 0 -> -maxRight
                                else -> 0f
                            }
                            openSide = if (target > 0) -1 else if (target < 0) 1 else 0
                            SwipeBus.openKey = if (openSide != 0) key else null
                            scope.launch { x.animateTo(target, tween(160)) }
                        },
                        onDragCancel = {
                            val back = when (openSide) {
                                -1 -> maxLeft
                                1 -> -maxRight
                                else -> 0f
                            }
                            scope.launch { x.animateTo(back, tween(160)) }
                        },
                    ) { _, dx ->
                        // only horizontal drags ever reach here — apply the
                        // swipe with the ±24 px overdrag clamp.
                        val over = 24f * density.density
                        val next = (x.value + dx).coerceIn(-maxRight - over, maxLeft + over)
                        scope.launch { x.snapTo(next) }
                    }
                },
        ) {
            PressableRow(
                onClick = {
                    if (openSide != 0) {
                        scope.launch { x.animateTo(0f, tween(160)) }
                        openSide = 0
                        SwipeBus.openKey = null
                    } else onTap()
                },
                onLongClick = { if (openSide == 0) onLongPress?.invoke() },
            ) { row() }
        }
    }
}

/** Only one swipe row open at a time. */
object SwipeBus {
    var openKey: Any? by mutableStateOf(null)
}
