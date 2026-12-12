package com.example.domain

import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ImageOutputFormat(val ext: String, val mimeType: String, val label: String) {
    JPEG("jpg", "image/jpeg", "JPEG"),
    WEBP("webp", "image/webp", "WEBP"),
    PNG("png", "image/png", "PNG")
}

enum class CropAspectPreset(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    STANDARD("4:3", 4f / 3f),
    WIDESCREEN("16:9", 16f / 9f),
    DOCUMENT("A4", 210f / 297f)
}

data class NormalizedCropRect(
    val left: Float = 0.05f,
    val top: Float = 0.05f,
    val right: Float = 0.95f,
    val bottom: Float = 0.95f
)

data class CompressionPreviewResult(
    val originalBytes: Long,
    val compressedBytes: Long,
    val outputWidth: Int,
    val outputHeight: Int,
    val savedPercent: Int
)

object PhotoOptimizerEngine {

    suspend fun cropAndTransform(
        source: Bitmap,
        cropRect: NormalizedCropRect,
        rotationDegrees: Int = 0,
        flipHorizontal: Boolean = false
    ): Bitmap = withContext(Dispatchers.Default) {
        val x = (cropRect.left.coerceIn(0f, 0.95f) * source.width).roundToInt()
        val y = (cropRect.top.coerceIn(0f, 0.95f) * source.height).roundToInt()
        val right = (cropRect.right.coerceIn(cropRect.left + 0.05f, 1f) * source.width).roundToInt()
        val bottom = (cropRect.bottom.coerceIn(cropRect.top + 0.05f, 1f) * source.height).roundToInt()
        val w = max(32, right - x).coerceAtMost(source.width - x)
        val h = max(32, bottom - y).coerceAtMost(source.height - y)

        val cropped = Bitmap.createBitmap(source, x, y, w, h)
        if (rotationDegrees % 360 == 0 && !flipHorizontal) return@withContext cropped

        val matrix = Matrix().apply {
            if (rotationDegrees % 360 != 0) postRotate(rotationDegrees.toFloat())
            if (flipHorizontal) postScale(-1f, 1f)
        }
        val transformed = Bitmap.createBitmap(cropped, 0, 0, cropped.width, cropped.height, matrix, true)
        if (transformed != cropped) cropped.recycle()
        transformed
    }

    suspend fun estimateCompression(
        bitmap: Bitmap,
        originalFileBytes: Long,
        quality: Int,
        maxDimension: Int,
        format: ImageOutputFormat
    ): CompressionPreviewResult = withContext(Dispatchers.Default) {
        val scaled = scaleIfNeeded(bitmap, maxDimension)
        val baos = ByteArrayOutputStream()
        compressBitmapToStream(scaled, format, quality, baos)
        val outSize = baos.size().toLong()
        val outW = scaled.width
        val outH = scaled.height
        if (scaled != bitmap) scaled.recycle()

        val baseSize = max(1L, originalFileBytes)
        val savedPct = (((baseSize - outSize).toDouble() / baseSize.toDouble()) * 100.0).roundToInt()
        CompressionPreviewResult(
            originalBytes = originalFileBytes,
            compressedBytes = outSize,
            outputWidth = outW,
            outputHeight = outH,
            savedPercent = savedPct
        )
    }

    suspend fun saveOptimizedPhoto(
        bitmap: Bitmap,
        outputFile: File,
        quality: Int,
        maxDimension: Int,
        format: ImageOutputFormat
    ): File = withContext(Dispatchers.IO) {
        outputFile.parentFile?.mkdirs()
        val scaled = scaleIfNeeded(bitmap, maxDimension)
        try {
            FileOutputStream(outputFile).use { fos ->
                compressBitmapToStream(scaled, format, quality, fos)
            }
            outputFile
        } finally {
            if (scaled != bitmap) scaled.recycle()
        }
    }

    private fun scaleIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        if (maxDimension <= 0) return bitmap
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val newW = max(64, (bitmap.width * ratio).roundToInt())
        val newH = max(64, (bitmap.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    @Suppress("DEPRECATION")
    private fun compressBitmapToStream(
        bitmap: Bitmap,
        format: ImageOutputFormat,
        quality: Int,
        out: java.io.OutputStream
    ) {
        val clampedQuality = quality.coerceIn(10, 100)
        val compressFormat = when (format) {
            ImageOutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
            ImageOutputFormat.PNG -> Bitmap.CompressFormat.PNG
            ImageOutputFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
        }
        bitmap.compress(compressFormat, clampedQuality, out)
    }
}
