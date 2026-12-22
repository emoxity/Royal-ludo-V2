package com.example.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.example.game.BoardGeometry
import com.example.game.GameState
import com.example.game.MoveOption
import com.example.game.PlayerColor
import com.example.game.StepAnimationState
import com.example.game.Token
import com.example.game.TokenZone
import com.example.game.TurnPhase
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.BrassGoldDeep
import com.example.ui.theme.IvoryParchment
import com.example.ui.theme.MahoganyDark
import com.example.ui.theme.MahoganyMid
import com.example.ui.theme.MapleTileLight
import com.example.ui.theme.MapleTileWarm
import com.example.ui.theme.WalnutBorder
import com.example.ui.theme.WalnutElevated
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class RenderedTokenGroup(
    val tokens: List<Token>,
    val owner: PlayerColor,
    val isJori: Boolean,
    val center: Offset,
    val radius: Float,
    val isLegal: Boolean,
)

@Composable
fun LudoBoardCanvas(
    state: GameState,
    onTokenTapped: (String) -> Unit,
    modifier: Modifier = Modifier,
    stepAnimation: StepAnimationState? = null,
) {
    val textMeasurer = rememberTextMeasurer()
    val infiniteTransition = rememberInfiniteTransition(label = "board_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    var lastRenderedGroups by remember { mutableStateOf<List<RenderedTokenGroup>>(emptyList()) }

    val legalTokenIds = remember(state.legalMoves, state.phase, stepAnimation) {
        if (state.phase != TurnPhase.MOVING || stepAnimation != null) emptySet()
        else buildSet {
            state.legalMoves.filterIsInstance<MoveOption.MoveToken>().forEach { move ->
                add(move.tokenId)
                move.pairedTokenId?.let { add(it) }
            }
        }
    }

    val targetHighlights = remember(state.legalMoves, state.phase, stepAnimation) {
        if (state.phase != TurnPhase.MOVING || stepAnimation != null) emptyList()
        else state.legalMoves.filterIsInstance<MoveOption.MoveToken>().mapNotNull { move ->
            val pos = BoardGeometry.moveTargetGridPosition(move, move.actingColor) ?: return@mapNotNull null
            Triple(pos, move.actingColor, move.willCaptureIds.isNotEmpty())
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("ludo_board_canvas")
            .semantics { contentDescription = "15 by 15 Royal 3D Ludo game board" }
            .pointerInput(state.phase, state.legalMoves, stepAnimation) {
                detectTapGestures { tap ->
                    if (state.phase != TurnPhase.MOVING || stepAnimation != null) return@detectTapGestures
                    val hit = lastRenderedGroups
                        .filter { it.isLegal }
                        .minByOrNull { hypot(tap.x - it.center.x, tap.y - it.center.y) }
                    if (hit != null && hypot(tap.x - hit.center.x, tap.y - hit.center.y) <= hit.radius * 2.2f) {
                        onTokenTapped(hit.tokens.first().id)
                    }
                }
            },
    ) {
        val boardFull = size.minDimension
        val framePad = boardFull * 0.042f
        val innerSize = boardFull - framePad * 2f
        val cell = innerSize / 15f
        val ox = framePad
        val oy = framePad

        // 1. Deep 3D bevelled walnut wooden outer frame with brass trim & rivets
        drawWooden3DFrame(boardFull, framePad)

        // 2. Royal marble / parchment board bed with subtle diagonal veining
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFFCF6), IvoryParchment, MapleTileWarm),
                start = Offset(ox, oy),
                end = Offset(ox + innerSize, oy + innerSize),
            ),
            topLeft = Offset(ox, oy),
            size = Size(innerSize, innerSize),
        )
        drawMarbleVeins(ox, oy, innerSize)

        // 3. Draw 4 deeply recessed 3D jewel-tone corner yards
        for (color in PlayerColor.entries) {
            val isTurn = state.currentTurnColor == color && state.phase != TurnPhase.GAME_OVER
            val isPartnerAssistTarget = state.mode.isTeamMode &&
                state.activeMoveTokenOwner == color &&
                state.currentTurnColor != color &&
                state.phase != TurnPhase.GAME_OVER
            drawCornerYard3D(
                color = color,
                ox = ox,
                oy = oy,
                cell = cell,
                isActiveTurn = isTurn || isPartnerAssistTarget,
                pulse = pulse,
                playerHasKilled = state.players[color]?.hasKilled == true,
                textMeasurer = textMeasurer,
            )
        }

        // 4. Draw raised bevelled 3D outer 52 track squares
        for (idx in BoardGeometry.OUTER_TRACK.indices) {
            val coord = BoardGeometry.OUTER_TRACK[idx]
            val tl = Offset(ox + coord.col * cell, oy + coord.row * cell)
            val startOwner = BoardGeometry.startColorAt(idx)
            val isStar = idx in BoardGeometry.STAR_INDICES

            val tileTopColor = when {
                startOwner != null -> startOwner.palette().light.copy(alpha = 0.42f)
                (coord.row + coord.col) % 2 == 0 -> Color(0xFFFFFBF3)
                else -> MapleTileLight
            }
            val tileBottomColor = when {
                startOwner != null -> startOwner.palette().primary.copy(alpha = 0.34f)
                (coord.row + coord.col) % 2 == 0 -> MapleTileWarm.copy(alpha = 0.72f)
                else -> Color(0xFFD8BE99).copy(alpha = 0.78f)
            }
            drawBevelledTile(tl = tl, cell = cell, topColor = tileTopColor, bottomColor = tileBottomColor)

            val c = Offset(tl.x + cell * 0.5f, tl.y + cell * 0.5f)
            if (startOwner != null) {
                drawCircle(
                    color = startOwner.palette().dark.copy(alpha = 0.25f),
                    radius = cell * 0.36f,
                    center = Offset(c.x + cell * 0.03f, c.y + cell * 0.04f),
                )
                drawCircle(
                    color = startOwner.palette().primary.copy(alpha = 0.9f),
                    radius = cell * 0.34f,
                    center = c,
                    style = Stroke(width = cell * 0.065f),
                )
                drawStarShape3D(
                    center = c,
                    outerR = cell * 0.25f,
                    innerR = cell * 0.11f,
                    points = 8,
                    fill = startOwner.palette().primary,
                    highlight = startOwner.palette().light,
                    stroke = BrassGoldBright,
                )
            } else if (isStar) {
                drawCircle(
                    color = BrassGoldDeep.copy(alpha = 0.22f),
                    radius = cell * 0.38f,
                    center = Offset(c.x + cell * 0.03f, c.y + cell * 0.04f),
                )
                drawCircle(
                    color = BrassGold.copy(alpha = 0.24f),
                    radius = cell * 0.36f,
                    center = c,
                )
                drawStarShape3D(
                    center = c,
                    outerR = cell * 0.31f,
                    innerR = cell * 0.14f,
                    points = 8,
                    fill = BrassGold,
                    highlight = BrassGoldBright,
                    stroke = BrassGoldDeep,
                )
            }
        }

        // 5. Draw 3D bevelled 5-box colored Home Stretches + RULE 1 Brass Lock icon
        for (color in PlayerColor.entries) {
            val stretch = BoardGeometry.HOME_STRETCH[color] ?: continue
            val pal = color.palette()
            val playerState = state.players[color]
            val unlocked = playerState?.hasKilled == true
            val isParticipant = color in state.players

            stretch.forEachIndexed { i, coord ->
                val tl = Offset(ox + coord.col * cell, oy + coord.row * cell)
                drawBevelledTile(
                    tl = tl,
                    cell = cell,
                    topColor = pal.light.copy(alpha = 0.94f),
                    bottomColor = pal.dark.copy(alpha = 0.96f),
                    borderHighlight = BrassGoldBright.copy(alpha = 0.55f),
                )

                val center = Offset(tl.x + cell * 0.5f, tl.y + cell * 0.5f)
                if (i == 0 && isParticipant && !unlocked) {
                    drawLockBadge3D(center = center, cell = cell)
                } else if (i == 0 && isParticipant && unlocked) {
                    drawArrowTowardCenter(center = center, color = color, cell = cell)
                }
            }
        }

        // 6. Central Royal 3D Sanctuary with faceted pyramid triangles & raised golden medallion
        drawCenterHomeSanctuary3D(ox = ox, oy = oy, cell = cell)

        // 7. Highlight legal target landing squares
        for ((gridPos, actorColor, isCapture) in targetHighlights) {
            val cx = ox + gridPos.first * cell
            val cy = oy + gridPos.second * cell
            val ringColor = if (isCapture) Color(0xFFFF3D00) else actorColor.palette().light
            drawCircle(
                color = ringColor.copy(alpha = 0.28f + 0.26f * pulse),
                radius = cell * (0.39f + 0.05f * pulse),
                center = Offset(cx, cy),
                style = Stroke(width = cell * (if (isCapture) 0.105f else 0.06f)),
            )
            if (isCapture) {
                drawCircle(
                    color = Color(0xFFFFD54F).copy(alpha = 0.88f),
                    radius = cell * 0.12f,
                    center = Offset(cx, cy),
                )
            }
        }

        // 8. Group and render static board tokens (skipping those currently mid-hop!)
        val animatingIds = stepAnimation?.tokenIds.orEmpty()
        val visibleTokens = state.players.values
            .flatMap { it.tokens }
            .filter { it.zone != TokenZone.HOSTAGE && it.id !in animatingIds }
        val renderGroups = mutableListOf<RenderedTokenGroup>()

        for (tok in visibleTokens) {
            if (tok.zone == TokenZone.BASE || tok.zone == TokenZone.FINISHED) {
                val gp = BoardGeometry.tokenGridPosition(tok) ?: continue
                val center = Offset(ox + gp.first * cell, oy + gp.second * cell)
                val r = if (tok.zone == TokenZone.BASE) cell * 0.43f else cell * 0.215f
                renderGroups.add(
                    RenderedTokenGroup(
                        tokens = listOf(tok),
                        owner = tok.owner,
                        isJori = false,
                        center = center,
                        radius = r,
                        isLegal = tok.id in legalTokenIds,
                    )
                )
            }
        }

        val trackGroups = visibleTokens
            .filter { it.zone == TokenZone.TRACK || it.zone == TokenZone.HOME_STRETCH }
            .groupBy { BoardGeometry.squareKey(it) ?: it.id }

        for ((_, tokensAtCell) in trackGroups) {
            val joriPairs = tokensAtCell.filter { it.isJori }.groupBy { it.joriId!! }.values.toList()
            val singles = tokensAtCell.filter { !it.isJori }

            val units = mutableListOf<Pair<List<Token>, Boolean>>()
            joriPairs.forEach { units.add(it to true) }
            singles.forEach { units.add(listOf(it) to false) }

            val baseGrid = BoardGeometry.tokenGridPosition(tokensAtCell.first()) ?: continue
            val cellCenter = Offset(ox + baseGrid.first * cell, oy + baseGrid.second * cell)
            val offsets = fanOffsetsForCount(units.size, cell)
            val radiusScale = when (units.size) {
                1 -> 0.41f
                2 -> 0.31f
                3 -> 0.27f
                else -> 0.24f
            }

            units.forEachIndexed { idx, (toks, isJori) ->
                val off = offsets.getOrElse(idx) { Offset.Zero }
                val isLegal = toks.any { it.id in legalTokenIds }
                renderGroups.add(
                    RenderedTokenGroup(
                        tokens = toks,
                        owner = toks.first().owner,
                        isJori = isJori,
                        center = Offset(cellCenter.x + off.x, cellCenter.y + off.y),
                        radius = cell * radiusScale,
                        isLegal = isLegal,
                    )
                )
            }
        }

        renderGroups.sortedBy { if (it.isLegal) 1 else 0 }.forEach { grp ->
            val isPostKillLocked = state.killedThisTurnTokenId != null &&
                grp.tokens.any { it.id == state.killedThisTurnTokenId } &&
                !grp.isLegal
            drawTokenGroup3D(
                group = grp,
                pulse = pulse,
                textMeasurer = textMeasurer,
                isPostKillLocked = isPostKillLocked,
            )
        }

        // 9. Draw actively hopping token on top with smooth 3D parabolic arc & dynamic shadow!
        stepAnimation?.let { anim ->
            val f = anim.hopFraction.coerceIn(0f, 1f)
            val gx = anim.fromGrid.first + (anim.toGrid.first - anim.fromGrid.first) * f
            val gy = anim.fromGrid.second + (anim.toGrid.second - anim.fromGrid.second) * f
            val groundCenter = Offset(ox + gx * cell, oy + gy * cell)
            val arcLift = sin(f * PI).toFloat() * cell * 0.62f
            val pawnRadius = cell * 0.42f

            // Ground shadow expands & softens as token arcs upward
            drawOval(
                color = MahoganyDark.copy(alpha = 0.42f - 0.16f * sin(f * PI).toFloat()),
                topLeft = Offset(
                    groundCenter.x - pawnRadius * (0.95f + 0.16f * sin(f * PI).toFloat()),
                    groundCenter.y - pawnRadius * 0.35f + cell * 0.14f,
                ),
                size = Size(
                    pawnRadius * 2f * (0.95f + 0.16f * sin(f * PI).toFloat()),
                    pawnRadius * 0.85f,
                ),
            )

            val elevatedCenter = Offset(groundCenter.x, groundCenter.y - arcLift)
            val pal = anim.owner.palette()
            if (anim.isJori) {
                drawSinglePawn3D(Offset(elevatedCenter.x - pawnRadius * 0.16f, elevatedCenter.y + pawnRadius * 0.14f), pawnRadius * 0.9f, pal, true)
                drawSinglePawn3D(Offset(elevatedCenter.x + pawnRadius * 0.14f, elevatedCenter.y - pawnRadius * 0.14f), pawnRadius * 0.92f, pal, true)
                drawJoriBadge3D(elevatedCenter, pawnRadius, textMeasurer)
            } else {
                drawSinglePawn3D(elevatedCenter, pawnRadius, pal, false)
            }
        }

        lastRenderedGroups = renderGroups

        // Crisp inlaid double gold inner lip
        drawRect(
            color = MahoganyDark.copy(alpha = 0.55f),
            topLeft = Offset(ox - 1f, oy - 1f),
            size = Size(innerSize + 2f, innerSize + 2f),
            style = Stroke(width = framePad * 0.28f),
        )
        drawRect(
            brush = Brush.linearGradient(
                listOf(BrassGoldBright, BrassGold, BrassGoldDeep),
                start = Offset(ox, oy),
                end = Offset(ox + innerSize, oy + innerSize),
            ),
            topLeft = Offset(ox, oy),
            size = Size(innerSize, innerSize),
            style = Stroke(width = framePad * 0.16f),
        )
    }
}

