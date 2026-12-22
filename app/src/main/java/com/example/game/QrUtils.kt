package com.example.game

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter

object QrUtils {

    private val readerHints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
    )

    /** Generates a crisp offline QR code bitmap for the host's hotspot room payload. */
    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? = runCatching {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (bitMatrix[x, y]) Color.rgb(26, 14, 8) else Color.WHITE
            }
        }
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }.getOrNull()

    /** Decodes a QR code string from a CameraX YUV_420_888 ImageProxy frame completely offline. */
    fun decodeQrFromImageProxy(imageProxy: ImageProxy): String? {
        return runCatching {
            val plane = imageProxy.planes.firstOrNull() ?: return null
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.rewind()
            buffer.get(data)

            val width = imageProxy.width
            val height = imageProxy.height
            val rowStride = plane.rowStride

            // If rowStride matches width, pass directly; otherwise compact rows into a contiguous Y array
            val yBytes = if (rowStride == width) {
                data
            } else {
                val compacted = ByteArray(width * height)
                for (row in 0 until height) {
                    val srcPos = row * rowStride
                    val dstPos = row * width
                    if (srcPos + width <= data.size) {
                        System.arraycopy(data, srcPos, compacted, dstPos, width)
                    }
                }
                compacted
            }

            val source = PlanarYUVLuminanceSource(
                yBytes,
                width,
                height,
                0,
                0,
                width,
                height,
                false,
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().run {
                setHints(readerHints)
                decode(bitmap).text
            }
        }.getOrNull()
    }
}
