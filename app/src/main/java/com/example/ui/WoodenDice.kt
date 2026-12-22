package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import com.example.ui.theme.MahoganyDark

/**
 * Realistic 3D rounded ivory cube die with subtle side & bottom perspective depth,
 * luminous top specular lighting, deeply sunken dark concave pips,
 * smooth spring roll bounce, and a soft warm golden glow when ready to roll.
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
    framePadding: Dp = 3.dp,
    isSelected: Boolean = false,
    isUsed: Boolean = false,
    tiltDirection: Float = 1f,
    tag: String = "dice_roll_button",
) {
    val pulseTransition = rememberInfiniteTransition(label = "dice_warm_glow")
    val readyGlow by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(840, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ready_glow",
    )

    val isActiveRollInvite = isEnabled && !isRolling && !isUsed
    val scale by animateFloatAsState(
        targetValue = when {
            isRolling -> 1.16f
            isUsed -> 0.87f
            isSelected -> 1.07f
            isEnabled -> 1.02f + 0.03f * readyGlow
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
        targetValue = if (isRolling) -11f else if (isSelected) -3f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dice_lift",
    )

    val cornerDp = (dieSize * 0.24f).coerceIn(10.dp, 16.dp)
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
                alpha = if (isUsed) 0.36f else if (!isEnabled && !isRolling) 0.72f else 1f
            }
            .shadow(
                elevation = when {
                    isRolling -> 20.dp
                    isSelected -> 16.dp
                    isActiveRollInvite -> (10 + 8 * readyGlow).dp
                    else -> 6.dp
                },
                shape = shape,
                ambientColor = if (isSelected || isActiveRollInvite) BrassGoldBright else Color.Black,
                spotColor = if (isSelected || isActiveRollInvite) BrassGoldBright else accentColor,
            )
            .clip(shape)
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
        Canvas(modifier = Modifier.size(dieSize)) {
            val w = size.width
            val h = size.height

            // Subtle warm golden aura ring behind the 3D ivory cube when ready to roll or selected
            if (isActiveRollInvite || isSelected) {
                val auraAlpha = if (isSelected) 0.72f else (0.35f + 0.38f * readyGlow)
                drawRoundRect(
                    color = BrassGoldBright.copy(alpha = auraAlpha),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
                    style = Stroke(width = w * 0.085f),
                )
            }

            // Inner 3D cube geometry with subtle side (right) & bottom perspective thickness
            val pad = w * 0.045f
            val sideDepth = w * 0.095f
            val bottomDepth = h * 0.125f
            val faceW = w - pad * 2f - sideDepth
            val faceH = h - pad * 2f - bottomDepth
            val cr = CornerRadius(faceW * 0.24f, faceW * 0.24f)

            // 1. Contact drop shadow beneath the rounded ivory cube
            drawRoundRect(
                color = Color(0xFF0A0305).copy(alpha = 0.56f),
                topLeft = Offset(pad + sideDepth * 0.65f, pad + bottomDepth + 1.5f),
                size = Size(faceW + sideDepth * 0.5f, faceH * 0.96f),
                cornerRadius = cr,
            )

            // 2. Shaded 3D right & bottom cube body (warm carved bone depth)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFD9CBB4), // Soft sunlit side shoulder
                        Color(0xFFBBA88D), // Warm ivory side shadow
                        Color(0xFF8C785E), // Deep underside bevel
                    ),
                    start = Offset(pad + faceW * 0.2f, pad + faceH * 0.2f),
                    end = Offset(pad + faceW + sideDepth, pad + faceH + bottomDepth),
                ),
                topLeft = Offset(pad + sideDepth, pad + bottomDepth),
                size = Size(faceW, faceH),
                cornerRadius = cr,
            )

            // Smooth connecting curved corner body between top face and shaded back face
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFE7DCC8),
                        Color(0xFFCBBBA0),
                        Color(0xFFA08D72),
                    ),
                    start = Offset(pad, pad),
                    end = Offset(pad + faceW + sideDepth, pad + faceH + bottomDepth),
                ),
                topLeft = Offset(pad + sideDepth * 0.5f, pad + bottomDepth * 0.5f),
                size = Size(faceW, faceH),
                cornerRadius = cr,
            )

            // 3. Luminous rounded top ivory face (angled warm studio key light from top-left)
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        Color(0xFFFDF8EE),
                        Color(0xFFEDE0CA),
                    ),
                    start = Offset(pad, pad),
                    end = Offset(pad + faceW, pad + faceH),
                ),
                topLeft = Offset(pad, pad),
                size = Size(faceW, faceH),
                cornerRadius = cr,
            )

            // 4. Glossy upper-left specular lacquer sheen across top face
            drawRoundRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.0f),
                    ),
                    center = Offset(pad + faceW * 0.26f, pad + faceH * 0.24f),
                    radius = faceW * 0.65f,
                ),
                topLeft = Offset(pad + 1f, pad + 1f),
                size = Size(faceW - 2f, faceH - 2f),
                cornerRadius = cr,
            )

            // 5. Crisp ivory beveled rim highlight + subtle gold edge whisper
            drawRoundRect(
                color = Color.White.copy(alpha = 0.96f),
                topLeft = Offset(pad + 0.8f, pad + 0.8f),
                size = Size(faceW - 1.6f, faceH - 1.6f),
                cornerRadius = cr,
                style = Stroke(width = w * 0.028f),
            )
            drawRoundRect(
                color = if (isSelected) BrassGoldBright else BrassGold.copy(alpha = 0.35f),
                topLeft = Offset(pad, pad),
                size = Size(faceW, faceH),
                cornerRadius = cr,
                style = Stroke(width = w * 0.018f),
            )

            // 6. Deeply sunken dark concave pips (classic royal crimson-ebony on 1, obsidian on 2-6)
            val pips = when (value.coerceIn(1, 6)) {
                1 -> listOf(0.50f to 0.50f)
                2 -> listOf(0.28f to 0.28f, 0.72f to 0.72f)
                3 -> listOf(0.27f to 0.27f, 0.50f to 0.50f, 0.73f to 0.73f)
                4 -> listOf(0.28f to 0.28f, 0.72f to 0.28f, 0.28f to 0.72f, 0.72f to 0.72f)
                5 -> listOf(0.27f to 0.27f, 0.73f to 0.27f, 0.50f to 0.50f, 0.27f to 0.73f, 0.73f to 0.73f)
                else -> listOf(
                    0.29f to 0.23f, 0.71f to 0.23f,
                    0.29f to 0.50f, 0.71f to 0.50f,
                    0.29f to 0.77f, 0.71f to 0.77f,
                )
            }
            val pipRadius = if (value == 1) faceW * 0.165f else faceW * 0.105f
            val pipCore = if (value == 1) Color(0xFF8C1414) else Color(0xFF181210)
            val pipDeep = if (value == 1) Color(0xFF420606) else Color(0xFF070403)

            for ((px, py) in pips) {
                val center = Offset(pad + faceW * px, pad + faceH * py)
                // Bright lower-right rim glint showing carved concave lip
                drawCircle(
                    color = Color.White.copy(alpha = 0.94f),
                    radius = pipRadius * 1.15f,
                    center = Offset(center.x + faceW * 0.015f, center.y + faceH * 0.020f),
                )
                // Soft top-left recessed ambient occlusion shadow inside dimple
                drawCircle(
                    color = MahoganyDark.copy(alpha = 0.42f),
                    radius = pipRadius * 1.07f,
                    center = Offset(center.x - faceW * 0.010f, center.y - faceH * 0.012f),
                )
                // Deep dark sunken pip fill
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(pipCore, pipDeep),
                        center = Offset(center.x + pipRadius * 0.22f, center.y + pipRadius * 0.24f),
                        radius = pipRadius * 1.18f,
                    ),
                    radius = pipRadius,
                    center = center,
                )
                // Tiny crisp wet-lacquer specular dot
                drawCircle(
                    color = Color.White.copy(alpha = 0.36f),
                    radius = pipRadius * 0.24f,
                    center = Offset(center.x - pipRadius * 0.28f, center.y - pipRadius * 0.28f),
                )
            }
        }
    }
}