private fun fanOffsetsForCount(count: Int, cell: Float): List<Offset> = when (count) {
    1 -> listOf(Offset.Zero)
    2 -> listOf(Offset(-cell * 0.20f, 0f), Offset(cell * 0.20f, 0f))
    3 -> listOf(
        Offset(0f, -cell * 0.19f),
        Offset(-cell * 0.20f, cell * 0.16f),
        Offset(cell * 0.20f, cell * 0.16f),
    )
    else -> listOf(
        Offset(-cell * 0.20f, -cell * 0.19f),
        Offset(cell * 0.20f, -cell * 0.19f),
        Offset(-cell * 0.20f, cell * 0.19f),
        Offset(cell * 0.20f, cell * 0.19f),
    )
}

private fun DrawScope.drawWooden3DFrame(fullSize: Float, framePad: Float) {
    val corner = CornerRadius(fullSize * 0.036f, fullSize * 0.036f)
    // Heavy base extrusion rim (creates thick wooden board slab illusion)
    drawRoundRect(
        color = Color(0xFF0E0603),
        topLeft = Offset(0f, 4f),
        size = Size(fullSize, fullSize - 2f),
        cornerRadius = corner,
    )
    // Rich dark walnut body
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF5A3420), WalnutElevated, MahoganyMid, MahoganyDark),
            start = Offset.Zero,
            end = Offset(fullSize, fullSize),
        ),
        topLeft = Offset.Zero,
        size = Size(fullSize, fullSize - 4f),
        cornerRadius = corner,
    )
    // Subtle wood grain striations
    for (i in 1..10) {
        val y = fullSize * (i / 11f)
        drawLine(
            color = BrassGold.copy(alpha = 0.045f),
            start = Offset(0f, y),
            end = Offset(fullSize, y + fullSize * 0.015f),
            strokeWidth = 2.2f,
        )
    }
    // Warm top-left chamfered key highlight
    drawLine(
        color = BrassGoldBright.copy(alpha = 0.52f),
        start = Offset(fullSize * 0.04f, 2.5f),
        end = Offset(fullSize * 0.96f, 2.5f),
        strokeWidth = 2.5f,
    )
    drawLine(
        color = BrassGoldBright.copy(alpha = 0.35f),
        start = Offset(2.5f, fullSize * 0.04f),
        end = Offset(2.5f, fullSize * 0.94f),
        strokeWidth = 2.2f,
    )
    // Outer brass bezel frame
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(BrassGoldBright, BrassGold, BrassGoldDeep),
            start = Offset.Zero,
            end = Offset(fullSize, fullSize),
        ),
        topLeft = Offset(2.5f, 2.5f),
        size = Size(fullSize - 5f, fullSize - 8f),
        cornerRadius = corner,
        style = Stroke(width = framePad * 0.22f),
    )
    // Raised 3D brass dome corner rivets
    val rivetR = framePad * 0.22f
    val inset = framePad * 0.50f
    listOf(
        Offset(inset, inset),
        Offset(fullSize - inset, inset),
        Offset(inset, fullSize - inset - 2f),
        Offset(fullSize - inset, fullSize - inset - 2f),
    ).forEach { center ->
        drawCircle(color = MahoganyDark.copy(alpha = 0.7f), radius = rivetR * 1.25f, center = Offset(center.x + 1.5f, center.y + 1.8f))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(BrassGoldBright, BrassGold, BrassGoldDeep),
                center = Offset(center.x - rivetR * 0.28f, center.y - rivetR * 0.3f),
                radius = rivetR * 1.4f,
            ),
            radius = rivetR,
            center = center,
        )
    }
}

