package com.example.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.data.model.ImageModelOption
import com.example.data.model.ReasoningModelOption
import com.example.data.model.ThinkingDepth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Direct Gemini Developer API REST client for users who supply their own Google AI Studio API key.
 *
 * STRICT GEMINI 4 NEON RULES ENFORCED HERE:
 * - NEVER send temperature, topP, or topK to gemini-4-neon (or Gemini 4 family models).
 * - NEVER send thinkingLevel = "minimal" to gemini-4-neon.
 * - maxOutputTokens = 65536.
 * - OkHttp read/write/call timeouts >= 180s (configured to 210s).
 * - Exponential backoff retry on HTTP 429 / 503.
 */
class DirectGeminiRestClient {

    companion object {
        private const val TAG = "DirectGeminiRest"
        private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
        private const val MAX_OUTPUT_TOKENS = 65536
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(210, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .callTimeout(240, TimeUnit.SECONDS)
        .build()

    suspend fun testConnection(apiKey: String, model: ReasoningModelOption): Result<String> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("API key is empty."))
            }
            val result = generateText(
                apiKey = apiKey,
                model = model,
                thinkingDepth = ThinkingDepth.LOW,
                systemInstruction = "Respond concisely.",
                userPrompt = "Reply with OK if you can receive requests.",
                image = null,
                expectJson = false,
                enableGoogleSearch = false
            )
            result.map { "Connected to ${model.displayName} successfully." }
        }

    suspend fun generateText(
        apiKey: String,
        model: ReasoningModelOption,
        thinkingDepth: ThinkingDepth,
        systemInstruction: String,
        userPrompt: String,
        image: Bitmap?,
        expectJson: Boolean,
        enableGoogleSearch: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Direct Gemini API key is missing. Add it in AI & Settings or switch to Built-in Firebase AI.")
            )
        }

        val parts = JSONArray()
        if (image != null) {
            parts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", bitmapToBase64Jpeg(image))
                )
            )
        }
        parts.put(JSONObject().put("text", userPrompt))

        val generationConfig = JSONObject().apply {
            put("maxOutputTokens", MAX_OUTPUT_TOKENS)
            if (expectJson && !enableGoogleSearch) {
                put("responseMimeType", "application/json")
            }
            // STRICT RULE: Never send temperature, topP, or topK to gemini-4-neon / Gemini 4 models!
            // Also NEVER send thinkingLevel = "minimal" — only low, medium, high, xhigh.
            if (model.supportsThinkingDepth) {
                val safeThinkingLevel = when (thinkingDepth) {
                    ThinkingDepth.LOW -> "low"
                    ThinkingDepth.MEDIUM -> "medium"
                    ThinkingDepth.HIGH -> "high"
                    ThinkingDepth.XHIGH -> "xhigh"
                }
                put("thinkingConfig", JSONObject().put("thinkingLevel", safeThinkingLevel))
            }
        }

        val payload = JSONObject().apply {
            if (systemInstruction.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
            }
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            put("generationConfig", generationConfig)
            if (enableGoogleSearch) {
                put("tools", JSONArray().put(JSONObject().put("googleSearch", JSONObject())))
            }
        }

        executeWithBackoff(
            url = "$BASE_URL/${model.modelId}:generateContent?key=$apiKey",
            bodyJson = payload.toString()
        ) { responseJson ->
            extractTextFromGenerateContent(responseJson)
        }
    }

    suspend fun generateImage(
        apiKey: String,
        imageModel: ImageModelOption,
        prompt: String
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Direct Gemini API key is missing.")
            )
        }

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )
            put(
                "generationConfig",
                JSONObject().put("responseModalities", JSONArray().put("IMAGE"))
            )
        }

        executeWithBackoff(
            url = "$BASE_URL/${imageModel.modelId}:generateContent?key=$apiKey",
            bodyJson = payload.toString()
        ) { responseJson ->
            extractBitmapFromGenerateContent(responseJson)
        }
    }

    private suspend fun <T> executeWithBackoff(
        url: String,
        bodyJson: String,
        parser: (JSONObject) -> T
    ): Result<T> {
        var attempt = 0
        var backoffMs = 1500L
        val maxAttempts = 3

        while (attempt < maxAttempts) {
            attempt++
            try {
                val request = Request.Builder()
                    .url(url)
                    .post(bodyJson.toRequestBody(JSON_MEDIA))
                    .build()

                client.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val json = JSONObject(rawBody)
                        return Result.success(parser(json))
                    }
                    val code = response.code
                    val errMsg = parseApiErrorMessage(rawBody, code)
                    if ((code == 429 || code == 503) && attempt < maxAttempts) {
                        Log.w(TAG, "HTTP $code on attempt $attempt, retrying in ${backoffMs}ms...")
                        delay(backoffMs)
                        backoffMs *= 2
                    } else {
                        return Result.failure(IOException("HTTP $code: $errMsg"))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt >= maxAttempts) {
                    Log.e(TAG, "Direct Gemini API request failed after $attempt attempts", e)
                    return Result.failure(e)
                }
                delay(backoffMs)
                backoffMs *= 2
            }
        }
        return Result.failure(IOException("Request failed after retries."))
    }

    private fun extractTextFromGenerateContent(json: JSONObject): String {
        val candidates = json.optJSONArray("candidates")
            ?: throw IOException("No candidates returned by Gemini API.")
        if (candidates.length() == 0) throw IOException("Empty candidates list.")
        val content = candidates.getJSONObject(0).optJSONObject("content")
            ?: throw IOException("No content in candidate.")
        val parts = content.optJSONArray("parts")
            ?: throw IOException("No parts in candidate content.")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            // Skip internal thought parts if flagged
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) sb.append(text)
        }
        val result = sb.toString().trim()
        if (result.isEmpty()) throw IOException("Model returned empty text output.")
        return result
    }

    private fun extractBitmapFromGenerateContent(json: JSONObject): Bitmap {
        val candidates = json.optJSONArray("candidates")
            ?: throw IOException("No candidates returned for image generation.")
        for (c in 0 until candidates.length()) {
            val parts = candidates.getJSONObject(c)
                .optJSONObject("content")
                ?.optJSONArray("parts") ?: continue
            for (p in 0 until parts.length()) {
                val inlineData = parts.getJSONObject(p).optJSONObject("inlineData") ?: continue
                val base64Data = inlineData.optString("data", "")
                if (base64Data.isNotBlank()) {
                    val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bitmap != null) return bitmap
                }
            }
        }
        throw IOException("Image model did not return an image payload.")
    }

    private fun parseApiErrorMessage(rawBody: String, httpCode: Int): String {
        return try {
            val err = JSONObject(rawBody).optJSONObject("error")
            err?.optString("message")?.ifBlank { "Request failed ($httpCode)" }
                ?: "Request failed ($httpCode)"
        } catch (_: Exception) {
            "Request failed ($httpCode)"
        }
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val scaled = scaleBitmapIfNeeded(bitmap, maxDim = 1600)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
