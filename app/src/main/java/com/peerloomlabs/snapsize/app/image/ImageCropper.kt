package com.peerloomlabs.snapsize.app.image

import android.graphics.Bitmap
import android.graphics.Matrix
import kotlin.math.roundToInt

/**
 * Normalized crop rectangle where coordinates are fractions in [0f, 1f].
 */
data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val widthFraction: Float get() = (right - left).coerceAtLeast(MIN_SPAN)
    val heightFraction: Float get() = (bottom - top).coerceAtLeast(MIN_SPAN)

    val isFullImage: Boolean
        get() = left <= 0.001f && top <= 0.001f && right >= 0.999f && bottom >= 0.999f

    fun validated(): CropRect {
        val clampedLeft = left.coerceIn(0f, 1f - MIN_SPAN)
        val clampedTop = top.coerceIn(0f, 1f - MIN_SPAN)
        val clampedRight = right.coerceIn(clampedLeft + MIN_SPAN, 1f)
        val clampedBottom = bottom.coerceIn(clampedTop + MIN_SPAN, 1f)
        return CropRect(
            left = clampedLeft,
            top = clampedTop,
            right = clampedRight,
            bottom = clampedBottom
        )
    }

    companion object {
        const val MIN_SPAN = 0.08f
        val FULL = CropRect(0f, 0f, 1f, 1f)

        /**
         * Computes a centered normalized CropRect that matches [targetAspect] (width / height)
         * inside a source bitmap of [sourceWidth] x [sourceHeight].
         */
        fun centeredForAspectRatio(
            sourceWidth: Int,
            sourceHeight: Int,
            targetAspect: Float
        ): CropRect {
            if (sourceWidth <= 0 || sourceHeight <= 0 || targetAspect <= 0f) {
                return FULL
            }
            val sourceAspect = sourceWidth.toFloat() / sourceHeight.toFloat()
            return if (sourceAspect > targetAspect) {
                // Source is wider than target: full height, centered horizontal slice
                val normalizedWidth = (targetAspect / sourceAspect).coerceIn(MIN_SPAN, 1f)
                val marginX = (1f - normalizedWidth) / 2f
                CropRect(
                    left = marginX,
                    top = 0f,
                    right = 1f - marginX,
                    bottom = 1f
                ).validated()
            } else {
                // Source is taller than target: full width, centered vertical slice
                val normalizedHeight = (sourceAspect / targetAspect).coerceIn(MIN_SPAN, 1f)
                val marginY = (1f - normalizedHeight) / 2f
                CropRect(
                    left = 0f,
                    top = marginY,
                    right = 1f,
                    bottom = 1f - marginY
                ).validated()
            }
        }
    }
}

object ImageCropper {

    fun crop(source: Bitmap, cropRect: CropRect): Bitmap {
        val safe = cropRect.validated()
        if (safe.isFullImage) {
            return source.copy(Bitmap.Config.ARGB_8888, false)
        }

        val srcW = source.width
        val srcH = source.height
        val x = (safe.left * srcW).roundToInt().coerceIn(0, (srcW - 1).coerceAtLeast(0))
        val y = (safe.top * srcH).roundToInt().coerceIn(0, (srcH - 1).coerceAtLeast(0))
        val rightPx = (safe.right * srcW).roundToInt().coerceIn(x + 1, srcW)
        val bottomPx = (safe.bottom * srcH).roundToInt().coerceIn(y + 1, srcH)

        val cropW = (rightPx - x).coerceAtLeast(1)
        val cropH = (bottomPx - y).coerceAtLeast(1)

        return Bitmap.createBitmap(source, x, y, cropW, cropH)
    }

    fun rotate90Clockwise(source: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