private fun DrawScope.drawMarbleVeins(ox: Float, oy: Float, innerSize: Float) {
    val veinColor = Color(0xFFBBA37E).copy(alpha = 0.14f)
    for (i in 0..4) {
        val startX = ox + innerSize * (i * 0.22f)
        val p = Path().apply {
            moveTo(startX, oy)
            cubicTo(
                startX + innerSize * 0.08f, oy + innerSize * 0.32f,
                startX - innerSize * 0.06f, oy + innerSize * 0.68f,
                startX + innerSize * 0.16f, oy + innerSize,
            )
        }
        drawPath(p, color = veinColor, style = Stroke(width = 2.2f))
    }
}

private fun DrawScope.drawBevelledTile(
    tl: Offset,
    cell: Float,
    topColor: Color,
    bottomColor: Color,
    borderHighlight: Color = WalnutBorder.copy(alpha = 0.35f),
) {
    // Base tile gradient
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(topColor, bottomColor),
            start = tl,
            end = Offset(tl.x + cell, tl.y + cell),
        ),
        topLeft = tl,
        size = Size(cell, cell),
    )
    // Raised top & left bevel highlight
    val b = (cell * 0.07f).coerceAtLeast(1.4f)
    drawLine(Color.White.copy(alpha = 0.55f), Offset(tl.x + 1f, tl.y + 1f), Offset(tl.x + cell - 1f, tl.y + 1f), strokeWidth = b)
    drawLine(Color.White.copy(alpha = 0.42f), Offset(tl.x + 1f, tl.y + 1f), Offset(tl.x + 1f, tl.y + cell - 1f), strokeWidth = b)
    // Shaded bottom & right bevel lip
    drawLine(MahoganyDark.copy(alpha = 0.25f), Offset(tl.x + 1f, tl.y + cell - 1f), Offset(tl.x + cell - 1f, tl.y + cell - 1f), strokeWidth = b)
    drawLine(MahoganyDark.copy(alpha = 0.22f), Offset(tl.x + cell - 1f, tl.y + 1f), Offset(tl.x + cell - 1f, tl.y + cell - 1f), strokeWidth = b)
    // Crisp cell outline
    drawRect(
        color = borderHighlight,
        topLeft = tl,
        size = Size(cell, cell),
        style = Stroke(width = cell * 0.025f),
    )
}

