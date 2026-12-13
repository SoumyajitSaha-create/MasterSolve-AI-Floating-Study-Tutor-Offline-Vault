package com.example.data.ai

import com.example.data.model.DifficultyLevel
import com.example.data.model.FormulaEntry
import com.example.data.model.ImportanceLevel
import com.example.data.model.PracticeQuestion
import com.example.data.model.PyqMatch
import com.example.data.model.StructuredSolution
import org.json.JSONArray
import org.json.JSONObject

object StructuredSolutionParser {

    fun parseSolutionJson(rawResponse: String, defaultExam: String): StructuredSolution {
        val cleaned = extractJsonObject(rawResponse)
        val obj = JSONObject(cleaned)

        val formulasList = mutableListOf<FormulaEntry>()
        val formulasArr = obj.optJSONArray("formulas")
        if (formulasArr != null) {
            for (i in 0 until formulasArr.length()) {
                val f = formulasArr.optJSONObject(i) ?: continue
                formulasList.add(
                    FormulaEntry(
                        title = f.optString("title", "Key Formula ${i + 1}"),
                        formulaLatex = f.optString("formulaLatex", ""),
                        variablesAndUnits = f.optString("variablesAndUnits", ""),
                        fullDerivation = f.optString("fullDerivation", "")
                    )
                )
            }
        }

        val rememberList = mutableListOf<String>()
        val remArr = obj.optJSONArray("thingsToRemember")
        if (remArr != null) {
            for (i in 0 until remArr.length()) {
                val item = remArr.optString(i).trim()
                if (item.isNotEmpty()) rememberList.add(item)
            }
        }

        val pyqsList = parsePyqsArray(obj.optJSONArray("pyqMatches"))
        val practiceList = parsePracticeArray(obj.optJSONArray("practiceQuestions"))

        return StructuredSolution(
            subject = obj.optString("subject", "General STEM").ifBlank { "General STEM" },
            chapter = obj.optString("chapter", "Core Concepts").ifBlank { "Core Concepts" },
            topic = obj.optString("topic", "Problem Solving").ifBlank { "Problem Solving" },
            examCategory = obj.optString("examCategory", defaultExam).ifBlank { defaultExam },
            difficulty = DifficultyLevel.fromRaw(obj.optString("difficulty", "MODERATE")),
            targetTimeMinutes = obj.optInt("targetTimeMinutes", 3).coerceIn(1, 180),
            importanceLevel = ImportanceLevel.fromRaw(obj.optString("importanceLevel", "IMPORTANT")),
            importanceReasoning = obj.optString(
                "importanceReasoning",
                "Frequently tested conceptual foundation across competitive and university exams."
            ),
            questionSummary = obj.optString("questionSummary", "Step-by-step question analysis"),
            givenDataAndUnits = obj.optString("givenDataAndUnits", ""),
            stepByStepSolution = obj.optString("stepByStepSolution", ""),
            finalAnswer = obj.optString("finalAnswer", ""),
            detailedTheory = obj.optString("detailedTheory", ""),
            conceptAndEdgeCases = obj.optString("conceptAndEdgeCases", ""),
            numberOneMisconception = obj.optString("numberOneMisconception", ""),
            formulas = formulasList,
            shortcutTricks = obj.optString("shortcutTricks", ""),
            importantGraphsNotes = obj.optString("importantGraphsNotes", ""),
            requiresVisualDiagram = obj.optBoolean("requiresVisualDiagram", false),
            diagramPrompt = obj.optString("diagramPrompt", ""),
            thingsToRemember = rememberList,
            pyqMatches = pyqsList,
            practiceQuestions = practiceList
        )
    }

    fun parsePyqAndPracticeJson(rawResponse: String): Pair<List<PyqMatch>, List<PracticeQuestion>> {
        val cleaned = extractJsonObject(rawResponse)
        val obj = JSONObject(cleaned)
        return Pair(
            parsePyqsArray(obj.optJSONArray("pyqMatches")),
            parsePracticeArray(obj.optJSONArray("practiceQuestions"))
        )
    }

