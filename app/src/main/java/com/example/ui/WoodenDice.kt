package com.example.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.BrassGoldDeep
import com.example.ui.theme.IvoryParchment
import com.example.ui.theme.MahoganyDark
import com.example.ui.theme.MapleTileWarm

/**
 * Rich 3D-styled carved ivory & brass die with thick bevelled side extrusion,
 * top-left specular highlight, concave dimpled pips with internal rim glint,
 * smooth spring bounce/tilt rotation, and height-responsive drop shadow.
 */
@Composable
fun WoodenDiceButton(
    value: Int,
    isRolling: Boolean,
    isEnabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dieSize: Dp = 64.dp,
    framePadding: Dp = 5.dp,
    isSelected: Boolean = false,
    isUsed: Boolean = false,
    tiltDirection: Float = 1f,
    tag: String = "dice_roll_button",
) {
    val scale by animateFloatAsState(
        targetValue = when {
            isRolling -> 1.16f
            isUsed -> 0.87f
            isSelected -> 1.07f
            isEnabled -> 1.03f
            else -> 0.94f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dice_scale",
    )
    val rotation by animateFloatAsState(
        targetValue = if (isRolling) ((value * 23 - 68) * tiltDirection) else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "dice_rotation",
    )
    val liftY by animateFloatAsState(
        targetValue = if (isRolling) -10f else if (isSelected) -3f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dice_lift",
    )

    val cornerDp = (dieSize * 0.24f).coerceIn(8.dp, 16.dp)
    val shape = RoundedCornerShape(cornerDp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(dieSize + framePadding * 2)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
                translationY = liftY
                alpha = if (isUsed) 0.36f else if (!isEnabled && !isRolling) 0.50f else 1f
            }
            .shadow(
                elevation = when {
                    isRolling -> 16.dp
                    isSelected -> 12.dp
                    isEnabled -> 9.dp
                    else -> 2.dp
                },
                shape = shape,
                ambientColor = if (isSelected) BrassGoldBright else if (isEnabled) accentColor else MahoganyDark,
                spotColor = if (isSelected) BrassGoldBright else if (isEnabled) accentColor else MahoganyDark,
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    when {
                        isUsed -> listOf(MahoganyDark.copy(alpha = 0.7f), MahoganyDark.copy(alpha = 0.9f))
                        isSelected -> listOf(BrassGoldBright, BrassGold, accentColor)
                        isEnabled || isRolling -> listOf(BrassGoldBright, accentColor, BrassGoldDeep)
                        else -> listOf(BrassGoldDeep.copy(alpha = 0.5f), MahoganyDark.copy(alpha = 0.7f))
                    }
                )
            )
            .border(
                width = if (isSelected) 2.5.dp else 1.5.dp,
                color = when {
                    isSelected -> Color.White
                    isEnabled || isRolling -> BrassGoldBright
                    else -> BrassGoldDeep.copy(alpha = 0.35f)
                },
                shape = shape,
            )
            .clickable(
                enabled = isEnabled && !isUsed,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = BrassGoldBright),
                onClick = onClick,
            )
            .testTag(tag)
            .semantics {
                contentDescription = buildString {
                    append("Die showing $value")
                    if (isUsed) append(", used")
                    else if (isSelected) append(", active")
                    else if (isEnabled) append(". Tap to select or roll")
                }
            },
    ) {
        Canvas(modifier = Modifier.size(dieSize - 1.dp)) {
            val w = size.width
            val h = size.height
            val depth = (h * 0.11f).coerceAtLeast(3f)
            val faceH = h - depth
            val cr = CornerRadius(w * 0.2f, w * 0.2f)

            // 1. Thick 3D extruded lower cube lip (warm shaded bone edge)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFCBB18A), Color(0xFF9C7B52)),
                    startY = faceH * 0.5f,
                    endY = h,
                ),
                topLeft = Offset(0f, depth),
                size = Size(w, faceH),
                cornerRadius = cr,
            )

            // 2. Main top ivory face with angled warm key light
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), IvoryParchment, MapleTileWarm),
                    start = Offset(0f, 0f),
                    end = Offset(w, faceH),
                ),
                topLeft = Offset(0f, 0f),
                size = Size(w, faceH),
                cornerRadius = cr,
            )

            // 3. Crisp top-left specular bevel highlight arc
            drawRoundRect(
                color = Color.White.copy(alpha = 0.9f),
                topLeft = Offset(1.5f, 1.5f),
                size = Size(w - 3f, faceH - 3f),
                cornerRadius = cr,
                style = Stroke(width = 2.2f),
            )

            // 4. Inner recessed brass-tinted trim
            drawRoundRect(
                color = BrassGold.copy(alpha = 0.4f),
                topLeft = Offset(2.5f, 2.5f),
                size = Size(w - 5f, faceH - 5f),
                cornerRadius = cr,
                style = Stroke(width = 1.6f),
            )

            // 5. Recessed glossy pips normalized inside the top face
            val pips = when (value.coerceIn(1, 6)) {
                1 -> listOf(0.5f to 0.5f)
                2 -> listOf(0.28f to 0.28f, 0.72f to 0.72f)
                3 -> listOf(0.28f to 0.28f, 0.5f to 0.5f, 0.72f to 0.72f)
                4 -> listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.72f, 0.72f to 0.72f)
                5 -> listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.5f to 0.5f, 0.28f to 0.72f, 0.72f to 0.72f)
                else -> listOf(
                    0.28f to 0.24f, 0.72f to 0.24f,
                    0.28f to 0.5f, 0.72f to 0.5f,
                    0.28f to 0.76f, 0.72f to 0.76f,
                )
            }
            val pipRadius = if (value == 1) w * 0.135f else w * 0.09f
            val pipColor = if (value == 1 || value == 6) Color(0xFFA81D1D) else Color(0xFF28140B)

            for ((px, py) in pips) {
                val center = Offset(w * px, faceH * py)
                // Bright lower-right rim glint (shows dimple depth)
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = pipRadius * 1.12f,
                    center = Offset(center.x + 1.2f, center.y + 1.5f),
                )
                // Inner top-left AO shadow rim
                drawCircle(
                    color = Color.Black.copy(alpha = 0.25f),
                    radius = pipRadius * 1.06f,
                    center = Offset(center.x - 0.8f, center.y - 0.8f),
                )
                // Deep concave glossy pip fill
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(pipColor.copy(alpha = 0.78f), pipColor, Color(0xFF140804)),
                        center = Offset(center.x + pipRadius * 0.18f, center.y + pipRadius * 0.22f),
                        radius = pipRadius * 1.2f,
                    ),
                    radius = pipRadius,
                    center = center,
                )
                // Tiny specular glint inside dimple
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = pipRadius * 0.24f,
                    center = Offset(center.x - pipRadius * 0.28f, center.y - pipRadius * 0.28f),
                )
            }
        }
    }
}
