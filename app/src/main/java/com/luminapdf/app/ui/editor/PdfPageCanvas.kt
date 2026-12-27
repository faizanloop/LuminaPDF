package com.luminapdf.app.ui.editor

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luminapdf.app.model.EditorTool
import com.luminapdf.app.model.NormalizedPoint
import com.luminapdf.app.model.PdfAnnotation
import com.luminapdf.app.model.PdfPageModel
import com.luminapdf.app.model.PdfTemplateType
import com.luminapdf.app.model.ShapeType
import com.luminapdf.app.model.StampType
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun PdfPageCanvas(
    page: PdfPageModel,
    activeTool: EditorTool,
    selectedColorArgb: Long,
    penWidthNorm: Float,
    highlighterWidthNorm: Float,
    selectedShapeType: ShapeType,
    shapeFilled: Boolean,
    selectedStampType: StampType,
    textSizeNorm: Float,
    textBold: Boolean,
    onAddAnnotation: (PdfAnnotation) -> Unit,
    onRemoveAnnotation: (String) -> Unit,
    onRequestTextInput: (normX: Float, normY: Float, existing: PdfAnnotation.Text?) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgBitmap = remember(page.backgroundImagePath) {
        page.backgroundImagePath?.let { BitmapFactory.decodeFile(it)?.asImageBitmap() }
    }
    val textMeasurer = rememberTextMeasurer()

    var zoomScale by remember(page.id) { mutableFloatStateOf(1f) }
    var panOffset by remember(page.id) { mutableStateOf(Offset.Zero) }

    val animatedRotation by animateFloatAsState(
        targetValue = page.rotationDegrees.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pageRotate"
    )

    // In-progress drawing state
    val activeStrokePoints = remember { mutableStateListOf<NormalizedPoint>() }
    var activeShapeStart by remember { mutableStateOf<NormalizedPoint?>(null) }
    var activeShapeEnd by remember { mutableStateOf<NormalizedPoint?>(null) }

    val aspect = (page.widthPt / page.heightPt).coerceIn(0.4f, 2.2f)

    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        val gestureModifier = when (activeTool) {
            EditorTool.HAND -> Modifier.pointerInput(page.id) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                    zoomScale = newScale
                    panOffset = if (newScale > 1.02f) {
                        val maxX = size.width * (newScale - 1f) * 0.5f
                        val maxY = size.height * (newScale - 1f) * 0.5f
                        Offset(
                            (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                            (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    } else {
                        Offset.Zero
                    }
                }
            }

            EditorTool.PEN, EditorTool.HIGHLIGHTER -> Modifier.pointerInput(
                page.id, activeTool, selectedColorArgb, penWidthNorm, highlighterWidthNorm
            ) {
                detectDragGestures(
                    onDragStart = { offset ->
                        activeStrokePoints.clear()
                        activeStrokePoints.add(
                            NormalizedPoint(
                                (offset.x / size.width).coerceIn(0f, 1f),
                                (offset.y / size.height).coerceIn(0f, 1f)
                            )
                        )
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        activeStrokePoints.add(
                            NormalizedPoint(
                                (change.position.x / size.width).coerceIn(0f, 1f),
                                (change.position.y / size.height).coerceIn(0f, 1f)
                            )
                        )
                    },
                    onDragEnd = {
                        if (activeStrokePoints.isNotEmpty()) {
                            val isHi = activeTool == EditorTool.HIGHLIGHTER
                            onAddAnnotation(
                                PdfAnnotation.Stroke(
                                    points = activeStrokePoints.toList(),
                                    colorArgb = selectedColorArgb,
                                    strokeWidthNorm = if (isHi) highlighterWidthNorm else penWidthNorm,
                                    alpha = if (isHi) 0.36f else 1f,
                                    isHighlighter = isHi
                                )
                            )
                        }
                        activeStrokePoints.clear()
                    },
                    onDragCancel = { activeStrokePoints.clear() }
                )
            }

            EditorTool.SHAPE -> Modifier.pointerInput(
                page.id, selectedShapeType, selectedColorArgb, penWidthNorm, shapeFilled
            ) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val p = NormalizedPoint(
                            (offset.x / size.width).coerceIn(0f, 1f),
                            (offset.y / size.height).coerceIn(0f, 1f)
                        )
                        activeShapeStart = p
                        activeShapeEnd = p
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        activeShapeEnd = NormalizedPoint(
                            (change.position.x / size.width).coerceIn(0f, 1f),
                            (change.position.y / size.height).coerceIn(0f, 1f)
                        )
                    },
                    onDragEnd = {
                        val s = activeShapeStart
                        val e = activeShapeEnd
                        if (s != null && e != null && hypot((e.x - s.x).toDouble(), (e.y - s.y).toDouble()) > 0.015) {
                            onAddAnnotation(
                                PdfAnnotation.Shape(
                                    shapeType = selectedShapeType,
                                    startX = s.x,
                                    startY = s.y,
                                    endX = e.x,
                                    endY = e.y,
                                    colorArgb = selectedColorArgb,
                                    strokeWidthNorm = penWidthNorm,
                                    filled = shapeFilled
                                )
                            )
                        }
                        activeShapeStart = null
                        activeShapeEnd = null
                    },
                    onDragCancel = {
                        activeShapeStart = null
                        activeShapeEnd = null
                    }
                )
            }

            EditorTool.TEXT -> Modifier.pointerInput(page.id, page.annotations, textSizeNorm, textBold, selectedColorArgb) {
                detectTapGestures { offset ->
                    val nx = (offset.x / size.width).coerceIn(0.05f, 0.9f)
                    val ny = (offset.y / size.height).coerceIn(0.05f, 0.95f)
                    val hitText = page.annotations.filterIsInstance<PdfAnnotation.Text>().lastOrNull { ann ->
                        hypot((ann.x - nx).toDouble(), (ann.y - ny).toDouble()) < 0.09
                    }
                    onRequestTextInput(nx, ny, hitText)
                }
            }

            EditorTool.STAMP -> Modifier.pointerInput(page.id, selectedStampType) {
                detectTapGestures { offset ->
                    val nx = (offset.x / size.width).coerceIn(0.12f, 0.88f)
                    val ny = (offset.y / size.height).coerceIn(0.08f, 0.92f)
                    onAddAnnotation(
                        PdfAnnotation.Stamp(
                            stampType = selectedStampType,
                            x = nx,
                            y = ny
                        )
                    )
                }
            }

            EditorTool.ERASER -> Modifier.pointerInput(page.id, page.annotations) {
                detectTapGestures { offset ->
                    val nx = offset.x / size.width
                    val ny = offset.y / size.height
                    val hit = findHitAnnotation(page.annotations, nx, ny)
                    if (hit != null) {
                        onRemoveAnnotation(hit.id)
                    }
                }
            }

            else -> Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxSize(0.94f)
                .aspectRatio(aspect, matchHeightConstraintsFirst = false)
                .graphicsLayer {
                    scaleX = zoomScale
                    scaleY = zoomScale
                    translationX = panOffset.x
                    translationY = panOffset.y
                    rotationZ = animatedRotation
                }
                .shadow(14.dp, RoundedCornerShape(8.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White)
                .then(gestureModifier)
        ) {
            // 1. Background PDF bitmap or template
            if (bgBitmap != null) {
                Image(
                    bitmap = bgBitmap,
                    contentDescription = "Page ${page.pageNumber}",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawTemplateCompose(page.templateType)
                }
            }

            // 2. Embedded image & signature annotations
            page.annotations.filterIsInstance<PdfAnnotation.Image>().forEach { imgAnn ->
                val bmp = remember(imgAnn.imagePath) {
                    BitmapFactory.decodeFile(imgAnn.imagePath)?.asImageBitmap()
                }
                if (bmp != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawImage(
                            image = bmp,
                            dstOffset = androidx.compose.ui.unit.IntOffset(
                                (imgAnn.x * size.width).toInt(),
                                (imgAnn.y * size.height).toInt()
                            ),
                            dstSize = androidx.compose.ui.unit.IntSize(
                                (imgAnn.widthNorm * size.width).toInt().coerceAtLeast(1),
                                (imgAnn.heightNorm * size.height).toInt().coerceAtLeast(1)
                            )
                        )
                    }
                }
            }

            // 3. Vector annotations (strokes, shapes, text, stamps) + live previews
            Canvas(modifier = Modifier.fillMaxSize()) {
                page.annotations.forEach { ann ->
                    when (ann) {
                        is PdfAnnotation.Stroke -> drawStrokeCompose(ann)
                        is PdfAnnotation.Shape -> drawShapeCompose(ann)
                        is PdfAnnotation.Text -> drawTextCompose(ann, textMeasurer)
                        is PdfAnnotation.Stamp -> drawStampCompose(ann, textMeasurer)
                        is PdfAnnotation.Image -> Unit
                    }
                }

                if (activeStrokePoints.isNotEmpty()) {
                    val isHi = activeTool == EditorTool.HIGHLIGHTER
                    drawStrokeCompose(
                        PdfAnnotation.Stroke(
                            points = activeStrokePoints.toList(),
                            colorArgb = selectedColorArgb,
                            strokeWidthNorm = if (isHi) highlighterWidthNorm else penWidthNorm,
                            alpha = if (isHi) 0.36f else 1f,
                            isHighlighter = isHi
                        )
                    )
                }

                val s = activeShapeStart
                val e = activeShapeEnd
                if (s != null && e != null) {
                    drawShapeCompose(
                        PdfAnnotation.Shape(
                            shapeType = selectedShapeType,
                            startX = s.x,
                            startY = s.y,
                            endX = e.x,
                            endY = e.y,
                            colorArgb = selectedColorArgb,
                            strokeWidthNorm = penWidthNorm,
                            filled = shapeFilled
                        )
                    )
                }
            }
        }
    }
}

