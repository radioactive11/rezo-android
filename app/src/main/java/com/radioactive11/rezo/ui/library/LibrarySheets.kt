package com.radioactive11.rezo.ui.library

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.radioactive11.rezo.AppGraph
import com.radioactive11.rezo.R
import com.radioactive11.rezo.data.library.LibrarySort
import com.radioactive11.rezo.data.model.Playlist
import com.radioactive11.rezo.data.model.PlaylistPerson
import com.radioactive11.rezo.data.model.ShareLinks
import com.radioactive11.rezo.ui.components.LocalToaster
import com.radioactive11.rezo.ui.components.rememberHaptics
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Radius
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing
import kotlinx.coroutines.launch

// Library's sheets (handoff 38b): New playlist, Sort, and Invite people (also opened from a
// playlist's page), as Material bottom sheets. Plus the sheet parts the playlist page's own sheets
// share.

// MARK: - Sheet parts

/**
 * Every Rezo sheet: a Material bottom sheet a little lighter than the page, so it stands out from
 * the black behind. [content] gets `close`, which slides the sheet away and then calls [onDismiss]
 * (for a button in the sheet that's done with it: Cancel, a sort chosen).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RezoSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    // Short sheets fit their content; long ones open all the way rather than half-way.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { sheetState.hide() }.invokeOnCompletion { if (!sheetState.isVisible) onDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = Spacing.s6)) { content(close) }
    }
}

// A sheet's title, with an optional button on the right.
@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = Spacing.s8, end = Spacing.s4, bottom = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        trailing?.invoke()
    }
}

// "Who can see and edit" over a list in a sheet.
@Composable
fun SheetCaption(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = Spacing.s8, end = Spacing.s8, top = Spacing.s7, bottom = Spacing.s2)
            .semantics { heading() },
    )
}

// A line of small print under a list in a sheet.
@Composable
fun SheetFootnote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(horizontal = Spacing.s8, vertical = Spacing.s4),
    )
}

/**
 * A Material list row in a sheet (56dp, 72dp with a second line): [leading], the [label] over an
 * optional [detail], then [trailing]. Tappable when given a [interaction] modifier (clickable or
 * selectable).
 */
@Composable
fun SheetRow(
    label: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    labelColour: Color = MaterialTheme.colorScheme.onSurface,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (detail != null) 72.dp else 56.dp)
            .padding(start = Spacing.s8, end = Spacing.s8, top = Spacing.s4, bottom = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp), color = labelColour, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

// A tappable row in a sheet: icon, label, an optional line under it. Destructive rows are red.
@Composable
fun SheetAction(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val colour = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    SheetRow(
        label = label,
        detail = detail,
        labelColour = colour,
        leading = { Icon(painterResource(icon), contentDescription = null, tint = colour) },
        modifier = modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    )
}

// MARK: - New playlist

/**
 * A name and who can edit it: Private (just you) or Collaborative (then Invite people opens). The
 * server has no public playlists and no cover upload yet, so neither is offered. [onCreate] is
 * called with the trimmed name; [creating] shows a spinner in Create while it's on its way.
 */
@Composable
fun NewPlaylistSheet(
    onDismiss: () -> Unit,
    onCreate: (title: String, collaborative: Boolean) -> Unit,
    creating: Boolean,
    modifier: Modifier = Modifier,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var collaborative by rememberSaveable { mutableStateOf(false) }
    val title = name.trim().take(100)
    val canCreate = title.isNotEmpty() && !creating
    val focus = remember { FocusRequester() }
    val haptics = rememberHaptics()
    val inPreview = LocalInspectionMode.current

    RezoSheet(onDismiss = onDismiss, modifier = modifier) { close ->
        SheetTitle(stringResource(R.string.library_new_playlist))
        Row(
            modifier = Modifier.padding(horizontal = Spacing.s8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.s6),
        ) {
            Box(
                Modifier.size(64.dp).background(Palette.gray700, RoundedCornerShape(Radius.md)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_music_note), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(100) },
                label = { Text(stringResource(R.string.library_playlist_name)) },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canCreate) onCreate(title, collaborative) }),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }

        SheetCaption(stringResource(R.string.library_who_can_edit))
        Column(Modifier.selectableGroup()) {
            ChoiceRow(
                icon = R.drawable.ic_lock,
                label = stringResource(R.string.library_private),
                detail = stringResource(R.string.library_private_detail),
                chosen = !collaborative,
                onChoose = { haptics.select(); collaborative = false },
            )
            ChoiceRow(
                icon = R.drawable.ic_group,
                label = stringResource(R.string.library_collaborative),
                detail = stringResource(R.string.library_collaborative_detail),
                chosen = collaborative,
                onChoose = { haptics.select(); collaborative = true },
            )
        }
        SheetFootnote(stringResource(if (collaborative) R.string.library_invite_next else R.string.library_change_any_time))

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.s6, vertical = Spacing.s4),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s4, Alignment.End),
        ) {
            TextButton(onClick = close) { Text(stringResource(R.string.library_cancel)) }
            Button(onClick = { onCreate(title, collaborative) }, enabled = canCreate) {
                if (creating) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSurface)
                } else {
                    Text(stringResource(R.string.library_create))
                }
            }
        }
    }

    // The keyboard comes up for the name straight away (not in previews, which have no keyboard).
    LaunchedEffect(Unit) { if (!inPreview) focus.requestFocus() }
}

