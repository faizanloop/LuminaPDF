package com.luminapdf.app.model

import java.util.UUID

data class NormalizedPoint(
    val x: Float,
    val y: Float
)

enum class PdfTemplateType(
    val title: String,
    val subtitle: String,
    val accentHex: Long
) {
    BLANK("Blank Canvas", "Clean A4 sheet", 0xFF6366F1),
    LINED("Ruled Notes", "Classic college-ruled", 0xFF0EA5E9),
    GRID("Dot & Grid", "Engineering 5mm grid", 0xFF10B981),
    CORNELL("Cornell Notes", "Cue, notes & summary", 0xFFF59E0B),
    MINIMAL_COVER("Studio Cover", "Editorial title page", 0xFFEC4899)
}

enum class EditorTool(val label: String) {
    HAND("Pan"),
    PEN("Pen"),
    HIGHLIGHTER("Highlight"),
    TEXT("Text"),
    SHAPE("Shapes"),
    SIGNATURE("Sign"),
    STAMP("Stamps"),
    IMAGE("Image"),
    ERASER("Eraser")
}

enum class ShapeType(val label: String) {
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    ARROW("Arrow"),
    LINE("Line")
}

enum class StampType(val label: String, val colorArgb: Long) {
    APPROVED("APPROVED", 0xFF16A34A),
    DRAFT("DRAFT", 0xFFD97706),
    CONFIDENTIAL("CONFIDENTIAL", 0xFFDC2626),
    REVIEWED("REVIEWED", 0xFF2563EB)
}

sealed class PdfAnnotation {
    abstract val id: String

    data class Stroke(
        override val id: String = UUID.randomUUID().toString(),
        val points: List<NormalizedPoint>,
        val colorArgb: Long,
        val strokeWidthNorm: Float,
        val alpha: Float = 1f,
        val isHighlighter: Boolean = false
    ) : PdfAnnotation()

    data class Text(
        override val id: String = UUID.randomUUID().toString(),
        val x: Float,
        val y: Float,
        val text: String,
        val colorArgb: Long,
        val fontSizeNorm: Float = 0.026f,
        val isBold: Boolean = false
    ) : PdfAnnotation()

    data class Shape(
        override val id: String = UUID.randomUUID().toString(),
        val shapeType: ShapeType,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val colorArgb: Long,
        val strokeWidthNorm: Float = 0.004f,
        val filled: Boolean = false
    ) : PdfAnnotation()

    data class Stamp(
        override val id: String = UUID.randomUUID().toString(),
        val stampType: StampType,
        val x: Float,
        val y: Float,
        val scale: Float = 1f,
        val rotation: Float = -12f
    ) : PdfAnnotation()

    data class Image(
        override val id: String = UUID.randomUUID().toString(),
        val imagePath: String,
        val x: Float,
        val y: Float,
        val widthNorm: Float,
        val heightNorm: Float,
        val isSignature: Boolean = false
    ) : PdfAnnotation()
}

data class PdfPageModel(
    val id: String = UUID.randomUUID().toString(),
    val pageNumber: Int,
    val widthPt: Float = 595f,
    val heightPt: Float = 842f,
    val rotationDegrees: Int = 0,
    val backgroundImagePath: String? = null,
    val templateType: PdfTemplateType = PdfTemplateType.BLANK,
    val annotations: List<PdfAnnotation> = emptyList()
)

data class PdfDocumentEntry(
    val id: String,
    val title: String,
    val filePath: String,
    val pageCount: Int,
    val lastModified: Long,
    val fileSizeBytes: Long,
    val thumbnailPath: String?
)
