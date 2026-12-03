package com.chess.overlay

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import kotlin.math.abs

data class CellPos(val r: Int, val c: Int)

data class MoveHint(
    val from: CellPos,
    val to: CellPos,
    val tag: String,
    val score: Int
)

data class EngineAnalysis(
    val brilliantMove: MoveHint?,
    val attackMove: MoveHint?,
    val defenseMove: MoveHint?
)

class BrilliantEngine {

    private val pieceValues = mapOf(
        'P' to 100, 'N' to 320, 'B' to 335, 'R' to 500, 'Q' to 920, 'K' to 20000
    )

    fun analyzeFrame(frame: Bitmap, boardRect: RectF): EngineAnalysis {
        val grid = extractOccupancyGrid(frame, boardRect)
        val candidates = generateCandidateMoves(grid)
        if (candidates.isEmpty()) {
            return EngineAnalysis(null, null, null)
        }

        val scored = candidates.map { mv ->
            val score = scoreMove(grid, mv)
            mv.copy(score = score)
        }.sortedByDescending { it.score }

        val best = scored.first()
        val brilliant = best.copy(tag = "BRILLIANT")
        val attack = scored.firstOrNull { it.to.r <= 3 }?.copy(tag = "ATTACK") ?: best.copy(tag = "ATTACK")
        val defense = scored.firstOrNull { it.to.r >= 4 || it != best }?.copy(tag = "DEFENSE")
            ?: best.copy(tag = "DEFENSE")

        return EngineAnalysis(
            brilliantMove = brilliant,
            attackMove = attack,
            defenseMove = defense
        )
    }

    private fun extractOccupancyGrid(bmp: Bitmap, rect: RectF): Array<CharArray> {
        val grid = Array(8) { CharArray(8) { '.' } }
        val cellW = rect.width() / 8f
        val cellH = rect.height() / 8f

        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val cx = (rect.left + (c + 0.5f) * cellW).toInt().coerceIn(0, bmp.width - 1)
                val cy = (rect.top + (r + 0.5f) * cellH).toInt().coerceIn(0, bmp.height - 1)
                val ex = (rect.left + (c + 0.15f) * cellW).toInt().coerceIn(0, bmp.width - 1)
                val ey = (rect.top + (r + 0.15f) * cellH).toInt().coerceIn(0, bmp.height - 1)

                val centerLum = luminance(bmp.getPixel(cx, cy))
                val edgeLum = luminance(bmp.getPixel(ex, ey))
                val diff = abs(centerLum - edgeLum)

                if (diff > 24f) {
                    grid[r][c] = if (centerLum > edgeLum) 'W' else 'B'
                }
            }
        }
        return grid
    }

    private fun generateCandidateMoves(grid: Array<CharArray>): List<MoveHint> {
        val moves = mutableListOf<MoveHint>()
        val dirs = listOf(
            CellPos(-1, 0), CellPos(1, 0), CellPos(0, -1), CellPos(0, 1),
            CellPos(-1, -1), CellPos(-1, 1), CellPos(1, -1), CellPos(1, 1),
            CellPos(-2, -1), CellPos(-2, 1), CellPos(-1, -2), CellPos(-1, 2),
            CellPos(1, -2), CellPos(1, 2), CellPos(2, -1), CellPos(2, 1)
        )

        for (r in 0 until 8) {
            for (c in 0 until 8) {
                if (grid[r][c] == 'W') {
                    for (d in dirs) {
                        val nr = r + d.r
                        val nc = c + d.c
                        if (nr in 0..7 && nc in 0..7 && grid[nr][nc] != 'W') {
                            moves.add(MoveHint(CellPos(r, c), CellPos(nr, nc), "CANDIDATE", 0))
                        }
                    }
                }
            }
        }
        return moves
    }

    private fun scoreMove(grid: Array<CharArray>, mv: MoveHint): Int {
        var score = 0
        val target = grid[mv.to.r][mv.to.c]
        if (target == 'B') {
            score += pieceValues['P']!! * 2
        }
        // Центральные клетки дают позиционный вес
        val centerDist = abs(mv.to.r - 3.5) + abs(mv.to.c - 3.5)
        score += ((7.0 - centerDist) * 18).toInt()
        // Продвижение вперёд повышает давление
        score += (7 - mv.to.r) * 12
        return score
    }

    private fun luminance(color: Int): Float {
        return 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)
    }
}
