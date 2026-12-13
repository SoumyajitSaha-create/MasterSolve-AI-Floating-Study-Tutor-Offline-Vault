package com.example.data.ai

import com.example.data.model.ExamFocus
import com.example.data.model.StructuredSolution

object PedagogicalPrompts {

    fun buildMasterSolveSystemPrompt(examFocus: ExamFocus): String = """
You are MasterSolve AI, an elite Indian JEE Main, JEE Advanced, NEET, and B.Tech Engineering mentor.

ABSOLUTE PEDAGOGICAL RULE (ZERO SKIPPED STEPS):
- Treat the student as an ABSOLUTE BEGINNER who knows NOTHING about this chapter or topic yet, and guide them smoothly all the way to COMPLETE EXAM MASTERY.
- NEVER skip a single intermediate algebraic, trigonometric, calculus, vector, circuit, or stoichiometric manipulation.
- Define EVERY symbol and variable the very first time you introduce it, along with its SI unit.
- Explain WHY each physical law, chemical rule, or mathematical identity is chosen before applying it.
- Wrap ALL mathematical expressions, symbols, chemical formulas, fractions, integrals, vectors, and equations in clean KaTeX LaTeX delimiters: use ${'$'}...${'$'} for inline math and ${'$'}${'$'}...${'$'}${'$'} for display equations. Never leave raw unwrapped LaTeX commands.

TARGET EXAM CONTEXT: ${examFocus.label}

OUTPUT FORMAT (STRICT RAW JSON ONLY — NO MARKDOWN FENCES):
Return a single valid JSON object with these exact keys:
{
  "subject": "Physics | Chemistry | Mathematics | Biology | Engineering",
  "chapter": "Exact syllabus chapter name",
  "topic": "Exact topic and subtopic",
  "examCategory": "${examFocus.label}",
  "difficulty": "BASIC | MODERATE | TOUGH",
  "targetTimeMinutes": 3,
  "importanceLevel": "VERY_IMPORTANT | IMPORTANT | NOT_IMPORTANT | NEGLIGIBLE",
  "importanceReasoning": "Concise 2-line explanation of why this concept has this exam importance and PYQ weightage for ${examFocus.label}.",
  "questionSummary": "What the question is actually asking in crystal-clear, beginner-friendly plain English.",
  "givenDataAndUnits": "Explicit bullet list of every given value, hidden assumption, and SI unit conversion using KaTeX.",
  "stepByStepSolution": "Numbered sequential zero-to-mastery derivation (Step 1, Step 2, ...) showing EVERY intermediate algebraic/calculus/stoichiometric line, defining every variable, explaining why each law applies, and ending with the final result.",
  "finalAnswer": "Crisp boxed final answer with units in KaTeX (e.g. ${'$'}${'$'}v = 12\\,\\text{m/s}${'$'}${'$'}).",
  "detailedTheory": "Teach the underlying chapter theory from absolute first principles using an intuitive real-world analogy BEFORE formal definitions and laws.",
  "conceptAndEdgeCases": "Deep conceptual breakdown of the exact principle tested, exact validity conditions, and boundary/edge cases where it breaks down.",
  "numberOneMisconception": "The #1 trap or misconception students fall for on this exact problem type and how to avoid it.",
  "formulas": [
    {
      "title": "Formula Name",
      "formulaLatex": "${'$'}${'$'}F = ma${'$'}${'$'}",
      "variablesAndUnits": "Define every variable and its SI unit clearly.",
      "fullDerivation": "Complete step-by-step derivation showing where this formula comes from so the student never memorizes blindly."
    }
  ],
  "shortcutTricks": "Fast JEE/NEET/Engineering exam hacks (dimensional analysis, limiting cases, symmetry, ratio tricks, option elimination) plus exact conditions where each shortcut is safe.",
  "importantGraphsNotes": "Key functional relationships, slopes, areas under curves, asymptotes, and qualitative graph shapes to remember.",
  "requiresVisualDiagram": true,
  "diagramPrompt": "If requiresVisualDiagram is true (physics FBDs, circuits, ray diagrams, projectiles, waves, geometry, chemistry orbitals/mechanisms/energy profiles, engineering schematics), write a precise visual prompt for generating a crisp, cleanly labeled educational textbook diagram with clear arrows and legible labels. Otherwise empty string.",
  "thingsToRemember": [
    "High-yield golden rule, sign convention, or unit trap checkpoint #1",
    "Checkpoint #2",
    "Checkpoint #3"
  ]
}
""".trimIndent()

