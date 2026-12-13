package com.example.util

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.model.StructuredSolution
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class TtsReadScope(val label: String) {
    CURRENT_TAB("Current Tab"),
    FULL_SOLUTION("Full Solution"),
    FORMULAS_AND_SUMMARY("Formulas & Summary")
}

data class TtsUiState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val speed: Float = 1.0f,
    val languageTag: String = "en-IN",
    val availableLanguages: List<Pair<String, String>> = listOf(
        "en-IN" to "English (India)",
        "en-US" to "English (US)",
        "hi-IN" to "Hindi (India)"
    ),
    val currentSectionTitle: String = "",
    val currentSectionIndex: Int = 0,
    val totalSections: Int = 0,
    val readScope: TtsReadScope = TtsReadScope.FULL_SOLUTION
)

class AudioTutorController(context: Context) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "AudioTutorController"
        val SPEED_STEPS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
    }

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private val _state = MutableStateFlow(TtsUiState())
    val state: StateFlow<TtsUiState> = _state.asStateFlow()

    private var sections: List<Pair<String, String>> = emptyList()
    private var activeIndex: Int = 0

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val engine = tts ?: return
            applyLocale(engine, _state.value.languageTag)
            engine.setSpeechRate(_state.value.speed)

            val detected = mutableListOf<Pair<String, String>>()
            val candidates = listOf(
                "en-IN" to "English (India)",
                "en-US" to "English (US)",
                "en-GB" to "English (UK)",
                "hi-IN" to "Hindi (India)"
            )
            candidates.forEach { pair ->
                val loc = Locale.forLanguageTag(pair.first)
                val avail = engine.isLanguageAvailable(loc)
                if (avail >= TextToSpeech.LANG_AVAILABLE) {
                    detected.add(pair)
                }
            }

            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.value = _state.value.copy(isPlaying = true, isPaused = false)
                }

                override fun onDone(utteranceId: String?) {
                    if (_state.value.isPlaying && ! _state.value.isPaused) {
                        if (activeIndex + 1 < sections.size) {
                            activeIndex++
                            speakCurrentSection()
                        } else {
                            _state.value = _state.value.copy(
                                isPlaying = false,
                                isPaused = false,
                                currentSectionTitle = "Finished reading"
                            )
                        }
                    }
                }

                @Deprecated("Deprecated in Android API")
                override fun onError(utteranceId: String?) {
                    _state.value = _state.value.copy(isPlaying = false, isPaused = false)
                }
            })

            _state.value = _state.value.copy(
                isReady = true,
                availableLanguages = if (detected.isNotEmpty()) detected else candidates
            )
        } else {
            Log.e(TAG, "Android TextToSpeech initialization failed with code $status")
        }
    }

    fun playSolution(
        solution: StructuredSolution,
        scope: TtsReadScope,
        currentTabIndex: Int
    ) {
        val rawSections = buildSectionsForScope(solution, scope, currentTabIndex)
        if (rawSections.isEmpty()) return
        sections = rawSections.map { (title, body) ->
            title to MathSpeechSanitizer.sanitizeForSpeech(body)
        }.filter { it.second.isNotBlank() }

        if (sections.isEmpty()) return
        activeIndex = 0
        _state.value = _state.value.copy(
            readScope = scope,
            totalSections = sections.size,
            currentSectionIndex = 0,
            currentSectionTitle = sections[0].first,
            isPlaying = true,
            isPaused = false
        )
        speakCurrentSection()
    }

    fun togglePlayPause(
        solution: StructuredSolution?,
        currentTabIndex: Int
    ) {
        val current = _state.value
        if (current.isPlaying) {
            tts?.stop()
            _state.value = current.copy(isPlaying = false, isPaused = true)
        } else if (current.isPaused && sections.isNotEmpty()) {
            _state.value = current.copy(isPlaying = true, isPaused = false)
            speakCurrentSection()
        } else if (solution != null) {
            playSolution(solution, current.readScope, currentTabIndex)
        }
    }

    fun skipSection() {
        if (sections.isEmpty()) return
        tts?.stop()
        activeIndex = (activeIndex + 1) % sections.size
        _state.value = _state.value.copy(
            currentSectionIndex = activeIndex,
            currentSectionTitle = sections[activeIndex].first,
            isPlaying = true,
            isPaused = false
        )
        speakCurrentSection()
    }

    fun stop() {
        tts?.stop()
        _state.value = _state.value.copy(
            isPlaying = false,
            isPaused = false,
            currentSectionTitle = ""
        )
    }

    fun setScope(scope: TtsReadScope) {
        _state.value = _state.value.copy(readScope = scope)
    }

    fun cycleSpeed(): Float {
        val current = _state.value.speed
        val idx = SPEED_STEPS.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        val next = SPEED_STEPS[(idx + 1) % SPEED_STEPS.size]
        setSpeed(next)
        return next
    }

    fun setSpeed(speed: Float) {
        tts?.setSpeechRate(speed)
        _state.value = _state.value.copy(speed = speed)
        if (_state.value.isPlaying) {
            speakCurrentSection()
        }
    }

    fun setLanguage(tag: String) {
        val engine = tts ?: return
        applyLocale(engine, tag)
        _state.value = _state.value.copy(languageTag = tag)
        if (_state.value.isPlaying) {
            speakCurrentSection()
        }
    }

    private fun applyLocale(engine: TextToSpeech, tag: String) {
        val locale = Locale.forLanguageTag(tag)
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
    }

    private fun speakCurrentSection() {
        val engine = tts ?: return
        if (!_state.value.isReady || activeIndex !in sections.indices) return
        val (title, text) = sections[activeIndex]
        _state.value = _state.value.copy(
            currentSectionIndex = activeIndex,
            currentSectionTitle = title,
            totalSections = sections.size,
            isPlaying = true,
            isPaused = false
        )
        val spoken = "$title. $text".take(3600)
        val params = Bundle()
        engine.speak(spoken, TextToSpeech.QUEUE_FLUSH, params, "ms_sec_$activeIndex")
    }

    private fun buildSectionsForScope(
        solution: StructuredSolution,
        scope: TtsReadScope,
        currentTabIndex: Int
    ): List<Pair<String, String>> {
        return when (scope) {
            TtsReadScope.FORMULAS_AND_SUMMARY -> buildList {
                add("Question Overview" to "${solution.questionSummary}. Final answer: ${solution.finalAnswer}")
                if (solution.formulas.isNotEmpty()) {
                    val fText = solution.formulas.joinToString(". ") {
                        "${it.title}: ${it.formulaLatex}. ${it.variablesAndUnits}"
                    }
                    add("Important Formulas" to fText)
                }
                if (solution.thingsToRemember.isNotEmpty()) {
                    add("Things to Remember" to solution.thingsToRemember.joinToString(". "))
                }
            }
            TtsReadScope.CURRENT_TAB -> when (currentTabIndex) {
                0 -> listOf(
                    "Question Overview" to solution.questionSummary,
                    "Given Data" to solution.givenDataAndUnits,
                    "Step by Step Solution" to solution.stepByStepSolution,
                    "Final Answer" to solution.finalAnswer
                )
                1 -> listOf(
                    "Detailed Theory" to solution.detailedTheory,
                    "Concepts and Edge Cases" to "${solution.conceptAndEdgeCases}. Common misconception: ${solution.numberOneMisconception}",
                    "Formulas and Derivations" to solution.formulas.joinToString(". ") {
                        "${it.title}: ${it.formulaLatex}. Derivation: ${it.fullDerivation}"
                    },
                    "Shortcut Tricks" to solution.shortcutTricks,
                    "Golden Rules" to solution.thingsToRemember.joinToString(". ")
                )
                2 -> listOf(
                    "Important Graphs and Diagrams" to solution.importantGraphsNotes
                )
                else -> listOf(
                    "Previous Year Questions and Practice" to solution.pyqMatches.joinToString(". ") {
                        "${it.examName} ${it.year}: ${it.questionText}"
                    }
                )
            }
            TtsReadScope.FULL_SOLUTION -> buildList {
                add("Exam Relevance" to "${solution.importanceLevel.label}. ${solution.importanceReasoning}")
                add("What the Question is Asking" to solution.questionSummary)
                if (solution.givenDataAndUnits.isNotBlank()) {
                    add("Given Data and Units" to solution.givenDataAndUnits)
                }
                add("Complete Step by Step Solution" to solution.stepByStepSolution)
                add("Final Answer" to solution.finalAnswer)
                if (solution.detailedTheory.isNotBlank()) {
                    add("Detailed Theory" to solution.detailedTheory)
                }
                if (solution.formulas.isNotEmpty()) {
                    add(
                        "Important Formulas" to solution.formulas.joinToString(". ") {
                            "${it.title}: ${it.formulaLatex}"
                        }
                    )
                }
                if (solution.shortcutTricks.isNotBlank()) {
                    add("Shortcut Tricks" to solution.shortcutTricks)
                }
                if (solution.thingsToRemember.isNotEmpty()) {
                    add("Golden Rules to Remember" to solution.thingsToRemember.joinToString(". "))
                }
            }
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
