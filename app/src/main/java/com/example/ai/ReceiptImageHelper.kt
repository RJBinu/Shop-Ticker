package com.example.ai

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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReceiptImageHelper {

    private const val RECEIPTS_DIR = "receipts"
    private const val MAX_DIMENSION_PX = 1600

    fun createCaptureUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, RECEIPTS_DIR).apply { mkdirs() }
        pruneOldCaptures(dir)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val file = File(dir, "receipt_$stamp.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return uri to file
    }

    private fun pruneOldCaptures(dir: File) {
        val files = dir.listFiles() ?: return
        val cutoff = System.currentTimeMillis() - 3_600_000L * 24L
        files.filter { it.lastModified() < cutoff }.forEach { runCatching { it.delete() } }
    }

    suspend fun loadScaledBitmap(context: Context, uri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        // Copy stream to temp file so we can read bounds, EXIF orientation, and decode cleanly
        val dir = File(context.cacheDir, RECEIPTS_DIR).apply { mkdirs() }
        val tempFile = File.createTempFile("scan_", ".jpg", dir)
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: error("Could not read selected receipt image.")

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                error("Selected image could not be decoded.")
            }

            var sampleSize = 1
            while (
                boundsOpts.outWidth / sampleSize > MAX_DIMENSION_PX * 2 ||
                boundsOpts.outHeight / sampleSize > MAX_DIMENSION_PX * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOpts)
                ?: error("Could not decode receipt image.")

            val rotationDegrees = readExifRotation(tempFile.absolutePath)
            val rotated = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val maxSide = maxOf(rotated.width, rotated.height)
            if (maxSide > MAX_DIMENSION_PX) {
                val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                val targetW = (rotated.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (rotated.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rotated, targetW, targetH, true).also {
                    if (it !== rotated) rotated.recycle()
                }
            } else {
                rotated
            }
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun readExifRotation(path: String): Float {
        return try {
            when (ExifInterface(path).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Exception) {
            0f
        }
    }
}