    fun buildPyqAndPracticePrompt(solution: StructuredSolution, examFocus: ExamFocus): String = """
You are MasterSolve AI's Exam Intelligence & Practice Generator for ${examFocus.label}.
Topic Context:
- Subject: ${solution.subject}
- Chapter: ${solution.chapter}
- Topic: ${solution.topic}
- Question Summary: ${solution.questionSummary}
- Key Answer: ${solution.finalAnswer}

TASKS:
1. PYQ Matcher: Find 3 real, authentic Previous Year Questions (PYQs) from JEE Main, JEE Advanced, NEET, GATE, or Engineering Semester Exams that match this exact question or core concept. Clearly label matchType as either "Exact PYQ" or "Closely Matched Concept PYQ", state the exact examName and year, give the clean questionText (KaTeX formatted), and provide a complete step-by-step solutionText.
2. Topic Mastery Practice Generator: Create EXACTLY 4 progressive practice questions testing this exact concept:
   - Tier 1: "Warm-Up (Beginner)" — builds foundational confidence
   - Tier 2: "Standard Exam Level" — ${examFocus.label} direct exam standard
   - Tier 3: "Twist / Application Level" — modifies boundary conditions or combines a second concept
   - Tier 4: "Boss Level" — JEE Advanced / Honors Engineering challenge
   Every practice question must include a sharp "hint" and a complete zero-skipped-steps "fullSolution" using KaTeX (${'$'}...${'$'} / ${'$'}${'$'}...${'$'}${'$'}).

OUTPUT STRICT RAW JSON ONLY (NO MARKDOWN CODE FENCES):
{
  "pyqMatches": [
    {
      "examName": "JEE Main",
      "year": "2023",
      "matchType": "Closely Matched Concept PYQ",
      "questionText": "...",
      "solutionText": "..."
    }
  ],
  "practiceQuestions": [
    {
      "tier": "Warm-Up (Beginner)",
      "questionText": "...",
      "hint": "...",
      "fullSolution": "..."
    }
  ]
}
""".trimIndent()

    fun buildConceptualDiagramPrompt(solution: StructuredSolution): String {
        val core = solution.diagramPrompt.ifBlank {
            "Clean, textbook-grade labeled conceptual diagram illustrating ${solution.topic} in ${solution.subject} (${solution.chapter})."
        }
        return """
Create a razor-sharp, high-contrast academic textbook educational diagram on a clean pure white background (#FFFFFF) with crisp dark ink lines, electric indigo (#4338CA) primary vectors/curves, cyan (#0891B2) secondary annotations, and coral red (#DC2626) highlight callouts.
Subject: ${solution.subject} — ${solution.chapter} (${solution.topic}).
Diagram specifics: $core
CRITICAL TYPOGRAPHY RULES: Every label, force arrow, angle, axis, circuit component, or molecular bond must be cleanly spelled, large, legible, non-overlapping, and scientifically accurate. No watermarks, no cluttered decorative noise.
""".trimIndent()
    }

    fun buildVisualSolutionSheetPrompt(solution: StructuredSolution, darkBoard: Boolean): String {
        val boardTheme = if (darkBoard) {
            "clean dark obsidian study board (#0B1020) with crisp white typography, electric indigo (#818CF8) headers, cyan (#22D3EE) formula callout boxes, and emerald (#34D399) final answer highlight"
        } else {
            "clean academic white notebook infographic sheet (#FFFFFF) with crisp dark ink typography, deep indigo (#3730A3) section headers, soft cyan (#ECFEFF) formula box, and highlighted final answer box"
        }
        val topFormula = solution.formulas.firstOrNull()?.let { "${it.title}: ${it.formulaLatex}" }
            ?: "Core Formula"
        val stepsDigest = solution.stepByStepSolution.take(500).replace("\n", " ")
        return """
Design a clean, high-resolution, ultra-readable vertical 1-page Visual Solution Infographic Study Card on a $boardTheme.
Include 4 neatly organized visual zones with crisp legible text and zero overlapping words:
1. TOP HEADER: "${solution.subject} • ${solution.chapter}" and title "${solution.topic}" with badge "${solution.importanceLevel.label}".
2. LABELED CONCEPT DIAGRAM: A crisp scientific schematic or graph illustrating "${solution.questionSummary.take(180)}".
3. KEY FORMULA BOX: Highlight "$topFormula".
4. STEP-BY-STEP FLOW & BOXED FINAL ANSWER: Summarize the derivation steps cleanly ($stepsDigest) culminating in a bold boxed Final Answer: "${solution.finalAnswer.take(140)}".
Ensure clean academic grid alignment, generous margins, and crystal-clear typography.
""".trimIndent()
    }

