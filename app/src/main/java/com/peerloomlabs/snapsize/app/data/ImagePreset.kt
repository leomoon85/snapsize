package com.peerloomlabs.snapsize.app.data

enum class ResizerMode(
    val displayName: String,
    val filePrefix: String
) {
    PHOTO(displayName = "Photo", filePrefix = "SnapSize_Photo"),
    SIGNATURE(displayName = "Signature", filePrefix = "SnapSize_Signature")
}

enum class OutputFormat(
    val displayName: String,
    val extension: String,
    val mimeType: String
) {
    JPEG(displayName = "JPEG", extension = "jpg", mimeType = "image/jpeg"),
    PNG(displayName = "PNG", extension = "png", mimeType = "image/png")
}

enum class SignatureWhiteningLevel(
    val displayName: String,
    val description: String,
    val whitePoint: Int,
    val blackPoint: Int
) {
    OFF(
        displayName = "Original",
        description = "Keep original paper background",
        whitePoint = 255,
        blackPoint = 0
    ),
    LIGHT(
        displayName = "Light",
        description = "Brighten light paper shading",
        whitePoint = 225,
        blackPoint = 30
    ),
    MEDIUM(
        displayName = "Clean White",
        description = "Recommended for white paper photos",
        whitePoint = 198,
        blackPoint = 52
    ),
    STRONG(
        displayName = "High Contrast",
        description = "Remove darker shadows & sharpen ink",
        whitePoint = 168,
        blackPoint = 72
    )
}

data class ImagePreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val mode: ResizerMode,
    val width: Int,
    val height: Int,
    val minSizeKb: Int?,
    val maxSizeKb: Int,
    val format: OutputFormat = OutputFormat.JPEG
) {
    val dimensionsLabel: String
        get() = "$width × $height px"

    val sizeLimitLabel: String
        get() = if (minSizeKb != null && minSizeKb > 0) {
            "$minSizeKb–$maxSizeKb KB"
        } else {
            "Max $maxSizeKb KB"
        }

    val aspectRatio: Float
        get() = if (height > 0) width.toFloat() / height.toFloat() else 1f
}
