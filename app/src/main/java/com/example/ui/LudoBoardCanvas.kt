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
        val framePad = boardFull * 0.048f
        val innerSize = boardFull - framePad * 2f
        val cell = innerSize / 15f
        val ox = framePad
        val oy = framePad

        // 1. Thick 3D carved wood & brushed metallic gold outer frame with corner ornaments & soft outer shadow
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
                startOwner != null -> startOwner.palette().light.copy(alpha = 0.65f)
                (coord.row + coord.col) % 2 == 0 -> Color(0xFFFFFFFF)
                else -> Color(0xFFF7EFE0)
            }
            val tileBottomColor = when {
                startOwner != null -> startOwner.palette().primary.copy(alpha = 0.72f)
                (coord.row + coord.col) % 2 == 0 -> Color(0xFFE7D8C0)
                else -> Color(0xFFD8C2A0)
            }
            drawBevelledTile(
                tl = tl,
                cell = cell,
                topColor = tileTopColor,
                bottomColor = tileBottomColor,
                borderHighlight = if (startOwner != null) BrassGoldBright.copy(alpha = 0.65f) else WalnutBorder.copy(alpha = 0.36f),
            )

            val c = Offset(tl.x + cell * 0.5f, tl.y + cell * 0.5f)
            if (startOwner != null) {
                // Carved glossy medallion + clean directional entry arrow showing track direction
                drawCircle(
                    color = MahoganyDark.copy(alpha = 0.34f),
                    radius = cell * 0.37f,
                    center = Offset(c.x + cell * 0.03f, c.y + cell * 0.04f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(startOwner.palette().light, startOwner.palette().primary, startOwner.palette().dark),
                        center = Offset(c.x - cell * 0.1f, c.y - cell * 0.1f),
                        radius = cell * 0.5f,
                    ),
                    radius = cell * 0.35f,
                    center = c,
                )
                drawCircle(
                    color = BrassGoldBright,
                    radius = cell * 0.35f,
                    center = c,
                    style = Stroke(width = cell * 0.055f),
                )
                drawCarvedStartArrow(center = c, owner = startOwner, cell = cell)
            } else if (isStar) {
                // Crisp metallic gold sun/star Safe Stop medallion with deep recessed halo
                drawCircle(
                    color = MahoganyDark.copy(alpha = 0.30f),
                    radius = cell * 0.40f,
                    center = Offset(c.x + cell * 0.03f, c.y + cell * 0.04f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xFF4F2F18), Color(0xFF2B170B)),
                    ),
                    radius = cell * 0.38f,
                    center = c,
                )
                drawCircle(
                    color = BrassGoldBright.copy(alpha = 0.9f),
                    radius = cell * 0.38f,
                    center = c,
                    style = Stroke(width = cell * 0.05f),
                )
                drawStarShape3D(
                    center = c,
                    outerR = cell * 0.30f,
                    innerR = cell * 0.135f,
                    points = 8,
                    fill = BrassGold,
                    highlight = Color(0xFFFFF4C2),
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
                // Tall sculpted pawns standing proudly out of their recessed round sockets
                val r = if (tok.zone == TokenZone.BASE) cell * 0.45f else cell * 0.245f
                renderGroups.add(
                    RenderedTokenGroup(
                        tokens = listOf(tok),
                        owner = tok.owner,
                        isJori = false,
                        center = Offset(center.x, if (tok.zone == TokenZone.BASE) center.y - cell * 0.20f else center.y - cell * 0.06f),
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
                1 -> 0.42f
                2 -> 0.34f
                3 -> 0.29f
                else -> 0.26f
            }

            units.forEachIndexed { idx, (toks, isJori) ->
                val off = offsets.getOrElse(idx) { Offset.Zero }
                val isLegal = toks.any { it.id in legalTokenIds }
                renderGroups.add(
                    RenderedTokenGroup(
                        tokens = toks,
                        owner = toks.first().owner,
                        isJori = isJori,
                        center = Offset(cellCenter.x + off.x, cellCenter.y + off.y - cell * 0.19f),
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
            val arcLift = sin(f * PI).toFloat() * cell * 0.72f
            val pawnRadius = cell * 0.50f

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
    val corner = CornerRadius(fullSize * 0.040f, fullSize * 0.040f)

    // 1. Deep multi-layer outer cast shadow elevating the entire wooden board above the burgundy velvet
    drawRoundRect(
        color = Color(0xFF0A0205).copy(alpha = 0.56f),
        topLeft = Offset(0f, 13f),
        size = Size(fullSize, fullSize),
        cornerRadius = CornerRadius(fullSize * 0.048f, fullSize * 0.048f),
    )
    drawRoundRect(
        color = Color(0xFF120408).copy(alpha = 0.85f),
        topLeft = Offset(0f, 7f),
        size = Size(fullSize, fullSize - 2f),
        cornerRadius = corner,
    )

    // 2. Thick lower carved wood extrusion edge (creates heavy tangible board slab)
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF3E1E10), Color(0xFF1E0C06)),
            startY = fullSize * 0.7f,
            endY = fullSize,
        ),
        topLeft = Offset(0f, 4f),
        size = Size(fullSize, fullSize - 4f),
        cornerRadius = corner,
    )

    // 3. Carved mahogany / walnut main frame body with angled warm studio bevel
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF7B4326), // Warm sunlit upper-left bevel
                Color(0xFF562B16),
                Color(0xFF3A1B0D),
                Color(0xFF220E06), // Deep shaded bottom-right bevel
            ),
            start = Offset.Zero,
            end = Offset(fullSize, fullSize - 5f),
        ),
        topLeft = Offset.Zero,
        size = Size(fullSize, fullSize - 6f),
        cornerRadius = corner,
    )

    // Subtle rich wood grain striations along top/bottom rails
    for (i in 1..16) {
        val y = (fullSize - 6f) * (i / 17f)
        drawLine(
            color = BrassGoldBright.copy(alpha = if (i % 2 == 0) 0.055f else 0.028f),
            start = Offset(4f, y),
            end = Offset(fullSize - 4f, y + fullSize * 0.012f),
            strokeWidth = 2.0f,
        )
    }

    // 4. Outer & inner brushed metallic gold trim moldings
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFFFFF2C2), BrassGoldBright, BrassGold, BrassGoldDeep, BrassGold),
            start = Offset.Zero,
            end = Offset(fullSize, fullSize - 6f),
        ),
        topLeft = Offset(1.5f, 1.5f),
        size = Size(fullSize - 3f, fullSize - 9f),
        cornerRadius = corner,
        style = Stroke(width = framePad * 0.14f),
    )

    val midBevel = framePad * 0.72f
    drawRoundRect(
        color = MahoganyDark.copy(alpha = 0.65f),
        topLeft = Offset(midBevel - 1f, midBevel - 1f),
        size = Size(fullSize - midBevel * 2f + 2f, fullSize - midBevel * 2f - 4f),
        cornerRadius = CornerRadius(fullSize * 0.02f, fullSize * 0.02f),
        style = Stroke(width = framePad * 0.12f),
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(BrassGoldBright, BrassGold, BrassGoldDeep),
            start = Offset(midBevel, midBevel),
            end = Offset(fullSize - midBevel, fullSize - midBevel),
        ),
        topLeft = Offset(midBevel, midBevel),
        size = Size(fullSize - midBevel * 2f, fullSize - midBevel * 2f - 6f),
        cornerRadius = CornerRadius(fullSize * 0.02f, fullSize * 0.02f),
        style = Stroke(width = framePad * 0.11f),
    )

    // 5. Ornate solid brushed-gold corner plates (chamfered metallic L-shields)
    val plateLen = framePad * 2.25f
    val plateThick = framePad * 0.66f
    val pBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFF4C8), BrassGoldBright, BrassGold, BrassGoldDeep),
        start = Offset.Zero,
        end = Offset(fullSize, fullSize),
    )
    fun drawCornerPlate(cornerX: Float, cornerY: Float, sx: Float, sy: Float) {
        val path = Path().apply {
            moveTo(cornerX, cornerY)
            lineTo(cornerX + sx * plateLen, cornerY)
            lineTo(cornerX + sx * (plateLen - plateThick * 0.35f), cornerY + sy * plateThick)
            lineTo(cornerX + sx * plateThick, cornerY + sy * plateThick)
            lineTo(cornerX + sx * plateThick, cornerY + sy * (plateLen - plateThick * 0.35f))
            lineTo(cornerX, cornerY + sy * plateLen)
            close()
        }
        drawPath(path, brush = pBrush)
        drawPath(path, color = BrassGoldDeep.copy(alpha = 0.85f), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
    }
    drawCornerPlate(1f, 1f, 1f, 1f)
    drawCornerPlate(fullSize - 1f, 1f, -1f, 1f)
    drawCornerPlate(1f, fullSize - 7f, 1f, -1f)
    drawCornerPlate(fullSize - 1f, fullSize - 7f, -1f, -1f)

    // 6. Raised 3D brass dome rivets on corner plates + side midpoints
    val rivetR = framePad * 0.19f
    val cInset = framePad * 0.34f
    val sideOff = framePad * 1.48f
    val mid = fullSize * 0.5f
    val rivets = listOf(
        // Main corner domes
        Offset(cInset, cInset),
        Offset(fullSize - cInset, cInset),
        Offset(cInset, fullSize - 6f - cInset),
        Offset(fullSize - cInset, fullSize - 6f - cInset),
        // Secondary corner plate wing studs
        Offset(sideOff, cInset),
        Offset(cInset, sideOff),
        Offset(fullSize - sideOff, cInset),
        Offset(fullSize - cInset, sideOff),
        Offset(sideOff, fullSize - 6f - cInset),
        Offset(cInset, fullSize - 6f - sideOff),
        Offset(fullSize - sideOff, fullSize - 6f - cInset),
        Offset(fullSize - cInset, fullSize - 6f - sideOff),
        // Rail midpoint ornaments
        Offset(mid, framePad * 0.42f),
        Offset(mid, fullSize - 6f - framePad * 0.42f),
        Offset(framePad * 0.42f, mid - 3f),
        Offset(fullSize - framePad * 0.42f, mid - 3f),
    )
    rivets.forEachIndexed { idx, center ->
        val r = when {
            idx < 4 -> rivetR * 1.15f
            idx >= 12 -> rivetR * 0.92f
            else -> rivetR * 0.65f
        }
        drawCircle(color = MahoganyDark.copy(alpha = 0.72f), radius = r * 1.24f, center = Offset(center.x + 1.0f, center.y + 1.4f))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFF8DC), BrassGoldBright, BrassGold, BrassGoldDeep),
                center = Offset(center.x - r * 0.28f, center.y - r * 0.30f),
                radius = r * 1.4f,
            ),
            radius = r,
            center = center,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.90f),
            radius = r * 0.24f,
            center = Offset(center.x - r * 0.26f, center.y - r * 0.28f),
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
    // Deep recessed mortar bed behind raised stone tile
    drawRect(
        color = Color(0xFF422819).copy(alpha = 0.42f),
        topLeft = tl,
        size = Size(cell, cell),
    )

    val g = (cell * 0.045f).coerceAtLeast(1.0f)
    val cr = CornerRadius(cell * 0.13f, cell * 0.13f)
    val innerTL = Offset(tl.x + g, tl.y + g)
    val innerSz = Size(cell - g * 2f, cell - g * 2f)

    // Raised glossy 3D stone/enamel block face
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(topColor, bottomColor),
            start = innerTL,
            end = Offset(innerTL.x + innerSz.width, innerTL.y + innerSz.height),
        ),
        topLeft = innerTL,
        size = innerSz,
        cornerRadius = cr,
    )
    // Glossy diagonal specular highlight along top-left edge
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = 0.58f), Color.Transparent),
            start = innerTL,
            end = Offset(innerTL.x + innerSz.width * 0.65f, innerTL.y + innerSz.height * 0.55f),
        ),
        topLeft = Offset(innerTL.x + 1f, innerTL.y + 1f),
        size = Size(innerSz.width - 2f, innerSz.height - 2f),
        cornerRadius = cr,
    )
    // Bottom-right inner bevel shadow
    drawRoundRect(
        color = borderHighlight,
        topLeft = innerTL,
        size = innerSz,
        cornerRadius = cr,
        style = Stroke(width = (cell * 0.032f).coerceAtLeast(0.8f)),
    )
    // Crisp top-left bevel glint line
    drawLine(
        Color.White.copy(alpha = 0.72f),
        Offset(innerTL.x + cell * 0.12f, innerTL.y + 1.0f),
        Offset(innerTL.x + innerSz.width - cell * 0.12f, innerTL.y + 1.0f),
        strokeWidth = (cell * 0.045f).coerceAtLeast(1.0f),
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

    // Recessed 3D royal tray with subtle jewel-velvet interior shading & thin golden filigree trim
    val innerPad = cell * 0.78f
    val innerTL = Offset(tl.x + innerPad, tl.y + innerPad)
    val innerSz = yardSize - innerPad * 2f
    val trayCorner = CornerRadius(cell * 0.50f, cell * 0.50f)

    // Outer recessed lip drop shadow inside yard wall
    drawRoundRect(
        color = MahoganyDark.copy(alpha = 0.56f),
        topLeft = Offset(innerTL.x + cell * 0.03f, innerTL.y + cell * 0.05f),
        size = Size(innerSz, innerSz),
        cornerRadius = trayCorner,
    )
    // Softly shaded recessed velvet/enamel tray harmonized to player's jewel color (no flat white slab!)
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF6ECDA),
                pal.tint.copy(alpha = 0.92f),
                pal.primary.copy(alpha = 0.48f),
            ),
            center = Offset(innerTL.x + innerSz * 0.46f, innerTL.y + innerSz * 0.42f),
            radius = innerSz * 0.85f,
        ),
        topLeft = innerTL,
        size = Size(innerSz, innerSz),
        cornerRadius = trayCorner,
    )
    // Subtle inner ambient occlusion shadow along top & left rim to look genuinely sunken
    drawRoundRect(
        color = MahoganyDark.copy(alpha = 0.24f),
        topLeft = Offset(innerTL.x + cell * 0.06f, innerTL.y + cell * 0.06f),
        size = Size(innerSz - cell * 0.12f, innerSz - cell * 0.12f),
        cornerRadius = CornerRadius(cell * 0.44f, cell * 0.44f),
        style = Stroke(width = cell * 0.14f),
    )
    // Brushed metallic gold outer tray bezel
    drawRoundRect(
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFF4C2), BrassGoldBright, BrassGold, BrassGoldDeep),
            start = innerTL,
            end = Offset(innerTL.x + innerSz, innerTL.y + innerSz),
        ),
        topLeft = innerTL,
        size = Size(innerSz, innerSz),
        cornerRadius = trayCorner,
        style = Stroke(width = cell * 0.09f),
    )
    // Thin delicate inner golden filigree line + 4 corner diamond flourishes
    val filiPad = cell * 0.22f
    val fTL = Offset(innerTL.x + filiPad, innerTL.y + filiPad)
    val fSz = innerSz - filiPad * 2f
    drawRoundRect(
        color = BrassGold.copy(alpha = 0.65f),
        topLeft = fTL,
        size = Size(fSz, fSz),
        cornerRadius = CornerRadius(cell * 0.34f, cell * 0.34f),
        style = Stroke(width = cell * 0.032f),
    )
    val dR = cell * 0.12f
    listOf(
        Offset(fTL.x + cell * 0.12f, fTL.y + cell * 0.12f),
        Offset(fTL.x + fSz - cell * 0.12f, fTL.y + cell * 0.12f),
        Offset(fTL.x + cell * 0.12f, fTL.y + fSz - cell * 0.12f),
        Offset(fTL.x + fSz - cell * 0.12f, fTL.y + fSz - cell * 0.12f),
    ).forEach { dc ->
        val dp = Path().apply {
            moveTo(dc.x, dc.y - dR)
            lineTo(dc.x + dR, dc.y)
            lineTo(dc.x, dc.y + dR)
            lineTo(dc.x - dR, dc.y)
            close()
        }
        drawPath(dp, color = BrassGoldBright.copy(alpha = 0.85f))
    }

    // 4 softly shaded recessed 3D round sockets with brushed gold rim
    BoardGeometry.BASE_SLOTS[color]?.forEach { (gx, gy) ->
        val c = Offset(ox + gx * cell, oy + gy * cell)
        // Soft sunken outer well shadow
        drawCircle(
            color = MahoganyDark.copy(alpha = 0.34f),
            radius = cell * 0.61f,
            center = Offset(c.x + cell * 0.02f, c.y + cell * 0.04f),
        )
        // Thin metallic brushed gold socket rim
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFF4C2), BrassGoldBright, BrassGold, BrassGoldDeep),
                start = Offset(c.x - cell * 0.56f, c.y - cell * 0.56f),
                end = Offset(c.x + cell * 0.56f, c.y + cell * 0.56f),
            ),
            radius = cell * 0.59f,
            center = c,
        )
        // Softly shaded velvet inner socket cushion matching player's royal jewel hue
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    pal.dark.copy(alpha = 0.88f),
                    pal.primary.copy(alpha = 0.82f),
                    pal.light.copy(alpha = 0.36f),
                ),
                center = Offset(c.x - cell * 0.05f, c.y - cell * 0.07f),
                radius = cell * 0.54f,
            ),
            radius = cell * 0.50f,
            center = c,
        )
        // Subtle inner shadow arc inside top-left edge for deep recessed socket feel
        drawArc(
            color = MahoganyDark.copy(alpha = 0.45f),
            startAngle = 195f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(c.x - cell * 0.48f, c.y - cell * 0.48f),
            size = Size(cell * 0.96f, cell * 0.96f),
            style = Stroke(width = cell * 0.06f),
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

    // Raised faceted 3D pyramid slopes (each slope has a brighter sunlit facet & deeper shaded facet)
    drawPyramidSlope3D(Offset(left, bottom), Offset(right, bottom), center, PlayerColor.RED, lightLeft = true)
    drawPyramidSlope3D(Offset(left, top), Offset(left, bottom), center, PlayerColor.GREEN, lightLeft = true)
    drawPyramidSlope3D(Offset(left, top), Offset(right, top), center, PlayerColor.YELLOW, lightLeft = true)
    drawPyramidSlope3D(Offset(right, top), Offset(right, bottom), center, PlayerColor.BLUE, lightLeft = false)

    // Raised gleaming metallic gold pyramid diagonal ridges & border frame
    drawLine(Color(0xFFFFF4C2), Offset(left, top), Offset(right, bottom), strokeWidth = cell * 0.08f)
    drawLine(Color(0xFFFFF4C2), Offset(right, top), Offset(left, bottom), strokeWidth = cell * 0.08f)
    drawLine(BrassGoldDeep, Offset(left, top + 1.5f), Offset(right, bottom + 1.5f), strokeWidth = cell * 0.03f)
    drawLine(BrassGoldDeep, Offset(right, top + 1.5f), Offset(left, bottom + 1.5f), strokeWidth = cell * 0.03f)
    drawRect(
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFF4C2), BrassGoldBright, BrassGold, BrassGoldDeep),
            start = Offset(left, top),
            end = Offset(right, bottom),
        ),
        topLeft = Offset(left, top),
        size = Size(sz, sz),
        style = Stroke(width = cell * 0.11f),
    )

    // Gleaming raised 3D golden gem/emblem right at the peak of the pyramid
    drawCircle(color = MahoganyDark.copy(alpha = 0.58f), radius = cell * 0.54f, center = Offset(center.x + 2.5f, center.y + 4f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF9DA), BrassGoldBright, BrassGold, BrassGoldDeep),
            center = Offset(center.x - cell * 0.14f, center.y - cell * 0.16f),
            radius = cell * 0.68f,
        ),
        radius = cell * 0.50f,
        center = center,
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.7f),
        radius = cell * 0.44f,
        center = center,
        style = Stroke(width = cell * 0.035f),
    )
    // Faceted radiant royal ruby-gold jewel star center
    drawStarShape3D(
        center = center,
        outerR = cell * 0.34f,
        innerR = cell * 0.14f,
        points = 8,
        fill = Color(0xFFB71C1C),
        highlight = Color(0xFFFF8A80),
        stroke = Color(0xFFFFF2B2),
    )
    // Tiny peak sparkling diamond glint
    drawCircle(
        color = Color.White.copy(alpha = 0.94f),
        radius = cell * 0.075f,
        center = Offset(center.x - cell * 0.10f, center.y - cell * 0.10f),
    )
}

