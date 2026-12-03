package com.radioactive11.rezo.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing
import com.radioactive11.rezo.ui.theme.rememberReduceMotion

/**
 * A part of a page that loads on its own: still loading, there, or failed (the iPhone app's
 * Loadable). A ViewModel holds one per section, so the header can show while the songs still load.
 */
sealed interface Loadable<out T> {
    data object Loading : Loadable<Nothing>
    data class Loaded<out T>(val value: T) : Loadable<T>
    data object Failed : Loadable<Nothing>

    // The value once it's loaded, otherwise null.
    val valueOrNull: T?
        get() = (this as? Loaded)?.value
}

/**
 * Draws [content] once [state] has loaded, and Rezo's loading and error states before that.
 * [loading] defaults to a spinner; pass skeletons shaped like the content where the handoff has them.
 */
@Composable
fun <T> LoadableContent(
    state: Loadable<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    loading: @Composable () -> Unit = { LoadingState() },
    failed: @Composable () -> Unit = { ErrorState(onRetry = onRetry) },
    content: @Composable (T) -> Unit,
) {
    Box(modifier) {
        when (state) {
            Loadable.Loading -> loading()
            Loadable.Failed -> failed()
            is Loadable.Loaded -> content(state.value)
        }
    }
}

// A spinner in the middle of the space it's given.
@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    val label = stringResource(R.string.components_loading)
    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = Spacing.s10).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Nothing to show: an icon, a title, an optional line of explanation and an optional button
 * ("No albums in Jazz yet" … "Back to Explore").
 */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    @DrawableRes icon: Int? = R.drawable.ic_music_note,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    MessageState(
        title = title,
        message = message,
        icon = icon,
        modifier = modifier,
        action = if (actionLabel != null && onAction != null) {
            {
                FilledTonalButton(
                    onClick = onAction,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Palette.surfaceActive,
                        contentColor = Color.White,
                    ),
                ) { Text(actionLabel, style = MaterialTheme.typography.labelLarge) }
            }
        } else null,
    )
}

/**
 * Something didn't load: the no-connection icon, a title, a line of advice, and an orange
 * "Try again" button when [onRetry] is given.
 */
@Composable
fun ErrorState(
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.components_error_title),
    message: String? = stringResource(R.string.components_error_message),
    onRetry: (() -> Unit)? = null,
) {
    MessageState(
        title = title,
        message = message,
        icon = R.drawable.ic_wifi_off,
        modifier = modifier,
        action = onRetry?.let { retry ->
            {
                Button(onClick = retry, contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
                    Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.components_try_again), style = MaterialTheme.typography.labelLarge)
                }
            }
        },
    )
}

@Composable
private fun MessageState(
    title: String,
    message: String?,
    @DrawableRes icon: Int?,
    modifier: Modifier,
    action: (@Composable () -> Unit)?,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.s9, vertical = Spacing.s11),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.s4),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, tint = Palette.gray500, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(Spacing.s2))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(Spacing.s4))
            action()
        }
    }
}

/**
 * A grey shape in the place of something still loading, gently pulsing (white 7% → 13%, 1.4s).
 * Still, at 9%, when animations are turned off on the phone. Give it a size and a [shape].
 */
@Composable
fun Skeleton(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(50)) {
    val alpha = if (rememberReduceMotion()) {
        null
    } else {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 0.07f,
            targetValue = 0.13f,
            animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulse",
        )
    }
    // Drawn, not composed, on every frame of the pulse: only the drawing repeats.
    Box(modifier.clip(shape).drawBehind { drawRect(Color.White.copy(alpha = alpha?.value ?: 0.09f)) })
}

/**
 * A song row while it loads, the same size as [TrackRow]: an optional number, a cover and two bars.
 * [titleWidth] varies the first bar so a list of them doesn't look stamped out.
 */
@Composable
fun TrackRowSkeleton(
    modifier: Modifier = Modifier,
    showNumber: Boolean = false,
    showArtwork: Boolean = true,
    titleWidth: Dp = 150.dp,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(64.dp).padding(horizontal = Spacing.screenEdge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        // 24dp wide, like TrackRow's number column.
        if (showNumber) Skeleton(Modifier.padding(horizontal = 5.dp).size(14.dp), CircleShape)
        if (showArtwork) Skeleton(Modifier.size(Sizes.rowArtwork), ArtworkShape.Rounded)
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.s4)) {
            Skeleton(Modifier.width(titleWidth).height(13.dp))
            Skeleton(Modifier.width(90.dp).height(10.dp))
        }
    }
}

// Several song rows while a list loads.
@Composable
fun TrackListSkeleton(modifier: Modifier = Modifier, rows: Int = 6, showNumber: Boolean = false, showArtwork: Boolean = true) {
    val label = stringResource(R.string.components_loading)
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = label }) {
        repeat(rows) { i ->
            TrackRowSkeleton(showNumber = showNumber, showArtwork = showArtwork, titleWidth = (150 - (i % 3) * 24).dp)
        }
    }
}

@Preview
@Composable
private fun LoadStatesPreview() {
    PreviewSurface {
        TrackListSkeleton(rows = 3, showNumber = true)
        LoadingState()
        EmptyState(
            title = "No albums in Jazz yet",
            message = "This chart refreshes every 6 hours. Check back soon, or explore other genres.",
            icon = R.drawable.ic_album,
            actionLabel = "Back to Explore",
            onAction = {},
        )
        ErrorState(onRetry = {})
    }
}

@Preview
@Composable
private fun LoadableContentPreview() {
    PreviewSurface {
        LoadableContent(state = Loadable.Loaded("Loaded!"), onRetry = {}, modifier = Modifier.fillMaxSize()) {
            Text(it, Modifier.padding(horizontal = Spacing.screenEdge))
        }
    }
}