private fun DrawScope.drawCornerYard3D(
    color: PlayerColor,
    ox: Float,
    oy: Float,
    cell: Float,
    isActiveTurn: Boolean,
    pulse: Float,
    playerHasKilled: Boolean,
    textMeasurer: TextMeasurer,
) {
    val pal = color.palette()
    val yardSize = cell * 6f
    val tl = Offset(ox + color.yardColStart * cell, oy + color.yardRowStart * cell)

    // Deep glossy lacquered yard base
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(pal.light.copy(alpha = 0.92f), pal.primary, pal.dark),
            center = Offset(tl.x + yardSize * 0.30f, tl.y + yardSize * 0.28f),
            radius = yardSize * 1.05f,
        ),
        topLeft = tl,
        size = Size(yardSize, yardSize),
    )
    // Bevelled edge shadow inside yard frame
    drawRect(
        color = MahoganyDark.copy(alpha = 0.3f),
        topLeft = tl,
        size = Size(yardSize, yardSize),
        style = Stroke(width = cell * 0.14f),
    )

    if (isActiveTurn) {
        drawRect(
            color = BrassGoldBright.copy(alpha = 0.45f + 0.52f * pulse),
            topLeft = Offset(tl.x + cell * 0.12f, tl.y + cell * 0.12f),
            size = Size(yardSize - cell * 0.24f, yardSize - cell * 0.24f),
            style = Stroke(width = cell * (0.14f + 0.06f * pulse)),
        )
    }

    // Recessed ivory marble inner tray with drop shadow
    val innerPad = cell * 0.85f
    val innerTL = Offset(tl.x + innerPad, tl.y + innerPad)
    val innerSz = yardSize - innerPad * 2f
    val trayCorner = CornerRadius(cell * 0.48f, cell * 0.48f)

    drawRoundRect(
        color = MahoganyDark.copy(alpha = 0.42f),
        topLeft = Offset(innerTL.x + cell * 0.06f, innerTL.y + cell * 0.10f),
        size = Size(innerSz, innerSz),
        cornerRadius = trayCorner,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFFFFF), IvoryParchment, MapleTileWarm),
            start = innerTL,
            end = Offset(innerTL.x + innerSz, innerTL.y + innerSz),
        ),
        topLeft = innerTL,
        size = Size(innerSz, innerSz),
        cornerRadius = trayCorner,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(BrassGoldBright, BrassGold, BrassGoldDeep),
            start = innerTL,
            end = Offset(innerTL.x + innerSz, innerTL.y + innerSz),
        ),
        topLeft = innerTL,
        size = Size(innerSz, innerSz),
        cornerRadius = trayCorner,
        style = Stroke(width = cell * 0.09f),
    )

    // 4 sunken 3D gold-bevelled resting pedestals
    BoardGeometry.BASE_SLOTS[color]?.forEach { (gx, gy) ->
        val c = Offset(ox + gx * cell, oy + gy * cell)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(pal.dark.copy(alpha = 0.28f), pal.primary.copy(alpha = 0.12f)),
                center = Offset(c.x + cell * 0.05f, c.y + cell * 0.06f),
                radius = cell * 0.68f,
            ),
            radius = cell * 0.64f,
            center = c,
        )
        drawCircle(
            color = pal.primary,
            radius = cell * 0.53f,
            center = c,
            style = Stroke(width = cell * 0.085f),
        )
        drawCircle(
            color = BrassGoldBright.copy(alpha = 0.72f),
            radius = cell * 0.63f,
            center = c,
            style = Stroke(width = cell * 0.035f),
        )
    }

    val yardCenter = Offset(tl.x + yardSize * 0.5f, tl.y + yardSize * 0.5f)
    if (playerHasKilled) {
        drawCircle(
            brush = Brush.radialGradient(listOf(BrassGoldBright, BrassGold.copy(alpha = 0.2f))),
            radius = cell * 0.44f,
            center = yardCenter,
        )
        val star = textMeasurer.measure(
            text = "★",
            style = TextStyle(color = BrassGoldDeep, fontSize = (cell * 0.45f).sp, fontWeight = FontWeight.Bold),
        )
        drawText(
            star,
            topLeft = Offset(yardCenter.x - star.size.width / 2f, yardCenter.y - star.size.height / 2f),
        )
    }
}