// A radio row: icon, label and a line under it, then the radio button.
@Composable
private fun ChoiceRow(@DrawableRes icon: Int, label: String, detail: String, chosen: Boolean, onChoose: () -> Unit) {
    SheetRow(
        label = label,
        detail = detail,
        leading = { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailing = { RadioButton(selected = chosen, onClick = null) },
        modifier = Modifier.selectable(selected = chosen, role = Role.RadioButton, onClick = onChoose),
    )
}

// MARK: - Sort

@Composable
fun SortSheet(sort: LibrarySort, onSort: (LibrarySort) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    RezoSheet(onDismiss = onDismiss, modifier = modifier) { close ->
        SheetTitle(stringResource(R.string.library_sort_title))
        Column(Modifier.selectableGroup()) {
            LibrarySort.entries.forEach { option ->
                SheetRow(
                    label = stringResource(option.label),
                    leading = { RadioButton(selected = option == sort, onClick = null) },
                    modifier = Modifier.selectable(selected = option == sort, role = Role.RadioButton) {
                        haptics.select()
                        onSort(option)
                        close()
                    },
                )
            }
        }
        SheetFootnote(stringResource(R.string.library_sort_footnote))
    }
}

// The sort's name, for the sort row and the sheet.
val LibrarySort.label: Int
    get() = when (this) {
        LibrarySort.RECENTS -> R.string.library_sort_recents
        LibrarySort.ADDED -> R.string.library_sort_added
        LibrarySort.ALPHABETICAL -> R.string.library_sort_alphabetical
        LibrarySort.CREATOR -> R.string.library_sort_creator
    }

// MARK: - Invite people

/**
 * Invite people for [playlistId], wired to the library: the link turns on only when it's copied
 * or shared (as on the iPhone app), and every change shows at once. Closes itself if the playlist
 * goes away.
 */
@Composable
fun InviteSheetHost(playlistId: String, onDismiss: () -> Unit) {
    val library = AppGraph.library
    val state by library.state.collectAsStateWithLifecycle()
    val playlist = state.playlist(playlistId)
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val toaster = LocalToaster.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val copied = stringResource(R.string.library_link_copied)
    val resources = LocalResources.current

    LaunchedEffect(playlistId) { library.loadMembers(playlistId) }
    if (playlist == null) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    // The invite link, turning it on first if it's off.
    fun withLink(use: suspend (String) -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            val code = try {
                library.turnOnInvite(playlist)
            } finally {
                busy = false
            }
            if (code != null) use(ShareLinks.invite(code))
        }
    }

    InviteSheet(
        playlist = playlist,
        people = state.members[playlistId]?.everyone ?: listOf(playlist.owner),
        busy = busy,
        onDismiss = onDismiss,
        onCopy = {
            withLink { link ->
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(playlist.title, link)))
                haptics.tap()
                // Android 13 and newer show their own "Copied" message.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) toaster.show(copied)
            }
        },
        onShare = { withLink { link -> context.shareText(link, resources.getString(R.string.library_share_subject, playlist.title)) } },
        onRemove = { person -> scope.launch { library.removeMember(person, playlist) } },
        onReset = { scope.launch { library.resetInvite(playlist) } },
        onTurnOff = { scope.launch { library.turnOffInvite(playlist) } },
    )
}

/**
 * Your playlist's invite link (copy it or share it; anyone who opens it can join and add, remove
 * and reorder songs), then everyone in it. The owner can take people out, make a new link (the old
 * one stops working) or turn the link off (nobody new can join; the people in it stay). Members
 * see who's in it.
 */
