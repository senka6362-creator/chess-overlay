package com.chess.overlay

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.min

data class BoardDetectionResult(
    val found: Boolean,
    val justDetected: Boolean,
    val boardRect: RectF?
)

class BoardDetector {

    private var wasFoundLastFrame = false

    fun detectBoard(frame: Bitmap): BoardDetectionResult {
        val w = frame.width
        val h = frame.height
        if (w < 160 || h < 160) {
            return updateState(false, null)
        }

        // Сканируем кадр с шагом для скорости на мобильном процессоре
        val step = maxOf(4, min(w, h) / 140)
        val minSize = (min(w, h) * 0.35f).toInt()
        val maxSize = (min(w, h) * 0.96f).toInt()

        var bestRect: RectF? = null
        var bestScore = 0f

        for (size in minSize..maxSize step step * 3) {
            val cell = size / 8f
            if (cell < 14f) continue

            for (top in 0..(h - size) step step * 2) {
                for (left in 0..(w - size) step step * 2) {
                    val score = scoreGrid8x8(frame, left.toFloat(), top.toFloat(), cell)
                    if (score > bestScore) {
                        bestScore = score
                        bestRect = RectF(left.toFloat(), top.toFloat(), left + size.toFloat(), top + size.toFloat())
                    }
                }
            }
        }

        // Порог отсечения: отсекает случайный текст, кнопки и не-шахматные элементы
        val isBoard = bestRect != null && bestScore >= 0.62f
        return updateState(isBoard, if (isBoard) bestRect else null)
    }

    private fun scoreGrid8x8(bmp: Bitmap, left: Float, top: Float, cell: Float): Float {
        var alternatingPairs = 0
        var totalPairs = 0
        var contrastSum = 0f

        for (r in 0 until 8) {
            for (c in 0 until 8) {
                val lumA = sampleCellLuminance(bmp, left + c * cell, top + r * cell, cell)
                if (c < 7) {
                    val lumB = sampleCellLuminance(bmp, left + (c + 1) * cell, top + r * cell, cell)
                    totalPairs++
                    val diff = abs(lumA - lumB)
                    if (diff > 18f) {
                        alternatingPairs++
                        contrastSum += min(diff / 90f, 1.5f)
                    }
                }
                if (r < 7) {
                    val lumC = sampleCellLuminance(bmp, left + c * cell, top + (r + 1) * cell, cell)
                    totalPairs++
                    val diff = abs(lumA - lumC)
                    if (diff > 18f) {
                        alternatingPairs++
                        contrastSum += min(diff / 90f, 1.5f)
                    }
                }
            }
        }

        if (totalPairs == 0) return 0f
        val altRatio = alternatingPairs.toFloat() / totalPairs.toFloat()
        val avgContrast = contrastSum / totalPairs.toFloat()
        return altRatio * 0.7f + min(avgContrast, 1f) * 0.3f
    }

    private fun sampleCellLuminance(bmp: Bitmap, x0: Float, y0: Float, cell: Float): Float {
        // Берём 4 точки ближе к краям клетки, где меньше вероятность перекрытия фигурой
        val offsets = listOf(0.22f, 0.78f)
        var sum = 0f
        var count = 0
        for (oy in offsets) {
            for (ox in offsets) {
                val px = (x0 + cell * ox).toInt().coerceIn(0, bmp.width - 1)
                val py = (y0 + cell * oy).toInt().coerceIn(0, bmp.height - 1)
                val color = bmp.getPixel(px, py)
                val lum = 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color)
                sum += lum
                count++
            }
        }
        return if (count > 0) sum / count else 0f
    }

    private fun updateState(found: Boolean, rect: RectF?): BoardDetectionResult {
        val justDetected = found && !wasFoundLastFrame
        wasFoundLastFrame = found
        return BoardDetectionResult(
            found = found,
            justDetected = justDetected,
            boardRect = rect
        )
    }

    fun reset() {
        wasFoundLastFrame = false
    }
}
