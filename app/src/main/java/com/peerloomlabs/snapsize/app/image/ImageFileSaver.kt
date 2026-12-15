package com.peerloomlabs.snapsize.app.image

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.peerloomlabs.snapsize.app.data.OutputFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

sealed class SaveResult {
    data class Success(
        val uri: Uri,
        val fileName: String,
        val displayLocation: String
    ) : SaveResult()

    data class Error(val message: String) : SaveResult()
}

object ImageFileSaver {

    private const val ALBUM_FOLDER = "SnapSize"
    private const val SHARE_CACHE_SUBDIR = "shared_images"

    /**
     * Saves processed bytes to Pictures/SnapSize without overwriting any existing user image.
     * Uses scoped MediaStore on Android 10+ (zero permissions required).
     */
    suspend fun saveToGallery(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        format: OutputFormat
    ): SaveResult = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val relativePath = "${Environment.DIRECTORY_PICTURES}/$ALBUM_FOLDER"
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }

                val itemUri = resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                ) ?: return@withContext SaveResult.Error(
                    "Could not create output file in Gallery. Check available device storage."
                )

                try {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: throw IOException("Unable to open output stream.")

                    val completeValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(itemUri, completeValues, null, null)

                    SaveResult.Success(
                        uri = itemUri,
                        fileName = fileName,
                        displayLocation = "Pictures/$ALBUM_FOLDER/$fileName"
                    )
                } catch (e: Exception) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val picturesDir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_PICTURES
                )
                val albumDir = File(picturesDir, ALBUM_FOLDER)
                if (!albumDir.exists() && !albumDir.mkdirs()) {
                    return@withContext SaveResult.Error(
                        "Unable to access Pictures folder. Please use 'Save As...' instead."
                    )
                }

                val outFile = uniqueFile(albumDir, fileName)
                FileOutputStream(outFile).use { out ->
                    out.write(bytes)
                    out.flush()
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(outFile.absolutePath),
                    arrayOf(format.mimeType),
                    null
                )
                SaveResult.Success(
                    uri = Uri.fromFile(outFile),
                    fileName = outFile.name,
                    displayLocation = "Pictures/$ALBUM_FOLDER/${outFile.name}"
                )
            }
        } catch (e: IOException) {
            SaveResult.Error(
                "Could not save file (storage may be full): ${e.localizedMessage ?: "I/O error"}"
            )
        } catch (e: SecurityException) {
            SaveResult.Error(
                "Storage permission required on older Android. Try using 'Save As...' to pick a folder."
            )
        } catch (e: Exception) {
            SaveResult.Error(
                "Save failed: ${e.localizedMessage ?: "Unexpected error"}"
            )
        }
    }

    /**
     * Writes processed bytes to a user-chosen Storage Access Framework document URI.
     */
    suspend fun saveToDocumentUri(
        context: Context,
        targetUri: Uri,
        bytes: ByteArray,
        fileName: String
    ): SaveResult = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(targetUri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return@withContext SaveResult.Error("Could not open selected destination file.")

            SaveResult.Success(
                uri = targetUri,
                fileName = fileName,
                displayLocation = "Saved to selected folder ($fileName)"
            )
        } catch (e: Exception) {
            SaveResult.Error("Could not save file: ${e.localizedMessage ?: "Write error"}")
        }
    }

    /**
     * Prepares a temporary file in app cache and returns a ready-to-launch chooser Intent.
     */
    suspend fun createShareIntent(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        format: OutputFormat
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val shareDir = File(context.cacheDir, SHARE_CACHE_SUBDIR)
            if (shareDir.exists()) {
                // Clean up stale shared files so app cache stays tiny
                shareDir.listFiles()?.forEach { runCatching { it.delete() } }
            } else {
                shareDir.mkdirs()
            }

            val shareFile = File(shareDir, fileName)
            FileOutputStream(shareFile).use { out ->
                out.write(bytes)
                out.flush()
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                shareFile
            )

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, "Share $fileName")
        }
    }

    private fun uniqueFile(dir: File, desiredName: String): File {
        var candidate = File(dir, desiredName)
        if (!candidate.exists()) return candidate
        val dot = desiredName.lastIndexOf('.')
        val base = if (dot > 0) desiredName.substring(0, dot) else desiredName
        val ext = if (dot > 0) desiredName.substring(dot) else ""
        var counter = 2
        while (candidate.exists() && counter < 1000) {
            candidate = File(dir, "${base}_$counter$ext")
            counter++
        }
        return candidate
    }
}
