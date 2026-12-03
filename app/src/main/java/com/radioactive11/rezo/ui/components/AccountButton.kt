package com.radioactive11.rezo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * Your photo (or your initial on orange) at the end of a tab's top bar. Tapping it shows who's
 * signed in and "Log out", like the iPhone app's AccountButton and rezo-web's AccountMenu.
 *
 * Plain values in, so it doesn't depend on the sign-in code: [name] is the person's full name if
 * they have one, [email] their email, [photoUrl] their profile photo.
 */
@Composable
fun AccountButton(
    name: String?,
    email: String?,
    photoUrl: String?,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = name?.takeIf { it.isNotBlank() } ?: email ?: stringResource(R.string.components_your_account)
    val initial = (name?.takeIf { it.isNotBlank() } ?: email ?: "?").take(1).uppercase()
    val accountLabel = stringResource(R.string.components_account)

    Box(modifier) {
        IconButton(onClick = { open = true }, modifier = Modifier.semantics { contentDescription = accountLabel }) {
            Box(
                Modifier.size(32.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = initial,
                    color = Palette.black,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (photoUrl != null) {
                    Artwork(
                        url = photoUrl,
                        contentDescription = null,
                        shape = ArtworkShape.Circle,
                        pixels = 96,
                        placeholderColor = Color.Transparent,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }

        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            // Who's signed in: the name, and the email under it when it's different.
            Column(Modifier.padding(horizontal = Spacing.s6, vertical = Spacing.s4)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (email != null && email != title) {
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.components_log_out)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_logout), contentDescription = null) },
                colors = MenuDefaults.itemColors(
                    textColor = MaterialTheme.colorScheme.error,
                    leadingIconColor = MaterialTheme.colorScheme.error,
                ),
                onClick = {
                    open = false
                    onLogOut()
                },
            )
        }
    }
}

@Preview
@Composable
private fun AccountButtonPreview() {
    PreviewSurface {
        Row(Modifier.padding(horizontal = Spacing.s4)) {
            AccountButton(name = "Sam Rivera", email = "sam@example.com", photoUrl = null, onLogOut = {})
            AccountButton(name = null, email = "nova@example.com", photoUrl = "https://example.com/me.jpg", onLogOut = {})
        }
    }
}