private fun DrawScope.drawCenterHomeSanctuary3D(ox: Float, oy: Float, cell: Float) {
    val left = ox + 6f * cell
    val top = oy + 6f * cell
    val sz = 3f * cell
    val right = left + sz
    val bottom = top + sz
    val center = Offset(left + sz / 2f, top + sz / 2f)

    drawTriangle3D(Offset(left, bottom), Offset(right, bottom), center, PlayerColor.RED)
    drawTriangle3D(Offset(left, top), Offset(left, bottom), center, PlayerColor.GREEN)
    drawTriangle3D(Offset(left, top), Offset(right, top), center, PlayerColor.YELLOW)
    drawTriangle3D(Offset(right, top), Offset(right, bottom), center, PlayerColor.BLUE)

    drawLine(BrassGoldBright, Offset(left, top), Offset(right, bottom), strokeWidth = cell * 0.065f)
    drawLine(BrassGoldBright, Offset(right, top), Offset(left, bottom), strokeWidth = cell * 0.065f)
    drawRect(BrassGold, Offset(left, top), Size(sz, sz), style = Stroke(width = cell * 0.09f))

    // Raised 3D golden center medallion
    drawCircle(color = MahoganyDark.copy(alpha = 0.55f), radius = cell * 0.46f, center = Offset(center.x + 2f, center.y + 3f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF4C2), BrassGoldBright, BrassGold, BrassGoldDeep),
            center = Offset(center.x - cell * 0.12f, center.y - cell * 0.12f),
            radius = cell * 0.6f,
        ),
        radius = cell * 0.44f,
        center = center,
    )
    drawStarShape3D(
        center = center,
        outerR = cell * 0.28f,
        innerR = cell * 0.12f,
        points = 8,
        fill = MahoganyDark,
        highlight = WalnutElevated,
        stroke = BrassGoldBright,
    )
}

