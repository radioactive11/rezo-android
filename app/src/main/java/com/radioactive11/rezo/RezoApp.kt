package com.radioactive11.rezo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.theme.Palette
import com.radioactive11.rezo.theme.RezoTheme

// The app's first screen. For now it's a placeholder. Later it shows the login screen to someone
// signed out and the app to someone signed in, like the iPhone app's RootView.swift.
@Composable
fun RezoApp() {
    RezoTheme {
        // Surface paints the background and makes text white by default (the theme's onBackground).
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Rezo", fontSize = 40.sp, fontWeight = FontWeight.SemiBold)
                Text("Coming soon to Android", color = Palette.gray400)
            }
        }
    }
}

@Preview
@Composable
private fun RezoAppPreview() {
    RezoApp()
}
