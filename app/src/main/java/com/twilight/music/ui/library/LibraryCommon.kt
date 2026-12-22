package com.twilight.music.ui.library

import androidx.compose.foundation.background
import com.twilight.music.ui.components.popIn
import com.twilight.music.ui.components.PageEntranceHost
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.twilight.music.R
import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How much room the mini player and tab bar take at the bottom. Pages draw behind them
 * (so the frosted mini player has something to blur) and add this much padding at the end of
 * their lists so the last item can still scroll into view.
 */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

/** Bottom padding for a list: the usual gap plus room for the mini player and tab bar. */
@Composable
fun listBottomPadding(extra: Dp = 16.dp): Dp = LocalBottomBarPadding.current + extra

/**
 * The soft gradient behind the main tabs: the theme's primary color washes down from the top,
 * fades into the plain background, and a hint of the tertiary color rises from the bottom.
 * A gentle glow of the secondary color sits behind the title. Follows the palette and light/dark.
 *
 * Drawn once behind all pages rather than by each tab, so it stays perfectly still while tabs switch.
 * @param strength 0..1, read while drawing: it fades away on pages that aren't tabs.
 */
@Composable
fun Modifier.tabBackground(strength: () -> Float): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val top = colors.primaryContainer.copy(alpha = if (dark) 0.42f else 0.65f)
    val glow = colors.secondaryContainer.copy(alpha = if (dark) 0.35f else 0.55f)
    val bottom = colors.tertiaryContainer.copy(alpha = if (dark) 0.28f else 0.45f)
    return drawWithCache {
        val wash = Brush.verticalGradient(0f to top, 0.45f to Color.Transparent, 0.7f to Color.Transparent, 1f to bottom)
        val light = Brush.radialGradient(
            listOf(glow, Color.Transparent),
            center = Offset(size.width * 0.15f, size.height * 0.05f),
            radius = size.width * 0.9f,
        )
        onDrawBehind {
            val alpha = strength()
            if (alpha > 0f) {
                drawRect(wash, alpha = alpha)
                drawRect(light, alpha = alpha)
            }
        }
    }
}

/** One of the main tabs. With [popIn], its pieces pop in one after another as it appears (used when switching tabs). */
@Composable
fun TabPage(popIn: Boolean = false, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) { PageEntranceHost(animate = popIn, content = content) }
}

/** Big bold page title used at the top of each tab. */
@Composable
fun LibraryHeader(title: String, subtitle: String?, onSearch: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(
        modifier
            .popIn()
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (onSearch != null) {
            FilledTonalIconButton(onClick = onSearch, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.search))
            }
        }
    }
}

/**
 * Lets a header inside a padded grid stretch out to the screen edges, so it lines up exactly
 * with the headers on list pages (Songs, Artists).
 */
fun Modifier.ignoreHorizontalPadding(padding: Dp): Modifier = layout { measurable, constraints ->
    val extra = (padding * 2).roundToPx()
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

@Composable
fun LoadingOrEmpty(loaded: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        if (!loaded) {
            LoadingIndicator(Modifier.size(72.dp))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Box(
                    Modifier
                        .size(120.dp)
                        .clip(MaterialShapes.SoftBurst.toShape())
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.MusicOff, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(48.dp))
                }
                Spacer(Modifier.height(20.dp))
                Text(stringResource(R.string.no_music_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.no_music_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun plural(count: Int, @PluralsRes id: Int): String = pluralStringResource(id, count, count)
