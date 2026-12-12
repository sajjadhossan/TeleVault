package com.example

import com.example.data.model.ScanFilterMode
import com.example.domain.DocumentProcessor
import com.example.domain.DocumentQuad
import com.example.domain.NormalizedPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentProcessorTest {

    @Test
    fun testScanFilterMode_hasAllProFilters() {
        val modes = ScanFilterMode.entries.map { it.name }
        assertTrue(modes.contains("ORIGINAL"))
        assertTrue(modes.contains("MAGIC_COLOR"))
        assertTrue(modes.contains("MAGIC_VIVID"))
        assertTrue(modes.contains("CRISP_BW"))
        assertTrue(modes.contains("SEAL_PROTECT_BW"))
        assertTrue(modes.contains("SHADOW_CLEAR"))
        assertTrue(modes.contains("GRAYSCALE"))
        assertTrue(modes.contains("THERMAL_RECEIPT"))
        assertEquals(8, modes.size)
    }

    @Test
    fun testDocumentPaperSize_presets() {
        val a4 = com.example.domain.DocumentPaperSize.A4
        val letter = com.example.domain.DocumentPaperSize.US_LETTER
        val legal = com.example.domain.DocumentPaperSize.LEGAL
        val auto = com.example.domain.DocumentPaperSize.AUTO_FIT

        assertEquals(1240, a4.widthPt)
        assertEquals(1754, a4.heightPt)
        assertEquals(1275, letter.widthPt)
        assertEquals(1650, letter.heightPt)
        assertEquals(1275, legal.widthPt)
        assertEquals(2100, legal.heightPt)
        assertEquals(0, auto.widthPt)
    }

    @Test
    fun testDocumentQuad_defaultValues() {
        val quad = DocumentQuad()
        assertEquals(0.06f, quad.topLeft.x, 0.001f)
        assertEquals(0.06f, quad.topLeft.y, 0.001f)
        assertEquals(0.94f, quad.topRight.x, 0.001f)
        assertEquals(0.06f, quad.topRight.y, 0.001f)
        assertEquals(0.94f, quad.bottomRight.x, 0.001f)
        assertEquals(0.94f, quad.bottomRight.y, 0.001f)
        assertEquals(0.06f, quad.bottomLeft.x, 0.001f)
        assertEquals(0.94f, quad.bottomLeft.y, 0.001f)
    }

    @Test
    fun testDocumentQuad_computeAreaAndFullFrame() {
        val defaultQuad = DocumentQuad()
        val area = defaultQuad.computeArea()
        // width = 0.94 - 0.06 = 0.88, height = 0.94 - 0.06 = 0.88, area = 0.88 * 0.88 = 0.7744
        assertEquals(0.7744f, area, 0.01f)

        val fullFrame = DocumentQuad.fullFrame()
        assertEquals(0.02f, fullFrame.topLeft.x, 0.001f)
        assertEquals(0.02f, fullFrame.topLeft.y, 0.001f)
        assertEquals(0.98f, fullFrame.bottomRight.x, 0.001f)
        assertEquals(0.98f, fullFrame.bottomRight.y, 0.001f)
        assertTrue(fullFrame.computeArea() > 0.90f)
    }

    @Test
    fun testConvexQuadrilateralCrossProduct() {
        fun crossProduct(p1: NormalizedPoint, p2: NormalizedPoint, p3: NormalizedPoint): Float {
            val dx1 = p2.x - p1.x
            val dy1 = p2.y - p1.y
            val dx2 = p3.x - p2.x
            val dy2 = p3.y - p2.y
            return dx1 * dy2 - dy1 * dx2
        }

        val quad = DocumentQuad()
        val cp1 = crossProduct(quad.topLeft, quad.topRight, quad.bottomRight)
        val cp2 = crossProduct(quad.topRight, quad.bottomRight, quad.bottomLeft)
        val cp3 = crossProduct(quad.bottomRight, quad.bottomLeft, quad.topLeft)
        val cp4 = crossProduct(quad.bottomLeft, quad.topLeft, quad.topRight)

        assertTrue(
            "All cross products should have same sign for convex polygon",
            (cp1 > 0 && cp2 > 0 && cp3 > 0 && cp4 > 0) || (cp1 < 0 && cp2 < 0 && cp3 < 0 && cp4 < 0)
        )
    }

    @Test
    fun testFineTuningMath_clamping() {
        fun testTune(value: Int, brightness: Int, contrast: Float): Int {
            val withContrast = ((value - 128f) * contrast) + 128f
            return Math.round(withContrast + brightness).coerceIn(0, 255)
        }

        // Neutral values (0 brightness, 1.0f contrast)
        assertEquals(128, testTune(128, 0, 1.0f))
        assertEquals(200, testTune(200, 0, 1.0f))
        assertEquals(50, testTune(50, 0, 1.0f))

        // Brightness boost
        assertEquals(148, testTune(128, 20, 1.0f))

        // Contrast boost
        assertTrue(testTune(200, 0, 1.4f) > 200)
        assertTrue(testTune(50, 0, 1.4f) < 50)

        // Extreme clamping
        assertEquals(255, testTune(250, 50, 2.0f))
        assertEquals(0, testTune(10, -50, 2.0f))
    }

    @Test
    fun testStudioScanMode_entries() {
        val modes = com.example.ui.screens.StudioScanMode.entries.map { it.name }
        assertTrue(modes.contains("DOCUMENT"))
        assertTrue(modes.contains("BOOK_SPLIT"))
        assertTrue(modes.contains("ID_CARD"))
        assertTrue(modes.contains("RECEIPT"))
        assertEquals(4, modes.size)
    }

    @Test
    fun testWhiteoutStroke_creationAndRadius() {
        val stroke = com.example.domain.WhiteoutStroke(
            points = listOf(NormalizedPoint(0.2f, 0.3f), NormalizedPoint(0.4f, 0.3f)),
            radiusDp = 30f
        )
        assertEquals(2, stroke.points.size)
        assertEquals(30f, stroke.radiusDp, 0.01f)
    }

    @Test
    fun testPdfQuality_presetsAndCompressionScales() {
        val high = com.example.domain.PdfQuality.HIGH
        val standard = com.example.domain.PdfQuality.STANDARD
        val compact = com.example.domain.PdfQuality.COMPACT

        assertEquals(1.0f, high.scale, 0.001f)
        assertEquals(95, high.jpegQuality)

        assertEquals(0.75f, standard.scale, 0.001f)
        assertEquals(80, standard.jpegQuality)

        assertEquals(0.50f, compact.scale, 0.001f)
        assertEquals(55, compact.jpegQuality)

        assertTrue(compact.approxSizeLabel.contains("320"))
    }

    @Test
    fun testHighlightStroke_creationAndPoints() {
        val stroke = com.example.domain.HighlightStroke(
            points = listOf(
                NormalizedPoint(0.1f, 0.2f),
                NormalizedPoint(0.5f, 0.2f),
                NormalizedPoint(0.9f, 0.2f)
            ),
            colorArgb = 0x66FACC15.toInt(),
            strokeWidthDp = 26f
        )
        assertEquals(3, stroke.points.size)
        assertEquals(0x66FACC15.toInt(), stroke.colorArgb)
        assertEquals(26f, stroke.strokeWidthDp, 0.01f)
    }

    @Test
    fun testManualCornerAdjustment_nudgeAndClamping() {
        fun nudgeCorner(quad: DocumentQuad, cornerIndex: Int, dx: Float, dy: Float): DocumentQuad {
            fun clamp(p: NormalizedPoint) = NormalizedPoint(
                (p.x + dx).coerceIn(0.005f, 0.995f),
                (p.y + dy).coerceIn(0.005f, 0.995f)
            )
            return when (cornerIndex) {
                0 -> quad.copy(topLeft = clamp(quad.topLeft))
                1 -> quad.copy(topRight = clamp(quad.topRight))
                2 -> quad.copy(bottomRight = clamp(quad.bottomRight))
                3 -> quad.copy(bottomLeft = clamp(quad.bottomLeft))
                else -> quad
            }
        }

        val baseQuad = DocumentQuad(
            topLeft = NormalizedPoint(0.1f, 0.1f),
            topRight = NormalizedPoint(0.9f, 0.1f),
            bottomRight = NormalizedPoint(0.9f, 0.9f),
            bottomLeft = NormalizedPoint(0.1f, 0.9f)
        )

        // Nudge Top-Left right and down
        val nudgedTL = nudgeCorner(baseQuad, 0, 0.05f, 0.02f)
        assertEquals(0.15f, nudgedTL.topLeft.x, 0.001f)
        assertEquals(0.12f, nudgedTL.topLeft.y, 0.001f)
        assertEquals(0.9f, nudgedTL.topRight.x, 0.001f) // untouched

        // Nudge Top-Right with boundary clamp
        val clampedTR = nudgeCorner(baseQuad, 1, 0.5f, -0.5f)
        assertEquals(0.995f, clampedTR.topRight.x, 0.001f)
        assertEquals(0.005f, clampedTR.topRight.y, 0.001f)
    }

    @Test
    fun testManualCornerAdjustment_rotateAndInset() {
        fun rotateQuad90Clockwise(q: DocumentQuad): DocumentQuad {
            fun rot(p: NormalizedPoint) = NormalizedPoint(
                (1f - p.y).coerceIn(0f, 1f),
                p.x.coerceIn(0f, 1f)
            )
            return DocumentQuad(
                topLeft = rot(q.bottomLeft),
                topRight = rot(q.topLeft),
                bottomRight = rot(q.topRight),
                bottomLeft = rot(q.bottomRight)
            )
        }

        fun insetQuad(q: DocumentQuad, factor: Float = 0.02f): DocumentQuad {
            val cx = (q.topLeft.x + q.topRight.x + q.bottomRight.x + q.bottomLeft.x) / 4f
            val cy = (q.topLeft.y + q.topRight.y + q.bottomRight.y + q.bottomLeft.y) / 4f
            fun pull(p: NormalizedPoint) = NormalizedPoint(
                (p.x + (cx - p.x) * factor).coerceIn(0.01f, 0.99f),
                (p.y + (cy - p.y) * factor).coerceIn(0.01f, 0.99f)
            )
            return DocumentQuad(
                topLeft = pull(q.topLeft),
                topRight = pull(q.topRight),
                bottomRight = pull(q.bottomRight),
                bottomLeft = pull(q.bottomLeft)
            )
        }

        val quad = DocumentQuad(
            topLeft = NormalizedPoint(0.1f, 0.2f),
            topRight = NormalizedPoint(0.8f, 0.2f),
            bottomRight = NormalizedPoint(0.8f, 0.9f),
            bottomLeft = NormalizedPoint(0.1f, 0.9f)
        )

        val rotated = rotateQuad90Clockwise(quad)
        // rot(bottomLeft (0.1, 0.9)) -> x = 1 - 0.9 = 0.1, y = 0.1
        assertEquals(0.1f, rotated.topLeft.x, 0.001f)
        assertEquals(0.1f, rotated.topLeft.y, 0.001f)

        // Inset by 10%
        val inset = insetQuad(quad, 0.10f)
        assertEquals(0.135f, inset.topLeft.x, 0.001f)
        assertEquals(0.235f, inset.topLeft.y, 0.001f)
    }

    @Test
    fun testDocumentOrientationScoring_uprightVsSideways() {
        val w = 100
        val h = 140
        val rowDarkness = FloatArray(h)
        val colDarkness = FloatArray(w)

        for (y in 0 until h) {
            val isTextRow = (y in 20..24) || (y in 35..39) || (y in 50..54) || (y in 65..69) || (y in 80..84)
            rowDarkness[y] = if (isTextRow) 0.6f else 0.01f
        }
        for (x in 0 until w) {
            colDarkness[x] = 0.2f
        }

        var hDiffEnergy = 0f
        for (y in 1 until h) {
            val diff = rowDarkness[y] - rowDarkness[y - 1]
            hDiffEnergy += diff * diff
        }
        hDiffEnergy /= (h - 1)

        var vDiffEnergy = 0f
        for (x in 1 until w) {
            val diff = colDarkness[x] - colDarkness[x - 1]
            vDiffEnergy += diff * diff
        }
        vDiffEnergy /= (w - 1)

        assertTrue("Horizontal text line energy should exceed vertical for upright page", hDiffEnergy > vDiffEnergy * 5f)

        val sidewaysW = 140
        val sidewaysH = 100
        val sidewaysColDarkness = FloatArray(sidewaysW)
        val sidewaysRowDarkness = FloatArray(sidewaysH)
        for (x in 0 until sidewaysW) {
            val isTextCol = (x in 20..24) || (x in 35..39) || (x in 50..54) || (x in 65..69) || (x in 80..84)
            sidewaysColDarkness[x] = if (isTextCol) 0.6f else 0.01f
        }
        for (y in 0 until sidewaysH) {
            sidewaysRowDarkness[y] = 0.2f
        }

        var sHDiffEnergy = 0f
        for (y in 1 until sidewaysH) {
            val diff = sidewaysRowDarkness[y] - sidewaysRowDarkness[y - 1]
            sHDiffEnergy += diff * diff
        }
        sHDiffEnergy /= (sidewaysH - 1)

        var sVDiffEnergy = 0f
        for (x in 1 until sidewaysW) {
            val diff = sidewaysColDarkness[x] - sidewaysColDarkness[x - 1]
            sVDiffEnergy += diff * diff
        }
        sVDiffEnergy /= (sidewaysW - 1)

        assertTrue("Vertical energy must dominate in sideways document", sVDiffEnergy > sHDiffEnergy * 5f)
    }

    @Test
    fun testDocumentOrientationResult_dataClass() {
        val res0 = com.example.domain.DocumentOrientationResult(0, 0.95f, true, "Upright")
        assertEquals(0, res0.rotationDegrees)
        assertTrue(res0.isAlreadyUpright)

        val res90 = com.example.domain.DocumentOrientationResult(90, 0.88f, false, "Rotated 90")
        assertEquals(90, res90.rotationDegrees)
        assertTrue(!res90.isAlreadyUpright)

        val res180 = com.example.domain.DocumentOrientationResult(180, 0.82f, false, "Inverted 180")
        assertEquals(180, res180.rotationDegrees)

        val res270 = com.example.domain.DocumentOrientationResult(270, 0.85f, false, "Rotated 270")
        assertEquals(270, res270.rotationDegrees)
    }
}
