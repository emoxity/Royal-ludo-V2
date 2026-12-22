package com.example.game

/**
 * Exact 15x15 standard Ludo board geometry with 52 outer track squares,
 * 4 safe star/stop tiles + 4 safe start tiles, 5-square colored home stretches,
 * and 4 base yards.
 */
object BoardGeometry {

    const val BOARD_SIZE = 15

    /** Clockwise 52-square outer track starting at Red's exit square (13, 6) */
    val OUTER_TRACK: List<GridCoord> = listOf(
        // Red arm going UP (0..4)
        GridCoord(13, 6), // 0: RED START (safe)
        GridCoord(12, 6), // 1
        GridCoord(11, 6), // 2
        GridCoord(10, 6), // 3
        GridCoord(9, 6),  // 4
        // Green bottom row going LEFT (5..10)
        GridCoord(8, 5),  // 5
        GridCoord(8, 4),  // 6
        GridCoord(8, 3),  // 7
        GridCoord(8, 2),  // 8: STAR SAFE
        GridCoord(8, 1),  // 9
        GridCoord(8, 0),  // 10
        // Left edge turning UP (11..12)
        GridCoord(7, 0),  // 11: GREEN HOME ENTRANCE
        GridCoord(6, 0),  // 12
        // Green top row going RIGHT (13..17)
        GridCoord(6, 1),  // 13: GREEN START (safe)
        GridCoord(6, 2),  // 14
        GridCoord(6, 3),  // 15
        GridCoord(6, 4),  // 16
        GridCoord(6, 5),  // 17
        // Yellow left column going UP (18..23)
        GridCoord(5, 6),  // 18
        GridCoord(4, 6),  // 19
        GridCoord(3, 6),  // 20
        GridCoord(2, 6),  // 21: STAR SAFE
        GridCoord(1, 6),  // 22
        GridCoord(0, 6),  // 23
        // Top edge turning RIGHT (24..25)
        GridCoord(0, 7),  // 24: YELLOW HOME ENTRANCE
        GridCoord(0, 8),  // 25
        // Yellow right column going DOWN (26..30)
        GridCoord(1, 8),  // 26: YELLOW START (safe)
        GridCoord(2, 8),  // 27
        GridCoord(3, 8),  // 28
        GridCoord(4, 8),  // 29
        GridCoord(5, 8),  // 30
        // Blue top row going RIGHT (31..36)
        GridCoord(6, 9),  // 31
        GridCoord(6, 10), // 32
        GridCoord(6, 11), // 33
        GridCoord(6, 12), // 34: STAR SAFE
        GridCoord(6, 13), // 35
        GridCoord(6, 14), // 36
        // Right edge turning DOWN (37..38)
        GridCoord(7, 14), // 37: BLUE HOME ENTRANCE
        GridCoord(8, 14), // 38
        // Blue bottom row going LEFT (39..43)
        GridCoord(8, 13), // 39: BLUE START (safe)
        GridCoord(8, 12), // 40
        GridCoord(8, 11), // 41
        GridCoord(8, 10), // 42
        GridCoord(8, 9),  // 43
        // Red right column going DOWN (44..49)
        GridCoord(9, 8),  // 44
        GridCoord(10, 8), // 45
        GridCoord(11, 8), // 46
        GridCoord(12, 8), // 47: STAR SAFE
        GridCoord(13, 8), // 48
        GridCoord(14, 8), // 49
        // Bottom edge turning LEFT (50..51)
        GridCoord(14, 7), // 50: RED HOME ENTRANCE
        GridCoord(14, 6), // 51
    )

    /** 5 colored home-stretch squares (index 0..4 corresponds to progress 1..5) */
    val HOME_STRETCH: Map<PlayerColor, List<GridCoord>> = mapOf(
        PlayerColor.RED to listOf(
            GridCoord(13, 7),
            GridCoord(12, 7),
            GridCoord(11, 7),
            GridCoord(10, 7),
            GridCoord(9, 7),
        ),
        PlayerColor.GREEN to listOf(
            GridCoord(7, 1),
            GridCoord(7, 2),
            GridCoord(7, 3),
            GridCoord(7, 4),
            GridCoord(7, 5),
        ),
        PlayerColor.YELLOW to listOf(
            GridCoord(1, 7),
            GridCoord(2, 7),
            GridCoord(3, 7),
            GridCoord(4, 7),
            GridCoord(5, 7),
        ),
        PlayerColor.BLUE to listOf(
            GridCoord(7, 13),
            GridCoord(7, 12),
            GridCoord(7, 11),
            GridCoord(7, 10),
            GridCoord(7, 9),
        ),
    )

