package com.radioactive11.rezo.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Sizes
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * A section's title ("Trending", "Popular", "More by Okomi"), at the screen's text margin.
 *
 * Two ways to lead somewhere, as the handoff uses both:
 * - [actionLabel] and [onClick]: a text button on the right ("See all" on Home's "Your artists").
 * - [onClick] alone: the whole title is tappable, with a › after it (an artist page's sections).
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val tappableTitle = onClick != null && actionLabel == null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget)
            .then(if (tappableTitle) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(start = Spacing.screenEdge, end = if (actionLabel != null) Spacing.s4 else Spacing.screenEdge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s2),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = !tappableTitle).semantics { heading() },
        )
        if (tappableTitle) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        if (actionLabel != null && onClick != null) {
            TextButton(onClick = onClick) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Preview
@Composable
private fun SectionHeaderPreview() {
    PreviewSurface {
        SectionHeader("Trending")
        SectionHeader("Your artists", actionLabel = stringResource(R.string.components_see_all), onClick = {})
        SectionHeader("Discography", onClick = {})
    }
}
