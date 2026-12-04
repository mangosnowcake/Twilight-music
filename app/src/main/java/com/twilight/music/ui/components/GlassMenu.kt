package com.twilight.music.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * Twilight's pop-up menus (the ⋮ buttons, the sort button).
 *
 * Material's DropdownMenu opens in a separate window, which can't blur the app behind it. These menus
 * are drawn inside the app instead, by [GlassMenuLayer], so they get the same frosted glass as the
 * mini player and pop in with the same springy rise.
 */
class GlassMenuItem(
    val label: String,
    val icon: ImageVector? = null,
    /** Shows a check and a highlighted background (e.g. the current sort order). */
    val selected: Boolean = false,
    /** Colors the item as a "remove" kind of action. */
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

internal class MenuRequest(val anchor: Rect, val items: List<GlassMenuItem>, val blur: Boolean)

/** Shows one menu at a time; provided once at the top of the UI. */
@Stable
class GlassMenuHost {
    internal var request by mutableStateOf<MenuRequest?>(null)
        private set
    internal var visible by mutableStateOf(false)
        private set

    internal fun show(r: MenuRequest) {
        request = r
        visible = true
    }

    fun dismiss() {
        visible = false
    }
}

val LocalGlassMenuHost = staticCompositionLocalOf<GlassMenuHost?> { null }

/** Remembers where a menu button is, so the menu can open next to it. */
@Stable
class GlassMenuAnchor internal constructor(private val host: GlassMenuHost?, private val blur: Boolean) {
    internal var bounds: Rect = Rect.Zero

    fun open(items: List<GlassMenuItem>) {
        if (items.isEmpty()) return
        host?.show(MenuRequest(bounds, items, blur))
    }
}

/**
 * @param blur false where the pages behind aren't what's on screen (Now Playing): the menu then
 *   uses a nearly solid tint instead of blurring the hidden library.
 */
@Composable
fun rememberGlassMenu(blur: Boolean = true): GlassMenuAnchor {
    val host = LocalGlassMenuHost.current
    return remember(host, blur) { GlassMenuAnchor(host, blur) }
}

/** Put this on the button that opens the menu. */
fun Modifier.glassMenuAnchor(anchor: GlassMenuAnchor): Modifier =
    onGloballyPositioned { anchor.bounds = it.boundsInRoot() }

/** Draws the open menu above everything. Place it last in the root Box, filling the screen. */
@Composable
fun GlassMenuLayer(host: GlassMenuHost, hazeState: HazeState) {
    val request = host.request ?: return
    // 0 = hidden, 1 = open. Opening springs with a little bounce, like the mini player's pop-up.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(request, host.visible) {
        if (host.visible) {
            progress.snapTo(0f)
            progress.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow))
        } else {
            progress.animateTo(0f, tween(140))
        }
    }
    if (!host.visible && progress.value == 0f) return

    BackHandler(enabled = host.visible) { host.dismiss() }

    val density = LocalDensity.current
    val topLimit = WindowInsets.statusBars.getTop(density) + with(density) { 8.dp.roundToPx() }
    val bottomInset = WindowInsets.navigationBars.getBottom(density) + with(density) { 12.dp.roundToPx() }
    val edge = with(density) { 12.dp.roundToPx() }
    var opensUp by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            // Any touch outside the menu closes it, and doesn't reach the page underneath.
            .pointerInput(host) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    host.dismiss()
                }
            },
    ) {
        Layout(
            content = {
                MenuCard(request, hazeState, progress.value, opensUp) { host.dismiss() }
            },
        ) { measurables, constraints ->
            val card = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth - edge * 2, maxHeight = constraints.maxHeight - topLimit - bottomInset))
            val a = request.anchor
            // Line the menu's right edge up with the button's, kept on screen.
            val x = (a.right.toInt() - card.width).coerceIn(edge, constraints.maxWidth - card.width - edge)
            // Below the button if it fits, otherwise above it.
            val below = a.bottom.toInt() - with(density) { 4.dp.roundToPx() }
            val fitsBelow = below + card.height <= constraints.maxHeight - bottomInset
            opensUp = !fitsBelow
            val y = if (fitsBelow) below else (a.top.toInt() - card.height + with(density) { 4.dp.roundToPx() }).coerceAtLeast(topLimit)
            layout(constraints.maxWidth, constraints.maxHeight) { card.place(x, y) }
        }
    }
}

@Composable
private fun MenuCard(request: MenuRequest, hazeState: HazeState, p: Float, opensUp: Boolean, close: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val glassModifier = if (request.blur && supportsBlur) {
        Modifier.glass(hazeState, tint = colors.surfaceContainerHigh.copy(alpha = 0.62f))
    } else {
        Modifier.background(colors.surfaceContainerHigh.copy(alpha = 0.96f))
    }
    Column(
        Modifier
            // As wide as the longest label needs, within limits.
            .width(IntrinsicSize.Max)
            .widthIn(min = 200.dp, max = 280.dp)
            // Grows out of the button's corner: fades in, rises (or drops) into place and overshoots a touch.
            .graphicsLayer {
                alpha = p.coerceIn(0f, 1f)
                val scale = 0.82f + 0.18f * p
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(1f, if (opensUp) 1f else 0f)
                translationY = (1f - p) * (if (opensUp) 16.dp else (-16).dp).toPx()
            }
            .shadow(16.dp, shape, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.22f))
            .clip(shape)
            .then(glassModifier)
            .border(1.dp, colors.onSurface.copy(alpha = 0.08f), shape)
            // Taps on the card itself must not fall through to the "close" layer.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
            .padding(6.dp),
    ) {
        val count = request.items.size
        request.items.forEachIndexed { i, item ->
            // Items follow the card in a quick cascade, starting nearest the button.
            val order = if (opensUp) count - 1 - i else i
            val stagger = 0.06f
            val itemP = (p * (1f + stagger * (count - 1)) - order * stagger).coerceIn(0f, 1.2f)
            MenuRow(item, itemP, opensUp) { close(); item.onClick() }
        }
    }
}

@Composable
private fun MenuRow(item: GlassMenuItem, p: Float, opensUp: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = when {
        item.destructive -> colors.error
        item.selected -> colors.onSecondaryContainer
        else -> colors.onSurface
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .graphicsLayer {
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p.coerceAtMost(1f)) * (if (opensUp) 8.dp else (-8).dp).toPx()
            }
            .clip(RoundedCornerShape(20.dp))
            .background(if (item.selected) colors.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.icon != null) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (item.destructive) colors.errorContainer.copy(alpha = 0.7f) else colors.primaryContainer.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    item.icon, null,
                    tint = if (item.destructive) colors.onErrorContainer else colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
        }
        Text(
            item.label,
            style = MaterialTheme.typography.titleSmall,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (item.selected) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Rounded.Check, null, tint = colors.onSecondaryContainer, modifier = Modifier.size(20.dp))
        }
    }
}
