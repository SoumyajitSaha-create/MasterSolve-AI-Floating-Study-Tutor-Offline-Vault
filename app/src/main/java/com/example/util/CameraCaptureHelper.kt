package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Zero-permission media & voice input helpers:
 * - Full-resolution camera photos via FileProvider cache URI + TakePicture (no CAMERA permission needed)
 * - Software-backed bitmap decoding scaled safely for Gemini multimodal prompts
 * - Android system Speech Recognizer intent builder (no RECORD_AUDIO permission needed)
 */
object CameraCaptureHelper {

    fun createTempCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_captures").apply {
            if (!exists()) mkdirs()
        }
        // Clean up older temporary files so cache stays lean
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach {
            runCatching { it.delete() }
        }
        val photoFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
    }

    fun decodeSoftwareBitmap(context: Context, uri: Uri, maxDim: Int = 2048): Bitmap? {
        return try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                if (w > maxDim || h > maxDim) {
                    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                    decoder.setTargetSize(
                        (w * scale).toInt().coerceAtLeast(1),
                        (h * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
            decoded
        } catch (_: Exception) {
            null
        }
    }

    fun createVoiceAskIntent(languageTag: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag.ifBlank { "en-IN" })
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your question or doubt...")
        }
    }
}