private fun DrawScope.drawTriangle3D(p1: Offset, p2: Offset, p3: Offset, color: PlayerColor) {
    val pal = color.palette()
    val path = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(pal.light, pal.primary, pal.dark),
            start = p1,
            end = p3,
        ),
    )
}

private fun DrawScope.drawStarShape3D(
    center: Offset,
    outerR: Float,
    innerR: Float,
    points: Int,
    fill: Color,
    highlight: Color,
    stroke: Color,
) {
    val path = Path()
    val step = PI / points
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = i * step - PI / 2.0
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path,
        brush = Brush.radialGradient(
            colors = listOf(highlight, fill),
            center = Offset(center.x - outerR * 0.2f, center.y - outerR * 0.22f),
            radius = outerR * 1.3f,
        ),
    )
    drawPath(path, color = stroke, style = Stroke(width = outerR * 0.12f, join = StrokeJoin.Round))
}

private fun DrawScope.drawLockBadge3D(center: Offset, cell: Float) {
    val r = cell * 0.35f
    drawCircle(color = MahoganyDark.copy(alpha = 0.55f), radius = r, center = Offset(center.x + 1.5f, center.y + 2f))
    drawCircle(
        brush = Brush.radialGradient(listOf(WalnutElevated, MahoganyDark)),
        radius = r,
        center = center,
    )
    drawCircle(color = BrassGoldBright, radius = r, center = center, style = Stroke(width = cell * 0.06f))

    val shackleW = cell * 0.22f
    val shackleH = cell * 0.18f
    drawArc(
        color = BrassGoldBright,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - shackleW / 2f, center.y - shackleH * 1.15f),
        size = Size(shackleW, shackleH),
        style = Stroke(width = cell * 0.055f, cap = StrokeCap.Round),
    )
    val bodyW = cell * 0.32f
    val bodyH = cell * 0.26f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(BrassGoldBright, BrassGoldDeep)),
        topLeft = Offset(center.x - bodyW / 2f, center.y - bodyH * 0.15f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(cell * 0.05f, cell * 0.05f),
    )
    drawCircle(
        color = MahoganyDark,
        radius = cell * 0.04f,
        center = Offset(center.x, center.y + bodyH * 0.32f),
    )
}

