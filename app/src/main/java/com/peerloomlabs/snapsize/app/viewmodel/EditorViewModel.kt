package com.peerloomlabs.snapsize.app.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.peerloomlabs.snapsize.app.data.ImagePreset
import com.peerloomlabs.snapsize.app.data.OutputFormat
import com.peerloomlabs.snapsize.app.data.PresetRepository
import com.peerloomlabs.snapsize.app.data.ResizerMode
import com.peerloomlabs.snapsize.app.data.SettingsRepository
import com.peerloomlabs.snapsize.app.data.SignatureWhiteningLevel
import com.peerloomlabs.snapsize.app.data.UserSettings
import com.peerloomlabs.snapsize.app.image.CompressionResult
import com.peerloomlabs.snapsize.app.image.CropRect
import com.peerloomlabs.snapsize.app.image.ImageCompressor
import com.peerloomlabs.snapsize.app.image.ImageCropper
import com.peerloomlabs.snapsize.app.image.ImageFileSaver
import com.peerloomlabs.snapsize.app.image.ImageLoadResult
import com.peerloomlabs.snapsize.app.image.ImageLoader
import com.peerloomlabs.snapsize.app.image.ImageResizer
import com.peerloomlabs.snapsize.app.image.SaveResult
import com.peerloomlabs.snapsize.app.monetization.BillingManager
import com.peerloomlabs.snapsize.app.monetization.BillingUiState
import com.peerloomlabs.snapsize.app.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProcessedOutput(
    val previewBitmap: Bitmap,
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val compression: CompressionResult,
    val mode: ResizerMode,
    val presetName: String?,
    val targetMinKb: Int?,
    val targetMaxKb: Int,
    val fileName: String
)

