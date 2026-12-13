package com.example.overlay

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ExamFocus
import com.example.ui.theme.AcademicCyan
import com.example.ui.theme.ElectricIndigo
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class CropDragHandle {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
    LEFT, RIGHT, TOP, BOTTOM, MOVE
}

/**
 * Google Lens-style 3x3 resizable screen cropper over a frozen screenshot frame.
 * Features dimmed outer scrim, Academic Cyan corner L-handles, 3x3 alignment grid,
 * and floating bottom control pill with Exam Focus switcher, Retake, Cancel, and Solve Now.
 */
@Composable
fun LensCropperOverlay(
    screenshot: Bitmap,
    selectedExam: ExamFocus,
    onExamChanged: (ExamFocus) -> Unit,
    onRetake: () -> Unit,
    onCancel: () -> Unit,
    onConfirmCrop: (Bitmap, ExamFocus) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(screenshot) { screenshot.asImageBitmap() }
    var examMenuExpanded by remember { mutableStateOf(false) }

    // Normalized crop box [0f..1f]
    var leftFrac by remember { mutableFloatStateOf(0.08f) }
    var topFrac by remember { mutableFloatStateOf(0.22f) }
    var rightFrac by remember { mutableFloatStateOf(0.92f) }
    var bottomFrac by remember { mutableFloatStateOf(0.62f) }

    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
    val density = LocalDensity.current
    val touchSlopPx = with(density) { 36.dp.toPx() }
    val minFrac = 0.12f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val canvasW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val canvasH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Image(
            bitmap = imageBitmap,
            contentDescription = "Captured screen for cropping",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        // Interactive Cropper Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(canvasW, canvasH) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val l = leftFrac * canvasW
                            val t = topFrac * canvasH
                            val r = rightFrac * canvasW
                            val b = bottomFrac * canvasH
                            activeHandle = when {
                                abs(offset.x - l) < touchSlopPx && abs(offset.y - t) < touchSlopPx -> CropDragHandle.TOP_LEFT
                                abs(offset.x - r) < touchSlopPx && abs(offset.y - t) < touchSlopPx -> CropDragHandle.TOP_RIGHT
                                abs(offset.x - l) < touchSlopPx && abs(offset.y - b) < touchSlopPx -> CropDragHandle.BOTTOM_LEFT
                                abs(offset.x - r) < touchSlopPx && abs(offset.y - b) < touchSlopPx -> CropDragHandle.BOTTOM_RIGHT
                                abs(offset.x - l) < touchSlopPx && offset.y in t..b -> CropDragHandle.LEFT
                                abs(offset.x - r) < touchSlopPx && offset.y in t..b -> CropDragHandle.RIGHT
                                abs(offset.y - t) < touchSlopPx && offset.x in l..r -> CropDragHandle.TOP
                                abs(offset.y - b) < touchSlopPx && offset.x in l..r -> CropDragHandle.BOTTOM
                                offset.x in l..r && offset.y in t..b -> CropDragHandle.MOVE
                                else -> CropDragHandle.NONE
                            }
                        },
                        onDragEnd = { activeHandle = CropDragHandle.NONE },
                        onDragCancel = { activeHandle = CropDragHandle.NONE },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val dx = dragAmount.x / canvasW
                            val dy = dragAmount.y / canvasH
                            when (activeHandle) {
                                CropDragHandle.TOP_LEFT -> {
                                    leftFrac = (leftFrac + dx).coerceIn(0f, rightFrac - minFrac)
                                    topFrac = (topFrac + dy).coerceIn(0f, bottomFrac - minFrac)
                                }
                                CropDragHandle.TOP_RIGHT -> {
                                    rightFrac = (rightFrac + dx).coerceIn(leftFrac + minFrac, 1f)
                                    topFrac = (topFrac + dy).coerceIn(0f, bottomFrac - minFrac)
                                }
                                CropDragHandle.BOTTOM_LEFT -> {
                                    leftFrac = (leftFrac + dx).coerceIn(0f, rightFrac - minFrac)
                                    bottomFrac = (bottomFrac + dy).coerceIn(topFrac + minFrac, 1f)
                                }
                                CropDragHandle.BOTTOM_RIGHT -> {
                                    rightFrac = (rightFrac + dx).coerceIn(leftFrac + minFrac, 1f)
                                    bottomFrac = (bottomFrac + dy).coerceIn(topFrac + minFrac, 1f)
                                }
                                CropDragHandle.LEFT -> {
                                    leftFrac = (leftFrac + dx).coerceIn(0f, rightFrac - minFrac)
                                }
                                CropDragHandle.RIGHT -> {
                                    rightFrac = (rightFrac + dx).coerceIn(leftFrac + minFrac, 1f)
                                }
                                CropDragHandle.TOP -> {
                                    topFrac = (topFrac + dy).coerceIn(0f, bottomFrac - minFrac)
                                }
                                CropDragHandle.BOTTOM -> {
                                    bottomFrac = (bottomFrac + dy).coerceIn(topFrac + minFrac, 1f)
                                }
                                CropDragHandle.MOVE -> {
                                    val w = rightFrac - leftFrac
                                    val h = bottomFrac - topFrac
                                    val newL = (leftFrac + dx).coerceIn(0f, 1f - w)
                                    val newT = (topFrac + dy).coerceIn(0f, 1f - h)
                                    leftFrac = newL
                                    rightFrac = newL + w
                                    topFrac = newT
                                    bottomFrac = newT + h
                                }
                                CropDragHandle.NONE -> Unit
                            }
                        }
                    )
                }
        ) {
            val l = leftFrac * size.width
            val t = topFrac * size.height
            val r = rightFrac * size.width
            val b = bottomFrac * size.height
            val rect = Rect(l, t, r, b)

            // Dimmed outer scrim (4 rectangles around crop hole)
            val scrim = Color.Black.copy(alpha = 0.62f)
            drawRect(scrim, Offset.Zero, Size(size.width, t))
            drawRect(scrim, Offset(0f, b), Size(size.width, size.height - b))
            drawRect(scrim, Offset(0f, t), Size(l, rect.height))
            drawRect(scrim, Offset(r, t), Size(size.width - r, rect.height))

            // Crisp border
            drawRect(
                color = AcademicCyan.copy(alpha = 0.9f),
                topLeft = rect.topLeft,
                size = rect.size,
                style = Stroke(width = 2.dp.toPx())
            )

            // 3x3 Rule-of-Thirds Alignment Grid
            val gridColor = Color.White.copy(alpha = 0.35f)
            val strokeGrid = 1.dp.toPx()
            val thirdW = rect.width / 3f
            val thirdH = rect.height / 3f
            for (i in 1..2) {
                drawLine(
                    color = gridColor,
                    start = Offset(l + thirdW * i, t),
                    end = Offset(l + thirdW * i, b),
                    strokeWidth = strokeGrid
                )
                drawLine(
                    color = gridColor,
                    start = Offset(l, t + thirdH * i),
                    end = Offset(r, t + thirdH * i),
                    strokeWidth = strokeGrid
                )
            }

            // Bright Cyan Corner L-Handles
            val handleLen = 24.dp.toPx().coerceAtMost(minOf(rect.width, rect.height) * 0.35f)
            val handleStroke = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)

            val cornersPath = Path().apply {
                // Top-left
                moveTo(l, t + handleLen); lineTo(l, t); lineTo(l + handleLen, t)
                // Top-right
                moveTo(r - handleLen, t); lineTo(r, t); lineTo(r, t + handleLen)
                // Bottom-left
                moveTo(l, b - handleLen); lineTo(l, b); lineTo(l + handleLen, b)
                // Bottom-right
                moveTo(r - handleLen, b); lineTo(r, b); lineTo(r, b - handleLen)
            }
            drawPath(cornersPath, color = AcademicCyan, style = handleStroke)
        }

        // Top Instruction Pill
        Surface(
            color = Color(0xCC0A0E17),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 14.dp)
                .border(1.dp, AcademicCyan.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
        ) {
            Text(
                text = "Drag corners to frame the question",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        // Floating Bottom Pill
        Surface(
            color = Color(0xEB0E131D),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 8.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .border(1.dp, ElectricIndigo.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box {
                        Surface(
                            onClick = { examMenuExpanded = true },
                            color = ElectricIndigo.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("cropper_exam_selector")
                        ) {
                            Text(
                                text = "Exam: ${selectedExam.shortTag} ▾",
                                style = MaterialTheme.typography.labelLarge,
                                color = AcademicCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = examMenuExpanded,
                            onDismissRequest = { examMenuExpanded = false }
                        ) {
                            ExamFocus.entries.forEach { focus ->
                                DropdownMenuItem(
                                    text = { Text(focus.label) },
                                    onClick = {
                                        onExamChanged(focus)
                                        examMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onRetake,
                            modifier = Modifier.testTag("cropper_retake_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Retake screenshot",
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("cropper_cancel_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Cancel crop",
                                tint = Color.White
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val cropped = cropBitmapNormalized(
                            source = screenshot,
                            left = leftFrac,
                            top = topFrac,
                            right = rightFrac,
                            bottom = bottomFrac
                        )
                        onConfirmCrop(cropped, selectedExam)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricIndigo,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cropper_solve_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Solve Now",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun cropBitmapNormalized(
    source: Bitmap,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float
): Bitmap {
    val x = (left * source.width).roundToInt().coerceIn(0, source.width - 1)
    val y = (top * source.height).roundToInt().coerceIn(0, source.height - 1)
    val w = ((right - left) * source.width).roundToInt().coerceIn(16, source.width - x)
    val h = ((bottom - top) * source.height).roundToInt().coerceIn(16, source.height - y)
    return Bitmap.createBitmap(source, x, y, w, h)
}
