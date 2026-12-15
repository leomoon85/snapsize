package com.peerloomlabs.snapsize.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.peerloomlabs.snapsize.app.image.CropRect
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private enum class DragHandle {
    NONE,
    MOVE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT
}

@Composable
fun InteractiveCropBox(
    bitmap: Bitmap,
    cropRect: CropRect,
    lockAspectRatio: Boolean,
    targetAspectRatio: Float?,
    onCropRectChange: (CropRect) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val currentCrop by rememberUpdatedState(cropRect)
    val currentLock by rememberUpdatedState(lockAspectRatio)
    val currentTargetAspect by rememberUpdatedState(targetAspectRatio)
    val currentOnChange by rememberUpdatedState(onCropRectChange)

    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 34.dp.toPx() }
    val handleLengthPx = with(density) { 18.dp.toPx() }
    val handleStrokePx = with(density) { 3.5.dp.toPx() }
    val borderStrokePx = with(density) { 1.75.dp.toPx() }
    val gridStrokePx = with(density) { 0.8.dp.toPx() }
    val canvasPaddingPx = with(density) { 14.dp.toPx() }

    var renderedImageRect by remember { mutableStateOf(Rect.Zero) }
    var activeHandle by remember { mutableStateOf(DragHandle.NONE) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF141920))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(bitmap) {
                    detectDragGestures(
                        onDragStart = { touch ->
                            val imgRect = renderedImageRect
                            if (imgRect.width <= 1f || imgRect.height <= 1f) {
                                activeHandle = DragHandle.NONE
                                return@detectDragGestures
                            }
                            val c = currentCrop
                            val leftPx = imgRect.left + c.left * imgRect.width
                            val topPx = imgRect.top + c.top * imgRect.height
                            val rightPx = imgRect.left + c.right * imgRect.width
                            val bottomPx = imgRect.top + c.bottom * imgRect.height

                            val corners = listOf(
                                DragHandle.TOP_LEFT to Offset(leftPx, topPx),
                                DragHandle.TOP_RIGHT to Offset(rightPx, topPx),
                                DragHandle.BOTTOM_LEFT to Offset(leftPx, bottomPx),
                                DragHandle.BOTTOM_RIGHT to Offset(rightPx, bottomPx)
                            )
                            val nearest = corners.minByOrNull { (_, pt) ->
                                hypot(touch.x - pt.x, touch.y - pt.y)
                            }
                            val nearestDist = nearest?.let { (_, pt) ->
                                hypot(touch.x - pt.x, touch.y - pt.y)
                            } ?: Float.MAX_VALUE

                            activeHandle = when {
                                nearest != null && nearestDist <= handleHitRadiusPx -> nearest.first
                                touch.x in leftPx..rightPx && touch.y in topPx..bottomPx -> DragHandle.MOVE
                                else -> DragHandle.NONE
                            }
                        },
                        onDragEnd = { activeHandle = DragHandle.NONE },
                        onDragCancel = { activeHandle = DragHandle.NONE },
                        onDrag = { change, dragAmount ->
                            val imgRect = renderedImageRect
                            if (activeHandle == DragHandle.NONE || imgRect.width <= 1f || imgRect.height <= 1f) {
                                return@detectDragGestures
                            }
                            change.consume()

                            val dx = dragAmount.x / imgRect.width
                            val dy = dragAmount.y / imgRect.height
                            val c = currentCrop

                            // Normalized aspect ratio: (cropW * srcW) / (cropH * srcH) = targetAspect
                            // => cropW / cropH = targetAspect * (srcH / srcW)
                            val normalizedAspect: Float? = if (
                                currentLock &&
                                currentTargetAspect != null &&
                                bitmap.width > 0 &&
                                bitmap.height > 0
                            ) {
                                currentTargetAspect!! * (bitmap.height.toFloat() / bitmap.width.toFloat())
                            } else {
                                null
                            }

                            val updated = when (activeHandle) {
                                DragHandle.MOVE -> {
                                    val w = c.right - c.left
                                    val h = c.bottom - c.top
                                    val newLeft = (c.left + dx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
                                    val newTop = (c.top + dy).coerceIn(0f, (1f - h).coerceAtLeast(0f))
                                    CropRect(
                                        left = newLeft,
                                        top = newTop,
                                        right = (newLeft + w).coerceAtMost(1f),
                                        bottom = (newTop + h).coerceAtMost(1f)
                                    )
                                }

                                DragHandle.BOTTOM_RIGHT -> {
                                    resizeFromAnchor(
                                        anchorX = c.left,
                                        anchorY = c.top,
                                        movingX = c.right + dx,
                                        movingY = c.bottom + dy,
                                        dirX = 1f,
                                        dirY = 1f,
                                        normalizedAspect = normalizedAspect
                                    )
                                }

                                DragHandle.TOP_LEFT -> {
                                    resizeFromAnchor(
                                        anchorX = c.right,
                                        anchorY = c.bottom,
                                        movingX = c.left + dx,
                                        movingY = c.top + dy,
                                        dirX = -1f,
                                        dirY = -1f,
                                        normalizedAspect = normalizedAspect
                                    )
                                }

                                DragHandle.TOP_RIGHT -> {
                                    resizeFromAnchor(
                                        anchorX = c.left,
                                        anchorY = c.bottom,
                                        movingX = c.right + dx,
                                        movingY = c.top + dy,
                                        dirX = 1f,
                                        dirY = -1f,
                                        normalizedAspect = normalizedAspect
                                    )
                                }

                                DragHandle.BOTTOM_LEFT -> {
                                    resizeFromAnchor(
                                        anchorX = c.right,
                                        anchorY = c.top,
                                        movingX = c.left + dx,
                                        movingY = c.bottom + dy,
                                        dirX = -1f,
                                        dirY = 1f,
                                        normalizedAspect = normalizedAspect
                                    )
                                }

                                DragHandle.NONE -> c
                            }
                            currentOnChange(updated.validated())
                        }
                    )
                }
        ) {
            val availW = (size.width - canvasPaddingPx * 2f).coerceAtLeast(1f)
            val availH = (size.height - canvasPaddingPx * 2f).coerceAtLeast(1f)
            val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
            val drawW = bitmap.width * scale
            val drawH = bitmap.height * scale
            val offsetX = (size.width - drawW) / 2f
            val offsetY = (size.height - drawH) / 2f

            val imgRect = Rect(offsetX, offsetY, offsetX + drawW, offsetY + drawH)
            renderedImageRect = imgRect

            drawImage(
                image = imageBitmap,
                dstOffset = IntOffset(offsetX.roundToInt(), offsetY.roundToInt()),
                dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1))
            )

            val cropLeft = imgRect.left + cropRect.left * imgRect.width
            val cropTop = imgRect.top + cropRect.top * imgRect.height
            val cropRight = imgRect.left + cropRect.right * imgRect.width
            val cropBottom = imgRect.top + cropRect.bottom * imgRect.height
            val cropW = (cropRight - cropLeft).coerceAtLeast(1f)
            val cropH = (cropBottom - cropTop).coerceAtLeast(1f)

            // Dim area outside the crop box
            val holePath = Path().apply {
                addRect(Rect(cropLeft, cropTop, cropRight, cropBottom))
            }
            clipPath(holePath, clipOp = ClipOp.Difference) {
                drawRect(
                    color = Color.Black.copy(alpha = 0.58f),
                    topLeft = Offset(imgRect.left, imgRect.top),
                    size = Size(imgRect.width, imgRect.height)
                )
            }

            // Rule of thirds subtle grid
            val gridColor = Color.White.copy(alpha = 0.38f)
            for (i in 1..2) {
                val gx = cropLeft + (cropW * i / 3f)
                val gy = cropTop + (cropH * i / 3f)
                drawLine(gridColor, Offset(gx, cropTop), Offset(gx, cropBottom), strokeWidth = gridStrokePx)
                drawLine(gridColor, Offset(cropLeft, gy), Offset(cropRight, gy), strokeWidth = gridStrokePx)
            }

            // Crisp white crop border
            drawRect(
                color = Color.White,
                topLeft = Offset(cropLeft, cropTop),
                size = Size(cropW, cropH),
                style = Stroke(width = borderStrokePx)
            )

            // Corner L-handles
            val len = min(handleLengthPx, min(cropW, cropH) * 0.4f)
            val handleColor = Color(0xFF69B1FF)

            // Top-Left
            drawLine(handleColor, Offset(cropLeft, cropTop), Offset(cropLeft + len, cropTop), handleStrokePx)
            drawLine(handleColor, Offset(cropLeft, cropTop), Offset(cropLeft, cropTop + len), handleStrokePx)

            // Top-Right
            drawLine(handleColor, Offset(cropRight, cropTop), Offset(cropRight - len, cropTop), handleStrokePx)
            drawLine(handleColor, Offset(cropRight, cropTop), Offset(cropRight, cropTop + len), handleStrokePx)

            // Bottom-Left
            drawLine(handleColor, Offset(cropLeft, cropBottom), Offset(cropLeft + len, cropBottom), handleStrokePx)
            drawLine(handleColor, Offset(cropLeft, cropBottom), Offset(cropLeft, cropBottom - len), handleStrokePx)

            // Bottom-Right
            drawLine(handleColor, Offset(cropRight, cropBottom), Offset(cropRight - len, cropBottom), handleStrokePx)
            drawLine(handleColor, Offset(cropRight, cropBottom), Offset(cropRight, cropBottom - len), handleStrokePx)
        }
    }
}

