package com.twilight.music.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Twilight's bottom panels (queue, sleep timer, song actions, add to playlist, folders) are frosted glass.
 *
 * A bottom sheet opens in its own window and can't blur the app behind it. So the app blurs itself
 * ([backdropBlur] on the root) while a panel is open, and the panel is see-through: together they look
 * like one sheet of frosted glass.
 */
@Stable
class BackdropBlurState {
    private val wanting = mutableStateMapOf<Any, Boolean>()

    /** True while any panel is open (or opening). */
    val active: Boolean get() = wanting.values.any { it }

    internal fun set(key: Any, want: Boolean) {
        wanting[key] = want
    }

    internal fun remove(key: Any) {
        wanting.remove(key)
    }
}

val LocalBackdropBlur = staticCompositionLocalOf<BackdropBlurState?> { null }

/** Blurs this content while a [GlassBottomSheet] is open. Put it on the app's root. */
@Composable
fun Modifier.backdropBlur(state: BackdropBlurState): Modifier {
    val radius by animateDpAsState(if (state.active && supportsBlur) 24.dp else 0.dp, tween(320), label = "backdropBlur")
    return if (radius > 0.dp) this.blur(radius, BlurredEdgeTreatment.Rectangle) else this
}

/** A bottom sheet with Twilight's frosted-glass look. Use it like ModalBottomSheet. */
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    /** False while something inside handles its own drags (e.g. reordering), so the sheet doesn't move. */
    gesturesEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val blur = LocalBackdropBlur.current
    val key = remember { Any() }
    // Blur while the sheet is on its way up or open; un-blur as soon as it starts going down.
    LaunchedEffect(blur, sheetState.targetValue) {
        blur?.set(key, sheetState.targetValue != SheetValue.Hidden)
    }
    DisposableEffect(blur) { onDispose { blur?.remove(key) } }

    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        sheetGesturesEnabled = gesturesEnabled,
        // See-through over the blurred app; solid on phones without blur.
        containerColor = if (supportsBlur) colors.surfaceContainerLow.copy(alpha = 0.72f) else colors.surfaceContainerLow,
        // Must be explicit: a see-through container doesn't match any theme color, so the automatic
        // text color would fall back to black.
        contentColor = colors.onSurface,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = if (supportsBlur) 0.18f else 0.32f),
        content = content,
    )
}