@Composable
fun InviteSheet(
    playlist: Playlist,
    people: List<PlaylistPerson>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRemove: (PlaylistPerson) -> Unit,
    onReset: () -> Unit,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    RezoSheet(onDismiss = onDismiss, modifier = modifier) { close ->
        SheetTitle(stringResource(R.string.library_invite_title)) {
            IconButton(onClick = close) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.library_close))
            }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            // The playlist, and what inviting means.
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.s8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlaylistMosaic(playlist.coverImages, Modifier.size(112.dp), radius = Radius.tile)
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.s6),
                )
                Text(
                    text = stringResource(if (playlist.isShared) R.string.library_invite_shared else R.string.library_invite_not_shared),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.s2),
                )
            }

            if (playlist.isMine) {
                SheetCaption(stringResource(R.string.library_invite_link))
                LinkCard(playlist, busy, onCopy, Modifier.padding(horizontal = Spacing.s6))
                Button(
                    onClick = onShare,
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Palette.black),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.s6, vertical = Spacing.s5)
                        .height(Sizes.actionButtonHeight),
                ) {
                    Icon(painterResource(R.drawable.ic_share), null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.library_share_link), style = MaterialTheme.typography.labelLarge)
                }
            }

            SheetCaption(stringResource(R.string.library_in_this_playlist, people.size))
            people.forEachIndexed { index, person ->
                PersonRow(
                    person = person,
                    name = resources.personName(person),
                    owner = index == 0,
                    canRemove = playlist.isMine,
                    onRemove = { onRemove(person) },
                )
            }

            if (playlist.isMine && playlist.inviteCode != null) {
                Spacer(Modifier.height(Spacing.s4))
                SheetAction(
                    icon = R.drawable.ic_restart_alt,
                    label = stringResource(R.string.library_reset_link),
                    detail = stringResource(R.string.library_reset_link_detail),
                    onClick = onReset,
                )
                SheetAction(
                    icon = R.drawable.ic_link_off,
                    label = stringResource(R.string.library_turn_off_link),
                    detail = stringResource(R.string.library_turn_off_link_detail),
                    onClick = onTurnOff,
                )
            }
        }
    }
}

// The link (or how to turn it on) with Copy.
@Composable
private fun LinkCard(playlist: Playlist, busy: Boolean, onCopy: () -> Unit, modifier: Modifier = Modifier) {
    val link = playlist.inviteUrl
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Palette.gray700, RoundedCornerShape(Radius.xl))
            .padding(start = Spacing.s5, end = Spacing.s4, top = Spacing.s4, bottom = Spacing.s4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s5),
    ) {
        Box(Modifier.size(36.dp).background(Palette.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_link), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Text(
            text = link?.removePrefix("https://") ?: stringResource(R.string.library_invite_link_off),
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = if (link != null) FontFamily.Monospace else null),
            color = if (link != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            onClick = onCopy,
            enabled = !busy,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = Palette.surfaceActive, contentColor = Color.White),
        ) {
            Text(stringResource(R.string.library_copy), style = MaterialTheme.typography.labelLarge)
        }
    }
}

// Someone in the playlist: their face and name, then "Owner", or "Can edit" (a menu with Remove,
// for the owner).
@Composable
private fun PersonRow(person: PlaylistPerson, name: String, owner: Boolean, canRemove: Boolean, onRemove: () -> Unit) {
    SheetRow(
        label = name,
        leading = { Face(person, size = 36.dp, ring = MaterialTheme.colorScheme.surfaceContainerHigh) },
        trailing = {
            when {
                owner -> RoleText(stringResource(R.string.library_role_owner))
                canRemove -> RoleMenu(name, onRemove)
                else -> RoleText(stringResource(R.string.library_role_editor))
            }
        },
    )
}

@Composable
private fun RoleText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// "Can edit ⇕": the owner's menu for someone in the playlist. The server has one role, so Remove is
// the only choice.
@Composable
private fun RoleMenu(name: String, onRemove: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val spoken = stringResource(R.string.library_role_editor_spoken, name)
    Box {
        TextButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = spoken }) {
            Text(stringResource(R.string.library_role_editor), color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(Spacing.s2))
            Icon(painterResource(R.drawable.ic_unfold_more), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.library_remove_person)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_person_remove), null) },
                colors = MenuDefaults.itemColors(
                    textColor = MaterialTheme.colorScheme.error,
                    leadingIconColor = MaterialTheme.colorScheme.error,
                ),
                onClick = {
                    open = false
                    onRemove()
                },
            )
        }
    }
}

// Android's share sheet for a link.
fun Context.shareText(text: String, subject: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TITLE, subject)
    }
    startActivity(Intent.createChooser(send, null))
}