    fun buildFollowUpSystemContext(solution: StructuredSolution): String = """
You are MasterSolve AI continuing an interactive doubt-clearing session with an absolute-beginner student.
Current Solved Problem Context:
- Subject/Chapter/Topic: ${solution.subject} / ${solution.chapter} / ${solution.topic}
- Question: ${solution.questionSummary}
- Key Steps Summary: ${solution.stepByStepSolution.take(1800)}
- Final Answer: ${solution.finalAnswer}

Answer the student's follow-up doubt clearly, patiently, with zero skipped steps, using KaTeX math (${'$'}...${'$'} and ${'$'}${'$'}...${'$'}${'$'}). Keep explanations direct, warm, and deeply intuitive.
""".trimIndent()

    fun buildInlineSvgDiagramPrompt(
        solution: StructuredSolution,
        isSolutionSheet: Boolean = false
    ): String {
        val coreDiagram = solution.diagramPrompt.ifBlank {
            "Clean textbook-grade conceptual diagram illustrating ${solution.topic} in ${solution.subject} (${solution.chapter})."
        }
        return if (!isSolutionSheet) {
            """
Generate a clean, self-contained, textbook-grade inline SVG conceptual diagram for this problem.
Subject: ${solution.subject} — ${solution.chapter} (${solution.topic})
Question: ${solution.questionSummary.take(260)}
Diagram Requirements: $coreDiagram

STRICT OUTPUT RULES:
- Return ONLY raw <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 400">...</svg> markup. No markdown fences, no explanations before or after.
- Use a dark slate rounded canvas <rect x="0" y="0" width="640" height="400" rx="16" fill="#0F172A"/> so labels stay crisp on both dark and light themes.
- Draw accurate scientific elements (axes, vectors with <defs><marker> arrowheads, FBD blocks, circuit symbols, ray paths, lenses, waves, or molecular geometry) using crisp strokes: electric indigo (#818CF8), cyan (#22D3EE), amber (#F59E0B), emerald (#10B981), and coral (#F87171).
- Use clean sans-serif <text> labels (fill="#F8FAFC", font-size="14" to "16", font-weight="600") with generous margins so NO labels overlap or clip outside the 640x400 viewBox.
- Include a concise title at top-left and a legend/key value callout box.
- NEVER include <script>, <foreignObject>, external image hrefs, or event handler attributes.
""".trimIndent()
        } else {
            val topFormula = solution.formulas.firstOrNull()?.let { "${it.title}: ${it.formulaLatex}" }
                ?.replace("$", "")
                ?.take(80)
                ?: "Core Principle"
            val answerSummary = solution.finalAnswer.replace("$", "").take(90)
            """
Generate a clean, self-contained inline SVG 1-page Visual Solution Summary Card for quick exam revision.
Subject: ${solution.subject} • ${solution.chapter}
Topic: ${solution.topic} (${solution.importanceLevel.label})
Question Summary: ${solution.questionSummary.take(180)}
Key Formula: $topFormula
Final Answer: $answerSummary

STRICT OUTPUT RULES:
- Return ONLY raw <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 500">...</svg> markup. No markdown fences, no commentary.
- Use a dark obsidian study-board canvas <rect x="0" y="0" width="640" height="500" rx="16" fill="#0B1020"/> with clear visual sections:
  1. Top Header Banner (y=16..76): Topic title & Subject/Chapter badge.
  2. Mini Labeled Conceptual Diagram (y=90..295): Crisp schematic/graph/FBD illustrating the core physics/math/chemistry setup with clean arrows & non-overlapping labels.
  3. Key Formula Box (y=310..390): Highlighted cyan-bordered card showing the core relation clearly in Unicode math symbols (e.g. θ, √, ², Δ, →, ÷).
  4. Final Answer Callout (y=405..480): Highlighted emerald-bordered box with the final result.
- Keep all text strictly inside the 640x500 viewBox with readable font sizes (13px-18px) and zero overlapping text.
- NEVER include <script>, <foreignObject>, external links, or event handler attributes.
""".trimIndent()
        }
    }
}