private fun DrawScope.drawArrowTowardCenter(center: Offset, color: PlayerColor, cell: Float) {
    val r = cell * 0.23f
    val path = when (color) {
        PlayerColor.RED -> Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x - r * 0.9f, center.y + r * 0.7f)
            lineTo(center.x + r * 0.9f, center.y + r * 0.7f)
            close()
        }
        PlayerColor.YELLOW -> Path().apply {
            moveTo(center.x, center.y + r)
            lineTo(center.x - r * 0.9f, center.y - r * 0.7f)
            lineTo(center.x + r * 0.9f, center.y - r * 0.7f)
            close()
        }
        PlayerColor.GREEN -> Path().apply {
            moveTo(center.x + r, center.y)
            lineTo(center.x - r * 0.7f, center.y - r * 0.9f)
            lineTo(center.x - r * 0.7f, center.y + r * 0.9f)
            close()
        }
        PlayerColor.BLUE -> Path().apply {
            moveTo(center.x - r, center.y)
            lineTo(center.x + r * 0.7f, center.y - r * 0.9f)
            lineTo(center.x + r * 0.7f, center.y + r * 0.9f)
            close()
        }
    }
    drawPath(path, color = BrassGoldBright.copy(alpha = 0.9f))
}

private fun DrawScope.drawTokenGroup3D(
    group: RenderedTokenGroup,
    pulse: Float,
    textMeasurer: TextMeasurer,
    isPostKillLocked: Boolean = false,
) {
    val pal = group.owner.palette()
    val c = group.center
    val r = group.radius

    if (group.isLegal) {
        drawCircle(
            color = BrassGoldBright.copy(alpha = 0.32f + 0.40f * pulse),
            radius = r * (1.36f + 0.22f * pulse),
            center = c,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.95f),
            radius = r * (1.20f + 0.12f * pulse),
            center = c,
            style = Stroke(width = r * 0.22f),
        )
    } else if (isPostKillLocked) {
        drawCircle(
            color = MahoganyDark.copy(alpha = 0.72f),
            radius = r * 1.18f,
            center = c,
            style = Stroke(width = r * 0.16f),
        )
    }

    if (group.isJori) {
        val lower = Offset(c.x - r * 0.18f, c.y + r * 0.16f)
        val upper = Offset(c.x + r * 0.14f, c.y - r * 0.14f)
        drawSinglePawn3D(center = lower, radius = r * 0.92f, pal = pal, isDoubleRim = true)
        drawSinglePawn3D(center = upper, radius = r * 0.94f, pal = pal, isDoubleRim = true)
        drawJoriBadge3D(center = c, radius = r, textMeasurer = textMeasurer)
    } else {
        drawSinglePawn3D(center = c, radius = r, pal = pal, isDoubleRim = false)
    }

    if (isPostKillLocked) {
        val badgeCenter = Offset(c.x + r * 0.72f, c.y - r * 0.72f)
        drawCircle(color = MahoganyDark, radius = r * 0.48f, center = badgeCenter)
        drawCircle(color = BrassGold, radius = r * 0.48f, center = badgeCenter, style = Stroke(width = r * 0.1f))
        drawRoundRect(
            color = BrassGoldBright,
            topLeft = Offset(badgeCenter.x - r * 0.22f, badgeCenter.y - r * 0.06f),
            size = Size(r * 0.44f, r * 0.32f),
            cornerRadius = CornerRadius(r * 0.06f, r * 0.06f),
        )
        drawArc(
            color = BrassGoldBright,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(badgeCenter.x - r * 0.15f, badgeCenter.y - r * 0.28f),
            size = Size(r * 0.30f, r * 0.24f),
            style = Stroke(width = r * 0.09f),
        )
    }
}

