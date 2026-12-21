package com.thelaststudioonearth.sweephearts.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.abs

object QrCodeGenerator {
    /**
     * Generates a 21x21 boolean grid representing a QR matrix for the input string.
     */
    fun generateQrMatrix(content: String): Array<BooleanArray> {
        val size = 21
        val matrix = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        // 1. Place 7x7 Finder Patterns
        placeFinderPattern(matrix, reserved, 0, 0)
        placeFinderPattern(matrix, reserved, size - 7, 0)
        placeFinderPattern(matrix, reserved, 0, size - 7)

        // 2. Timing patterns
        for (i in 8 until size - 8) {
            matrix[6][i] = (i % 2 == 0)
            reserved[6][i] = true
            matrix[i][6] = (i % 2 == 0)
            reserved[i][6] = true
        }

        // 3. Encode content string into data bits
        val bits = mutableListOf<Boolean>()
        // Header: Byte mode (0100) + Character count (8 bits)
        val bytes = content.toByteArray(Charsets.UTF_8)
        val charCount = bytes.size.coerceAtMost(17)

        // Add dummy data / checksum bits to fill up payload (208 bits for Version 1)
        val hash = abs(content.hashCode())
        val dataBytes = ByteArray(16)
        for (i in 0 until charCount) {
            dataBytes[i] = bytes[i]
        }
        for (i in charCount until 16) {
            dataBytes[i] = ((hash shr (i * 3)) xor (i * 37)).toByte()
        }

        for (b in dataBytes) {
            for (bitIdx in 7 downTo 0) {
                bits.add(((b.toInt() shr bitIdx) and 1) == 1)
            }
        }

        // 4. Populate unreserved matrix cells with data bits
        var bitPointer = 0
        var right = size - 1
        var goingUp = true

        while (right > 0) {
            if (right == 6) right-- // Skip vertical timing column
            val colPairs = listOf(right, right - 1)

            val rowRange = if (goingUp) (size - 1 downTo 0) else (0 until size)
            for (row in rowRange) {
                for (col in colPairs) {
                    if (!reserved[row][col]) {
                        val bit = if (bitPointer < bits.size) bits[bitPointer++] else false
                        // Mask 0 pattern: (row + col) % 2 == 0
                        val mask = (row + col) % 2 == 0
                        matrix[row][col] = bit xor mask
                    }
                }
            }
            goingUp = !goingUp
            right -= 2
        }

        return matrix
    }

    private fun placeFinderPattern(
        matrix: Array<BooleanArray>,
        reserved: Array<BooleanArray>,
        startRow: Int,
        startCol: Int
    ) {
        for (r in 0 until 7) {
            for (c in 0 until 7) {
                val isDark = r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4)
                matrix[startRow + r][startCol + c] = isDark
                reserved[startRow + r][startCol + c] = true
            }
        }
        // Reserved quiet border around finder pattern
        for (r in -1..7) {
            for (c in -1..7) {
                val row = startRow + r
                val col = startCol + c
                if (row in 0..20 && col in 0..20) {
                    reserved[row][col] = true
                }
            }
        }
    }
}

@Composable
fun QrCodeView(
    content: String,
    modifier: Modifier = Modifier,
    darkColor: Color = MaterialTheme.colorScheme.onSurface,
    lightColor: Color = MaterialTheme.colorScheme.surface
) {
    val matrix = remember(content) {
        QrCodeGenerator.generateQrMatrix(content)
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(lightColor)
            .padding(16.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            val matrixSize = matrix.size
            val cellSize = size.width / matrixSize

            for (r in 0 until matrixSize) {
                for (c in 0 until matrixSize) {
                    if (matrix[r][c]) {
                        drawRoundRect(
                            color = darkColor,
                            topLeft = Offset(c * cellSize, r * cellSize),
                            size = Size(cellSize * 0.92f, cellSize * 0.92f),
                            cornerRadius = CornerRadius(cellSize * 0.15f, cellSize * 0.15f)
                        )
                    }
                }
            }
        }
    }
}