private fun DrawScope.drawPyramidSlope3D(
    p1: Offset,
    p2: Offset,
    apex: Offset,
    color: PlayerColor,
    lightLeft: Boolean,
) {
    val pal = color.palette()
    val mid = Offset((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f)
    val f1 = Path().apply {
        moveTo(p1.x, p1.y)
        lineTo(mid.x, mid.y)
        lineTo(apex.x, apex.y)
        close()
    }
    val f2 = Path().apply {
        moveTo(mid.x, mid.y)
        lineTo(p2.x, p2.y)
        lineTo(apex.x, apex.y)
        close()
    }
    drawPath(
        path = f1,
        brush = Brush.linearGradient(
            colors = if (lightLeft) listOf(pal.light, pal.primary) else listOf(pal.primary, pal.dark),
            start = p1,
            end = apex,
        ),
    )
    drawPath(
        path = f2,
        brush = Brush.linearGradient(
            colors = if (lightLeft) listOf(pal.primary, pal.dark) else listOf(pal.dark, Color(0xFF0A1424)),
            start = mid,
            end = apex,
        ),
    )
    // Subtle sunlit ridge line down center of slope
    drawLine(
        color = Color.White.copy(alpha = 0.24f),
        start = mid,
        end = apex,
        strokeWidth = 1.6f,
    )
}

private fun DrawScope.drawCarvedStartArrow(center: Offset, owner: PlayerColor, cell: Float) {
    val r = cell * 0.19f
    val path = when (owner) {
        PlayerColor.GREEN -> Path().apply {
            moveTo(center.x + r, center.y)
            lineTo(center.x - r * 0.7f, center.y - r * 0.85f)
            lineTo(center.x - r * 0.35f, center.y)
            lineTo(center.x - r * 0.7f, center.y + r * 0.85f)
            close()
        }
        PlayerColor.YELLOW -> Path().apply {
            moveTo(center.x, center.y + r)
            lineTo(center.x - r * 0.85f, center.y - r * 0.7f)
            lineTo(center.x, center.y - r * 0.35f)
            lineTo(center.x + r * 0.85f, center.y - r * 0.7f)
            close()
        }
        PlayerColor.BLUE -> Path().apply {
            moveTo(center.x - r, center.y)
            lineTo(center.x + r * 0.7f, center.y - r * 0.85f)
            lineTo(center.x + r * 0.35f, center.y)
            lineTo(center.x + r * 0.7f, center.y + r * 0.85f)
            close()
        }
        PlayerColor.RED -> Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x - r * 0.85f, center.y + r * 0.7f)
            lineTo(center.x, center.y + r * 0.35f)
            lineTo(center.x + r * 0.85f, center.y + r * 0.7f)
            close()
        }
    }
    drawPath(path, color = Color(0xFFFFF4C2))
    drawPath(path, color = MahoganyDark.copy(alpha = 0.55f), style = Stroke(width = cell * 0.025f, join = StrokeJoin.Round))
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
    val baseY = c.y + r * 0.56f

    // Warm pulsing golden glowing halo under the BASE of legal movable tokens
    if (group.isLegal) {
        val haloW = r * (2.35f + 0.38f * pulse)
        val haloH = r * (1.12f + 0.18f * pulse)
        drawOval(
            color = BrassGoldBright.copy(alpha = 0.28f + 0.42f * pulse),
            topLeft = Offset(c.x - haloW / 2f, baseY - haloH * 0.45f),
            size = Size(haloW, haloH),
        )
        drawOval(
            color = Color.White.copy(alpha = 0.88f),
            topLeft = Offset(c.x - r * (1.06f + 0.10f * pulse), baseY - r * (0.46f + 0.05f * pulse)),
            size = Size(r * (2.12f + 0.20f * pulse), r * (0.86f + 0.08f * pulse)),
            style = Stroke(width = r * 0.16f),
        )
    } else if (isPostKillLocked) {
        drawOval(
            color = MahoganyDark.copy(alpha = 0.78f),
            topLeft = Offset(c.x - r * 1.05f, baseY - r * 0.46f),
            size = Size(r * 2.1f, r * 0.88f),
            style = Stroke(width = r * 0.15f),
        )
    }

    if (group.isJori) {
        // Subtle golden glowing ring locked underneath paired Jori pawns
        val ringW = r * 2.55f
        val ringH = r * 1.15f
        drawOval(
            color = BrassGoldBright.copy(alpha = 0.28f + 0.18f * pulse),
            topLeft = Offset(c.x - ringW / 2f, baseY - ringH * 0.45f),
            size = Size(ringW, ringH),
        )
        drawOval(
            color = BrassGoldBright,
            topLeft = Offset(c.x - r * 1.16f, baseY - r * 0.42f),
            size = Size(r * 2.32f, r * 0.82f),
            style = Stroke(width = r * 0.14f),
        )
        // Side-by-side overlapping miniature 3D royal pawns locked together
        val leftPawn = Offset(c.x - r * 0.44f, c.y + r * 0.08f)
        val rightPawn = Offset(c.x + r * 0.44f, c.y - r * 0.02f)
        drawSinglePawn3D(center = leftPawn, radius = r * 0.80f, pal = pal, isDoubleRim = true)
        drawSinglePawn3D(center = rightPawn, radius = r * 0.82f, pal = pal, isDoubleRim = true)
        drawJoriBadge3D(center = c, radius = r, textMeasurer = textMeasurer)
    } else {
        drawSinglePawn3D(center = c, radius = r, pal = pal, isDoubleRim = false)
    }

    if (isPostKillLocked) {
        val badgeCenter = Offset(c.x + r * 0.72f, c.y - r * 0.78f)
        drawCircle(color = MahoganyDark, radius = r * 0.46f, center = badgeCenter)
        drawCircle(color = BrassGold, radius = r * 0.46f, center = badgeCenter, style = Stroke(width = r * 0.1f))
        drawRoundRect(
            color = BrassGoldBright,
            topLeft = Offset(badgeCenter.x - r * 0.21f, badgeCenter.y - r * 0.06f),
            size = Size(r * 0.42f, r * 0.30f),
            cornerRadius = CornerRadius(r * 0.06f, r * 0.06f),
        )
        drawArc(
            color = BrassGoldBright,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(badgeCenter.x - r * 0.14f, badgeCenter.y - r * 0.27f),
            size = Size(r * 0.28f, r * 0.22f),
            style = Stroke(width = r * 0.09f),
        )
    }
}

