package com.peerloomlabs.snapsize.app.image

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LoadedSourceImage(
    val bitmap: Bitmap,
    val originalWidth: Int,
    val originalHeight: Int,
    val originalSizeBytes: Long,
    val mimeType: String?
)

sealed class ImageLoadResult {
    data class Success(val image: LoadedSourceImage) : ImageLoadResult()
    data class Error(val message: String) : ImageLoadResult()
}

object ImageLoader {

    private const val MAX_DECODE_DIMENSION = 3072
    private const val MIN_VALID_DIMENSION = 16

    suspend fun loadFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_DECODE_DIMENSION
    ): ImageLoadResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val fileSize = queryFileSize(resolver, uri)

            // 1. Inspect image bounds without allocating pixel memory
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: return@withContext ImageLoadResult.Error(
                "Could not open the selected image. Please choose another file."
            )

            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                return@withContext ImageLoadResult.Error(
                    "Selected file is not a valid or supported image format (use JPG, PNG, or WEBP)."
                )
            }
            if (rawWidth < MIN_VALID_DIMENSION || rawHeight < MIN_VALID_DIMENSION) {
                return@withContext ImageLoadResult.Error(
                    "Image is too small (${rawWidth}×${rawHeight} px). Minimum supported size is ${MIN_VALID_DIMENSION}×${MIN_VALID_DIMENSION} px."
                )
            }

            // 2. Read EXIF orientation safely
            val exifOrientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            // 3. Calculate safe power-of-two downsampling for large camera images
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(rawWidth, rawHeight, maxDimension)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext ImageLoadResult.Error(
                "Failed to decode image data. The file may be corrupted."
            )

            // 4. Correct orientation & flatten any transparency onto pure white
            val oriented = applyExifOrientation(decoded, exifOrientation)
            val flattened = flattenOntoWhiteIfTransparent(oriented)
            if (flattened !== oriented && !oriented.isRecycled) {
                oriented.recycle()
            }

            val isRotated90 = exifOrientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                exifOrientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                exifOrientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                exifOrientation == ExifInterface.ORIENTATION_TRANSVERSE

            val trueOrigW = if (isRotated90) rawHeight else rawWidth
            val trueOrigH = if (isRotated90) rawWidth else rawHeight

            ImageLoadResult.Success(
                LoadedSourceImage(
                    bitmap = flattened,
                    originalWidth = trueOrigW,
                    originalHeight = trueOrigH,
                    originalSizeBytes = fileSize,
                    mimeType = boundsOptions.outMimeType
                )
            )
        } catch (oom: OutOfMemoryError) {
            ImageLoadResult.Error(
                "Not enough memory to open this photograph. Try closing other apps or picking a smaller photo."
            )
        } catch (e: SecurityException) {
            ImageLoadResult.Error(
                "Permission denied while reading the selected file. Please pick it again."
            )
        } catch (e: Exception) {
            ImageLoadResult.Error(
                "Unable to load image: ${e.localizedMessage ?: "Unknown error"}"
            )
        }
    }

    internal fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        val largestSide = maxOf(width, height)
        if (largestSide > maxDimension) {
            while ((largestSide / (inSampleSize * 2)) >= maxDimension) {
                inSampleSize *= 2
            }
            if (largestSide / inSampleSize > maxDimension) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val transformed = Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            matrix,
            true
        )
        if (transformed !== bitmap && !bitmap.isRecycled) {
            bitmap.recycle()
        }
        return transformed
    }

    internal fun flattenOntoWhiteIfTransparent(source: Bitmap): Bitmap {
        if (!source.hasAlpha()) return source
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, 0f, 0f, null)
        return output
    }

    private fun queryFileSize(resolver: ContentResolver, uri: Uri): Long {
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex != -1 && cursor.moveToFirst() && !cursor.isNull(sizeIndex)) {
                    return cursor.getLong(sizeIndex)
                }
            }
        }
        runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0) return afd.length
            }
        }
        return 0L
    }
}
