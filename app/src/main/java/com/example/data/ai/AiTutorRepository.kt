package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiConnectionMode
import com.example.data.model.AppSettings
import com.example.data.model.ExamFocus
import com.example.data.model.FollowUpMessage
import com.example.data.model.ImageModelOption
import com.example.data.model.PracticeQuestion
import com.example.data.model.PyqMatch
import com.example.data.model.ReasoningModelOption
import com.example.data.model.StructuredSolution
import com.example.data.prefs.SecurePreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

class AiTutorRepository(
    private val prefs: SecurePreferences,
    private val directClient: DirectGeminiRestClient = DirectGeminiRestClient()
) {
    companion object {
        private const val TAG = "AiTutorRepository"
        private const val FIREBASE_FREE_FALLBACK_MODEL = "gemini-3.8-flash"
        private const val REASONING_TIMEOUT_MS = 180_000L
        private const val IMAGE_TIMEOUT_MS = 90_000L
    }

    private suspend fun <T> executeFirebaseWithFallback(
        primaryModelId: String,
        onFallback: (() -> Unit)? = null,
        block: suspend (modelId: String) -> T
    ): Pair<T, String> {
        return try {
            block(primaryModelId) to primaryModelId
        } catch (e: CancellationException) {
            throw e
        } catch (primaryErr: Exception) {
            if (primaryModelId == FIREBASE_FREE_FALLBACK_MODEL) {
                throw primaryErr
            }
            Log.w(
                TAG,
                "Firebase AI Logic call failed for '$primaryModelId' (${primaryErr.message}); falling back to $FIREBASE_FREE_FALLBACK_MODEL"
            )
            onFallback?.invoke()
            block(FIREBASE_FREE_FALLBACK_MODEL) to FIREBASE_FREE_FALLBACK_MODEL
        }
    }

    private fun buildSolutionSchema(): Schema = Schema.obj(
        properties = mapOf(
            "subject" to Schema.string("Subject name"),
            "chapter" to Schema.string("Chapter name"),
            "topic" to Schema.string("Exact topic and subtopic"),
            "examCategory" to Schema.string("Target exam category"),
            "difficulty" to Schema.enumeration(listOf("BASIC", "MODERATE", "TOUGH")),
            "targetTimeMinutes" to Schema.integer("Target solve time in minutes"),
            "importanceLevel" to Schema.enumeration(
                listOf("VERY_IMPORTANT", "IMPORTANT", "NOT_IMPORTANT", "NEGLIGIBLE")
            ),
            "importanceReasoning" to Schema.string("2-line exam relevance reasoning"),
            "questionSummary" to Schema.string("Plain-English summary of what the question asks"),
            "givenDataAndUnits" to Schema.string("Explicit given data and SI unit conversions"),
            "stepByStepSolution" to Schema.string("Zero-skipped-steps derivation in KaTeX"),
            "finalAnswer" to Schema.string("Boxed final answer in KaTeX"),
            "detailedTheory" to Schema.string("First-principles theory with intuitive analogies"),
            "conceptAndEdgeCases" to Schema.string("Deep conceptual breakdown and boundary cases"),
            "numberOneMisconception" to Schema.string("Most common student trap"),
            "formulas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(),
                        "formulaLatex" to Schema.string(),
                        "variablesAndUnits" to Schema.string(),
                        "fullDerivation" to Schema.string()
                    )
                )
            ),
            "shortcutTricks" to Schema.string("Fast exam hacks and safe conditions"),
            "importantGraphsNotes" to Schema.string("Key graphs, slopes, and areas"),
            "requiresVisualDiagram" to Schema.boolean("True if diagram significantly aids understanding"),
            "diagramPrompt" to Schema.string("Detailed scientific diagram prompt"),
            "thingsToRemember" to Schema.array(items = Schema.string())
        )
    )

    private fun buildPyqPracticeSchema(): Schema = Schema.obj(
        properties = mapOf(
            "pyqMatches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "examName" to Schema.string(),
                        "year" to Schema.string(),
                        "matchType" to Schema.string(),
                        "questionText" to Schema.string(),
                        "solutionText" to Schema.string()
                    )
                )
            ),
            "practiceQuestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "tier" to Schema.string(),
                        "questionText" to Schema.string(),
                        "hint" to Schema.string(),
                        "fullSolution" to Schema.string()
                    )
                )
            )
        )
    )

    suspend fun solveQuestion(
        questionBitmap: Bitmap?,
        questionText: String?,
        examFocus: ExamFocus,
        onProgressStage: (String) -> Unit
    ): Result<StructuredSolution> {
        val settings = prefs.settingsFlow.first()
        val systemPrompt = PedagogicalPrompts.buildMasterSolveSystemPrompt(examFocus)
        val userPrompt = buildString {
            append("Analyze and solve this ${examFocus.label} problem completely from absolute beginner level to full mastery with zero skipped steps.")
            if (!questionText.isNullOrBlank()) {
                append("\n\nQuestion Text / Student Input:\n")
                append(questionText.trim())
            }
            if (questionBitmap != null) {
                append("\n\nCarefully read every word, equation, subscript, unit, diagram label, and option from the attached question image.")
            }
        }

        return try {
            onProgressStage("Analyzing question & reading equations...")
            val rawJson = when (settings.connectionMode) {
                AiConnectionMode.DIRECT_GEMINI_API -> {
                    val apiKey = prefs.getDirectApiKey()
                    onProgressStage("Running ${settings.reasoningModel.displayName} (${settings.thinkingDepth.label} thinking)...")
                    val res = directClient.generateText(
                        apiKey = apiKey,
                        model = settings.reasoningModel,
                        thinkingDepth = settings.thinkingDepth,
                        systemInstruction = systemPrompt,
                        userPrompt = userPrompt,
                        image = questionBitmap,
                        expectJson = true,
                        enableGoogleSearch = false
                    )
                    res.getOrThrow()
                }
                AiConnectionMode.FIREBASE_AI_LOGIC -> {
                    onProgressStage("Running ${settings.reasoningModel.displayName} via Firebase AI...")
                    callFirebaseAiStructured(
                        settings = settings,
                        systemPrompt = systemPrompt,
                        userPrompt = userPrompt,
                        bitmap = questionBitmap,
                        schema = buildSolutionSchema(),
                        onProgressStage = onProgressStage
                    )
                }
            }
            onProgressStage("Formatting KaTeX equations & mastery cards...")
            val parsed = StructuredSolutionParser.parseSolutionJson(rawJson, examFocus.label)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Solving timed out", e)
            Result.failure(Exception("Solving timed out. Try switching to Gemini 3.8 Flash or Flash-Lite for faster response."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Solving failed", e)
            Result.failure(e)
        }
    }

    suspend fun fetchPyqsAndPractice(
        solution: StructuredSolution,
        examFocus: ExamFocus
    ): Result<Pair<List<PyqMatch>, List<PracticeQuestion>>> {
        val settings = prefs.settingsFlow.first()
        val prompt = PedagogicalPrompts.buildPyqAndPracticePrompt(solution, examFocus)

        return try {
            val rawJson = when (settings.connectionMode) {
                AiConnectionMode.DIRECT_GEMINI_API -> {
                    val apiKey = prefs.getDirectApiKey()
                    directClient.generateText(
                        apiKey = apiKey,
                        model = settings.reasoningModel,
                        thinkingDepth = settings.thinkingDepth,
                        systemInstruction = "You are a precise JEE/NEET/Engineering PYQ research assistant. Return ONLY valid raw JSON.",
                        userPrompt = prompt,
                        image = null,
                        expectJson = false,
                        enableGoogleSearch = true
                    ).getOrThrow()
                }
                AiConnectionMode.FIREBASE_AI_LOGIC -> {
                    callFirebaseAiPyqWithSearch(settings, prompt)
                }
            }
            val parsed = StructuredSolutionParser.parsePyqAndPracticeJson(rawJson)
            Result.success(parsed)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("PYQ search timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "PYQ & practice generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun askFollowUpDoubt(
        solution: StructuredSolution,
        history: List<FollowUpMessage>,
        studentQuestion: String
    ): Result<String> {
        val settings = prefs.settingsFlow.first()
        val systemContext = PedagogicalPrompts.buildFollowUpSystemContext(solution)
        val conversationPrompt = buildString {
            if (history.isNotEmpty()) {
                append("Previous follow-up conversation:\n")
                history.takeLast(6).forEach { msg ->
                    append(if (msg.isUser) "Student: " else "Tutor: ")
                    append(msg.text).append("\n")
                }
                append("\n")
            }
            append("Student's new doubt: ").append(studentQuestion)
        }

        return try {
            val answer = when (settings.connectionMode) {
                AiConnectionMode.DIRECT_GEMINI_API -> {
                    val apiKey = prefs.getDirectApiKey()
                    directClient.generateText(
                        apiKey = apiKey,
                        model = settings.reasoningModel,
                        thinkingDepth = settings.thinkingDepth,
                        systemInstruction = systemContext,
                        userPrompt = conversationPrompt,
                        image = null,
                        expectJson = false,
                        enableGoogleSearch = false
                    ).getOrThrow()
                }
                AiConnectionMode.FIREBASE_AI_LOGIC -> {
                    executeFirebaseWithFallback(settings.reasoningModel.firebaseAiModelId) { modelId ->
                        val model = Firebase.ai.generativeModel(
                            modelName = modelId,
                            systemInstruction = content { text(systemContext) }
                        )
                        withTimeout(60_000L) {
                            model.generateContent(conversationPrompt).text
                                ?: throw IllegalStateException("Empty tutor reply.")
                        }
                    }.first
                }
            }
            Result.success(answer.trim())
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Follow-up timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Follow-up doubt failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateConceptualDiagram(solution: StructuredSolution): Result<Bitmap> {
        val prompt = PedagogicalPrompts.buildConceptualDiagramPrompt(solution)
        return generateImageInternal(prompt)
    }

    suspend fun generateVisualSolutionSheet(
        solution: StructuredSolution,
        darkBoard: Boolean
    ): Result<Bitmap> {
        val prompt = PedagogicalPrompts.buildVisualSolutionSheetPrompt(solution, darkBoard)
        return generateImageInternal(prompt)
    }

    /**
     * Free-tier Spark fallback: generates a crisp, cleanly labeled inline SVG diagram using the
     * active reasoning model whenever Nano Banana image generation is unavailable due to billing
     * or free-tier limits.
     */
    suspend fun generateInlineSvgDiagram(
        solution: StructuredSolution,
        isSolutionSheet: Boolean = false
    ): Result<String> {
        val settings = prefs.settingsFlow.first()
        val prompt = PedagogicalPrompts.buildInlineSvgDiagramPrompt(solution, isSolutionSheet)
        val systemInstruction = "You are a scientific SVG illustrator. Output ONLY one valid, self-contained <svg>...</svg> element with clean non-overlapping labels. No markdown fences."

        return try {
            val rawOutput = when (settings.connectionMode) {
                AiConnectionMode.DIRECT_GEMINI_API -> {
                    directClient.generateText(
                        apiKey = prefs.getDirectApiKey(),
                        model = settings.reasoningModel,
                        thinkingDepth = settings.thinkingDepth,
                        systemInstruction = systemInstruction,
                        userPrompt = prompt,
                        image = null,
                        expectJson = false,
                        enableGoogleSearch = false
                    ).getOrThrow()
                }
                AiConnectionMode.FIREBASE_AI_LOGIC -> {
                    executeFirebaseWithFallback(settings.reasoningModel.firebaseAiModelId) { modelId ->
                        val model = Firebase.ai.generativeModel(
                            modelName = modelId,
                            systemInstruction = content { text(systemInstruction) }
                        )
                        withTimeout(60_000L) {
                            model.generateContent(prompt).text
                                ?: throw IllegalStateException("Empty SVG diagram output.")
                        }
                    }.first
                }
            }
            val cleanedSvg = sanitizeSvgMarkup(rawOutput)
                ?: return Result.failure(IllegalStateException("Could not extract a valid inline SVG diagram."))
            Result.success(cleanedSvg)
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Vector diagram fallback timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Inline SVG diagram fallback failed", e)
            Result.failure(e)
        }
    }

    suspend fun testActiveConnection(): Result<String> {
        val settings = prefs.settingsFlow.first()
        return when (settings.connectionMode) {
            AiConnectionMode.DIRECT_GEMINI_API -> {
                directClient.testConnection(prefs.getDirectApiKey(), settings.reasoningModel)
            }
            AiConnectionMode.FIREBASE_AI_LOGIC -> {
                try {
                    val primaryId = settings.reasoningModel.firebaseAiModelId
                    val (text, usedModelId) = executeFirebaseWithFallback(primaryId) { modelId ->
                        val model = Firebase.ai.generativeModel(modelId)
                        withTimeout(30_000L) {
                            model.generateContent("Reply with OK.").text
                                ?: throw IllegalStateException("Received empty response from Firebase AI Logic.")
                        }
                    }
                    if (text.isNotBlank()) {
                        val detail = if (usedModelId == primaryId) {
                            "Built-in Firebase AI Logic ($usedModelId) is active and responding."
                        } else {
                            "Primary model '$primaryId' was unavailable; automatically fell back to $usedModelId and responded."
                        }
                        Result.success(detail)
                    } else {
                        Result.failure(IllegalStateException("Received empty response from Firebase AI Logic."))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }
    }

    private suspend fun callFirebaseAiStructured(
        settings: AppSettings,
        systemPrompt: String,
        userPrompt: String,
        bitmap: Bitmap?,
        schema: Schema,
        onProgressStage: (String) -> Unit
    ): String {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
        }
        val primaryId = settings.reasoningModel.firebaseAiModelId
        val (rawText, _) = executeFirebaseWithFallback(
            primaryModelId = primaryId,
            onFallback = {
                onProgressStage("Switching to Gemini 3.8 Flash fallback...")
            }
        ) { modelId ->
            val model = Firebase.ai.generativeModel(
                modelName = modelId,
                generationConfig = config,
                systemInstruction = content { text(systemPrompt) }
            )
            withTimeout(REASONING_TIMEOUT_MS) {
                val response = model.generateContent(
                    content {
                        if (bitmap != null) {
                            image(downscaleForPayload(bitmap))
                        }
                        text(userPrompt)
                    }
                )
                response.text ?: throw IllegalStateException("Gemini returned an empty response.")
            }
        }
        return rawText
    }

    private suspend fun callFirebaseAiPyqWithSearch(
        settings: AppSettings,
        prompt: String
    ): String {
        val primaryId = settings.reasoningModel.firebaseAiModelId
        return try {
            // Try with Google Search grounding first for authentic PYQ verification
            executeFirebaseWithFallback(primaryId) { modelId ->
                val groundedModel = Firebase.ai.generativeModel(
                    modelName = modelId,
                    tools = listOf(Tool.googleSearch())
                )
                withTimeout(90_000L) {
                    groundedModel.generateContent(prompt).text
                        ?: throw IllegalStateException("Empty grounded PYQ response.")
                }
            }.first
        } catch (e: CancellationException) {
            throw e
        } catch (searchErr: Exception) {
            Log.w(TAG, "Google Search grounding fallback to structured schema: ${searchErr.message}")
            val config = generationConfig {
                responseMimeType = "application/json"
                responseSchema = buildPyqPracticeSchema()
            }
            executeFirebaseWithFallback(primaryId) { modelId ->
                val structuredModel = Firebase.ai.generativeModel(
                    modelName = modelId,
                    generationConfig = config
                )
                withTimeout(90_000L) {
                    structuredModel.generateContent(prompt).text
                        ?: throw IllegalStateException("Empty PYQ response.")
                }
            }.first
        }
    }

    private suspend fun generateImageInternal(prompt: String): Result<Bitmap> {
        val settings = prefs.settingsFlow.first()
        val imageModel: ImageModelOption = settings.imageModel
        return try {
            when (settings.connectionMode) {
                AiConnectionMode.DIRECT_GEMINI_API -> {
                    directClient.generateImage(prefs.getDirectApiKey(), imageModel, prompt)
                }
                AiConnectionMode.FIREBASE_AI_LOGIC -> {
                    val config = generationConfig {
                        responseModalities = listOf(ResponseModality.IMAGE)
                    }
                    val model = Firebase.ai.generativeModel(
                        modelName = imageModel.firebaseAiModelId,
                        generationConfig = config
                    )
                    val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                        val response = model.generateContent(prompt)
                        response.candidates.firstOrNull()
                            ?.content?.parts
                            ?.filterIsInstance<ImagePart>()
                            ?.firstOrNull()
                            ?.image
                    }
                    if (bitmap != null) {
                        Result.success(bitmap)
                    } else {
                        Result.failure(IllegalStateException("Nano Banana did not return an image. Check Firebase Blaze billing or try regenerating."))
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("Image generation timed out after 90 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(e)
        }
    }

    private fun sanitizeSvgMarkup(raw: String): String? {
        val startIdx = raw.indexOf("<svg", ignoreCase = true)
        val endIdx = raw.lastIndexOf("</svg>", ignoreCase = true)
        if (startIdx == -1 || endIdx <= startIdx) return null
        var svg = raw.substring(startIdx, endIdx + 6)
        svg = svg
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .replace(Regex("(?is)<foreignObject[^>]*>.*?</foreignObject>"), "")
            .replace(Regex("(?i)\\son[a-z]+\\s*=\\s*\"[^\"]*\""), "")
            .replace(Regex("(?i)\\son[a-z]+\\s*=\\s*'[^']*'"), "")
            .replace(Regex("(?i)javascript:"), "")
            .trim()
        if (!svg.contains("viewBox", ignoreCase = true)) {
            svg = svg.replaceFirst(
                Regex("(?i)<svg"),
                "<svg viewBox=\"0 0 640 400\""
            )
        }
        if (!svg.contains("xmlns=", ignoreCase = true)) {
            svg = svg.replaceFirst(
                Regex("(?i)<svg"),
                "<svg xmlns=\"http://www.w3.org/2000/svg\""
            )
        }
        return svg
    }

    private fun downscaleForPayload(bitmap: Bitmap, maxDim: Int = 1600): Bitmap {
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
