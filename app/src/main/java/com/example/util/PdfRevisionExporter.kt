package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.ai.StructuredSolutionParser
import com.example.data.local.SavedQuestionEntity
import com.example.data.model.ImportanceLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class PdfExportResult(
    val uri: Uri,
    val fileName: String,
    val questionCount: Int,
    val pageCount: Int
)

/**
 * Generates clean, printable A4 Revision Cheat Sheet PDFs (595 x 842 pt) with multi-page
 * pagination, key formulas, shortcuts/golden rules, PYQ highlights, personal mistake tags/notes,
 * and embedded saved diagrams/solution sheets.
 *
 * Saves directly to Downloads/MasterSolveAI/ via Android MediaStore.Downloads (Android 10-16
 * scoped-storage compliant, zero legacy WRITE_EXTERNAL_STORAGE permissions).
 */
class PdfRevisionExporter(private val context: Context) {

    companion object {
        private const val PAGE_WIDTH = 595
        private const val PAGE_HEIGHT = 842
        private const val MARGIN = 36f
        private const val FOOTER_HEIGHT = 24f
        private const val CONTENT_WIDTH = (PAGE_WIDTH - 72)
        private const val BOTTOM_LIMIT = PAGE_HEIGHT - MARGIN - FOOTER_HEIGHT
    }

    suspend fun exportRevisionSheetPdf(
        sheetTitle: String,
        questions: List<SavedQuestionEntity>
    ): Result<PdfExportResult> = withContext(Dispatchers.IO) {
        if (questions.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No saved questions available to export."))
        }
        val document = PdfDocument()
        try {
            var pageNumber = 1
            var page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            var canvas = page.canvas
            var y = MARGIN

            val dateLabel = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)

            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(49, 46, 129) // Deep Indigo
                textSize = 17f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val sectionLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(67, 56, 202)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val questionHeadingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val formulaTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(14, 116, 144)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val answerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                textSize = 9.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val noteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(146, 64, 14)
                textSize = 9.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(71, 85, 105)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            }