private fun DrawScope.drawJoriBadge3D(
    center: Offset,
    radius: Float,
    textMeasurer: TextMeasurer,
) {
    val badgeW = radius * 1.54f
    val badgeH = radius * 0.84f
    val badgeCenter = Offset(center.x, center.y + radius * 0.68f)
    drawRoundRect(
        color = MahoganyDark.copy(alpha = 0.72f),
        topLeft = Offset(badgeCenter.x - badgeW / 2f + 1.2f, badgeCenter.y - badgeH / 2f + 1.8f),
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
            fontSize = (radius * 0.58f).coerceAtLeast(8.5f).sp,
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

/**
 * Classic 3D Royal Ludo Pawn / Pin:
 * - Soft dark elliptical drop shadow under the base
 * - Wide rounded oval pedestal base with rich 3D thickness
 * - Smooth tapered curved neck/body via cubic Bezier paths
 * - Metallic golden/white collar ring
 * - Glossy spherical crown head with top-left curved specular shine
 */
private fun DrawScope.drawSinglePawn3D(
    center: Offset,
    radius: Float,
    pal: PlayerPalette,
    isDoubleRim: Boolean,
) {
    val cx = center.x
    // Tall, sculpted classic 3D Chess / Royal Ludo Pawn proportions!
    val baseY = center.y + radius * 0.72f
    val upperBaseY = center.y + radius * 0.46f
    val waistY = center.y - radius * 0.10f
    val collarY = center.y - radius * 0.28f
    val headR = radius * 0.46f
    val headCenter = Offset(cx, collarY - headR * 0.86f)

    val baseW = radius * 0.78f
    val baseH = radius * 0.29f
    val upperBaseW = radius * 0.62f
    val upperBaseH = radius * 0.22f
    val neckW = radius * 0.22f
    val rimColor = if (isDoubleRim) BrassGoldBright else Color(0xFFFFF4D6).copy(alpha = 0.72f)

    // 1. Soft angled cast drop shadow falling diagonally down-right onto the board tiles
    val castShadow = Path().apply {
        moveTo(cx - baseW * 0.7f, baseY + baseH * 0.25f)
        lineTo(cx + baseW * 0.85f + radius * 0.68f, baseY + radius * 0.30f)
        cubicTo(
            cx + baseW * 1.15f + radius * 0.78f, baseY + radius * 0.05f,
            cx + baseW * 0.85f + radius * 0.42f, baseY - baseH * 0.55f,
            cx + baseW * 0.2f, baseY - baseH * 0.1f,
        )
        close()
    }
    drawPath(castShadow, color = Color(0xFF0A0303).copy(alpha = 0.34f))
    // Tight dark contact shadow directly under base rim
    drawOval(
        color = Color(0xFF0A0303).copy(alpha = 0.58f),
        topLeft = Offset(cx - baseW * 0.98f + radius * 0.06f, baseY - baseH * 0.26f + radius * 0.10f),
        size = Size(baseW * 1.96f, baseH * 1.56f),
    )

    // 2. Tier 1: Wide lower circular pedestal base (3D turned lacquer)
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(pal.dark, Color(0xFF140705)),
            startY = baseY - baseH * 0.2f,
            endY = baseY + baseH * 1.15f,
        ),
        topLeft = Offset(cx - baseW, baseY - baseH * 0.30f),
        size = Size(baseW * 2f, baseH * 1.48f),
    )
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(pal.light, pal.primary, pal.dark),
            start = Offset(cx - baseW, baseY - baseH),
            end = Offset(cx + baseW, baseY + baseH),
        ),
        topLeft = Offset(cx - baseW, baseY - baseH * 0.52f),
        size = Size(baseW * 2f, baseH * 1.24f),
    )
    drawArc(
        color = BrassGoldBright.copy(alpha = 0.72f),
        startAngle = 12f,
        sweepAngle = 156f,
        useCenter = false,
        topLeft = Offset(cx - baseW * 0.96f, baseY - baseH * 0.38f),
        size = Size(baseW * 1.92f, baseH * 1.10f),
        style = Stroke(width = radius * 0.055f, cap = StrokeCap.Round),
    )

    // 3. Tier 2: Stepped upper circular collar/ledge resting on the base
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(pal.light, pal.primary, pal.dark),
            start = Offset(cx - upperBaseW, upperBaseY - upperBaseH),
            end = Offset(cx + upperBaseW, upperBaseY + upperBaseH),
        ),
        topLeft = Offset(cx - upperBaseW, upperBaseY - upperBaseH * 0.45f),
        size = Size(upperBaseW * 2f, upperBaseH * 1.45f),
    )

    // 4. Gracefully curved, tall, waisted sculpted body rising from stepped base to narrow neck
    val bodyPath = Path().apply {
        moveTo(cx - upperBaseW * 0.92f, upperBaseY + upperBaseH * 0.16f)
        // Curved bottom meeting tier 2 cleanly
        cubicTo(
            cx - upperBaseW * 0.8f, upperBaseY + upperBaseH * 0.92f,
            cx + upperBaseW * 0.8f, upperBaseY + upperBaseH * 0.92f,
            cx + upperBaseW * 0.92f, upperBaseY + upperBaseH * 0.16f,
        )
        // Deep graceful concave inward curve sweeping up right side to slender waist/neck
        cubicTo(
            cx + upperBaseW * 0.56f, upperBaseY - radius * 0.24f,
            cx + neckW * 1.18f, waistY,
            cx + neckW, collarY,
        )
        lineTo(cx - neckW, collarY)
        // Mirror concave inward curve flowing down left side
        cubicTo(
            cx - neckW * 1.18f, waistY,
            cx - upperBaseW * 0.56f, upperBaseY - radius * 0.24f,
            cx - upperBaseW * 0.92f, upperBaseY + upperBaseH * 0.16f,
        )
        close()
    }
    drawPath(
        path = bodyPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                pal.light,
                Color.White.copy(alpha = 0.72f),
                pal.primary,
                pal.dark,
                Color(0xFF150806).copy(alpha = 0.85f),
            ),
            startX = cx - upperBaseW,
            endX = cx + upperBaseW,
        ),
    )
    // Glossy left-side specular curve along the slender body
    val bodyHighlight = Path().apply {
        moveTo(cx - upperBaseW * 0.48f, upperBaseY + upperBaseH * 0.10f)
        cubicTo(
            cx - upperBaseW * 0.28f, upperBaseY - radius * 0.26f,
            cx - neckW * 0.72f, waistY,
            cx - neckW * 0.42f, collarY + radius * 0.04f,
        )
    }
    drawPath(
        path = bodyHighlight,
        color = Color.White.copy(alpha = 0.56f),
        style = Stroke(width = radius * 0.105f, cap = StrokeCap.Round),
    )
    drawPath(
        path = bodyPath,
        color = rimColor,
        style = Stroke(width = radius * (if (isDoubleRim) 0.085f else 0.048f), join = StrokeJoin.Round),
    )

    // 5. Flared sculpted royal brass-gold neck collar ring
    val collarW = radius * 0.46f
    val collarH = radius * 0.15f
    drawOval(
        color = MahoganyDark.copy(alpha = 0.45f),
        topLeft = Offset(cx - collarW, collarY - collarH * 0.18f + 1.4f),
        size = Size(collarW * 2f, collarH * 1.42f),
    )
    drawOval(
        brush = Brush.horizontalGradient(
            colors = listOf(BrassGoldDeep, BrassGoldBright, Color(0xFFFFF8DC), BrassGold, BrassGoldDeep),
            startX = cx - collarW,
            endX = cx + collarW,
        ),
        topLeft = Offset(cx - collarW, collarY - collarH * 0.42f),
        size = Size(collarW * 2f, collarH * 1.42f),
    )
    drawOval(
        color = Color.White.copy(alpha = 0.50f),
        topLeft = Offset(cx - collarW, collarY - collarH * 0.42f),
        size = Size(collarW * 2f, collarH * 1.42f),
        style = Stroke(width = radius * 0.032f),
    )

    // 6. Proud, large glossy spherical head/crown perched cleanly above the collar
    drawCircle(
        color = MahoganyDark.copy(alpha = 0.30f),
        radius = headR * 1.02f,
        center = Offset(headCenter.x + radius * 0.06f, headCenter.y + radius * 0.08f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.98f),
                pal.light,
                pal.primary,
                pal.dark,
                Color(0xFF140705),
            ),
            center = Offset(headCenter.x - headR * 0.36f, headCenter.y - headR * 0.36f),
            radius = headR * 1.62f,
        ),
        radius = headR,
        center = headCenter,
    )
    // Subtle warm bounce-light crescent on lower-right side of head sphere
    drawArc(
        color = pal.light.copy(alpha = 0.42f),
        startAngle = 25f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(headCenter.x - headR * 0.86f, headCenter.y - headR * 0.86f),
        size = Size(headR * 1.72f, headR * 1.72f),
        style = Stroke(width = headR * 0.14f, cap = StrokeCap.Round),
    )
    // Crisp sleek rim border on crown
    drawCircle(
        color = rimColor,
        radius = headR,
        center = headCenter,
        style = Stroke(width = radius * (if (isDoubleRim) 0.085f else 0.045f)),
    )
    // Bright curved white glossy shine mark on top-left of pawn sphere
    drawArc(
        color = Color.White.copy(alpha = 0.96f),
        startAngle = 198f,
        sweepAngle = 74f,
        useCenter = false,
        topLeft = Offset(headCenter.x - headR * 0.72f, headCenter.y - headR * 0.72f),
        size = Size(headR * 1.04f, headR * 1.04f),
        style = Stroke(width = headR * 0.22f, cap = StrokeCap.Round),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.90f),
        radius = headR * 0.11f,
        center = Offset(headCenter.x - headR * 0.42f, headCenter.y - headR * 0.14f),
    )
}
