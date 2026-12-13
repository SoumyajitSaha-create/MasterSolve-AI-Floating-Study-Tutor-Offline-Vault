package com.example.data.model

enum class ExamFocus(val label: String, val shortTag: String) {
    JEE_MAIN("JEE Main", "JEE Main"),
    JEE_ADVANCED("JEE Advanced", "JEE Adv"),
    NEET("NEET UG", "NEET"),
    BTECH_ENGINEERING("B.Tech / Engineering", "B.Tech");

    companion object {
        fun fromNameOrDefault(raw: String?): ExamFocus =
            entries.firstOrNull { it.name == raw || it.label.equals(raw, ignoreCase = true) } ?: JEE_MAIN
    }
}

enum class AiConnectionMode(val label: String, val subtitle: String) {
    FIREBASE_AI_LOGIC(
        "Built-in Firebase AI",
        "Zero-setup built-in Gemini via Firebase AI Logic (no API key required)"
    ),
    DIRECT_GEMINI_API(
        "Direct Gemini API Key",
        "Use your Google AI Studio API key for Gemini 4 Neon / Carbon / Hydrogen"
    );

    companion object {
        fun fromNameOrDefault(raw: String?): AiConnectionMode =
            entries.firstOrNull { it.name == raw } ?: FIREBASE_AI_LOGIC
    }
}

enum class ReasoningModelOption(
    val modelId: String,
    val displayName: String,
    val shortBadge: String,
    val description: String,
    val supportsThinkingDepth: Boolean,
    val isGemini4Family: Boolean,
    val firebaseAiModelId: String
) {
    GEMINI_4_HYDROGEN(
        modelId = "gemini-4-hydrogen",
        displayName = "Gemini 4 Hydrogen",
        shortBadge = "Hydrogen",
        description = "Default Built-in AI — fast daily solving (auto-fallback: Flash 3.8)",
        supportsThinkingDepth = false,
        isGemini4Family = true,
        firebaseAiModelId = "gemini-4-hydrogen"
    ),
    GEMINI_4_NEON(
        modelId = "gemini-4-neon",
        displayName = "Gemini 4 Neon",
        shortBadge = "Neon",
        description = "Deep STEM reasoning model with configurable thinking depth",
        supportsThinkingDepth = true,
        isGemini4Family = true,
        firebaseAiModelId = "gemini-4-neon"
    ),
    GEMINI_4_CARBON(
        modelId = "gemini-4-carbon",
        displayName = "Gemini 4 Carbon",
        shortBadge = "Carbon",
        description = "Hardest multi-step JEE Advanced & engineering derivations",
        supportsThinkingDepth = true,
        isGemini4Family = true,
        firebaseAiModelId = "gemini-4-carbon"
    ),
    GEMINI_4_ARGON(
        modelId = "gemini-4-argon",
        displayName = "Gemini 4 Argon",
        shortBadge = "Argon",
        description = "High-power complex STEM reasoning & multi-step proofs",
        supportsThinkingDepth = false,
        isGemini4Family = true,
        firebaseAiModelId = "gemini-4-argon"
    ),
    GEMINI_3_8_FLASH(
        modelId = "gemini-3.8-flash",
        displayName = "Gemini 3.8 Flash",
        shortBadge = "Flash 3.8",
        description = "Fast free-tier multimodal solver & automatic fallback",
        supportsThinkingDepth = false,
        isGemini4Family = false,
        firebaseAiModelId = "gemini-3.8-flash"
    ),
    GEMINI_3_5_FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        displayName = "Gemini 3.5 Flash-Lite",
        shortBadge = "Lite 3.5",
        description = "Ultra-low-cost quick mode for rapid checks",
        supportsThinkingDepth = false,
        isGemini4Family = false,
        firebaseAiModelId = "gemini-3.5-flash-lite"
    );

    companion object {
        fun fromModelId(
            id: String?,
            defaultModel: ReasoningModelOption = GEMINI_4_HYDROGEN
        ): ReasoningModelOption =
            entries.firstOrNull { it.modelId == id } ?: defaultModel
    }
}

enum class ThinkingDepth(val apiValue: String, val label: String) {
    LOW("low", "Low"),
    MEDIUM("medium", "Medium"),
    HIGH("high", "High"),
    XHIGH("xhigh", "XHigh");

    companion object {
        fun fromValue(raw: String?): ThinkingDepth =
            entries.firstOrNull { it.apiValue.equals(raw, ignoreCase = true) || it.name == raw } ?: HIGH
    }
}

enum class ImageModelOption(
    val modelId: String,
    val displayName: String,
    val description: String,
    val firebaseAiModelId: String
) {
    NANO_BANANA_2_1(
        modelId = "gemini-nano-banana-2.1",
        displayName = "Nano Banana 2.1",
        description = "Default — crisp labeled diagrams & visual solution sheets",
        firebaseAiModelId = "gemini-nano-banana-2.1"
    ),
    NANO_BANANA_PRO(
        modelId = "gemini-3-pro-image",
        displayName = "Nano Banana Pro",
        description = "High-detail complex circuits, FBDs & molecular schematics",
        firebaseAiModelId = "gemini-3-pro-image"
    ),
    NANO_BANANA_2_LITE(
        modelId = "gemini-3.1-flash-lite-image",
        displayName = "Nano Banana 2 Fast",
        description = "Ultra-fast diagram synthesis",
        firebaseAiModelId = "gemini-3.1-flash-lite-image"
    );

    companion object {
        fun fromModelId(id: String?): ImageModelOption =
            entries.firstOrNull { it.modelId == id } ?: NANO_BANANA_2_1
    }
}

