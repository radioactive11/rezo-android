package com.radioactive11.rezo.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * An icon button for a top bar. [onImage] puts a dark see-through circle behind the icon, so it
 * stays readable over a bright cover or photo (album, artist, playlist and genre pages start with
 * their art under the top bar).
 */
@Composable
fun BarIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onImage: Boolean = false,
    tint: Color = Color.Unspecified,
) {
    if (onImage) {
        FilledIconButton(
            onClick = onClick,
            modifier = modifier,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = Palette.black.copy(alpha = 0.4f),
                contentColor = if (tint.isSpecified) tint else Color.White,
            ),
        ) {
            Icon(painterResource(icon), contentDescription)
        }
    } else {
        IconButton(onClick = onClick, modifier = modifier) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                tint = if (tint.isSpecified) tint else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

// The top bar's back arrow. Usually `BackButton(onClick = LocalNavigator.current::back)`.
@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier, onImage: Boolean = false) {
    BarIconButton(
        icon = R.drawable.ic_arrow_back,
        contentDescription = stringResource(R.string.components_back),
        onClick = onClick,
        modifier = modifier,
        onImage = onImage,
    )
}

// The ⋮ button at the end of a row or in a top bar, which opens the item's menu.
@Composable
fun MoreButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.components_more_options),
    onImage: Boolean = false,
) {
    BarIconButton(
        icon = R.drawable.ic_more_vert,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        onImage = onImage,
        tint = if (onImage) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Play and Shuffle, side by side, under an album's, playlist's or genre's header. Play is the
 * orange one; it turns into Pause while something from this page is playing ([isPlaying]).
 * [enabled] is false while the page loads or when it has no songs.
 */
@Composable
fun PlayShuffleButtons(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.screenEdge),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Button(
            onClick = onPlay,
            enabled = enabled,
            modifier = Modifier.weight(1f).height(Sizes.actionButtonHeight),
        ) {
            ButtonLabel(
                icon = if (isPlaying) R.drawable.ic_pause_filled else R.drawable.ic_play_arrow_filled,
                text = stringResource(if (isPlaying) R.string.components_pause else R.string.components_play),
            )
        }
        FilledTonalButton(
            onClick = onShuffle,
            enabled = enabled,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = Palette.surfaceActive,
                contentColor = Color.White,
            ),
            modifier = Modifier.weight(1f).height(Sizes.actionButtonHeight),
        ) {
            ButtonLabel(R.drawable.ic_shuffle, stringResource(R.string.components_shuffle))
        }
    }
}

// An icon and a word, the way Material lays out a button with an icon.
@Composable
private fun ButtonLabel(@DrawableRes icon: Int, text: String) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
    Text(text, style = MaterialTheme.typography.labelLarge)
}

@Preview
@Composable
private fun ButtonsPreview() {
    PreviewSurface {
        PlayShuffleButtons(onPlay = {}, onShuffle = {})
        PlayShuffleButtons(onPlay = {}, onShuffle = {}, isPlaying = true)
        PlayShuffleButtons(onPlay = {}, onShuffle = {}, enabled = false)
        Row(Modifier.padding(horizontal = Spacing.s4)) {
            BackButton({})
            BackButton({}, onImage = true)
            MoreButton({})
            MoreButton({}, onImage = true)
        }
    }
}