private fun findHitAnnotation(annotations: List<PdfAnnotation>, nx: Float, ny: Float): PdfAnnotation? {
    return annotations.lastOrNull { ann ->
        when (ann) {
            is PdfAnnotation.Stroke -> ann.points.any { p ->
                hypot((p.x - nx).toDouble(), (p.y - ny).toDouble()) < 0.045
            }
            is PdfAnnotation.Text -> hypot((ann.x - nx).toDouble(), (ann.y - ny).toDouble()) < 0.09
            is PdfAnnotation.Stamp -> hypot((ann.x - nx).toDouble(), (ann.y - ny).toDouble()) < 0.1
            is PdfAnnotation.Shape -> {
                val minX = min(ann.startX, ann.endX) - 0.04f
                val maxX = max(ann.startX, ann.endX) + 0.04f
                val minY = min(ann.startY, ann.endY) - 0.04f
                val maxY = max(ann.startY, ann.endY) + 0.04f
                nx in minX..maxX && ny in minY..maxY
            }
            is PdfAnnotation.Image -> {
                nx in ann.x..(ann.x + ann.widthNorm) && ny in ann.y..(ann.y + ann.heightNorm)
            }
        }
    }
}

private fun DrawScope.drawTemplateCompose(template: PdfTemplateType) {
    drawRect(Color.White)
    when (template) {
        PdfTemplateType.BLANK -> Unit
        PdfTemplateType.LINED -> {
            val marginX = size.width * 0.12f
            drawLine(Color(0xFFFDA4AF), Offset(marginX, 0f), Offset(marginX, size.height), 2f)
            var y = size.height * 0.1f
            val step = size.height * 0.032f
            while (y < size.height * 0.94f) {
                drawLine(Color(0xFFCBD5E1), Offset(0f, y), Offset(size.width, y), 1.2f)
                y += step
            }
        }
        PdfTemplateType.GRID -> {
            val step = size.width / 24f
            var x = step
            while (x < size.width) {
                drawLine(Color(0xFFE2E8F0), Offset(x, 0f), Offset(x, size.height), 1f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(Color(0xFFE2E8F0), Offset(0f, y), Offset(size.width, y), 1f)
                y += step
            }
        }
        PdfTemplateType.CORNELL -> {
            val topY = size.height * 0.12f
            val bottomY = size.height * 0.82f
            val cueX = size.width * 0.28f
            drawLine(Color(0xFF6366F1), Offset(0f, topY), Offset(size.width, topY), 2.5f)
            drawLine(Color(0xFF6366F1), Offset(0f, bottomY), Offset(size.width, bottomY), 2.5f)
            drawLine(Color(0xFF6366F1), Offset(cueX, topY), Offset(cueX, bottomY), 2.5f)
            var y = topY + size.height * 0.035f
            while (y < bottomY) {
                drawLine(Color(0xFFE2E8F0), Offset(cueX + 16f, y), Offset(size.width - 24f, y), 1.2f)
                y += size.height * 0.035f
            }
        }
        PdfTemplateType.MINIMAL_COVER -> {
            drawRect(Color(0xFF6366F1), Offset.Zero, Size(size.width * 0.04f, size.height))
            drawCircle(Color(0xFFEEF2FF), radius = size.width * 0.22f, center = Offset(size.width * 0.85f, size.height * 0.18f))
            drawRect(Color(0xFF6366F1), Offset(size.width * 0.095f, size.height * 0.14f), Size(size.width * 0.125f, size.height * 0.006f))
        }
    }
}

private fun DrawScope.drawStrokeCompose(stroke: PdfAnnotation.Stroke) {
    if (stroke.points.isEmpty()) return
    val path = Path()
    val first = stroke.points.first()
    path.moveTo(first.x * size.width, first.y * size.height)
    for (i in 1 until stroke.points.size) {
        val prev = stroke.points[i - 1]
        val curr = stroke.points[i]
        val midX = (prev.x + curr.x) * 0.5f * size.width
        val midY = (prev.y + curr.y) * 0.5f * size.height
        path.quadraticTo(prev.x * size.width, prev.y * size.height, midX, midY)
    }
    val last = stroke.points.last()
    path.lineTo(last.x * size.width, last.y * size.height)

    drawPath(
        path = path,
        color = Color(stroke.colorArgb).copy(alpha = stroke.alpha),
        style = Stroke(
            width = stroke.strokeWidthNorm * size.width,
            cap = if (stroke.isHighlighter) StrokeCap.Square else StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun DrawScope.drawShapeCompose(shape: PdfAnnotation.Shape) {
    val sx = shape.startX * size.width
    val sy = shape.startY * size.height
    val ex = shape.endX * size.width
    val ey = shape.endY * size.height
    val color = Color(shape.colorArgb)
    val strokeW = shape.strokeWidthNorm * size.width
    val style = if (shape.filled && (shape.shapeType == ShapeType.RECTANGLE || shape.shapeType == ShapeType.CIRCLE)) {
        Fill
    } else {
        Stroke(width = strokeW, cap = StrokeCap.Round)
    }

    when (shape.shapeType) {
        ShapeType.RECTANGLE -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(min(sx, ex), min(sy, ey)),
                size = Size(kotlin.math.abs(ex - sx), kotlin.math.abs(ey - sy)),
                cornerRadius = CornerRadius(8f, 8f),
                style = style
            )
        }
        ShapeType.CIRCLE -> {
            drawOval(
                color = color,
                topLeft = Offset(min(sx, ex), min(sy, ey)),
                size = Size(kotlin.math.abs(ex - sx), kotlin.math.abs(ey - sy)),
                style = style
            )
        }
        ShapeType.LINE -> {
            drawLine(color = color, start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = strokeW, cap = StrokeCap.Round)
        }
        ShapeType.ARROW -> {
            drawLine(color = color, start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = strokeW, cap = StrokeCap.Round)
            val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val arrowLen = max(18f, strokeW * 4f)
            val a1 = angle - Math.PI / 6
            val a2 = angle + Math.PI / 6
            drawLine(
                color = color,
                start = Offset(ex, ey),
                end = Offset((ex - arrowLen * cos(a1)).toFloat(), (ey - arrowLen * sin(a1)).toFloat()),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(ex, ey),
                end = Offset((ex - arrowLen * cos(a2)).toFloat(), (ey - arrowLen * sin(a2)).toFloat()),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawTextCompose(ann: PdfAnnotation.Text, textMeasurer: TextMeasurer) {
    val pxSize = (ann.fontSizeNorm * size.height).coerceAtLeast(10f)
    val spSize = (pxSize / density).sp
    val layout = textMeasurer.measure(
        text = ann.text,
        style = TextStyle(
            color = Color(ann.colorArgb),
            fontSize = spSize,
            fontWeight = if (ann.isBold) FontWeight.Bold else FontWeight.Normal
        )
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(ann.x * size.width, (ann.y * size.height - pxSize).coerceAtLeast(0f))
    )
}

private fun DrawScope.drawStampCompose(ann: PdfAnnotation.Stamp, textMeasurer: TextMeasurer) {
    val cx = ann.x * size.width
    val cy = ann.y * size.height
    val color = Color(ann.stampType.colorArgb)
    val layout = textMeasurer.measure(
        text = ann.stampType.label,
        style = TextStyle(
            color = color,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.2.sp
        )
    )
    val padX = 16.dp.toPx()
    val padY = 8.dp.toPx()
    val w = layout.size.width + padX * 2
    val h = layout.size.height + padY * 2

    rotate(degrees = ann.rotation, pivot = Offset(cx, cy)) {
        drawRoundRect(
            color = color,
            topLeft = Offset(cx - w / 2f, cy - h / 2f),
            size = Size(w, h),
            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            style = Stroke(
                width = 2.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f), 0f)
            )
        )
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f)
        )
    }
}
