package com.radioactive11.rezo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Short messages over the bottom of the screen for a moment ("Added to Liked songs", "Playing
 * next"), with an optional Undo, like the iPhone app's Toaster. A new message replaces the one
 * showing.
 *
 * Any screen reaches it with `LocalToaster.current.show("…")`. It's safe to call from anywhere,
 * including a ViewModel or a background thread, so it can also be handed to the music engine or the
 * library for their notices. The app shell draws the messages (see [ToastHost]).
 */
@Stable
class Toaster {
    // One message waiting at most: a newer one replaces it. It waits for the host, so a message sent
    // before the shell has drawn (a page showing one as it opens) still shows.
    internal val requests = Channel<Toast>(Channel.CONFLATED)

    /**
     * Shows [text] for [durationMillis] (longer for people using TalkBack). [undo] adds an Undo
     * button that runs it ("Removed from playlist" → put it back).
     */
    fun show(text: String, durationMillis: Long = DEFAULT_DURATION_MILLIS, undo: (() -> Unit)? = null, busy: Boolean = false) {
        requests.trySend(Toast(text, durationMillis, undo, busy))
    }

    // [busy]: a spinner shows before the text, while something slow happens ("Starting song radio…").
    internal class Toast(val text: String, val durationMillis: Long, val undo: (() -> Unit)?, val busy: Boolean = false)

    companion object {
        // The handoff shows notices for 2.2–3.2s; 2.8s sits in the middle.
        const val DEFAULT_DURATION_MILLIS = 2_800L
    }
}

// The app's Toaster. The app shell provides it; previews and tests can provide their own.
val LocalToaster = staticCompositionLocalOf<Toaster> {
    error("No Toaster here. Screens get one from AppShell; previews and tests can provide Toaster().")
}

/**
 * Draws [toaster]'s messages as Material snackbars in Rezo's colours: a dark pill with white text
 * and an orange Undo. Put it where the messages should appear (the shell puts it just above the
 * mini player and navigation bar, or near the top while Now Playing is open).
 */
@Composable
fun ToastHost(toaster: Toaster, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    val accessibility = LocalAccessibilityManager.current
    val undoLabel = stringResource(R.string.components_undo)

    LaunchedEffect(toaster, hostState) {
        // A new message cancels the one showing, which puts it away.
        toaster.requests.receiveAsFlow().collectLatest { toast ->
            // TalkBack users get more time, as Material's own snackbars do.
            val millis = accessibility?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = toast.durationMillis,
                containsIcons = false,
                containsText = true,
                containsControls = toast.undo != null,
            ) ?: toast.durationMillis
            val result = withTimeoutOrNull(millis) {
                hostState.showSnackbar(
                    ToastVisuals(
                        message = toast.text,
                        actionLabel = if (toast.undo != null) undoLabel else null,
                        busy = toast.busy,
                    ),
                )
            }
            if (result == SnackbarResult.ActionPerformed) toast.undo?.invoke()
        }
    }

    SnackbarHost(hostState, modifier.padding(horizontal = Spacing.s6)) { data -> ToastPill(data) }
}

// One toast as drawn: a dark pill with white text and an orange Undo, or a spinner for a busy one.
// The queue sheet draws its own toasts with it too.
@Composable
internal fun ToastPill(data: SnackbarData) {
    if ((data.visuals as? ToastVisuals)?.busy == true) {
        BusyToast(data.visuals.message)
    } else {
        Snackbar(
            snackbarData = data,
            shape = RoundedCornerShape(Radius.xl),
            containerColor = Palette.gray700,
            contentColor = Palette.white,
            actionColor = MaterialTheme.colorScheme.primary,
        )
    }
}

// What a toast shows: its text, Undo or not, and whether it has a spinner. It stays up until the
// host's timer (or the next toast) puts it away.
internal class ToastVisuals(
    override val message: String,
    override val actionLabel: String?,
    val busy: Boolean,
) : SnackbarVisuals {
    override val withDismissAction: Boolean get() = false
    override val duration: SnackbarDuration get() = SnackbarDuration.Indefinite
}

// The same dark pill, with a small spinner before the text.
@Composable
private fun BusyToast(text: String) {
    Snackbar(
        shape = RoundedCornerShape(Radius.xl),
        containerColor = Palette.gray700,
        contentColor = Palette.white,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s5)) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Palette.white, strokeWidth = 2.dp)
            Text(text)
        }
    }
}

@Preview
@Composable
private fun ToastPreview() {
    PreviewSurface {
        Snackbar(
            modifier = Modifier.padding(horizontal = Spacing.s6),
            shape = RoundedCornerShape(Radius.xl),
            containerColor = Palette.gray700,
            contentColor = Palette.white,
            action = { TextButton(onClick = {}) { Text(stringResource(R.string.components_undo)) } },
        ) { Text("Removed “Low Tide”") }
    }
}
