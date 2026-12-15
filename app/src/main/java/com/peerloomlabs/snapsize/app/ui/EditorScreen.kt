package com.peerloomlabs.snapsize.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CropRotate
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.peerloomlabs.snapsize.app.data.ImagePreset
import com.peerloomlabs.snapsize.app.data.OutputFormat
import com.peerloomlabs.snapsize.app.data.PresetRepository
import com.peerloomlabs.snapsize.app.data.ResizerMode
import com.peerloomlabs.snapsize.app.data.SignatureWhiteningLevel
import com.peerloomlabs.snapsize.app.image.CropRect
import com.peerloomlabs.snapsize.app.ui.components.InteractiveCropBox
import com.peerloomlabs.snapsize.app.viewmodel.EditorUiState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    uiState: EditorUiState,
    onBack: () -> Unit,
    onPickDifferentImage: () -> Unit,
    onPresetSelected: (ImagePreset) -> Unit,
    onCustomModeSelected: () -> Unit,
    onWidthChanged: (String) -> Unit,
    onHeightChanged: (String) -> Unit,
    onMinKbChanged: (String) -> Unit,
    onMaxKbChanged: (String) -> Unit,
    onFormatChanged: (OutputFormat) -> Unit,
    onWhiteningChanged: (SignatureWhiteningLevel) -> Unit,
    onLockAspectChanged: (Boolean) -> Unit,
    onCropRectChanged: (CropRect) -> Unit,
    onResetCrop: () -> Unit,
    onRotate90: () -> Unit,
    onDismissError: () -> Unit,
    onContinueClick: () -> Unit
) {
    val bitmap = uiState.sourceBitmap
    val modePresets = PresetRepository.presetsForMode(uiState.mode)
    val quickKbTargets = if (uiState.mode == ResizerMode.SIGNATURE) {
        listOf(10, 20, 30, 50)
    } else {
        listOf(20, 50, 100, 200)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Edit ${uiState.mode.displayName}")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onPickDifferentImage) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${uiState.widthInput.ifBlank { "?" }} × ${uiState.heightInput.ifBlank { "?" }} px",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val kbSummary = if (uiState.minKbInput.isNotBlank()) {
                            "${uiState.minKbInput}–${uiState.maxKbInput.ifBlank { "?" }} KB"
                        } else {
                            "Max ${uiState.maxKbInput.ifBlank { "?" }} KB"
                        }
                        Text(
                            text = "$kbSummary • ${uiState.outputFormat.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onContinueClick,
                        enabled = !uiState.isProcessing && bitmap != null,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        if (uiState.isProcessing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Processing...")
                        } else {
                            Text("Resize & Preview")
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (bitmap == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No image selected.")
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onPickDifferentImage) {
                        Text("Select Image")
                    }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Error Banner
            if (uiState.errorMessage != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissError) {
                            Text("OK")
                        }
                    }
                }
            }

            // 1. Interactive Crop Workspace
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    InteractiveCropBox(
                        bitmap = bitmap,
                        cropRect = uiState.cropRect,
                        lockAspectRatio = uiState.lockAspectRatio,
                        targetAspectRatio = uiState.targetAspectRatio,
                        onCropRectChange = onCropRectChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val cropPxW = (uiState.cropRect.widthFraction * uiState.originalWidth)
                        .roundToInt().coerceAtLeast(1)
                    val cropPxH = (uiState.cropRect.heightFraction * uiState.originalHeight)
                        .roundToInt().coerceAtLeast(1)
                    val origKbLabel = if (uiState.originalSizeBytes > 0) {
                        val origKb = uiState.originalSizeBytes / 1024.0
                        if (origKb >= 1024) {
                            String.format(Locale.US, " (%.1f MB)", origKb / 1024.0)
                        } else {
                            String.format(Locale.US, " (%.0f KB)", origKb)
                        }
                    } else {
                        ""
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Selected region: $cropPxW × $cropPxH px",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Original: ${uiState.originalWidth} × ${uiState.originalHeight} px$origKbLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = onRotate90,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 10.dp,
                                    vertical = 6.dp
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CropRotate,
                                    contentDescription = "Rotate 90 degrees",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Rotate", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = onResetCrop,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 10.dp,
                                    vertical = 6.dp
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = "Reset crop",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Reset", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // 2. Preset Selector Chips
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Preset Template",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.selectedPresetId == null,
                            onClick = onCustomModeSelected,
                            label = { Text("Custom") }
                        )
                        modePresets.forEach { preset ->
                            FilterChip(
                                selected = uiState.selectedPresetId == preset.id,
                                onClick = { onPresetSelected(preset) },
                                label = { Text("${preset.name} (${preset.width}×${preset.height})") }
                            )
                        }
                    }
                }
            }

            // 3. Pixel Dimensions & Aspect Ratio Lock
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Output Dimensions (Pixels)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.widthInput,
                            onValueChange = onWidthChanged,
                            label = { Text("Width (px)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.heightInput,
                            onValueChange = onHeightChanged,
                            label = { Text("Height (px)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lock crop box to output ratio",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Prevents photo or signature from stretching",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.lockAspectRatio,
                            onCheckedChange = onLockAspectChanged
                        )
                    }
                }
            }

            // 4. Target KB Size Limit & Output Format
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Target File Size (KB) & Format",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.minKbInput,
                            onValueChange = onMinKbChanged,
                            label = { Text("Min KB (Optional)") },
                            placeholder = { Text("e.g. 20") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.maxKbInput,
                            onValueChange = onMaxKbChanged,
                            label = { Text("Max KB (Limit)") },
                            placeholder = { Text("e.g. 50") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quick Max:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        quickKbTargets.forEach { kb ->
                            FilterChip(
                                selected = uiState.maxKbInput == kb.toString(),
                                onClick = { onMaxKbChanged(kb.toString()) },
                                label = { Text("$kb KB") }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Format:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        OutputFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = uiState.outputFormat == fmt,
                                onClick = { onFormatChanged(fmt) },
                                label = {
                                    Text(
                                        if (fmt == OutputFormat.JPEG) "JPEG (Recommended for KB)"
                                        else "PNG"
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 5. White Background / Signature Enhancer
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (uiState.mode == ResizerMode.SIGNATURE) {
                                    "Signature Paper Whitening"
                                } else {
                                    "White Paper Contrast (For Signatures/Docs)"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Brightens dull gray paper shading to clean white",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SignatureWhiteningLevel.entries.forEach { level ->
                            FilterChip(
                                selected = uiState.whiteningLevel == level,
                                onClick = { onWhiteningChanged(level) },
                                label = { Text(level.displayName) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
