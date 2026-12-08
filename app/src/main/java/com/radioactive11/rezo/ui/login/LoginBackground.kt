package com.radioactive11.rezo.ui.login

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import com.radioactive11.rezo.ui.theme.Motion
import com.radioactive11.rezo.ui.theme.Palette
import kotlin.random.Random

// The login screen's backdrop, bottom to top: the middle album's colour washing down from the top
// and fading to black behind the headline and buttons, a soft spotlight from the top edge, and a
// little film grain. Like the iPhone app's LoginBackground (which uses the colour instead of the
// design's blurred cover, so it costs nothing to draw and works on every Android version).
@Composable
fun LoginBackground(color: Color, modifier: Modifier = Modifier) {
    // Crossfades over 1.2s when the cover changes, as designed.
    val wash by animateColorAsState(color, Motion.rezo(1_200), label = "backdrop")
    val grain = remember { ShaderBrush(ImageShader(grainTile(), TileMode.Repeated, TileMode.Repeated)) }

    Box(
        modifier.drawBehind {
            drawRect(Palette.black)
            drawRect(
                Brush.verticalGradient(
                    0f to wash,
                    0.3f to wash,
                    0.5f to wash.copy(alpha = wash.alpha * 0.45f),
                    0.72f to Color.Transparent,
                ),
            )

            // The spotlight: an ellipse 60% of the screen wide and 55% tall, centred just above the
            // top edge, fading from 14% white to clear. A circle, squashed into that ellipse.
            val centre = Offset(size.width / 2, size.height * -0.06f)
            val radius = size.width * 0.6f
            scale(scaleX = 1f, scaleY = size.height * 0.55f / radius, pivot = centre) {
                drawRect(
                    Brush.radialGradient(
                        0f to Color.White.copy(alpha = 0.14f),
                        0.72f to Color.Transparent,
                        center = centre,
                        radius = radius,
                    ),
                    topLeft = Offset(0f, centre.y - radius),
                    size = Size(size.width, radius * 2),
                )
            }

            drawRect(grain, alpha = 0.07f, blendMode = BlendMode.Overlay)
        },
    )
}

// A tile of grey noise, made once. Always the same noise, so screenshots don't change.
private fun grainTile(): ImageBitmap {
    val side = 128
    val random = Random(7)
    val pixels = IntArray(side * side) {
        val grey = random.nextInt(256)
        (0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey
    }
    return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
}
