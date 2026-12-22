package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Rich royal burgundy / dark maroon velvet background with clearly visible ornate gold
 * floral damask motifs softly faded across the top and bottom areas, a warm center glow,
 * softly drifting golden bokeh accents, and an understated velvet perimeter vignette.
 */
@Composable
fun RoyalVelvetBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "royal_velvet_anim")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "drift",
    )
    val shimmer by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shimmer",
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.49f)
            val maxDim = maxOf(w, h)

            // 1. Rich royal burgundy / dark maroon velvet gradient (clearly burgundy, never pure black!)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF3A0C1B), // Deep royal wine at top edge
                        Color(0xFF561529), // Sumptuous burgundy velvet upper band
                        Color(0xFF3E101E), // Velvet maroon mid-field behind board
                        Color(0xFF4F1326), // Warm burgundy lower band
                        Color(0xFF280812), // Deep velvet maroon base
                    ),
                ),
            )

            // 2. Warm royal crimson-gold radial velvet spotlight directly behind the elevated board
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF8C3629).copy(alpha = 0.44f + 0.08f * shimmer),
                        Color(0xFF6B1E2E).copy(alpha = 0.28f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxDim * 0.58f,
                ),
                center = center,
                radius = maxDim * 0.58f,
            )

            // 3. Softly faded ornate gold floral damask medallions across the top and bottom areas
            val tile = (w / 3.4f).coerceIn(92f, 155f)
            val cols = (w / tile).toInt() + 2
            val rows = (h / (tile * 0.85f)).toInt() + 2

            for (r in -1..rows) {
                val cy = r * (tile * 0.85f)
                // Strongly visible across top & bottom velvet bands, gently softened near screen center
                val ny = (cy / h).coerceIn(0f, 1f)
                val edgeWeight = (abs(ny - 0.49f) * 2.2f).coerceIn(0.22f, 1.0f)
                val damaskAlpha = 0.075f + 0.145f * edgeWeight

                for (c in -1..cols) {
                    val cx = c * tile + (if (r % 2 == 0) 0f else tile * 0.5f)
                    drawDamaskMedallion(
                        center = Offset(cx, cy),
                        radius = tile * 0.44f,
                        alpha = damaskAlpha,
                    )
                }
            }

            // 4. Delicate glowing golden bokeh sparks near upper & lower edges
            val bokehSpecs = listOf(
                Triple(0.10f, 0.12f, 0.10f),
                Triple(0.86f, 0.10f, 0.12f),
                Triple(0.24f, 0.24f, 0.07f),
                Triple(0.78f, 0.28f, 0.08f),
                Triple(0.16f, 0.84f, 0.12f),
                Triple(0.84f, 0.86f, 0.13f),
                Triple(0.48f, 0.06f, 0.08f),
                Triple(0.52f, 0.93f, 0.09f),
            )
            bokehSpecs.forEachIndexed { i, (nx, ny, nr) ->
                val phase = drift * PI * 2.0 + i * 1.15
                val ox = (sin(phase) * w * 0.015f).toFloat()
                val oy = (cos(phase * 0.85) * h * 0.012f).toFloat()
                val rad = maxDim * nr
                val orbCenter = Offset(w * nx + ox, h * ny + oy)
                val pulse = if (i % 2 == 0) shimmer else (1.58f - shimmer)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BrassGoldBright.copy(alpha = 0.14f * pulse),
                            BrassGold.copy(alpha = 0.045f * pulse),
                            Color.Transparent,
                        ),
                        center = orbCenter,
                        radius = rad,
                    ),
                    center = orbCenter,
                    radius = rad,
                )
            }

            // 5. Soft velvet corner vignette keeping burgundy unmistakably lush
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFF1A040B).copy(alpha = 0.42f),
                    ),
                    center = center,
                    radius = maxDim * 0.78f,
                ),
            )
        }

        content()
    }
}

/**
 * Ornate symmetrical royal damask / floral filigree medallion drawn with curved petals,
 * acanthus side scrolls, and a delicate gold center crest.
 */
private fun DrawScope.drawDamaskMedallion(
    center: Offset,
    radius: Float,
    alpha: Float,
) {
    val lineCol = BrassGoldBright.copy(alpha = alpha)
    val fillCol = BrassGold.copy(alpha = alpha * 0.28f)
    val strokeW = (radius * 0.026f).coerceAtLeast(1.1f)

    // Outer scalloped ogee frame enclosing the floral crest
    val frame = Path().apply {
        moveTo(center.x, center.y - radius)
        cubicTo(
            center.x + radius * 0.34f, center.y - radius * 0.62f,
            center.x + radius * 0.82f, center.y - radius * 0.38f,
            center.x + radius * 0.88f, center.y,
        )
        cubicTo(
            center.x + radius * 0.82f, center.y + radius * 0.38f,
            center.x + radius * 0.34f, center.y + radius * 0.62f,
            center.x, center.y + radius,
        )
        cubicTo(
            center.x - radius * 0.34f, center.y + radius * 0.62f,
            center.x - radius * 0.82f, center.y + radius * 0.38f,
            center.x - radius * 0.88f, center.y,
        )
        cubicTo(
            center.x - radius * 0.82f, center.y - radius * 0.38f,
            center.x - radius * 0.34f, center.y - radius * 0.62f,
            center.x, center.y - radius,
        )
        close()
    }
    drawPath(frame, color = lineCol, style = Stroke(width = strokeW))

    // 4-petal royal lotus / fleur-de-lis blossom inside medallion
    for (i in 0 until 4) {
        withTransform({
            rotate(degrees = i * 90f, pivot = center)
        }) {
            val petal = Path().apply {
                moveTo(center.x, center.y - radius * 0.14f)
                cubicTo(
                    center.x + radius * 0.24f, center.y - radius * 0.30f,
                    center.x + radius * 0.22f, center.y - radius * 0.60f,
                    center.x, center.y - radius * 0.72f,
                )
                cubicTo(
                    center.x - radius * 0.22f, center.y - radius * 0.60f,
                    center.x - radius * 0.24f, center.y - radius * 0.30f,
                    center.x, center.y - radius * 0.14f,
                )
                close()
            }
            drawPath(petal, color = fillCol)
            drawPath(petal, color = lineCol, style = Stroke(width = strokeW * 0.9f))

            // Side curling acanthus frond
            val frond = Path().apply {
                moveTo(center.x + radius * 0.18f, center.y - radius * 0.22f)
                cubicTo(
                    center.x + radius * 0.42f, center.y - radius * 0.42f,
                    center.x + radius * 0.50f, center.y - radius * 0.18f,
                    center.x + radius * 0.36f, center.y - radius * 0.08f,
                )
            }
            drawPath(frond, color = lineCol, style = Stroke(width = strokeW * 0.8f))
        }
    }

    // Center diamond gem dot
    val innerR = radius * 0.11f
    val diamond = Path().apply {
        moveTo(center.x, center.y - innerR)
        lineTo(center.x + innerR, center.y)
        lineTo(center.x, center.y + innerR)
        lineTo(center.x - innerR, center.y)
        close()
    }
    drawPath(diamond, color = BrassGoldBright.copy(alpha = alpha * 0.7f))
}