private fun resizeFromAnchor(
    anchorX: Float,
    anchorY: Float,
    movingX: Float,
    movingY: Float,
    dirX: Float,
    dirY: Float,
    normalizedAspect: Float?
): CropRect {
    val maxSpanX = if (dirX > 0f) (1f - anchorX) else anchorX
    val maxSpanY = if (dirY > 0f) (1f - anchorY) else anchorY

    var spanX = ((movingX - anchorX) * dirX).coerceIn(CropRect.MIN_SPAN, maxSpanX.coerceAtLeast(CropRect.MIN_SPAN))
    var spanY = ((movingY - anchorY) * dirY).coerceIn(CropRect.MIN_SPAN, maxSpanY.coerceAtLeast(CropRect.MIN_SPAN))

    if (normalizedAspect != null && normalizedAspect > 0f) {
        // Fit spanX and spanY to exact normalizedAspect within available bounds
        var desiredW = spanX
        var desiredH = desiredW / normalizedAspect

        if (desiredH > maxSpanY) {
            desiredH = maxSpanY
            desiredW = desiredH * normalizedAspect
        }
        if (desiredW > maxSpanX) {
            desiredW = maxSpanX
            desiredH = desiredW / normalizedAspect
        }
        if (desiredW < CropRect.MIN_SPAN) {
            desiredW = CropRect.MIN_SPAN.coerceAtMost(maxSpanX)
            desiredH = (desiredW / normalizedAspect).coerceAtMost(maxSpanY)
        }
        if (desiredH < CropRect.MIN_SPAN) {
            desiredH = CropRect.MIN_SPAN.coerceAtMost(maxSpanY)
            desiredW = (desiredH * normalizedAspect).coerceAtMost(maxSpanX)
        }
        spanX = desiredW
        spanY = desiredH
    }

    val x1 = anchorX
    val x2 = (anchorX + dirX * spanX).coerceIn(0f, 1f)
    val y1 = anchorY
    val y2 = (anchorY + dirY * spanY).coerceIn(0f, 1f)

    return CropRect(
        left = minOf(x1, x2),
        top = minOf(y1, y2),
        right = maxOf(x1, x2),
        bottom = maxOf(y1, y2)
    )
}
