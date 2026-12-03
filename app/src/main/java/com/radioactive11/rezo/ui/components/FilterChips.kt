package com.radioactive11.rezo.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import com.radioactive11.rezo.R
import com.radioactive11.rezo.ui.theme.Palette
import com.radioactive11.rezo.ui.theme.Spacing

/**
 * A Material filter chip in Rezo's colours: a white pill with black text when on, a faint
 * see-through pill when off. Home's genres, Library's filters (Playlists · Albums · Artists…) and
 * an artist's discography (All · Albums · Singles & EPs) use it. Put several in a Row or LazyRow
 * with [Spacing.s4] between them.
 */
@Composable
fun RezoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        modifier = modifier,
        leadingIcon = leadingIcon?.let { icon ->
            { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Palette.surfaceHover,
            labelColor = Color.White,
            iconColor = Color.White,
            selectedContainerColor = Color.White,
            selectedLabelColor = Palette.black,
            selectedLeadingIconColor = Palette.black,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Palette.borderSubtle,
            selectedBorderColor = Color.Transparent,
        ),
    )
}

@Preview
@Composable
private fun FilterChipsPreview() {
    PreviewSurface {
        Row(Modifier.padding(horizontal = Spacing.screenEdge), horizontalArrangement = Arrangement.spacedBy(Spacing.s4)) {
            RezoFilterChip("All", selected = true, onClick = {})
            RezoFilterChip("Pop", selected = false, onClick = {})
            RezoFilterChip("Okomi", selected = false, onClick = {}, leadingIcon = R.drawable.ic_close)
        }
    }
}
