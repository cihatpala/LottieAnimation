package com.cihat.egitim.lottieanimation.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ActionTone { PRIMARY, TERTIARY, ERROR }

data class SwipeAction(
    val icon: ImageVector,
    val label: String,
    val tone: ActionTone = ActionTone.PRIMARY,
    val onClick: () -> Unit
)

/** Remembers which row of a list is open, so opening one closes the other. */
@Stable
class SwipeGroup {
    var openKey by mutableStateOf<Any?>(null)
}

private val ButtonSize = 40.dp
private val Gap = 8.dp

/**
 * A row that slides sideways to show round buttons. [startActions] appear when it is pulled
 * to the right, [endActions] when it is pulled to the left. Screen readers get the same
 * actions without the gesture.
 */
@Composable
fun SwipeActions(
    key: Any,
    group: SwipeGroup,
    modifier: Modifier = Modifier,
    startActions: List<SwipeAction> = emptyList(),
    endActions: List<SwipeAction> = emptyList(),
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    fun widthOf(actions: List<SwipeAction>) =
        if (actions.isEmpty()) 0f else with(density) { ((ButtonSize + Gap) * actions.size + Gap).toPx() }

    val startWidth = widthOf(startActions)
    val endWidth = widthOf(endActions)
    val offset = remember(key) { Animatable(0f) }
    val side by remember(key) { derivedStateOf { offset.value.compareTo(0f) } }

    LaunchedEffect(group.openKey) {
        if (group.openKey != key && offset.value != 0f) offset.animateTo(0f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .semantics {
                customActions = (startActions + endActions).map { action ->
                    CustomAccessibilityAction(action.label) { action.onClick(); true }
                }
            }
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    scope.launch { offset.snapTo((offset.value + delta).coerceIn(-endWidth, startWidth)) }
                },
                onDragStarted = { group.openKey = key },
                onDragStopped = { velocity ->
                    val target = when {
                        velocity > FLING -> if (offset.value < 0f) 0f else startWidth
                        velocity < -FLING -> if (offset.value > 0f) 0f else -endWidth
                        offset.value > startWidth * 0.3f && startWidth > 0f -> startWidth
                        offset.value < -endWidth * 0.3f && endWidth > 0f -> -endWidth
                        else -> 0f
                    }
                    scope.launch {
                        offset.animateTo(target)
                        if (target == 0f && group.openKey == key) group.openKey = null
                    }
                }
            )
    ) {
        val close = { group.openKey = null }
        if (side > 0) {
            ActionRow(startActions, Modifier.align(Alignment.CenterStart).alpha(fraction(offset.value, startWidth)), close)
        }
        if (side < 0) {
            ActionRow(endActions, Modifier.align(Alignment.CenterEnd).alpha(fraction(offset.value, endWidth)), close)
        }
        Box(Modifier.fillMaxWidth().offset { IntOffset(offset.value.roundToInt(), 0) }) { content() }
    }
}

private const val FLING = 800f

private fun fraction(offset: Float, width: Float) = if (width == 0f) 0f else (abs(offset) / width).coerceIn(0f, 1f)

@Composable
private fun ActionRow(actions: List<SwipeAction>, modifier: Modifier, close: () -> Unit) {
    Row(
        modifier = modifier.padding(horizontal = Gap),
        horizontalArrangement = Arrangement.spacedBy(Gap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEach { action ->
            val (container, content) = action.tone.colors()
            FilledIconButton(
                onClick = { close(); action.onClick() },
                modifier = Modifier.size(ButtonSize),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = container, contentColor = content)
            ) { Icon(action.icon, contentDescription = action.label) }
        }
    }
}

@Composable
private fun ActionTone.colors(): Pair<Color, Color> = with(MaterialTheme.colorScheme) {
    when (this@colors) {
        ActionTone.PRIMARY -> primary to onPrimary
        ActionTone.TERTIARY -> tertiary to onTertiary
        ActionTone.ERROR -> error to onError
    }
}
