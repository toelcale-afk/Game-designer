package com.example.ui.sync

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * ISO/IEC 18004 QR Code encoder backed by ZXing Core so any pairing token + passcode hash URI
 * renders at full scannable precision for ML Kit Barcode Scanning.
 */
object PureQrCodeEncoder {
    fun encode(content: String): Array<BooleanArray> {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 0
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        val width = matrix.width
        val height = matrix.height
        return Array(height) { row ->
            BooleanArray(width) { col ->
                matrix.get(col, row)
            }
        }
    }
}

@Composable
fun SessionQrCode(
    content: String,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp,
    moduleColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val matrix = remember(content) {
        PureQrCodeEncoder.encode(content)
    }

    Box(
        modifier = modifier
            .size(size)
            .background(Color.White, RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("session_qr_code")
    ) {
        Canvas(modifier = Modifier.size(size - 28.dp)) {
            val moduleCount = matrix.size
            if (moduleCount <= 0) return@Canvas
            val cellSize = this.size.minDimension / moduleCount.toFloat()
            val darkColor = if (moduleColor.red + moduleColor.green + moduleColor.blue > 1.8f) {
                Color(0xFF1F2724)
            } else {
                moduleColor
            }
            for (row in 0 until moduleCount) {
                for (col in 0 until moduleCount) {
                    if (matrix[row][col]) {
                        drawRect(
                            color = darkColor,
                            topLeft = Offset(col * cellSize, row * cellSize),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
