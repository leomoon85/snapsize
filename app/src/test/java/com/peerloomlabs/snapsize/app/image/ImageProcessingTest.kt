package com.peerloomlabs.snapsize.app.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.peerloomlabs.snapsize.app.data.OutputFormat
import com.peerloomlabs.snapsize.app.data.PresetRepository
import com.peerloomlabs.snapsize.app.data.ResizerMode
import com.peerloomlabs.snapsize.app.data.SignatureWhiteningLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageProcessingTest {

    private fun createDetailedTestBitmap(width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (y in 0 until height step 8) {
            for (x in 0 until width step 8) {
                paint.color = Color.rgb(
                    (x * 37) % 256,
                    (y * 53) % 256,
                    ((x + y) * 19) % 256
                )
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + 8).toFloat(), (y + 8).toFloat(), paint)
            }
        }
        return bmp
    }

    @Test
    fun resizeExact_producesExactOutputDimensions() {
        val source = createDetailedTestBitmap(1600, 1200)
        val resized = ImageResizer.resizeExact(source, 200, 230)

        assertEquals(200, resized.width)
        assertEquals(230, resized.height)
    }

    @Test
    fun cropAndResize_centeredAspectRatioMatchesTargetRatio() {
        val targetAspect = 200f / 230f
        val rect = CropRect.centeredForAspectRatio(1600, 1200, targetAspect)
        val cropped = ImageCropper.crop(createDetailedTestBitmap(1600, 1200), rect)

        val actualAspect = cropped.width.toFloat() / cropped.height.toFloat()
        assertTrue(
            "Expected aspect ~$targetAspect but got $actualAspect",
            abs(actualAspect - targetAspect) < 0.02f
        )
    }

    @Test
    fun compressToTarget_50KbLimit_staysStrictlyWithin50Kb() {
        val bitmap = createDetailedTestBitmap(413, 531)
        val result = ImageCompressor.compressToTarget(
            bitmap = bitmap,
            maxSizeKb = 50,
            minSizeKb = null,
            format = OutputFormat.JPEG
        )

        assertTrue("Expected <= 51200 bytes, got ${result.sizeBytes}", result.sizeBytes <= 50 * 1024)
        assertTrue(result.withinLimit)

        val decoded = BitmapFactory.decodeByteArray(result.bytes, 0, result.bytes.size)
        assertNotNull(decoded)
        assertEquals(413, decoded.width)
        assertEquals(531, decoded.height)
    }

    @Test
    fun compressToTarget_20To50KbRange_padsCleanlyWhenImageIsTiny() {
        // Solid white 200x230 image compresses naturally to ~2 KB at quality 100
        val plainBitmap = Bitmap.createBitmap(200, 230, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }

        val result = ImageCompressor.compressToTarget(
            bitmap = plainBitmap,
            maxSizeKb = 50,
            minSizeKb = 20,
            format = OutputFormat.JPEG,
            ensureMinKbPadding = true
        )

        assertTrue("Expected >= 20 KB, got ${result.sizeBytes} bytes", result.sizeBytes >= 20 * 1024)
        assertTrue("Expected <= 50 KB, got ${result.sizeBytes} bytes", result.sizeBytes <= 50 * 1024)
        assertTrue(result.withinLimit)
        assertTrue(result.paddedForMinLimit)

        // Verify standard Android JPEG decoder reads the padded JPEG cleanly with exact dimensions
        val decoded = BitmapFactory.decodeByteArray(result.bytes, 0, result.bytes.size)
        assertNotNull("Padded JPEG must decode cleanly", decoded)
        assertEquals(200, decoded.width)
        assertEquals(230, decoded.height)
    }

    @Test
    fun signatureWhitening_turnsLightGrayPaperPureWhiteAndPreservesDarkInk() {
        val sig = Bitmap.createBitmap(140, 60, Bitmap.Config.ARGB_8888)
        // Fill with dull gray paper background (RGB 215, 215, 215)
        sig.eraseColor(Color.rgb(215, 215, 215))
        // Draw dark blue/black ink stroke at center
        sig.setPixel(70, 30, Color.rgb(20, 25, 45))

        val whitened = ImageResizer.applySignatureWhitening(sig, SignatureWhiteningLevel.MEDIUM)

        assertEquals(Color.WHITE, whitened.getPixel(5, 5))
        val inkPixel = whitened.getPixel(70, 30)
        assertTrue("Ink pixel should remain dark", Color.red(inkPixel) < 30)
    }

    @Test
    fun largeCameraImage_inSampleSizeDownsamplesSafely() {
        // Simulate 108 MP camera photo (12000 x 9000)
        val sampleSize = ImageLoader.calculateInSampleSize(12000, 9000, 3072)
        assertTrue("Expected sampleSize >= 4, got $sampleSize", sampleSize >= 4)
        assertTrue((12000 / sampleSize) <= 3072)
    }

    @Test
    fun presetRepository_hasBothPhotoAndSignaturePresets() {
        val photoPresets = PresetRepository.presetsForMode(ResizerMode.PHOTO)
        val sigPresets = PresetRepository.presetsForMode(ResizerMode.SIGNATURE)

        assertTrue(photoPresets.size >= 5)
        assertTrue(sigPresets.size >= 4)
        assertFalse(photoPresets.any { it.maxSizeKb <= 0 })
    }
}
