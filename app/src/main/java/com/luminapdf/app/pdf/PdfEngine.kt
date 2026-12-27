package com.luminapdf.app.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.luminapdf.app.model.PdfAnnotation
import com.luminapdf.app.model.PdfDocumentEntry
import com.luminapdf.app.model.PdfPageModel
import com.luminapdf.app.model.PdfTemplateType
import com.luminapdf.app.model.ShapeType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object PdfEngine {

    private const val PDF_DIR = "pdfs"
    private const val CACHE_PAGES_DIR = "rendered_pages"
    private const val THUMBS_DIR = "thumbs"
    private const val SIGNATURES_DIR = "signatures"
    private const val IMAGES_DIR = "embedded_images"

    fun getPdfDir(context: Context): File =
        File(context.filesDir, PDF_DIR).apply { mkdirs() }

    fun getPagesCacheDir(context: Context): File =
        File(context.cacheDir, CACHE_PAGES_DIR).apply { mkdirs() }

    fun getThumbsDir(context: Context): File =
        File(context.cacheDir, THUMBS_DIR).apply { mkdirs() }

    fun getSignaturesDir(context: Context): File =
        File(context.filesDir, SIGNATURES_DIR).apply { mkdirs() }

    fun getImagesDir(context: Context): File =
        File(context.filesDir, IMAGES_DIR).apply { mkdirs() }

    suspend fun ensureSampleDocuments(context: Context) = withContext(Dispatchers.IO) {
        val dir = getPdfDir(context)
        val existing = dir.listFiles { f -> f.extension.equals("pdf", ignoreCase = true) }
        if (!existing.isNullOrEmpty()) return@withContext

        createSampleProposalPdf(File(dir, "Lumina_Studio_Guide.pdf"))
        createTemplatePdfFile(
            file = File(dir, "Cornell_Study_Notes.pdf"),
            title = "Cornell Study Notes",
            template = PdfTemplateType.CORNELL,
            pageCount = 2
        )
    }

    private fun createSampleProposalPdf(outputFile: File) {
        val doc = PdfDocument()
        val pageInfo1 = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page1 = doc.startPage(pageInfo1)
        val c1 = page1.canvas
        drawTemplateOnCanvas(c1, 595f, 842f, PdfTemplateType.MINIMAL_COVER)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E1B4B")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 16f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#334155")
            textSize = 13f
        }
        c1.drawText("LuminaPDF Studio", 56f, 210f, titlePaint)
        c1.drawText("Interactive PDF Creation & Annotation Suite", 56f, 244f, subPaint)
        c1.drawText("• Draw with pressure-smooth ink & highlighters", 56f, 320f, bodyPaint)
        c1.drawText("• Insert text boxes, shapes, stamps & signatures", 56f, 348f, bodyPaint)
        c1.drawText("• Reorder, rotate, duplicate & export crisp PDFs", 56f, 376f, bodyPaint)
        doc.finishPage(page1)

        val pageInfo2 = PdfDocument.PageInfo.Builder(595, 842, 2).create()
        val page2 = doc.startPage(pageInfo2)
        drawTemplateOnCanvas(page2.canvas, 595f, 842f, PdfTemplateType.GRID)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        page2.canvas.drawText("Sketch & Architecture Grid", 48f, 64f, headerPaint)
        doc.finishPage(page2)

        FileOutputStream(outputFile).use { doc.writeTo(it) }
        doc.close()
    }

    suspend fun loadLibrary(context: Context): List<PdfDocumentEntry> = withContext(Dispatchers.IO) {
        val dir = getPdfDir(context)
        val files = dir.listFiles { f -> f.extension.equals("pdf", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

        files.mapNotNull { file ->
            try {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                val count = renderer.pageCount
                val thumbFile = File(getThumbsDir(context), "${file.nameWithoutExtension}_${file.lastModified()}.png")
                if (!thumbFile.exists() && count > 0) {
                    renderer.openPage(0).use { page ->
                        val targetW = 360
                        val targetH = (targetW.toFloat() / page.width * page.height).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(thumbFile).use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
                        }
                        bmp.recycle()
                    }
                }
                renderer.close()
                pfd.close()

                PdfDocumentEntry(
                    id = file.absolutePath,
                    title = file.nameWithoutExtension.replace('_', ' '),
                    filePath = file.absolutePath,
                    pageCount = count,
                    lastModified = file.lastModified(),
                    fileSizeBytes = file.length(),
                    thumbnailPath = thumbFile.takeIf { it.exists() }?.absolutePath
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun openPdfPages(context: Context, file: File): List<PdfPageModel> = withContext(Dispatchers.IO) {
        val pages = mutableListOf<PdfPageModel>()
        val cacheDir = getPagesCacheDir(context)
        val sessionPrefix = "${file.nameWithoutExtension}_${System.currentTimeMillis()}"

        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                for (i in 0 until renderer.pageCount) {
                    renderer.openPage(i).use { page ->
                        val renderW = 1190
                        val renderH = (renderW.toFloat() / page.width * page.height).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val imgFile = File(cacheDir, "${sessionPrefix}_p$i.png")
                        FileOutputStream(imgFile).use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                        }
                        bmp.recycle()

                        pages.add(
                            PdfPageModel(
                                pageNumber = i + 1,
                                widthPt = page.width.toFloat(),
                                heightPt = page.height.toFloat(),
                                backgroundImagePath = imgFile.absolutePath,
                                templateType = PdfTemplateType.BLANK
                            )
                        )
                    }
                }
            }
        }
        pages
    }

    suspend fun importUriToLocalPdf(context: Context, uri: Uri, displayName: String?): File? =
        withContext(Dispatchers.IO) {
            try {
                val safeName = (displayName ?: "Imported_${System.currentTimeMillis()}")
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .removeSuffix(".pdf")
                val dest = File(getPdfDir(context), "${safeName}_${System.currentTimeMillis() % 10000}.pdf")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(dest).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null
                dest
            } catch (_: Exception) {
                null
            }
        }

    suspend fun createTemplatePdf(
        context: Context,
        title: String,
        template: PdfTemplateType,
        pageCount: Int
    ): File = withContext(Dispatchers.IO) {
        val safeName = title.trim().ifEmpty { "Untitled_Document" }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(getPdfDir(context), "${safeName}_${System.currentTimeMillis() % 10000}.pdf")
        createTemplatePdfFile(file, title, template, pageCount)
        file
    }

    private fun createTemplatePdfFile(
        file: File,
        title: String,
        template: PdfTemplateType,
        pageCount: Int
    ) {
        val doc = PdfDocument()
        for (i in 1..pageCount.coerceIn(1, 20)) {
            val info = PdfDocument.PageInfo.Builder(595, 842, i).create()
            val page = doc.startPage(info)
            drawTemplateOnCanvas(page.canvas, 595f, 842f, template)
            if (i == 1 && template == PdfTemplateType.MINIMAL_COVER) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#1E293B")
                    textSize = 30f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                page.canvas.drawText(title, 56f, 220f, p)
            }
            doc.finishPage(page)
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
    }

    suspend fun createPdfFromImages(
        context: Context,
        title: String,
        uris: List<Uri>
    ): File = withContext(Dispatchers.IO) {
        val safeName = title.trim().ifEmpty { "Image_Scan" }
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(getPdfDir(context), "${safeName}_${System.currentTimeMillis() % 10000}.pdf")
        val doc = PdfDocument()
        var pageNum = 1
        uris.forEach { uri ->
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return@use
                val pageW = 595
                val pageH = 842
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum++).create()
                val page = doc.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val margin = 32f
                val availW = pageW - margin * 2
                val availH = pageH - margin * 2
                val scale = min(availW / bmp.width, availH / bmp.height)
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val left = (pageW - drawW) / 2f
                val top = (pageH - drawH) / 2f
                canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                bmp.recycle()
                doc.finishPage(page)
            }
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        file
    }

    suspend fun saveImageUriLocally(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dest = File(getImagesDir(context), "img_${UUID.randomUUID()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return@withContext null
                FileOutputStream(dest).use { out ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 92, out)
                }
                bmp.recycle()
            } ?: return@withContext null
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveSignatureBitmap(context: Context, bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val dest = File(getSignaturesDir(context), "sig_${System.currentTimeMillis()}.png")
        FileOutputStream(dest).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        dest.absolutePath
    }

    suspend fun exportEditedPdf(
        context: Context,
        pages: List<PdfPageModel>,
        outputFile: File
    ): File = withContext(Dispatchers.IO) {
        val doc = PdfDocument()
        pages.forEachIndexed { index, pageModel ->
            val rotated = pageModel.rotationDegrees % 180 != 0
            val outW = if (rotated) pageModel.heightPt.toInt() else pageModel.widthPt.toInt()
            val outH = if (rotated) pageModel.widthPt.toInt() else pageModel.heightPt.toInt()

            val info = PdfDocument.PageInfo.Builder(outW, outH, index + 1).create()
            val page = doc.startPage(info)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            canvas.save()
            // Apply page rotation around center
            if (pageModel.rotationDegrees != 0) {
                canvas.translate(outW / 2f, outH / 2f)
                canvas.rotate(pageModel.rotationDegrees.toFloat())
                canvas.translate(-pageModel.widthPt / 2f, -pageModel.heightPt / 2f)
            }

            val pw = pageModel.widthPt
            val ph = pageModel.heightPt

            // 1. Background (existing PDF bitmap or template)
            val bgPath = pageModel.backgroundImagePath
            if (bgPath != null && File(bgPath).exists()) {
                val bmp = BitmapFactory.decodeFile(bgPath)
                if (bmp != null) {
                    canvas.drawBitmap(bmp, null, RectF(0f, 0f, pw, ph), Paint(Paint.FILTER_BITMAP_FLAG))
                    bmp.recycle()
                }
            } else {
                drawTemplateOnCanvas(canvas, pw, ph, pageModel.templateType)
            }

            // 2. Annotations
            pageModel.annotations.forEach { annotation ->
                drawAnnotationOnCanvas(canvas, pw, ph, annotation)
            }

            canvas.restore()
            doc.finishPage(page)
        }

        FileOutputStream(outputFile).use { doc.writeTo(it) }
        doc.close()
        outputFile
    }

    fun drawTemplateOnCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        template: PdfTemplateType
    ) {
        canvas.drawColor(Color.WHITE)
        when (template) {
            PdfTemplateType.BLANK -> Unit
            PdfTemplateType.LINED -> {
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#CBD5E1")
                    strokeWidth = 1f
                }
                val marginPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#FDA4AF")
                    strokeWidth = 1.5f
                }
                val marginX = width * 0.12f
                canvas.drawLine(marginX, 0f, marginX, height, marginPaint)
                var y = height * 0.1f
                val step = height * 0.032f
                while (y < height * 0.94f) {
                    canvas.drawLine(0f, y, width, y, linePaint)
                    y += step
                }
            }
            PdfTemplateType.GRID -> {
                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E2E8F0")
                    strokeWidth = 0.8f
                }
                val step = width / 24f
                var x = step
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, gridPaint)
                    x += step
                }
                var y = step
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, gridPaint)
                    y += step
                }
            }
            PdfTemplateType.CORNELL -> {
                val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#E2E8F0")
                    strokeWidth = 1f
                }
                val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#6366F1")
                    strokeWidth = 1.8f
                }
                val topY = height * 0.12f
                val bottomY = height * 0.82f
                val cueX = width * 0.28f
                canvas.drawLine(0f, topY, width, topY, dividerPaint)
                canvas.drawLine(0f, bottomY, width, bottomY, dividerPaint)
                canvas.drawLine(cueX, topY, cueX, bottomY, dividerPaint)
                var y = topY + height * 0.035f
                while (y < bottomY) {
                    canvas.drawLine(cueX + 12f, y, width - 20f, y, linePaint)
                    y += height * 0.035f
                }
            }
            PdfTemplateType.MINIMAL_COVER -> {
                val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#6366F1")
                }
                val softShape = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#EEF2FF")
                }
                canvas.drawRect(0f, 0f, width * 0.04f, height, accentBar)
                canvas.drawCircle(width * 0.85f, height * 0.18f, width * 0.22f, softShape)
                canvas.drawRect(width * 0.095f, height * 0.14f, width * 0.22f, height * 0.146f, accentBar)
            }
        }
    }

    private fun drawAnnotationOnCanvas(
        canvas: Canvas,
        pw: Float,
        ph: Float,
        annotation: PdfAnnotation
    ) {
        when (annotation) {
            is PdfAnnotation.Stroke -> {
                if (annotation.points.isEmpty()) return
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = annotation.colorArgb.toInt()
                    alpha = (annotation.alpha * 255).toInt().coerceIn(0, 255)
                    style = Paint.Style.STROKE
                    strokeWidth = annotation.strokeWidthNorm * pw
                    strokeCap = if (annotation.isHighlighter) Paint.Cap.SQUARE else Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val path = Path()
                val first = annotation.points.first()
                path.moveTo(first.x * pw, first.y * ph)
                for (i in 1 until annotation.points.size) {
                    val prev = annotation.points[i - 1]
                    val curr = annotation.points[i]
                    val midX = (prev.x + curr.x) * 0.5f * pw
                    val midY = (prev.y + curr.y) * 0.5f * ph
                    path.quadTo(prev.x * pw, prev.y * ph, midX, midY)
                }
                val last = annotation.points.last()
                path.lineTo(last.x * pw, last.y * ph)
                canvas.drawPath(path, paint)
            }

            is PdfAnnotation.Text -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = annotation.colorArgb.toInt()
                    textSize = annotation.fontSizeNorm * ph
                    typeface = Typeface.create(
                        Typeface.DEFAULT,
                        if (annotation.isBold) Typeface.BOLD else Typeface.NORMAL
                    )
                }
                val lines = annotation.text.split("\n")
                var y = annotation.y * ph
                val lineHeight = paint.textSize * 1.25f
                lines.forEach { line ->
                    canvas.drawText(line, annotation.x * pw, y, paint)
                    y += lineHeight
                }
            }

            is PdfAnnotation.Shape -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = annotation.colorArgb.toInt()
                    style = if (annotation.filled && (annotation.shapeType == ShapeType.RECTANGLE || annotation.shapeType == ShapeType.CIRCLE)) {
                        Paint.Style.FILL
                    } else {
                        Paint.Style.STROKE
                    }
                    strokeWidth = annotation.strokeWidthNorm * pw
                    strokeCap = Paint.Cap.ROUND
                }
                val sx = annotation.startX * pw
                val sy = annotation.startY * ph
                val ex = annotation.endX * pw
                val ey = annotation.endY * ph
                when (annotation.shapeType) {
                    ShapeType.RECTANGLE -> {
                        canvas.drawRoundRect(
                            RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey)),
                            6f, 6f, paint
                        )
                    }
                    ShapeType.CIRCLE -> {
                        canvas.drawOval(
                            RectF(min(sx, ex), min(sy, ey), max(sx, ex), max(sy, ey)),
                            paint
                        )
                    }
                    ShapeType.LINE -> {
                        canvas.drawLine(sx, sy, ex, ey, paint)
                    }
                    ShapeType.ARROW -> {
                        canvas.drawLine(sx, sy, ex, ey, paint)
                        val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                        val arrowLen = max(14f, paint.strokeWidth * 4f)
                        val a1 = angle - Math.PI / 6
                        val a2 = angle + Math.PI / 6
                        canvas.drawLine(
                            ex, ey,
                            (ex - arrowLen * cos(a1)).toFloat(),
                            (ey - arrowLen * sin(a1)).toFloat(),
                            paint
                        )
                        canvas.drawLine(
                            ex, ey,
                            (ex - arrowLen * cos(a2)).toFloat(),
                            (ey - arrowLen * sin(a2)).toFloat(),
                            paint
                        )
                    }
                }
            }

            is PdfAnnotation.Stamp -> {
                val cx = annotation.x * pw
                val cy = annotation.y * ph
                canvas.save()
                canvas.translate(cx, cy)
                canvas.rotate(annotation.rotation)
                canvas.scale(annotation.scale, annotation.scale)

                val stampColor = annotation.stampType.colorArgb.toInt()
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = stampColor
                    textSize = 20f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val textW = textPaint.measureText(annotation.stampType.label)
                val rect = RectF(-textW / 2f - 16f, -22f, textW / 2f + 16f, 12f)
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = stampColor
                    style = Paint.Style.STROKE
                    strokeWidth = 2.5f
                    pathEffect = DashPathEffect(floatArrayOf(8f, 4f), 0f)
                }
                canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
                canvas.drawText(annotation.stampType.label, 0f, 2f, textPaint)
                canvas.restore()
            }

            is PdfAnnotation.Image -> {
                val file = File(annotation.imagePath)
                if (file.exists()) {
                    val bmp = BitmapFactory.decodeFile(file.absolutePath)
                    if (bmp != null) {
                        val left = annotation.x * pw
                        val top = annotation.y * ph
                        val right = left + annotation.widthNorm * pw
                        val bottom = top + annotation.heightNorm * ph
                        canvas.drawBitmap(bmp, null, RectF(left, top, right, bottom), Paint(Paint.FILTER_BITMAP_FLAG))
                        bmp.recycle()
                    }
                }
            }
        }
    }
}
