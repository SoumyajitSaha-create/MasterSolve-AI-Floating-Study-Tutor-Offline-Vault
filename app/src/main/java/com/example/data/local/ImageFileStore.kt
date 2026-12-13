package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ImageFileStore(private val context: Context) {

    private val imagesDir: File
        get() = File(context.filesDir, "mastersolve_images").apply {
            if (!exists()) mkdirs()
        }

    suspend fun saveBitmapPrivate(bitmap: Bitmap, fileNamePrefix: String): String =
        withContext(Dispatchers.IO) {
            val file = File(imagesDir, "${fileNamePrefix}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            file.absolutePath
        }

    suspend fun loadBitmapPrivate(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists()) return@withContext null
        BitmapFactory.decodeFile(file.absolutePath)
    }

    suspend fun deleteFileIfExists(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }

    /**
     * Exports a PNG image directly to Pictures/MasterSolveAI/ via Android MediaStore API
     * (compliant with Android 10–15/16 without WRITE_EXTERNAL_STORAGE).
     */
    suspend fun exportToGallery(bitmap: Bitmap, titlePrefix: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            try {
                val displayName = "${titlePrefix}_${System.currentTimeMillis()}.png"
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/MasterSolveAI"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }

                val resolver = context.contentResolver
                val uri = resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                ) ?: return@withContext Result.failure(
                    IllegalStateException("Unable to create MediaStore entry.")
                )

                resolver.openOutputStream(uri)?.use { stream ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        throw IllegalStateException("PNG compression failed.")
                    }
                } ?: throw IllegalStateException("Unable to open gallery output stream.")

                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)

                Result.success(uri)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