private fun DrawScope.drawJoriBadge3D(
    center: Offset,
    radius: Float,
    textMeasurer: TextMeasurer,
) {
    val badgeW = radius * 1.48f
    val badgeH = radius * 0.84f
    val badgeCenter = Offset(center.x, center.y + radius * 0.56f)
    drawRoundRect(
        color = MahoganyDark.copy(alpha = 0.65f),
        topLeft = Offset(badgeCenter.x - badgeW / 2f + 1.2f, badgeCenter.y - badgeH / 2f + 1.5f),
        size = Size(badgeW, badgeH),
        cornerRadius = CornerRadius(badgeH * 0.5f, badgeH * 0.5f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(WalnutElevated, MahoganyDark)),
        topLeft = Offset(badgeCenter.x - badgeW / 2f, badgeCenter.y - badgeH / 2f),
        size = Size(badgeW, badgeH),
        cornerRadius = CornerRadius(badgeH * 0.5f, badgeH * 0.5f),
    )
    drawRoundRect(
        color = BrassGoldBright,
        topLeft = Offset(badgeCenter.x - badgeW / 2f, badgeCenter.y - badgeH / 2f),
        size = Size(badgeW, badgeH),
        cornerRadius = CornerRadius(badgeH * 0.5f, badgeH * 0.5f),
        style = Stroke(width = radius * 0.11f),
    )
    val measured = textMeasurer.measure(
        text = "×2",
        style = TextStyle(
            color = BrassGoldBright,
            fontSize = (radius * 0.58f).coerceAtLeast(8f).sp,
            fontWeight = FontWeight.ExtraBold,
        ),
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(
            badgeCenter.x - measured.size.width / 2f,
            badgeCenter.y - measured.size.height / 2f,
        ),
    )
}

/** Rich sculpted 3D lacquered token with ground shadow, cylindrical skirt thickness, brass collar, and glossy crown specular. */
private fun DrawScope.drawSinglePawn3D(
    center: Offset,
    radius: Float,
    pal: PlayerPalette,
    isDoubleRim: Boolean,
) {
    // Soft ambient cast shadow
    drawOval(
        color = MahoganyDark.copy(alpha = 0.45f),
        topLeft = Offset(center.x - radius * 0.92f + radius * 0.14f, center.y - radius * 0.62f + radius * 0.36f),
        size = Size(radius * 1.88f, radius * 1.48f),
    )
    // Lower cylindrical 3D base skirt (gives physical thickness!)
    drawCircle(
        color = pal.dark,
        radius = radius * 0.98f,
        center = Offset(center.x, center.y + radius * 0.16f),
    )
    // Bevelled brass base collar ring
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(BrassGoldBright, BrassGold, BrassGoldDeep),
            start = Offset(center.x - radius, center.y - radius),
            end = Offset(center.x + radius, center.y + radius),
        ),
        radius = radius,
        center = center,
    )
    // Main sculpted dome lacquer
    val domeR = radius * (if (isDoubleRim) 0.78f else 0.84f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.92f), pal.light, pal.primary, pal.dark),
            center = Offset(center.x - domeR * 0.32f, center.y - domeR * 0.36f),
            radius = domeR * 1.55f,
        ),
        radius = domeR,
        center = center,
    )
    // Raised crown finial ring
    drawCircle(
        color = Color.White.copy(alpha = 0.25f),
        radius = domeR * 0.56f,
        center = Offset(center.x, center.y - domeR * 0.04f),
        style = Stroke(width = domeR * 0.10f),
    )
    // Glossy specular top highlight
    drawOval(
        color = Color.White.copy(alpha = 0.82f),
        topLeft = Offset(center.x - domeR * 0.44f, center.y - domeR * 0.52f),
        size = Size(domeR * 0.48f, domeR * 0.30f),
    )
}