enum class ImportanceLevel(val label: String, val emoji: String) {
    VERY_IMPORTANT("VERY IMPORTANT", "🔴"),
    IMPORTANT("IMPORTANT", "🟠"),
    NOT_IMPORTANT("NOT IMPORTANT", "🟡"),
    NEGLIGIBLE("NEGLIGIBLE IMPORTANCE", "⚪");

    companion object {
        fun fromRaw(raw: String?): ImportanceLevel {
            val normalized = raw?.uppercase()?.replace(" ", "_")?.trim() ?: ""
            return when {
                normalized.contains("VERY") -> VERY_IMPORTANT
                normalized.contains("NOT") -> NOT_IMPORTANT
                normalized.contains("NEGLIG") -> NEGLIGIBLE
                normalized.contains("IMPORTANT") -> IMPORTANT
                else -> IMPORTANT
            }
        }
    }
}

enum class DifficultyLevel(val label: String) {
    BASIC("Basic"),
    MODERATE("Moderate"),
    TOUGH("Tough");

    companion object {
        fun fromRaw(raw: String?): DifficultyLevel {
            val norm = raw?.uppercase()?.trim() ?: ""
            return when {
                norm.contains("BASIC") || norm.contains("EASY") -> BASIC
                norm.contains("TOUGH") || norm.contains("HARD") || norm.contains("ADV") -> TOUGH
                else -> MODERATE
            }
        }
    }
}

enum class MasteryStatus(val label: String) {
    NEED_REVISION("To Revise"),
    LEARNING("Learning"),
    MASTERED("Mastered");

    companion object {
        fun fromRaw(raw: String?): MasteryStatus =
            entries.firstOrNull { it.name == raw } ?: NEED_REVISION
    }
}

data class FormulaEntry(
    val title: String,
    val formulaLatex: String,
    val variablesAndUnits: String,
    val fullDerivation: String
)

data class PyqMatch(
    val examName: String,
    val year: String,
    val matchType: String, // "Exact PYQ" or "Closely Matched Concept PYQ"
    val questionText: String,
    val solutionText: String
)

data class PracticeQuestion(
    val tier: String, // Warm-Up, Standard Exam Level, Twist / Application Level, Boss Level
    val questionText: String,
    val hint: String,
    val fullSolution: String,
    val mastered: Boolean = false
)

data class StructuredSolution(
    val subject: String,
    val chapter: String,
    val topic: String,
    val examCategory: String,
    val difficulty: DifficultyLevel,
    val targetTimeMinutes: Int,
    val importanceLevel: ImportanceLevel,
    val importanceReasoning: String,
    val questionSummary: String,
    val givenDataAndUnits: String,
    val stepByStepSolution: String,
    val finalAnswer: String,
    val detailedTheory: String,
    val conceptAndEdgeCases: String,
    val numberOneMisconception: String,
    val formulas: List<FormulaEntry>,
    val shortcutTricks: String,
    val importantGraphsNotes: String,
    val requiresVisualDiagram: Boolean,
    val diagramPrompt: String,
    val thingsToRemember: List<String>,
    val pyqMatches: List<PyqMatch> = emptyList(),
    val practiceQuestions: List<PracticeQuestion> = emptyList()
)

data class FollowUpMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class AppSettings(
    val darkTheme: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val examFocusSet: Set<ExamFocus> = setOf(ExamFocus.JEE_MAIN, ExamFocus.JEE_ADVANCED),
    val activeExamMode: ExamFocus = ExamFocus.JEE_MAIN,
    val connectionMode: AiConnectionMode = AiConnectionMode.FIREBASE_AI_LOGIC,
    val reasoningModel: ReasoningModelOption = ReasoningModelOption.GEMINI_4_HYDROGEN,
    val thinkingDepth: ThinkingDepth = ThinkingDepth.HIGH,
    val imageModel: ImageModelOption = ImageModelOption.NANO_BANANA_2_1,
    val autoGenerateDiagrams: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val bubbleSizeDp: Float = 58f,
    val bubbleOpacity: Float = 0.92f,
    val floatingWindowOpacity: Float = 0.96f,
    val ttsSpeed: Float = 1.0f,
    val ttsLanguageTag: String = "en-IN",
    val pomodoroWorkMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5
)

data class StudyStats(
    val streakCount: Int = 0,
    val lastStudyDay: String = "",
    val todaySolvedCount: Int = 0,
    val totalSolvedCount: Int = 0
)

data class FlashcardItem(
    val questionId: String,
    val subject: String,
    val chapter: String,
    val frontPrompt: String,
    val backAnswer: String,
    val categoryLabel: String
)

data class WeakTopicItem(
    val subject: String,
    val chapter: String,
    val totalQuestions: Int,
    val veryImportantCount: Int,
    val needsRevisionCount: Int,
    val masteryPercent: Float
)