    /** Exact float positions inside each 6x6 corner yard for 4 resting tokens (in grid units) */
    val BASE_SLOTS: Map<PlayerColor, List<Pair<Float, Float>>> = mapOf(
        PlayerColor.RED to listOf(
            Pair(1.9f, 10.9f),
            Pair(4.1f, 10.9f),
            Pair(1.9f, 13.1f),
            Pair(4.1f, 13.1f),
        ),
        PlayerColor.GREEN to listOf(
            Pair(1.9f, 1.9f),
            Pair(4.1f, 1.9f),
            Pair(1.9f, 4.1f),
            Pair(4.1f, 4.1f),
        ),
        PlayerColor.YELLOW to listOf(
            Pair(10.9f, 1.9f),
            Pair(13.1f, 1.9f),
            Pair(10.9f, 4.1f),
            Pair(13.1f, 4.1f),
        ),
        PlayerColor.BLUE to listOf(
            Pair(10.9f, 10.9f),
            Pair(13.1f, 10.9f),
            Pair(10.9f, 13.1f),
            Pair(13.1f, 13.1f),
        ),
    )

    /** Finished token resting offsets inside each player's center home triangle (x=col, y=row) */
    val FINISH_SLOTS: Map<PlayerColor, List<Pair<Float, Float>>> = mapOf(
        PlayerColor.RED to listOf(
            Pair(6.95f, 8.62f),
            Pair(7.50f, 8.62f),
            Pair(8.05f, 8.62f),
            Pair(7.50f, 8.15f),
        ),
        PlayerColor.GREEN to listOf(
            Pair(6.38f, 6.95f),
            Pair(6.38f, 7.50f),
            Pair(6.38f, 8.05f),
            Pair(6.85f, 7.50f),
        ),
        PlayerColor.YELLOW to listOf(
            Pair(6.95f, 6.38f),
            Pair(7.50f, 6.38f),
            Pair(8.05f, 6.38f),
            Pair(7.50f, 6.85f),
        ),
        PlayerColor.BLUE to listOf(
            Pair(8.62f, 6.95f),
            Pair(8.62f, 7.50f),
            Pair(8.62f, 8.05f),
            Pair(8.15f, 7.50f),
        ),
    )

    /** Start squares (colored) and Star stop squares — all are Safe Squares (no capture, can split Jori) */
    val START_INDICES: Set<Int> = setOf(0, 13, 26, 39)
    val STAR_INDICES: Set<Int> = setOf(8, 21, 34, 47)
    val SAFE_INDICES: Set<Int> = START_INDICES + STAR_INDICES

    fun isSafeSquare(trackIndex: Int): Boolean = trackIndex in SAFE_INDICES

    fun startColorAt(trackIndex: Int): PlayerColor? = when (trackIndex) {
        0 -> PlayerColor.RED
        13 -> PlayerColor.GREEN
        26 -> PlayerColor.YELLOW
        39 -> PlayerColor.BLUE
        else -> null
    }

    /** Returns board coordinate (x = col center, y = row center) in 0..15 grid space */
    fun tokenGridPosition(token: Token): Pair<Float, Float>? = when (token.zone) {
        TokenZone.BASE -> BASE_SLOTS[token.owner]?.getOrNull(token.index)
        TokenZone.TRACK -> OUTER_TRACK.getOrNull(token.trackIndex)?.let {
            Pair(it.col + 0.5f, it.row + 0.5f)
        }
        TokenZone.HOME_STRETCH -> HOME_STRETCH[token.owner]?.getOrNull(token.progress - 1)?.let {
            Pair(it.col + 0.5f, it.row + 0.5f)
        }
        TokenZone.FINISHED -> FINISH_SLOTS[token.owner]?.getOrNull(token.index)
        TokenZone.HOSTAGE -> null
    }

    fun lockIconPosition(color: PlayerColor): Pair<Float, Float> {
        val firstHome = HOME_STRETCH[color]!!.first()
        return Pair(firstHome.col + 0.5f, firstHome.row + 0.5f)
    }

    /** A square key uniquely identifying a board cell where tokens stack/pair */
    fun squareKey(token: Token): String? = when (token.zone) {
        TokenZone.TRACK -> "T_${token.trackIndex}"
        TokenZone.HOME_STRETCH -> "H_${token.owner.name}_${token.progress}"
        else -> null
    }

    fun moveTargetGridPosition(option: MoveOption.MoveToken, owner: PlayerColor): Pair<Float, Float>? =
        when (option.targetZone) {
            TokenZone.TRACK -> OUTER_TRACK.getOrNull(option.targetTrackIndex)?.let {
                Pair(it.col + 0.5f, it.row + 0.5f)
            }
            TokenZone.HOME_STRETCH -> HOME_STRETCH[owner]?.getOrNull(option.targetProgress - 1)?.let {
                Pair(it.col + 0.5f, it.row + 0.5f)
            }
            TokenZone.FINISHED -> FINISH_SLOTS[owner]?.getOrNull(0)
            else -> null
        }
}
