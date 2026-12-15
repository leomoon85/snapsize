package com.peerloomlabs.snapsize.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.peerloomlabs.snapsize.app.R
import com.peerloomlabs.snapsize.app.data.OutputFormat
import com.peerloomlabs.snapsize.app.ui.theme.ValidationPassContainer
import com.peerloomlabs.snapsize.app.ui.theme.ValidationPassGreen
import com.peerloomlabs.snapsize.app.ui.theme.ValidationWarnAmber
import com.peerloomlabs.snapsize.app.ui.theme.ValidationWarnContainer
import com.peerloomlabs.snapsize.app.viewmodel.EditorUiState
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreviewScreen(
    uiState: EditorUiState,
    onBackToEditor: () -> Unit,
    onDoneHome: () -> Unit,
    onSaveToGallery: () -> Unit,
    onSaveToCustomUri: (Uri) -> Unit,
    onShareClick: () -> Unit,
    onDismissMessages: () -> Unit
) {
    val output = uiState.processedOutput

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            output?.compression?.format?.mimeType ?: "image/jpeg"
        )
    ) { targetUri: Uri? ->
        if (targetUri != null) {
            onSaveToCustomUri(targetUri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Preview & Save") },
                navigationIcon = {
                    IconButton(onClick = onBackToEditor) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Edit again"
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onDoneHome) {
                        Icon(
                            imageVector = Icons.Outlined.Home,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Home")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (output == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No processed image yet.")
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = onBackToEditor) {
                        Text("Back to Editor")
                    }
                }
            }
            return@Scaffold
        }

        val comp = output.compression
        val previewImageBitmap = remember(output.previewBitmap) {
            output.previewBitmap.asImageBitmap()
        }
        val formattedBytes = remember(comp.sizeBytes) {
            NumberFormat.getNumberInstance(Locale.US).format(comp.sizeBytes)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Validation Status Banner
            val passed = comp.withinLimit
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (passed) ValidationPassContainer else ValidationWarnContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = if (passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (passed) ValidationPassGreen else ValidationWarnAmber,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (passed) {
                                "Output Validation Passed"
                            } else {
                                "File Size Outside Target Limit"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = Color(0xFF161C24),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val explanation = when {
                            passed -> "The output meets your exact ${output.width} × ${output.height} px dimensions and KB limit."
                            !comp.withinMaxLimit && comp.format == OutputFormat.PNG ->
                                "PNG is lossless and produced ${comp.formattedSizeKb} (limit: ${output.targetMaxKb} KB). Tap 'Edit Again' and switch Format to JPEG."
                            !comp.withinMaxLimit ->
                                "Even at minimum JPEG quality (1%), ${output.width} × ${output.height} px requires ${comp.formattedSizeKb} (limit: ${output.targetMaxKb} KB). Try slightly smaller pixel dimensions."
                            else ->
                                "Output is ${comp.formattedSizeKb}, which is below your ${output.targetMinKb} KB minimum."
                        }
                        Text(
                            text = explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF2B3440)
                        )
                    }
                }
            }

            // 2. Final Output Image Preview Card
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Actual Compressed Preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 260.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFE6EBF2))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = previewImageBitmap,
                            contentDescription = "Final resized image preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .border(1.dp, Color(0xFFBFC8D6))
                                .background(Color.White)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = output.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Technical Specification Summary Table
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Technical Details",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    SpecRow(
                        label = "Dimensions",
                        value = "${output.width} × ${output.height} px"
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SpecRow(
                        label = "Actual File Size",
                        value = "${comp.formattedSizeKb} ($formattedBytes bytes)",
                        highlightColor = if (passed) ValidationPassGreen else ValidationWarnAmber
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    val targetText = if (output.targetMinKb != null) {
                        "${output.targetMinKb}–${output.targetMaxKb} KB"
                    } else {
                        "Up to ${output.targetMaxKb} KB"
                    }
                    SpecRow(
                        label = "Target Limit",
                        value = targetText
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    val qualityText = if (comp.format == OutputFormat.JPEG) {
                        "JPEG • Quality ${comp.quality}%"
                    } else {
                        "PNG • Lossless"
                    }
                    SpecRow(
                        label = "Format & Compression",
                        value = qualityText
                    )

                    if (output.presetName != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        SpecRow(
                            label = "Preset",
                            value = output.presetName
                        )
                    }
                }
            }

            // Save / Error status notifications
            if (uiState.statusMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = uiState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissMessages) {
                            Text("OK")
                        }
                    }
                }
            }

            if (uiState.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissMessages) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            // 4. Primary Save & Share Actions
            Button(
                onClick = onSaveToGallery,
                enabled = !uiState.isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (uiState.isSaving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Saving...")
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (uiState.lastSavedLocation != null) "Saved • Save Copy Again" else "Save to Gallery",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onShareClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share")
                }

                OutlinedButton(
                    onClick = { saveAsLauncher.launch(output.fileName) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save As...")
                }
            }

            OutlinedButton(
                onClick = onBackToEditor,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Edit Dimensions or Crop Again")
            }

            Text(
                text = stringResource(R.string.disclaimer_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun SpecRow(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
