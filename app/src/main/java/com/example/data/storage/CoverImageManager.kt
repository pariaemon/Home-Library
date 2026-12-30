package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class SavedCoverPair(
    val fullPath: String,
    val thumbnailPath: String
)

class CoverImageManager(private val context: Context) {

    val coversDir: File by lazy {
        File(context.filesDir, "covers").apply { mkdirs() }
    }

    val thumbnailsDir: File by lazy {
        File(context.filesDir, "thumbnails").apply { mkdirs() }
    }

    private val cameraCacheDir: File by lazy {
        File(context.cacheDir, "camera_captures").apply { mkdirs() }
    }

    fun createCameraCaptureUri(): Pair<Uri, File> {
        val tempFile = File(cameraCacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return uri to tempFile
    }

    /**
     * Imports an image URI (from Photo Picker or Camera), respects EXIF rotation,
     * compresses a full cover (max 1200px) and generates a crisp thumbnail (max 420px)
     * in app-managed offline storage.
     */
    suspend fun saveCoverFromUri(uri: Uri): SavedCoverPair? = withContext(Dispatchers.IO) {
        val baseName = "cover_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val fullFile = File(coversDir, "$baseName.jpg")
        val thumbFile = File(thumbnailsDir, "${baseName}_thumb.jpg")
        runCatching {
            val decoded = decodeSampledBitmap(uri, maxDimension = 1200) ?: return@withContext null
            var rotated: Bitmap? = null
            var fullBitmap: Bitmap? = null
            var thumbBitmap: Bitmap? = null
            try {
                rotated = rotateUsingExif(uri, decoded)
                fullBitmap = scaleDownIfNeeded(rotated, maxEdge = 1200)
                val fullOk = FileOutputStream(fullFile).use { out ->
                    fullBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                thumbBitmap = scaleDownIfNeeded(fullBitmap, maxEdge = 420)
                val thumbOk = FileOutputStream(thumbFile).use { out ->
                    thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
                if (!fullOk || !thumbOk || fullFile.length() == 0L || thumbFile.length() == 0L) {
                    runCatching { fullFile.delete() }
                    runCatching { thumbFile.delete() }
                    return@withContext null
                }
            } finally {
                if (thumbBitmap != null && thumbBitmap !== fullBitmap && !thumbBitmap.isRecycled) {
                    thumbBitmap.recycle()
                }
                if (fullBitmap != null && fullBitmap !== rotated && !fullBitmap.isRecycled) {
                    fullBitmap.recycle()
                }
                if (rotated != null && rotated !== decoded && !rotated.isRecycled) {
                    rotated.recycle()
                }
                if (!decoded.isRecycled) {
                    decoded.recycle()
                }
            }

            SavedCoverPair(
                fullPath = fullFile.absolutePath,
                thumbnailPath = thumbFile.absolutePath
            )
        }.onFailure {
            runCatching { fullFile.delete() }
            runCatching { thumbFile.delete() }
        }.getOrNull()
    }

    fun deleteTempCameraFile(filePath: String) {
        if (filePath.isBlank()) return
        runCatching {
            val f = File(filePath)
            val cachePrefix = cameraCacheDir.canonicalPath + File.separator
            if (f.exists() && f.canonicalPath.startsWith(cachePrefix)) {
                f.delete()
            }
        }
    }

    fun deleteCoverPair(fullPath: String, thumbnailPath: String) {
        if (fullPath.isNotBlank()) {
            runCatching {
                val f = File(fullPath)
                val coversPrefix = coversDir.canonicalPath + File.separator
                if (f.exists() && f.canonicalPath.startsWith(coversPrefix)) {
                    f.delete()
                }
            }
        }
        if (thumbnailPath.isNotBlank()) {
            runCatching {
                val f = File(thumbnailPath)
                val thumbsPrefix = thumbnailsDir.canonicalPath + File.separator
                if (f.exists() && f.canonicalPath.startsWith(thumbsPrefix)) {
                    f.delete()
                }
            }
        }
    }

    fun getTotalStorageBytes(): Long {
        val coverBytes = coversDir.listFiles()?.sumOf { it.length() } ?: 0L
        val thumbBytes = thumbnailsDir.listFiles()?.sumOf { it.length() } ?: 0L
        return coverBytes + thumbBytes
    }

    fun getCoverCount(): Int = coversDir.listFiles()?.count { it.isFile } ?: 0

    fun clearAllCovers() {
        coversDir.listFiles()?.forEach { runCatching { it.delete() } }
        thumbnailsDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    private fun decodeSampledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val srcWidth = bounds.outWidth
        val srcHeight = bounds.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        var sampleSize = 1
        val largest = max(srcWidth, srcHeight)
        while (largest / sampleSize > maxDimension * 2) {
            sampleSize *= 2
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    }

    private fun rotateUsingExif(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
