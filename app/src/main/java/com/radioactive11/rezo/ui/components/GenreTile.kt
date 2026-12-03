package com.radioactive11.rezo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.radioactive11.rezo.ui.theme.Spacing
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * A genre in its own colour, with its #1 album's cover tilted into the bottom-right corner
 * (rezo-web's GenreTile, the iPhone app's GenreTile): 150 × 110 in a [Shelf] (Explore), or as wide
 * as its column in a grid ([fillWidth], All genres).
 */
@Composable
fun GenreTile(
    name: String,
    genreId: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    val shape = RoundedCornerShape(18.dp)
    val brush = remember(genreId) { GenreColors.brush(genreId) }
    Box(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier.width(150.dp))
            .heightIn(min = 110.dp)
            .clip(shape)
            .background(brush)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Artwork(
            url = imageUrl,
            contentDescription = null,
            shape = RoundedCornerShape(10.dp),
            placeholderColor = Color.White.copy(alpha = 0.1f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 14.dp, y = 10.dp)
                .rotate(18f)
                .shadow(10.dp, RoundedCornerShape(10.dp))
                .size(81.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(Color.Black.copy(alpha = 0.3f), Offset(0f, 2f), 8f),
            ),
            color = Color.White,
            // Keeps the name clear of the tilted cover.
            modifier = Modifier
                .padding(14.dp)
                .then(if (fillWidth) Modifier.padding(end = 60.dp) else Modifier.widthIn(max = 117.dp)),
        )
    }
}

// Each genre's colour, from rezo-web (components/genres/genres.ts), the same as the iPhone app.
// The genre page's header uses the same colours.
object GenreColors {
    private val hues = mapOf(
        "20" to 165.0, "8" to 145.0, "5" to 225.0, "17" to 265.0, "7" to 245.0, "18" to 285.0,
        "11" to 205.0, "51" to 325.0, "14" to 345.0, "21" to 0.0, "1263" to 20.0, "1267" to 80.0,
        "1269" to 305.0, "1185" to 40.0, "1266" to 125.0, "punjabi" to 60.0, "1264" to 185.0, "1265" to 100.0,
    )

    // The genre's hue in degrees. A genre the server adds later still gets a steady colour of its own.
    fun hue(genreId: String): Double {
        hues[genreId]?.let { return it }
        var hash = 0
        for (unit in genreId) hash = (hash * 31 + unit.code) % 360
        return hash.toDouble()
    }

    // The tile's two colours: lighter at the top left, deeper at the bottom right.
    fun light(genreId: String): Color = oklch(0.58, 0.17, hue(genreId))
    fun deep(genreId: String): Color = oklch(0.36, 0.12, hue(genreId) + 20)

    // The gradient runs from near the top-left corner to near the bottom-right one of whatever it
    // fills, like the iPhone app's UnitPoint(0.18, 0.12) → UnitPoint(0.82, 0.88).
    fun brush(genreId: String): Brush {
        val colors = listOf(light(genreId), deep(genreId))
        return object : ShaderBrush() {
            override fun createShader(size: Size): Shader = LinearGradientShader(
                from = Offset(0.18f * size.width, 0.12f * size.height),
                to = Offset(0.82f * size.width, 0.88f * size.height),
                colors = colors,
            )
        }
    }
}

// A colour in OKLCH, the way rezo-web writes its genre colours: lightness 0–1, chroma (how vivid,
// about 0–0.4) and hue in degrees. Converted with Björn Ottosson's OKLab formulas, like the iPhone
// app's Color(oklch:).
fun oklch(lightness: Double, chroma: Double, hue: Double): Color {
    val radians = Math.toRadians(hue)
    val a = chroma * cos(radians)
    val b = chroma * sin(radians)

    val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
    val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
    val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)

    fun clamp(value: Double) = value.coerceIn(0.0, 1.0).toFloat()
    return Color(
        red = clamp(4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s),
        green = clamp(-1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s),
        blue = clamp(-0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s),
        colorSpace = ColorSpaces.LinearSrgb,
    ).convert(ColorSpaces.Srgb)
}

@Preview
@Composable
private fun GenreTilePreview() {
    PreviewSurface {
        Row(Modifier.padding(horizontal = Spacing.screenEdge)) {
            GenreTile("Hip-Hop/Rap", "18", "https://example.com/g1.jpg", {})
            Box(Modifier.width(Spacing.s5))
            GenreTile("Punjabi", "punjabi", "https://example.com/g2.jpg", {})
        }
        Box(Modifier.padding(horizontal = Spacing.screenEdge)) {
            GenreTile("Singer/Songwriter", "1267", "https://example.com/g3.jpg", {}, fillWidth = true)
        }
    }
}
