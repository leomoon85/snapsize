package com.peerloomlabs.snapsize.app.image

import android.graphics.Bitmap
import com.peerloomlabs.snapsize.app.data.SignatureWhiteningLevel
import kotlin.math.roundToInt

object ImageResizer {

    const val MIN_OUTPUT_PX = 16
    const val MAX_OUTPUT_PX = 6000

    /**
     * Resizes [source] to exact [targetWidth] x [targetHeight] pixels.
     * Uses multi-step progressive halving when shrinking significantly so fine details
     * (like handwritten signatures and facial features) stay crisp without aliasing.
     */
    fun resizeExact(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap {
        require(targetWidth in MIN_OUTPUT_PX..MAX_OUTPUT_PX) {
            "Width must be between $MIN_OUTPUT_PX and $MAX_OUTPUT_PX px."
        }
        require(targetHeight in MIN_OUTPUT_PX..MAX_OUTPUT_PX) {
            "Height must be between $MIN_OUTPUT_PX and $MAX_OUTPUT_PX px."
        }

        if (source.width == targetWidth && source.height == targetHeight) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }

        var current = source
        var ownsCurrent = false

        while (current.width / 2 >= targetWidth && current.height / 2 >= targetHeight) {
            val nextW = (current.width / 2).coerceAtLeast(targetWidth)
            val nextH = (current.height / 2).coerceAtLeast(targetHeight)
            val next = Bitmap.createScaledBitmap(current, nextW, nextH, true)
            if (ownsCurrent && next !== current && !current.isRecycled) {
                current.recycle()
            }
            current = next
            ownsCurrent = true
        }

        if (current.width == targetWidth && current.height == targetHeight) {
            return if (ownsCurrent) current else current.copy(Bitmap.Config.ARGB_8888, false)
        }

        val exact = Bitmap.createScaledBitmap(current, targetWidth, targetHeight, true)
        if (ownsCurrent && exact !== current && !current.isRecycled) {
            current.recycle()
        }
        return exact
    }

    /**
     * Basic white-background enhancer designed for handwritten signatures photographed on paper.
     * Lifts off-white/gray paper shading to pure #FFFFFF while keeping dark ink strokes smooth
     * and natural (avoiding harsh jagged 1-bit thresholding).
     */
    fun applySignatureWhitening(
        source: Bitmap,
        level: SignatureWhiteningLevel
    ): Bitmap {
        if (level == SignatureWhiteningLevel.OFF) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }

        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val whitePt = level.whitePoint
        val blackPt = level.blackPoint
        val span = (whitePt - blackPt).coerceAtLeast(1).toFloat()

        for (i in pixels.indices) {
            val px = pixels[i]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF

            // ITU-R BT.601 luma approximation using integer math
            val lum = (299 * r + 587 * g + 114 * b) / 1000

            if (lum >= whitePt) {
                pixels[i] = -0x1 // 0xFFFFFFFF pure white
            } else if (lum <= blackPt) {
                // Darken ink slightly for crisp legibility while preserving pen hue
                val nr = (r * 0.65f).roundToInt().coerceIn(0, 255)
                val ng = (g * 0.65f).roundToInt().coerceIn(0, 255)
                val nb = (b * 0.65f).roundToInt().coerceIn(0, 255)
                pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            } else {
                // Smooth blend toward pure white across the transition band
                val t = (lum - blackPt) / span
                val nr = (r + (255 - r) * t).roundToInt().coerceIn(0, 255)
                val ng = (g + (255 - g) * t).roundToInt().coerceIn(0, 255)
                val nb = (b + (255 - b) * t).roundToInt().coerceIn(0, 255)
                pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }
}
