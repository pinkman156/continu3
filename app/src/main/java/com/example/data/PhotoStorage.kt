package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class LocalPhotoStats(
    val fileCount: Int,
    val totalBytes: Long
)

class PhotoStorage(
    private val context: Context,
    private val dirName: String = PHOTOS_DIR_NAME,
    private val maxEdge: Int = MAX_EDGE_PX
) {

    private val photosDir: File
        get() = File(context.filesDir, dirName).apply {
            if (!exists()) mkdirs()
        }

    suspend fun copyFromPickerUri(uri: Uri, slotId: String): String? = withContext(Dispatchers.IO) {
        try {
            val tempFile = File.createTempFile("pick_", ".tmp", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext null
                }

                val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                    ?: return@withContext null

                val rotated = applyExifOrientation(tempFile.absolutePath, rawBitmap)
                val scaled = scaleDownIfNeeded(rotated, maxEdge)

                val fileName = "slot_${sanitizeId(slotId)}_${UUID.randomUUID().toString().take(8)}.jpg"
                val destFile = File(photosDir, fileName)
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                }

                if (rotated !== rawBitmap) rawBitmap.recycle()
                if (scaled !== rotated) rotated.recycle()
                scaled.recycle()

                fileName
            } finally {
                tempFile.delete()
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun loadBitmap(fileName: String?, maxEdgePx: Int = 960): Bitmap? = withContext(Dispatchers.IO) {
        if (fileName.isNullOrBlank()) return@withContext null
        val file = safeFile(fileName) ?: return@withContext null
        if (!file.exists()) return@withContext null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxEdgePx)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun deletePhoto(fileName: String?) {
        if (fileName.isNullOrBlank()) return
        safeFile(fileName)?.let { if (it.exists()) it.delete() }
    }

    fun photoExists(fileName: String?): Boolean {
        if (fileName.isNullOrBlank()) return false
        return safeFile(fileName)?.exists() == true
    }

    fun file(fileName: String): File? = safeFile(fileName)

    fun names(): List<String> = photosDir.list()?.toList() ?: emptyList()

    fun getLocalPhotoStats(): LocalPhotoStats {
        val files = photosDir.listFiles()?.filter { it.isFile } ?: emptyList()
        return LocalPhotoStats(
            fileCount = files.size,
            totalBytes = files.sumOf { it.length() }
        )
    }

    private fun safeFile(fileName: String): File? {
        val cleanName = File(fileName).name
        if (cleanName.isBlank() || cleanName != fileName) return null
        val target = File(photosDir, cleanName)
        return if (target.parentFile?.canonicalPath == photosDir.canonicalPath) target else null
    }

    private fun sanitizeId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_-]"), "").take(16).ifEmpty { "slot" }
    }

    private fun computeInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var inSampleSize = 1
        val largest = maxOf(width, height)
        while (largest / inSampleSize > maxEdge * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val largest = maxOf(bitmap.width, bitmap.height)
        if (largest <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyExifOrientation(path: String, bitmap: Bitmap): Bitmap {
        val orientation = try {
            ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    companion object {
        const val CARDS_DIR_NAME = "future_images"
        const val CARDS_MAX_EDGE_PX = 2400
        private const val PHOTOS_DIR_NAME = "slot_photos"
        private const val MAX_EDGE_PX = 1280
        private const val JPEG_QUALITY = 82
    }
}