            val headerBgPaint = Paint().apply {
                color = Color.rgb(238, 242, 255)
                style = Paint.Style.FILL
            }
            val cardBgPaint = Paint().apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            val answerBgPaint = Paint().apply {
                color = Color.rgb(236, 253, 245)
                style = Paint.Style.FILL
            }
            val noteBgPaint = Paint().apply {
                color = Color.rgb(255, 251, 235)
                style = Paint.Style.FILL
            }
            val borderPaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            val dividerPaint = Paint().apply {
                color = Color.rgb(226, 232, 240)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            fun measureLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
                return StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, width.coerceAtLeast(60))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.12f)
                    .build()
            }

            fun drawPageFooter() {
                val footerY = PAGE_HEIGHT - MARGIN + 6f
                canvas.drawLine(MARGIN, footerY - 12f, PAGE_WIDTH - MARGIN, footerY - 12f, dividerPaint)
                canvas.drawText(
                    "MasterSolve AI • Offline Exam Revision Cheat Sheet",
                    MARGIN,
                    footerY,
                    footerPaint
                )
                val pageStr = "Page $pageNumber"
                val textW = footerPaint.measureText(pageStr)
                canvas.drawText(pageStr, PAGE_WIDTH - MARGIN - textW, footerY, footerPaint)
            }

            fun drawPageHeader() {
                if (pageNumber == 1) {
                    val bannerRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 52f)
                    canvas.drawRoundRect(bannerRect, 8f, 8f, headerBgPaint)
                    canvas.drawRoundRect(bannerRect, 8f, 8f, borderPaint)
                    canvas.drawText("MasterSolve AI — A4 Revision Cheat Sheet", MARGIN + 12f, y + 22f, brandPaint)
                    canvas.drawText(
                        "${sheetTitle.take(66)}  •  ${questions.size} Saved  •  $dateLabel",
                        MARGIN + 12f,
                        y + 40f,
                        subHeaderPaint
                    )
                    y += 64f
                } else {
                    canvas.drawText(
                        "MasterSolve AI  •  ${sheetTitle.take(58)} (cont.)",
                        MARGIN,
                        y + 12f,
                        subHeaderPaint
                    )
                    canvas.drawLine(MARGIN, y + 18f, PAGE_WIDTH - MARGIN, y + 18f, dividerPaint)
                    y += 28f
                }
            }

            fun startNewPage() {
                drawPageFooter()
                document.finishPage(page)
                pageNumber++
                page = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                canvas = page.canvas
                y = MARGIN
                drawPageHeader()
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > BOTTOM_LIMIT && y > MARGIN + 70f) {
                    startNewPage()
                }
            }

            fun drawTextBlock(
                label: String?,
                body: String,
                bodyPaint: TextPaint,
                bgPaint: Paint? = null,
                accentColor: Int? = null
            ) {
                if (body.isBlank()) return
                val textWidth = CONTENT_WIDTH - 24
                val labelLayout = label?.let { measureLayout(it, sectionLabelPaint, textWidth) }
                val bodyLayout = measureLayout(body, bodyPaint, textWidth)
                val blockHeight = (labelLayout?.height ?: 0) +
                    (if (labelLayout != null) 4f else 0f) +
                    bodyLayout.height + 14f

                ensureSpace(blockHeight)

                if (bgPaint != null) {
                    val rect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + blockHeight)
                    canvas.drawRoundRect(rect, 6f, 6f, bgPaint)
                    canvas.drawRoundRect(rect, 6f, 6f, borderPaint)
                }
                if (accentColor != null) {
                    val barPaint = Paint().apply {
                        color = accentColor
                        style = Paint.Style.FILL
                    }
                    canvas.drawRect(MARGIN, y, MARGIN + 3.5f, y + blockHeight, barPaint)
                }

                var innerY = y + 7f
                if (labelLayout != null) {
                    canvas.save()
                    canvas.translate(MARGIN + 12f, innerY)
                    labelLayout.draw(canvas)
                    canvas.restore()
                    innerY += labelLayout.height + 4f
                }
                canvas.save()
                canvas.translate(MARGIN + 12f, innerY)
                bodyLayout.draw(canvas)
                canvas.restore()

                y += blockHeight + 6f
            }

            fun drawEmbeddedImage(path: String?, caption: String, maxHeightPt: Float = 210f) {
                if (path.isNullOrBlank()) return
                val bmp = decodeScaledBitmap(path, maxWidthPx = 900, maxHeightPx = 900) ?: return
                try {
                    val maxDrawW = (CONTENT_WIDTH - 24).toFloat()
                    val scale = minOf(maxDrawW / bmp.width.toFloat(), maxHeightPt / bmp.height.toFloat(), 1f)
                    val drawW = (bmp.width * scale).coerceAtLeast(40f)
                    val drawH = (bmp.height * scale).coerceAtLeast(40f)
                    val boxH = drawH + 28f

                    ensureSpace(boxH)

                    val boxRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + boxH)
                    canvas.drawRoundRect(boxRect, 6f, 6f, cardBgPaint)
                    canvas.drawRoundRect(boxRect, 6f, 6f, borderPaint)

                    val left = MARGIN + (CONTENT_WIDTH - drawW) / 2f
                    val top = y + 8f
                    val dst = RectF(left, top, left + drawW, top + drawH)
                    canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, null)
                    canvas.drawText(caption, MARGIN + 12f, top + drawH + 13f, captionPaint)

                    y += boxH + 8f
                } finally {
                    bmp.recycle()
                }
            }

            drawPageHeader()

            questions.forEachIndexed { idx, entity ->
                val parsed = try {
                    StructuredSolutionParser.parseSolutionJson(entity.structuredJson, entity.examCategory)
                } catch (_: Exception) {
                    null
                }

                val imp = ImportanceLevel.fromRaw(entity.importanceLevel)
                val impAccentColor = when (imp) {
                    ImportanceLevel.VERY_IMPORTANT -> Color.rgb(220, 38, 38)
                    ImportanceLevel.IMPORTANT -> Color.rgb(217, 119, 6)
                    ImportanceLevel.NOT_IMPORTANT -> Color.rgb(79, 70, 229)
                    ImportanceLevel.NEGLIGIBLE -> Color.rgb(100, 116, 139)
                }

                // Question Title Banner
                val heading = "${idx + 1}. [${imp.label}]  ${entity.chapter} — ${entity.topic}"
                val metaLine = "${entity.subject}  •  ${entity.examCategory}  •  ${entity.difficulty}  •  ~${entity.targetTimeMinutes} min"
                val headingLayout = measureLayout(heading, questionHeadingPaint, CONTENT_WIDTH - 24)
                val metaLayout = measureLayout(metaLine, bodyTextPaint, CONTENT_WIDTH - 24)
                val headerCardH = headingLayout.height + metaLayout.height + 18f

                ensureSpace(headerCardH + 54f)

                val headRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + headerCardH)
                canvas.drawRoundRect(headRect, 6f, 6f, cardBgPaint)
                val barPaint = Paint().apply {
                    color = impAccentColor
                    style = Paint.Style.FILL
                }
                canvas.drawRect(MARGIN, y, MARGIN + 4.5f, y + headerCardH, barPaint)
                canvas.drawRoundRect(headRect, 6f, 6f, borderPaint)

                canvas.save()
                canvas.translate(MARGIN + 12f, y + 8f)
                headingLayout.draw(canvas)
                canvas.restore()

                canvas.save()
                canvas.translate(MARGIN + 12f, y + 10f + headingLayout.height)
                metaLayout.draw(canvas)
                canvas.restore()

                y += headerCardH + 6f

                // 1. Saved Question Statement
                val questionStatement = entity.originalQuestionText.ifBlank { entity.questionSummary }
                drawTextBlock(
                    label = "QUESTION",
                    body = cleanLatexForPrint(questionStatement).take(550),
                    bodyPaint = bodyTextPaint
                )

                // 2. Final Answer Box
                if (entity.finalAnswer.isNotBlank()) {
                    drawTextBlock(
                        label = "FINAL ANSWER",
                        body = cleanLatexForPrint(entity.finalAnswer).take(260),
                        bodyPaint = answerTextPaint,
                        bgPaint = answerBgPaint,
                        accentColor = Color.rgb(16, 185, 129)
                    )
                }

                // 3. Key Formulas
                val formulasBlock = parsed?.formulas?.take(4)?.joinToString("\n") { f ->
                    val vars = cleanLatexForPrint(f.variablesAndUnits).take(120)
                    buildString {
                        append("• ${f.title}: ${cleanLatexForPrint(f.formulaLatex)}")
                        if (vars.isNotBlank()) append("  ($vars)")
                    }
                }.orEmpty()
                if (formulasBlock.isNotBlank()) {
                    drawTextBlock(
                        label = "KEY FORMULAS & VARIABLES",
                        body = formulasBlock,
                        bodyPaint = formulaTextPaint,
                        bgPaint = cardBgPaint
                    )
                }

                // 4. Shortcuts & Golden Rules
                val shortcutsAndRules = buildString {
                    val tricks = parsed?.shortcutTricks.orEmpty().trim()
                    if (tricks.isNotBlank()) {
                        append("Shortcut: ").append(cleanLatexForPrint(tricks).take(320))
                    }
                    val rules = parsed?.thingsToRemember.orEmpty().take(5)
                    if (rules.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        rules.forEachIndexed { rIdx, rule ->
                            if (rIdx > 0) append("\n")
                            append("✓ ").append(cleanLatexForPrint(rule))
                        }
                    }
                }
                if (shortcutsAndRules.isNotBlank()) {
                    drawTextBlock(
                        label = "SHORTCUTS & GOLDEN RULES",
                        body = shortcutsAndRules,
                        bodyPaint = bodyTextPaint
                    )
                }

                // 5. PYQ Highlights
                val pyqHighlights = parsed?.pyqMatches.orEmpty().take(3).joinToString("\n") { pyq ->
                    "• [${pyq.examName} ${pyq.year} • ${pyq.matchType}] ${cleanLatexForPrint(pyq.questionText).take(180)}"
                }
                if (pyqHighlights.isNotBlank()) {
                    drawTextBlock(
                        label = "PYQ HIGHLIGHTS",
                        body = pyqHighlights,
                        bodyPaint = bodyTextPaint,
                        bgPaint = cardBgPaint
                    )
                }

                // 6. Personal Mistake Tag & Revision Notes
                val personalNotes = buildString {
                    if (!entity.mistakeTag.isNullOrBlank()) {
                        append("Mistake Tag: ${entity.mistakeTag}")
                    }
                    if (!entity.userNote.isNullOrBlank()) {
                        if (isNotEmpty()) append("\n")
                        append("Personal Note: ${entity.userNote}")
                    }
                }
                if (personalNotes.isNotBlank()) {
                    drawTextBlock(
                        label = "PERSONAL MISTAKE TAG & REVISION NOTE",
                        body = personalNotes,
                        bodyPaint = noteTextPaint,
                        bgPaint = noteBgPaint,
                        accentColor = Color.rgb(245, 158, 11)
                    )
                }

                // 7. Embedded Conceptual Diagram / Solution Sheet Visuals (if saved as PNG)
                drawEmbeddedImage(
                    path = entity.diagramImagePath,
                    caption = "Conceptual Diagram — ${entity.topic}",
                    maxHeightPt = 195f
                )
                drawEmbeddedImage(
                    path = entity.solutionSheetImagePath,
                    caption = "Visual Solution Sheet — ${entity.chapter}",
                    maxHeightPt = 230f
                )
                if (entity.diagramImagePath.isNullOrBlank() &&
                    entity.solutionSheetImagePath.isNullOrBlank() &&
                    !entity.questionImagePath.isNullOrBlank()
                ) {
                    drawEmbeddedImage(
                        path = entity.questionImagePath,
                        caption = "Captured Question Snapshot",
                        maxHeightPt = 155f
                    )
                }

                // Separator between questions
                if (idx < questions.lastIndex) {
                    ensureSpace(16f)
                    canvas.drawLine(MARGIN, y + 4f, PAGE_WIDTH - MARGIN, y + 4f, dividerPaint)
                    y += 14f
                }
            }

            drawPageFooter()
            document.finishPage(page)

            val slug = sheetTitle
                .replace(Regex("[^a-zA-Z0-9]+"), "_")
                .trim('_')
                .take(40)
                .ifBlank { "Revision_Sheet" }
            val fileName = "MasterSolve_${slug}_${dateLabel}_${System.currentTimeMillis() % 10000}.pdf"

            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MasterSolveAI")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create PDF file in Downloads/MasterSolveAI/."))

            resolver.openOutputStream(uri)?.use { out ->
                document.writeTo(out)
            } ?: return@withContext Result.failure(IllegalStateException("Unable to write PDF output stream."))

            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)

            Result.success(
                PdfExportResult(
                    uri = uri,
                    fileName = fileName,
                    questionCount = questions.size,
                    pageCount = pageNumber
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            document.close()
        }
    }

    private fun decodeScaledBitmap(path: String, maxWidthPx: Int, maxHeightPx: Int): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxWidthPx || bounds.outHeight / sampleSize > maxHeightPx) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun cleanLatexForPrint(raw: String): String {
        return raw.replace("$$", "")
            .replace("$", "")
            .replace(Regex("\\\\[dt]?frac\\{([^{}]+)\\}\\{([^{}]+)\\}"), "($1)/($2)")
            .replace(Regex("\\\\sqrt\\{([^{}]+)\\}"), "√($1)")
            .replace("\\times", "×")
            .replace("\\cdot", "·")
            .replace("\\theta", "θ")
            .replace("\\pi", "π")
            .replace("\\Delta", "Δ")
            .replace("\\delta", "δ")
            .replace("\\lambda", "λ")
            .replace("\\mu", "μ")
            .replace("\\omega", "ω")
            .replace("\\Omega", "Ω")
            .replace("\\alpha", "α")
            .replace("\\beta", "β")
            .replace("\\gamma", "γ")
            .replace("\\sigma", "σ")
            .replace("\\phi", "φ")
            .replace("\\infty", "∞")
            .replace("\\int", "∫")
            .replace("\\sum", "∑")
            .replace("\\partial", "∂")
            .replace("\\circ", "°")
            .replace("\\rightarrow", "→")
            .replace("\\to", "→")
            .replace("\\pm", "±")
            .replace("\\leq", "≤")
            .replace("\\le", "≤")
            .replace("\\geq", "≥")
            .replace("\\ge", "≥")
            .replace("\\neq", "≠")
            .replace("\\ne", "≠")
            .replace("\\approx", "≈")
            .replace("^2", "²")
            .replace("^3", "³")
            .replace("\\text{", "")
            .replace("\\mathrm{", "")
            .replace("{", "")
            .replace("}", "")
            .replace("\\,", " ")
            .replace("\\;", " ")
            .replace("**", "")
            .trim()
    }
}
