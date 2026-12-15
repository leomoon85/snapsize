package com.peerloomlabs.snapsize.app.image

import android.graphics.Bitmap
import com.peerloomlabs.snapsize.app.data.OutputFormat
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.floor

data class CompressionResult(
    val bytes: ByteArray,
    val sizeBytes: Int,
    val sizeKbExact: Double,
    val sizeKbCeil: Int,
    val quality: Int,
    val format: OutputFormat,
    val withinMaxLimit: Boolean,
    val withinMinLimit: Boolean,
    val paddedForMinLimit: Boolean = false
) {
    val withinLimit: Boolean
        get() = withinMaxLimit && withinMinLimit

    /**
     * Human-readable KB display (1 decimal place, floored when within max limit so a
     * 49.96 KB valid file displays as "49.9 KB" rather than confusingly rounding to "50.0 KB",
     * and never rounding an over-limit 50.04 KB file down to "50.0 KB").
     */
    val formattedSizeKb: String
        get() {
            return if (sizeBytes < 1024) {
                "$sizeBytes B"
            } else {
                val tenths = if (withinMaxLimit) {
                    floor(sizeKbExact * 10.0) / 10.0
                } else {
                    kotlin.math.ceil(sizeKbExact * 10.0) / 10.0
                }
                String.format(Locale.US, "%.1f KB", tenths)
            }
        }
}

object ImageCompressor {

    /**
     * Iterative binary-search compressor that encodes [bitmap] to satisfy [maxSizeKb]
     * (and optionally [minSizeKb] when forms enforce a range such as 20–50 KB).
     */
    fun compressToTarget(
        bitmap: Bitmap,
        maxSizeKb: Int,
        minSizeKb: Int? = null,
        format: OutputFormat = OutputFormat.JPEG,
        ensureMinKbPadding: Boolean = true
    ): CompressionResult {
        val safeMaxKb = maxSizeKb.coerceAtLeast(1)
        val maxBytes = safeMaxKb * 1024
        val minBytes = if (minSizeKb != null && minSizeKb > 0) minSizeKb * 1024 else 0

        if (format == OutputFormat.PNG) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            val pngBytes = out.toByteArray()
            return buildResult(
                bytes = pngBytes,
                quality = 100,
                format = OutputFormat.PNG,
                minBytes = minBytes,
                maxBytes = maxBytes,
                padded = false
            )
        }

        // Iterative binary search across JPEG quality [1..100] to maximize visual quality <= maxBytes
        var low = 1
        var high = 100
        var bestBytes: ByteArray? = null
        var bestQuality = 0

        while (low <= high) {
            val quality = (low + high) / 2
            val output = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            val candidate = output.toByteArray()

            if (candidate.size <= maxBytes) {
                bestBytes = candidate
                bestQuality = quality
                low = quality + 1
            } else {
                high = quality - 1
            }
        }

        if (bestBytes == null) {
            // Even quality 1 exceeded maxBytes; return quality 1 and mark withinMaxLimit = false
            val fallbackOut = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 1, fallbackOut)
            val fallbackBytes = fallbackOut.toByteArray()
            return buildResult(
                bytes = fallbackBytes,
                quality = 1,
                format = OutputFormat.JPEG,
                minBytes = minBytes,
                maxBytes = maxBytes,
                padded = false
            )
        }

        var finalBytes = bestBytes
        var wasPadded = false

        // If an exam form specifies a strict minimum KB (e.g. 20–50 KB) and even quality 100
        // is smaller than minBytes, pad cleanly using standard JPEG COM (0xFFFE) metadata segment(s)
        // before EOI (0xFFD9) so pixel quality remains 100% untouched while meeting the portal check.
        if (minBytes > 0 && finalBytes.size < minBytes && ensureMinKbPadding && minBytes <= maxBytes) {
            val safetyMargin = minOf(512, maxBytes - minBytes)
            val targetSize = minBytes + safetyMargin
            val padded = padJpegWithCommentSegments(finalBytes, targetSize)
            if (padded != null && padded.size in minBytes..maxBytes) {
                finalBytes = padded
                wasPadded = true
            }
        }

        return buildResult(
            bytes = finalBytes,
            quality = bestQuality,
            format = OutputFormat.JPEG,
            minBytes = minBytes,
            maxBytes = maxBytes,
            padded = wasPadded
        )
    }

    /**
     * Inserts compliant JPEG COM (0xFF 0xFE) comment segment(s) immediately before EOI (0xFF 0xD9).
     * Decoded bitmap pixels and dimensions remain 100% identical.
     */
    internal fun padJpegWithCommentSegments(jpegBytes: ByteArray, targetBytes: Int): ByteArray? {
        if (jpegBytes.size < 4 || targetBytes <= jpegBytes.size) return jpegBytes
        // Verify SOI (FF D8) and locate trailing EOI (FF D9)
        if (jpegBytes[0] != 0xFF.toByte() || jpegBytes[1] != 0xD8.toByte()) return null

        var eoiIndex = -1
        for (i in jpegBytes.size - 2 downTo 2) {
            if (jpegBytes[i] == 0xFF.toByte() && jpegBytes[i + 1] == 0xD9.toByte()) {
                eoiIndex = i
                break
            }
        }
        if (eoiIndex == -1) return null

        var remaining = targetBytes - jpegBytes.size
        // Each COM segment requires at least 4 bytes: FF FE + 2-byte length (length >= 2)
        if (remaining < 4) {
            remaining = 4
        }

        val out = ByteArrayOutputStream(jpegBytes.size + remaining)
        out.write(jpegBytes, 0, eoiIndex)

        while (remaining >= 4) {
            // Max single COM segment total size is 2 (marker) + 65535 (len + payload) = 65537 bytes.
            // Be careful not to leave a 1..3 byte remainder that can't form a valid segment.
            var segTotal = minOf(remaining, 60000)
            val leftover = remaining - segTotal
            if (leftover in 1..3) {
                segTotal -= (4 - leftover)
            }
            if (segTotal < 4) break

            val lengthField = segTotal - 2 // includes the 2 length bytes themselves
            val payloadLen = lengthField - 2

            out.write(0xFF)
            out.write(0xFE)
            out.write((lengthField shr 8) and 0xFF)
            out.write(lengthField and 0xFF)
            if (payloadLen > 0) {
                val filler = ByteArray(payloadLen) { ' '.code.toByte() }
                out.write(filler)
            }
            remaining -= segTotal
        }

        // Write original EOI + any trailing bytes
        out.write(jpegBytes, eoiIndex, jpegBytes.size - eoiIndex)
        return out.toByteArray()
    }

    private fun buildResult(
        bytes: ByteArray,
        quality: Int,
        format: OutputFormat,
        minBytes: Int,
        maxBytes: Int,
        padded: Boolean
    ): CompressionResult {
        val exactKb = bytes.size / 1024.0
        val ceilKb = (bytes.size + 1023) / 1024
        return CompressionResult(
            bytes = bytes,
            sizeBytes = bytes.size,
            sizeKbExact = exactKb,
            sizeKbCeil = ceilKb,
            quality = quality,
            format = format,
            withinMaxLimit = bytes.size <= maxBytes,
            withinMinLimit = minBytes <= 0 || bytes.size >= minBytes,
            paddedForMinLimit = padded
        )
    }
}