    private fun parsePyqsArray(arr: JSONArray?): List<PyqMatch> {
        if (arr == null) return emptyList()
        val list = mutableListOf<PyqMatch>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            list.add(
                PyqMatch(
                    examName = item.optString("examName", "JEE Main"),
                    year = item.optString("year", "Recent"),
                    matchType = item.optString("matchType", "Closely Matched Concept PYQ"),
                    questionText = item.optString("questionText", ""),
                    solutionText = item.optString("solutionText", "")
                )
            )
        }
        return list
    }

    private fun parsePracticeArray(arr: JSONArray?): List<PracticeQuestion> {
        if (arr == null) return emptyList()
        val list = mutableListOf<PracticeQuestion>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            list.add(
                PracticeQuestion(
                    tier = item.optString("tier", "Level ${i + 1}"),
                    questionText = item.optString("questionText", ""),
                    hint = item.optString("hint", ""),
                    fullSolution = item.optString("fullSolution", ""),
                    mastered = item.optBoolean("mastered", false)
                )
            )
        }
        return list
    }

    fun toJsonString(solution: StructuredSolution): String {
        val obj = JSONObject()
        obj.put("subject", solution.subject)
        obj.put("chapter", solution.chapter)
        obj.put("topic", solution.topic)
        obj.put("examCategory", solution.examCategory)
        obj.put("difficulty", solution.difficulty.name)
        obj.put("targetTimeMinutes", solution.targetTimeMinutes)
        obj.put("importanceLevel", solution.importanceLevel.name)
        obj.put("importanceReasoning", solution.importanceReasoning)
        obj.put("questionSummary", solution.questionSummary)
        obj.put("givenDataAndUnits", solution.givenDataAndUnits)
        obj.put("stepByStepSolution", solution.stepByStepSolution)
        obj.put("finalAnswer", solution.finalAnswer)
        obj.put("detailedTheory", solution.detailedTheory)
        obj.put("conceptAndEdgeCases", solution.conceptAndEdgeCases)
        obj.put("numberOneMisconception", solution.numberOneMisconception)

        val formulasArr = JSONArray()
        solution.formulas.forEach { f ->
            formulasArr.put(JSONObject().apply {
                put("title", f.title)
                put("formulaLatex", f.formulaLatex)
                put("variablesAndUnits", f.variablesAndUnits)
                put("fullDerivation", f.fullDerivation)
            })
        }
        obj.put("formulas", formulasArr)

        obj.put("shortcutTricks", solution.shortcutTricks)
        obj.put("importantGraphsNotes", solution.importantGraphsNotes)
        obj.put("requiresVisualDiagram", solution.requiresVisualDiagram)
        obj.put("diagramPrompt", solution.diagramPrompt)

        val remArr = JSONArray()
        solution.thingsToRemember.forEach { remArr.put(it) }
        obj.put("thingsToRemember", remArr)

        val pyqsArr = JSONArray()
        solution.pyqMatches.forEach { p ->
            pyqsArr.put(JSONObject().apply {
                put("examName", p.examName)
                put("year", p.year)
                put("matchType", p.matchType)
                put("questionText", p.questionText)
                put("solutionText", p.solutionText)
            })
        }
        obj.put("pyqMatches", pyqsArr)

        val practiceArr = JSONArray()
        solution.practiceQuestions.forEach { pq ->
            practiceArr.put(JSONObject().apply {
                put("tier", pq.tier)
                put("questionText", pq.questionText)
                put("hint", pq.hint)
                put("fullSolution", pq.fullSolution)
                put("mastered", pq.mastered)
            })
        }
        obj.put("practiceQuestions", practiceArr)

        return obj.toString()
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return trimmed
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return trimmed
    }
}
