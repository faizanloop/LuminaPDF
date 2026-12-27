package com.luminapdf.app

import com.luminapdf.app.model.NormalizedPoint
import com.luminapdf.app.model.PdfAnnotation
import com.luminapdf.app.model.PdfPageModel
import com.luminapdf.app.model.PdfTemplateType
import com.luminapdf.app.model.StampType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfModelsTest {

    @Test
    fun pageModel_holdsNormalizedAnnotationsAndRotation() {
        val stroke = PdfAnnotation.Stroke(
            points = listOf(NormalizedPoint(0.1f, 0.2f), NormalizedPoint(0.8f, 0.9f)),
            colorArgb = 0xFF6366F1,
            strokeWidthNorm = 0.005f
        )
        val stamp = PdfAnnotation.Stamp(
            stampType = StampType.APPROVED,
            x = 0.5f,
            y = 0.5f
        )
        val page = PdfPageModel(
            pageNumber = 1,
            templateType = PdfTemplateType.CORNELL,
            rotationDegrees = 90,
            annotations = listOf(stroke, stamp)
        )

        assertEquals(2, page.annotations.size)
        assertEquals(90, page.rotationDegrees)
        assertTrue(page.annotations.first() is PdfAnnotation.Stroke)
    }
}
