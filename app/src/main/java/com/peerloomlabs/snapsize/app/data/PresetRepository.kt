package com.peerloomlabs.snapsize.app.data

object PresetRepository {

    val allPresets: List<ImagePreset> = listOf(
        // Photo Presets
        ImagePreset(
            id = "photo_standard_200x230",
            name = "Standard Form Photo",
            subtitle = "Common recruitment & banking size (200×230)",
            mode = ResizerMode.PHOTO,
            width = 200,
            height = 230,
            minSizeKb = 20,
            maxSizeKb = 50,
            format = OutputFormat.JPEG
        ),
        ImagePreset(
            id = "photo_passport_35x45mm",
            name = "Passport / Exam (3.5 × 4.5 cm)",
            subtitle = "300 DPI standard portrait (413×531)",
            mode = ResizerMode.PHOTO,
            width = 413,
            height = 531,
            minSizeKb = 20,
            maxSizeKb = 50,
            format = OutputFormat.JPEG
        ),
        ImagePreset(
            id = "photo_square_350",
            name = "Square Application Photo",
            subtitle = "1:1 square format (350×350)",
            mode = ResizerMode.PHOTO,
            width = 350,
            height = 350,
            minSizeKb = 20,
            maxSizeKb = 100,
            format = OutputFormat.JPEG
        ),
        ImagePreset(
            id = "photo_passport_600",
            name = "Passport / Visa Square HD",
            subtitle = "2×2 inch 300 DPI format (600×600)",
            mode = ResizerMode.PHOTO,
            width = 600,
            height = 600,
            minSizeKb = 50,
            maxSizeKb = 200,
            format = OutputFormat.JPEG
        ),
        ImagePreset(
            id = "photo_compact_150x200",
            name = "Compact Stamp Photo",
            subtitle = "Small portal upload (150×200)",
            mode = ResizerMode.PHOTO,
            width = 150,
            height = 200,
            minSizeKb = 10,
            maxSizeKb = 30,
            format = OutputFormat.JPEG
        ),

        // Signature Presets
        ImagePreset(
            id = "sig_standard_140x60",
            name = "Standard Exam Signature",
            subtitle = "Common banking & recruitment size (140×60)",
            mode = ResizerMode.SIGNATURE,
            width = 140,
            height = 60,
            minSizeKb = 10,
            maxSizeKb = 20,
            format = OutputFormat.JPEG
        ),
        ImagePreset(
            id = "sig_wide_300x100",
            name = "Wide Form Signature",
            subtitle = "3:1 horizontal signature box (300×100)",
            mode = ResizerMode.SIGNATURE,
            width = 300,
            height = 100,
            minSizeKb = 10,
            maxSizeKb = 30,
            format = OutputFormat.JPEG
        ),
        ImagePreset(
            id = "sig_strict_low_kb",
            name = "Strict Low-KB Signature",
            subtitle = "Compact portal limit (160×56, up to 12 KB)",
            mode = ResizerMode.SIGNATURE,
            width = 160,
            height = 56,
            minSizeKb = 4,
            maxSizeKb = 12,
            format = OutputFormat.JPEG
        ),
        ImagePreset(
            id = "sig_high_clarity_400x150",
            name = "High-Clarity Signature",
            subtitle = "Larger document signature (400×150)",
            mode = ResizerMode.SIGNATURE,
            width = 400,
            height = 150,
            minSizeKb = 20,
            maxSizeKb = 50,
            format = OutputFormat.JPEG
        )
    )

    fun presetsForMode(mode: ResizerMode): List<ImagePreset> {
        return allPresets.filter { it.mode == mode }
    }

    fun findById(id: String): ImagePreset? {
        return allPresets.find { it.id == id }
    }
}