data class EditorUiState(
    val mode: ResizerMode = ResizerMode.PHOTO,
    val selectedPresetId: String? = "photo_standard_200x230",
    val sourceBitmap: Bitmap? = null,
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val originalSizeBytes: Long = 0L,
    val isLoadingImage: Boolean = false,
    val cropRect: CropRect = CropRect.FULL,
    val lockAspectRatio: Boolean = true,
    val widthInput: String = "200",
    val heightInput: String = "230",
    val minKbInput: String = "20",
    val maxKbInput: String = "50",
    val outputFormat: OutputFormat = OutputFormat.JPEG,
    val whiteningLevel: SignatureWhiteningLevel = SignatureWhiteningLevel.OFF,
    val isProcessing: Boolean = false,
    val processedOutput: ProcessedOutput? = null,
    val isSaving: Boolean = false,
    val lastSavedLocation: String? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null
) {
    val targetWidthOrNull: Int?
        get() = widthInput.trim().toIntOrNull()

    val targetHeightOrNull: Int?
        get() = heightInput.trim().toIntOrNull()

    val targetAspectRatio: Float?
        get() {
            val w = targetWidthOrNull
            val h = targetHeightOrNull
            return if (w != null && h != null && w > 0 && h > 0) {
                w.toFloat() / h.toFloat()
            } else {
                null
            }
        }
}

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val billingManager = BillingManager(application, settingsRepository, viewModelScope)

    val billingState: StateFlow<BillingUiState> = billingManager.billingState

    val userSettings: StateFlow<UserSettings> = settingsRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserSettings()
        )

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var processJob: Job? = null

    fun startWithMode(mode: ResizerMode) {
        val settings = userSettings.value
        val defaultPreset = PresetRepository.presetsForMode(mode).firstOrNull()
        val whitening = if (mode == ResizerMode.SIGNATURE && settings.autoWhitenSignature) {
            SignatureWhiteningLevel.MEDIUM
        } else {
            SignatureWhiteningLevel.OFF
        }

        _uiState.update { current ->
            current.copy(
                mode = mode,
                selectedPresetId = defaultPreset?.id,
                widthInput = (defaultPreset?.width ?: if (mode == ResizerMode.PHOTO) 200 else 140).toString(),
                heightInput = (defaultPreset?.height ?: if (mode == ResizerMode.PHOTO) 230 else 60).toString(),
                minKbInput = defaultPreset?.minSizeKb?.toString() ?: "",
                maxKbInput = (defaultPreset?.maxSizeKb
                    ?: if (mode == ResizerMode.PHOTO) settings.defaultPhotoMaxKb else settings.defaultSignatureMaxKb
                    ).toString(),
                outputFormat = defaultPreset?.format ?: OutputFormat.JPEG,
                lockAspectRatio = true,
                whiteningLevel = whitening,
                processedOutput = null,
                lastSavedLocation = null,
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun startWithPreset(preset: ImagePreset) {
        val settings = userSettings.value
        val whitening = if (preset.mode == ResizerMode.SIGNATURE && settings.autoWhitenSignature) {
            SignatureWhiteningLevel.MEDIUM
        } else {
            SignatureWhiteningLevel.OFF
        }

        _uiState.update { current ->
            current.copy(
                mode = preset.mode,
                selectedPresetId = preset.id,
                widthInput = preset.width.toString(),
                heightInput = preset.height.toString(),
                minKbInput = preset.minSizeKb?.toString() ?: "",
                maxKbInput = preset.maxSizeKb.toString(),
                outputFormat = preset.format,
                lockAspectRatio = true,
                whiteningLevel = whitening,
                processedOutput = null,
                lastSavedLocation = null,
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun startCustomResize() {
        val settings = userSettings.value
        _uiState.update { current ->
            current.copy(
                mode = ResizerMode.PHOTO,
                selectedPresetId = null,
                widthInput = "300",
                heightInput = "400",
                minKbInput = "",
                maxKbInput = settings.defaultPhotoMaxKb.toString(),
                outputFormat = OutputFormat.JPEG,
                lockAspectRatio = false,
                whiteningLevel = SignatureWhiteningLevel.OFF,
                processedOutput = null,
                lastSavedLocation = null,
                errorMessage = null,
                statusMessage = null
            )
        }
    }

    fun onImageSelected(uri: Uri, onNavigateToEditor: () -> Unit) {
        loadJob?.cancel()
        processJob?.cancel()

        _uiState.update {
            it.copy(
                isLoadingImage = true,
                errorMessage = null,
                statusMessage = null,
                processedOutput = null,
                lastSavedLocation = null
            )
        }

        loadJob = viewModelScope.launch {
            when (val result = ImageLoader.loadFromUri(getApplication(), uri)) {
                is ImageLoadResult.Success -> {
                    val loaded = result.image
                    val state = _uiState.value
                    val initialCrop = computeInitialCrop(
                        bitmap = loaded.bitmap,
                        lockAspect = state.lockAspectRatio,
                        targetAspect = state.targetAspectRatio
                    )

                    _uiState.update { current ->
                        current.copy(
                            sourceBitmap = loaded.bitmap,
                            originalWidth = loaded.originalWidth,
                            originalHeight = loaded.originalHeight,
                            originalSizeBytes = loaded.originalSizeBytes,
                            cropRect = initialCrop,
                            isLoadingImage = false,
                            errorMessage = null
                        )
                    }
                    onNavigateToEditor()
                }
                is ImageLoadResult.Error -> {
                    _uiState.update { current ->
                        current.copy(
                            isLoadingImage = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun selectPresetInEditor(preset: ImagePreset) {
        _uiState.update { current ->
            val updatedCrop = if (current.lockAspectRatio && current.sourceBitmap != null) {
                CropRect.centeredForAspectRatio(
                    sourceWidth = current.sourceBitmap.width,
                    sourceHeight = current.sourceBitmap.height,
                    targetAspect = preset.aspectRatio
                )
            } else {
                current.cropRect
            }

            current.copy(
                mode = preset.mode,
                selectedPresetId = preset.id,
                widthInput = preset.width.toString(),
                heightInput = preset.height.toString(),
                minKbInput = preset.minSizeKb?.toString() ?: "",
                maxKbInput = preset.maxSizeKb.toString(),
                outputFormat = preset.format,
                cropRect = updatedCrop,
                errorMessage = null
            )
        }
    }

    fun clearPresetToCustom() {
        _uiState.update { it.copy(selectedPresetId = null) }
    }

    fun updateWidthInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(4)
        _uiState.update { current ->
            val newW = digits.toIntOrNull()
            val curH = current.targetHeightOrNull
            val updatedCrop = if (
                current.lockAspectRatio &&
                current.sourceBitmap != null &&
                newW != null && newW >= ImageResizer.MIN_OUTPUT_PX &&
                curH != null && curH >= ImageResizer.MIN_OUTPUT_PX
            ) {
                CropRect.centeredForAspectRatio(
                    current.sourceBitmap.width,
                    current.sourceBitmap.height,
                    newW.toFloat() / curH.toFloat()
                )
            } else {
                current.cropRect
            }
            current.copy(
                widthInput = digits,
                selectedPresetId = null,
                cropRect = updatedCrop,
                errorMessage = null
            )
        }
    }

    fun updateHeightInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(4)
        _uiState.update { current ->
            val curW = current.targetWidthOrNull
            val newH = digits.toIntOrNull()
            val updatedCrop = if (
                current.lockAspectRatio &&
                current.sourceBitmap != null &&
                curW != null && curW >= ImageResizer.MIN_OUTPUT_PX &&
                newH != null && newH >= ImageResizer.MIN_OUTPUT_PX
            ) {
                CropRect.centeredForAspectRatio(
                    current.sourceBitmap.width,
                    current.sourceBitmap.height,
                    curW.toFloat() / newH.toFloat()
                )
            } else {
                current.cropRect
            }
            current.copy(
                heightInput = digits,
                selectedPresetId = null,
                cropRect = updatedCrop,
                errorMessage = null
            )
        }
    }

    fun updateMinKbInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(4)
        _uiState.update {
            it.copy(
                minKbInput = digits,
                selectedPresetId = null,
                errorMessage = null
            )
        }
    }

    fun updateMaxKbInput(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(5)
        _uiState.update {
            it.copy(
                maxKbInput = digits,
                selectedPresetId = null,
                errorMessage = null
            )
        }
    }

    fun updateOutputFormat(format: OutputFormat) {
        _uiState.update {
            it.copy(
                outputFormat = format,
                errorMessage = null
            )
        }
    }

    fun updateWhiteningLevel(level: SignatureWhiteningLevel) {
        _uiState.update {
            it.copy(
                whiteningLevel = level,
                errorMessage = null
            )
        }
    }

    fun setLockAspectRatio(locked: Boolean) {
        _uiState.update { current ->
            val newCrop = if (locked && current.sourceBitmap != null && current.targetAspectRatio != null) {
                CropRect.centeredForAspectRatio(
                    current.sourceBitmap.width,
                    current.sourceBitmap.height,
                    current.targetAspectRatio!!
                )
            } else {
                current.cropRect
            }
            current.copy(
                lockAspectRatio = locked,
                cropRect = newCrop
            )
        }
    }

    fun updateCropRect(rect: CropRect) {
        _uiState.update { it.copy(cropRect = rect.validated()) }
    }

    fun resetCrop() {
        _uiState.update { current ->
            val bmp = current.sourceBitmap ?: return@update current
            val resetRect = computeInitialCrop(
                bitmap = bmp,
                lockAspect = current.lockAspectRatio,
                targetAspect = current.targetAspectRatio
            )
            current.copy(cropRect = resetRect)
        }
    }

    fun rotateSourceImage90() {
        val source = _uiState.value.sourceBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val rotated = ImageCropper.rotate90Clockwise(source)
            _uiState.update { current ->
                val resetRect = computeInitialCrop(
                    bitmap = rotated,
                    lockAspect = current.lockAspectRatio,
                    targetAspect = current.targetAspectRatio
                )
                current.copy(
                    sourceBitmap = rotated,
                    originalWidth = current.originalHeight,
                    originalHeight = current.originalWidth,
                    cropRect = resetRect
                )
            }
        }
    }

    fun processImage(onSuccess: () -> Unit) {
        val state = _uiState.value
        val source = state.sourceBitmap
        if (source == null) {
            _uiState.update { it.copy(errorMessage = "Please select an image first.") }
            return
        }

        val targetW = state.widthInput.toIntOrNull()
        val targetH = state.heightInput.toIntOrNull()
        if (targetW == null || targetW !in ImageResizer.MIN_OUTPUT_PX..ImageResizer.MAX_OUTPUT_PX) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid width between ${ImageResizer.MIN_OUTPUT_PX} and ${ImageResizer.MAX_OUTPUT_PX} px.")
            }
            return
        }
        if (targetH == null || targetH !in ImageResizer.MIN_OUTPUT_PX..ImageResizer.MAX_OUTPUT_PX) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid height between ${ImageResizer.MIN_OUTPUT_PX} and ${ImageResizer.MAX_OUTPUT_PX} px.")
            }
            return
        }

        val maxKb = state.maxKbInput.toIntOrNull()
        if (maxKb == null || maxKb !in 2..10240) {
            _uiState.update {
                it.copy(errorMessage = "Enter a valid maximum file size between 2 and 10,240 KB.")
            }
            return
        }

        val minKb = if (state.minKbInput.isBlank()) null else state.minKbInput.toIntOrNull()
        if (state.minKbInput.isNotBlank() && (minKb == null || minKb < 1)) {
            _uiState.update {
                it.copy(errorMessage = "Minimum KB must be a positive number (or leave it blank).")
            }
            return
        }
        if (minKb != null && minKb >= maxKb) {
            _uiState.update {
                it.copy(errorMessage = "Minimum KB ($minKb KB) must be smaller than Maximum KB ($maxKb KB).")
            }
            return
        }

        processJob?.cancel()
        _uiState.update {
            it.copy(
                isProcessing = true,
                errorMessage = null,
                statusMessage = null,
                lastSavedLocation = null
            )
        }

        val ensureMinPadding = userSettings.value.ensureMinKbRange
        val presetName = state.selectedPresetId?.let { PresetRepository.findById(it)?.name }

        processJob = viewModelScope.launch {
            try {
                val output = withContext(Dispatchers.Default) {
                    ensureActive()
                    val cropped = ImageCropper.crop(source, state.cropRect)
                    ensureActive()
                    val resized = ImageResizer.resizeExact(cropped, targetW, targetH)
                    if (resized !== cropped && cropped !== source && !cropped.isRecycled) {
                        cropped.recycle()
                    }
                    ensureActive()

                    val processedBitmap = if (state.whiteningLevel != SignatureWhiteningLevel.OFF) {
                        val whitened = ImageResizer.applySignatureWhitening(resized, state.whiteningLevel)
                        if (whitened !== resized && resized !== source && !resized.isRecycled) {
                            resized.recycle()
                        }
                        whitened
                    } else {
                        resized
                    }

                    ensureActive()
                    val compression = ImageCompressor.compressToTarget(
                        bitmap = processedBitmap,
                        maxSizeKb = maxKb,
                        minSizeKb = minKb,
                        format = state.outputFormat,
                        ensureMinKbPadding = ensureMinPadding
                    )

                    // Decode compressed bytes so preview displays exact compressed appearance
                    val decodedPreview = BitmapFactory.decodeByteArray(
                        compression.bytes,
                        0,
                        compression.bytes.size
                    ) ?: processedBitmap

                    if (decodedPreview !== processedBitmap && processedBitmap !== source && !processedBitmap.isRecycled) {
                        processedBitmap.recycle()
                    }

                    val nextName = settingsRepository.nextOutputFileName(
                        mode = state.mode,
                        format = state.outputFormat
                    )

                    ProcessedOutput(
                        previewBitmap = decodedPreview,
                        bytes = compression.bytes,
                        width = decodedPreview.width,
                        height = decodedPreview.height,
                        compression = compression,
                        mode = state.mode,
                        presetName = presetName,
                        targetMinKb = minKb,
                        targetMaxKb = maxKb,
                        fileName = nextName
                    )
                }

                _uiState.update { current ->
                    current.copy(
                        isProcessing = false,
                        processedOutput = output,
                        errorMessage = null
                    )
                }
                onSuccess()
            } catch (ce: CancellationException) {
                throw ce
            } catch (oom: OutOfMemoryError) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = "Out of memory while processing. Try smaller pixel dimensions."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = "Processing failed: ${e.localizedMessage ?: "Unexpected error"}"
                    )
                }
            }
        }
    }

    fun saveOutputToGallery() {
        val output = _uiState.value.processedOutput ?: return
        if (_uiState.value.isSaving) return

        _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            when (
                val result = ImageFileSaver.saveToGallery(
                    context = getApplication(),
                    bytes = output.bytes,
                    fileName = output.fileName,
                    format = output.compression.format
                )
            ) {
                is SaveResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            lastSavedLocation = result.displayLocation,
                            statusMessage = "Saved to ${result.displayLocation}"
                        )
                    }
                }
                is SaveResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun saveOutputToCustomUri(uri: Uri) {
        val output = _uiState.value.processedOutput ?: return
        _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
        viewModelScope.launch {
            when (
                val result = ImageFileSaver.saveToDocumentUri(
                    context = getApplication(),
                    targetUri = uri,
                    bytes = output.bytes,
                    fileName = output.fileName
                )
            ) {
                is SaveResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            lastSavedLocation = result.displayLocation,
                            statusMessage = result.displayLocation
                        )
                    }
                }
                is SaveResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun shareProcessedOutput(onShareIntentReady: (Intent) -> Unit) {
        val output = _uiState.value.processedOutput ?: return
        viewModelScope.launch {
            val result = ImageFileSaver.createShareIntent(
                context = getApplication(),
                bytes = output.bytes,
                fileName = output.fileName,
                format = output.compression.format
            )
            result.onSuccess { chooser ->
                onShareIntentReady(chooser)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = "Could not prepare file for sharing: ${err.localizedMessage ?: "Error"}")
                }
            }
        }
    }

    fun dismissMessages() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    // Settings actions
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDefaultPhotoMaxKb(kb: Int) {
        viewModelScope.launch { settingsRepository.setDefaultPhotoMaxKb(kb) }
    }

    fun setDefaultSignatureMaxKb(kb: Int) {
        viewModelScope.launch { settingsRepository.setDefaultSignatureMaxKb(kb) }
    }

    fun setAutoWhitenSignature(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoWhitenSignature(enabled) }
    }

    fun setEnsureMinKbRange(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEnsureMinKbRange(enabled) }
    }

    // Billing actions
    fun launchProPurchase(activity: Activity) {
        billingManager.launchPurchaseFlow(activity)
    }

    fun restoreProPurchases() {
        billingManager.restorePurchases()
    }

    fun dismissBillingMessage() {
        billingManager.clearMessage()
    }

    override fun onCleared() {
        super.onCleared()
        billingManager.endConnection()
    }

    private fun computeInitialCrop(
        bitmap: Bitmap,
        lockAspect: Boolean,
        targetAspect: Float?
    ): CropRect {
        return if (lockAspect && targetAspect != null) {
            CropRect.centeredForAspectRatio(bitmap.width, bitmap.height, targetAspect)
        } else {
            CropRect.FULL
        }
    }
}
