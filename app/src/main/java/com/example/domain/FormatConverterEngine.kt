package com.example.domain

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.Inflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SpreadsheetSheet(
    val name: String,
    val rows: List<List<String>>
)

data class SpreadsheetWorkbook(
    val fileName: String,
    val sheets: List<SpreadsheetSheet>
)

object FormatConverterEngine {

    /**
     * Converts a PDF file into a genuine OOXML Excel (.xlsx) workbook by extracting PDF text operators
     * (including FlateDecode compressed streams) and page layout metadata.
     */
    suspend fun convertPdfToExcel(pdfFile: File, outputXlsx: File): File = withContext(Dispatchers.IO) {
        val extractedRows = extractRowsFromPdf(pdfFile)
        val sheets = listOf(
            SpreadsheetSheet(
                name = "Extracted_Data",
                rows = extractedRows
            )
        )
        writeXlsxWorkbook(sheets, outputXlsx)
        outputXlsx
    }

    /**
     * Converts an Excel (.xlsx) or CSV (.csv) spreadsheet into a cleanly styled multi-page PDF.
     */
    suspend fun convertSpreadsheetToPdf(spreadsheetFile: File, outputPdf: File): File = withContext(Dispatchers.IO) {
        val workbook = parseSpreadsheet(spreadsheetFile)
        val rows = workbook.sheets.firstOrNull()?.rows ?: emptyList()
        outputPdf.parentFile?.mkdirs()

        val pdfDocument = PdfDocument()
        try {
            val pageW = 1240
            val pageH = 1754
            val margin = 56f
            val rowHeight = 36f
            val headerHeight = 44f
            val maxCols = (rows.maxOfOrNull { it.size } ?: 1).coerceIn(1, 8)
            val colWidth = (pageW - margin * 2) / maxCols

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0D1B2A")
                textSize = 26f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val headerBgPaint = Paint().apply { color = Color.parseColor("#0D1B2A") }
            val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val zebraBgPaint = Paint().apply { color = Color.parseColor("#F1F6FB") }
            val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 14f
            }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }

            val rowsPerPage = ((pageH - 220f) / rowHeight).toInt().coerceAtLeast(10)
            val totalPages = max(1, (rows.size + rowsPerPage - 1) / rowsPerPage)

            for (pageIndex in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var y = margin + 28f
                canvas.drawText(
                    "${spreadsheetFile.nameWithoutExtension}  •  Page ${pageIndex + 1}/$totalPages",
                    margin,
                    y,
                    titlePaint
                )
                y += 30f

                val startRow = pageIndex * rowsPerPage
                val endRow = min(rows.size, startRow + rowsPerPage)

                for (rIdx in startRow until endRow) {
                    val row = rows[rIdx]
                    val isHeader = rIdx == 0
                    val currentH = if (isHeader) headerHeight else rowHeight

                    if (isHeader) {
                        canvas.drawRect(margin, y, pageW - margin, y + currentH, headerBgPaint)
                    } else if (rIdx % 2 == 0) {
                        canvas.drawRect(margin, y, pageW - margin, y + currentH, zebraBgPaint)
                    }

                    for (cIdx in 0 until maxCols) {
                        val left = margin + cIdx * colWidth
                        val right = left + colWidth
                        canvas.drawRect(left, y, right, y + currentH, borderPaint)
                        val rawCell = row.getOrNull(cIdx).orEmpty()
                        val maxChars = max(6, (colWidth / 9f).toInt())
                        val clipped = if (rawCell.length > maxChars) rawCell.take(maxChars - 1) + "…" else rawCell
                        val paint = if (isHeader) headerTextPaint else cellTextPaint
                        canvas.drawText(clipped, left + 10f, y + currentH * 0.65f, paint)
                    }
                    y += currentH
                }

                pdfDocument.finishPage(page)
            }

            FileOutputStream(outputPdf).use { fos -> pdfDocument.writeTo(fos) }
            outputPdf
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Converts a PDF into PNG images (one per page, up to maxPages).
     */
    suspend fun convertPdfToImages(
        pdfFile: File,
        outputDir: File,
        maxPages: Int = 10
    ): List<File> = withContext(Dispatchers.IO) {
        outputDir.mkdirs()
        val createdFiles = mutableListOf<File>()
        ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = min(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    renderer.openPage(i).use { page ->
                        val scale = min(2.0f, 1400f / max(page.width, page.height).coerceAtLeast(1))
                        val w = (page.width * scale).roundToInt().coerceAtLeast(200)
                        val h = (page.height * scale).roundToInt().coerceAtLeast(200)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        val outFile = File(outputDir, "${pdfFile.nameWithoutExtension}_page_${i + 1}.png")
                        FileOutputStream(outFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
                        }
                        bmp.recycle()
                        createdFiles.add(outFile)
                    }
                }
            }
        }
        createdFiles
    }

    /**
     * Converts an image file into a clean A4 PDF.
     */
    suspend fun convertImageToPdf(imageFile: File, outputPdf: File): File = withContext(Dispatchers.IO) {
        val bmp = BitmapFactory.decodeFile(imageFile.absolutePath)
            ?: throw IllegalArgumentException("Unable to decode image ${imageFile.name}")
        try {
            DocumentProcessor.savePagesAsPdf(listOf(bmp), outputPdf)
        } finally {
            bmp.recycle()
        }
    }

    /**
     * Converts multiple scanned images (JPEG, PNG, WEBP) into a single unified multi-page PDF document.
     * Pages are decoded and drawn sequentially to preserve memory even when merging many large scans.
     */
    suspend fun convertMultipleImagesToPdf(
        imageFiles: List<File>,
        outputPdf: File,
        quality: PdfQuality = PdfQuality.STANDARD,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true,
        customFooterNote: String? = null
    ): File = withContext(Dispatchers.IO) {
        val validFiles = imageFiles.filter { it.exists() && it.length() > 0L }
        require(validFiles.isNotEmpty()) { "At least one valid image file is required to create a PDF." }
        outputPdf.parentFile?.mkdirs()

        val pdfDocument = PdfDocument()
        try {
            val defaultMargin = 44
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val totalPages = validFiles.size
            var pageCounter = 0

            validFiles.forEach { imageFile ->
                // Decode bounds first to check aspect ratio and size
                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(imageFile.absolutePath, options)
                val rawW = options.outWidth
                val rawH = options.outHeight

                if (rawW <= 0 || rawH <= 0) {
                    return@forEach
                }

                val maxTargetDim = when (quality) {
                    PdfQuality.HIGH -> 2600
                    PdfQuality.STANDARD -> 1800
                    PdfQuality.COMPACT -> 1200
                }
                var sampleSize = 1
                while ((rawW / sampleSize) > maxTargetDim || (rawH / sampleSize) > maxTargetDim) {
                    sampleSize *= 2
                }

                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val rawBmp = BitmapFactory.decodeFile(imageFile.absolutePath, decodeOptions)
                    ?: return@forEach

                pageCounter++
                try {
                    val pageW = if (paperSize == DocumentPaperSize.AUTO_FIT) rawBmp.width.coerceAtLeast(600) else paperSize.widthPt
                    val pageH = if (paperSize == DocumentPaperSize.AUTO_FIT) rawBmp.height.coerceAtLeast(600) else paperSize.heightPt
                    val margin = if (paperSize == DocumentPaperSize.AUTO_FIT) 24 else defaultMargin

                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageCounter).create()
                    val page = pdfDocument.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val preparedBmp: Bitmap = if (quality == PdfQuality.HIGH && sampleSize == 1) {
                        rawBmp
                    } else {
                        val targetScale = quality.scale
                        val scaledW = max(320, (rawBmp.width * targetScale).roundToInt())
                        val scaledH = max(320, (rawBmp.height * targetScale).roundToInt())
                        val downsampled = Bitmap.createScaledBitmap(rawBmp, scaledW, scaledH, true)

                        val stream = ByteArrayOutputStream()
                        downsampled.compress(Bitmap.CompressFormat.JPEG, quality.jpegQuality, stream)
                        val bytes = stream.toByteArray()
                        if (downsampled != rawBmp) downsampled.recycle()
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: rawBmp
                    }

                    val availW = pageW - margin * 2
                    val availH = pageH - margin * 2 - (if (includePageNumbers || !customFooterNote.isNullOrBlank()) 30 else 0)
                    val scale = min(availW.toFloat() / preparedBmp.width, availH.toFloat() / preparedBmp.height)
                    val drawW = (preparedBmp.width * scale).roundToInt()
                    val drawH = (preparedBmp.height * scale).roundToInt()
                    val left = (pageW - drawW) / 2
                    val top = (pageH - drawH - (if (includePageNumbers || !customFooterNote.isNullOrBlank()) 30 else 0)) / 2

                    canvas.drawBitmap(preparedBmp, null, Rect(left, top, left + drawW, top + drawH), paint)

                    if (preparedBmp != rawBmp) {
                        preparedBmp.recycle()
                    }

                    if (includePageNumbers || !customFooterNote.isNullOrBlank()) {
                        val footerDividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(40, 0, 0, 0)
                            strokeWidth = 1.2f
                        }
                        val footerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(160, 70, 70, 70)
                            textSize = 20f
                            textAlign = Paint.Align.CENTER
                            isFakeBoldText = true
                        }
                        val leftNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(140, 100, 100, 100)
                            textSize = 17f
                            textAlign = Paint.Align.LEFT
                        }
                        val footerY = (pageH - 24).toFloat()
                        canvas.drawLine(margin.toFloat(), footerY - 20f, (pageW - margin).toFloat(), footerY - 20f, footerDividerPaint)
                        if (includePageNumbers) {
                            canvas.drawText("Page $pageCounter of $totalPages", pageW / 2f, footerY, footerTextPaint)
                        }
                        if (!customFooterNote.isNullOrBlank()) {
                            canvas.drawText(customFooterNote.take(45), margin.toFloat(), footerY, leftNotePaint)
                        }
                    }

                    pdfDocument.finishPage(page)
                } finally {
                    rawBmp.recycle()
                }
            }

            FileOutputStream(outputPdf).use { fos ->
                pdfDocument.writeTo(fos)
            }
        } finally {
            pdfDocument.close()
        }

        outputPdf
    }

    /**
     * Transcodes an image between JPEG, PNG, and WEBP.
     */
    suspend fun convertImageFormat(
        sourceFile: File,
        outputFile: File,
        targetFormat: ImageOutputFormat,
        quality: Int = 90
    ): File = withContext(Dispatchers.IO) {
        val bmp = BitmapFactory.decodeFile(sourceFile.absolutePath)
            ?: throw IllegalArgumentException("Unable to decode image ${sourceFile.name}")
        try {
            PhotoOptimizerEngine.saveOptimizedPhoto(
                bitmap = bmp,
                outputFile = outputFile,
                quality = quality,
                maxDimension = 0,
                format = targetFormat
            )
        } finally {
            bmp.recycle()
        }
    }

    /**
     * Creates a valid OOXML Excel (.xlsx) workbook directly from structured rows.
     */
    suspend fun createXlsxFromRows(
        sheetName: String,
        rows: List<List<String>>,
        outputFile: File
    ): File = withContext(Dispatchers.IO) {
        writeXlsxWorkbook(listOf(SpreadsheetSheet(sheetName, rows)), outputFile)
        outputFile
    }

    /**
     * Parses both .xlsx (OOXML ZIP) and .csv files into a unified SpreadsheetWorkbook for viewing/conversion.
     */
    suspend fun parseSpreadsheet(file: File): SpreadsheetWorkbook = withContext(Dispatchers.IO) {
        if (file.extension.equals("csv", ignoreCase = true)) {
            val lines = file.readLines(Charsets.UTF_8)
            val rows = lines.map { parseCsvLine(it) }
            return@withContext SpreadsheetWorkbook(
                fileName = file.name,
                sheets = listOf(SpreadsheetSheet("CSV", rows))
            )
        }

        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(FileInputStream(file)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStringsXml(it) } ?: emptyList()
        val sheetEntries = entries.entries
            .filter { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }
            .sortedBy { it.key }

        val sheets = if (sheetEntries.isEmpty()) {
            listOf(SpreadsheetSheet("Sheet1", listOf(listOf("No worksheet data found"))))
        } else {
            sheetEntries.mapIndexed { idx, (_, bytes) ->
                SpreadsheetSheet(
                    name = "Sheet ${idx + 1}",
                    rows = parseWorksheetXml(bytes, sharedStrings)
                )
            }
        }
        SpreadsheetWorkbook(fileName = file.name, sheets = sheets)
    }

    private fun parseSharedStringsXml(xmlBytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") {
                        inSi = true
                        current.clear()
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi) current.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "si") {
                        result.add(current.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRow = mutableListOf<String>()
        var currentCellType: String? = null
        var currentCellRef: String? = null
        var readingValue = false
        val valueBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> currentRow = mutableListOf()
                        "c" -> {
                            currentCellType = parser.getAttributeValue(null, "t")
                            currentCellRef = parser.getAttributeValue(null, "r")
                            valueBuilder.clear()
                        }
                        "v", "t" -> readingValue = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (readingValue) valueBuilder.append(parser.text)
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v", "t" -> readingValue = false
                        "c" -> {
                            val raw = valueBuilder.toString()
                            val decoded = if (currentCellType == "s") {
                                raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                            } else {
                                raw
                            }
                            val colIndex = columnIndexFromCellRef(currentCellRef)
                            if (colIndex != null) {
                                while (currentRow.size < colIndex) currentRow.add("")
                                if (currentRow.size == colIndex) currentRow.add(decoded)
                                else currentRow[colIndex] = decoded
                            } else {
                                currentRow.add(decoded)
                            }
                        }
                        "row" -> {
                            if (currentRow.isNotEmpty()) rows.add(currentRow)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromCellRef(ref: String?): Int? {
        if (ref.isNullOrBlank()) return null
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return null
        var index = 0
        for (ch in letters) {
            index = index * 26 + (ch - 'A' + 1)
        }
        return (index - 1).coerceAtLeast(0)
    }

    private fun parseCsvLine(line: String): List<String> {
        val cols = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    cols.add(sb.toString().trim())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        cols.add(sb.toString().trim())
        return cols
    }

    /**
     * Extracts text lines/tables from raw and FlateDecode-compressed PDF streams, supplemented by PdfRenderer page info.
     */
    private fun extractRowsFromPdf(pdfFile: File): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        rows.add(listOf("Page / Source", "Extracted Field / Column 1", "Column 2", "Column 3"))

        val rawBytes = pdfFile.readBytes()
        val rawLatin = String(rawBytes, Charsets.ISO_8859_1)

        val extractedStrings = mutableListOf<String>()
        extractPdfTextOperators(rawLatin, extractedStrings)

        // Also inflate FlateDecode compressed streams inside PDF
        val streamRegex = Regex("stream\\r?\\n(.*?)\\r?\\nendstream", setOf(RegexOption.DOT_MATCHES_ALL))
        streamRegex.findAll(rawLatin).take(24).forEach { match ->
            val streamSegment = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val inflated = tryInflate(streamSegment)
            if (inflated != null) {
                extractPdfTextOperators(inflated, extractedStrings)
            }
        }

        val cleanedLines = extractedStrings
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotBlank() && it.length >= 2 }
            .distinct()

        if (cleanedLines.isNotEmpty()) {
            cleanedLines.forEachIndexed { idx, line ->
                val parts = line.split(Regex("\\s{2,}|\\t|\\||;"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                when {
                    parts.size >= 3 -> rows.add(listOf("Row ${idx + 1}", parts[0], parts[1], parts.drop(2).joinToString(" ")))
                    parts.size == 2 -> rows.add(listOf("Row ${idx + 1}", parts[0], parts[1], ""))
                    else -> rows.add(listOf("Row ${idx + 1}", line, "", ""))
                }
            }
        }

        // Append verified PDF page layout table via Android PdfRenderer
        try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    rows.add(listOf("Summary", "Source PDF", pdfFile.name, "${renderer.pageCount} page(s)"))
                    for (i in 0 until min(renderer.pageCount, 20)) {
                        renderer.openPage(i).use { page ->
                            rows.add(
                                listOf(
                                    "Page ${i + 1}",
                                    "Dimensions: ${page.width} x ${page.height} pt",
                                    "File Size: ${pdfFile.length()} bytes",
                                    if (cleanedLines.isEmpty()) "Scanned / Raster PDF Page" else "Text Indexed"
                                )
                            )
                        }
                    }
                }
            }
        } catch (_: Exception) {
            rows.add(listOf("Summary", pdfFile.name, "${pdfFile.length()} bytes", "Extracted"))
        }

        return rows
    }

    private fun extractPdfTextOperators(content: String, out: MutableList<String>) {
        // Match PDF literal string operators: (text) Tj or [(text) -20 (more)] TJ
        val tjRegex = Regex("\\(([^()\\\\]{2,200})\\)\\s*Tj")
        tjRegex.findAll(content).forEach { match ->
            val decoded = match.groupValues[1].trim()
            if (decoded.any { it.isLetterOrDigit() }) out.add(decoded)
        }
        val tjArrayRegex = Regex("\\[(.*?)\\]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        tjArrayRegex.findAll(content).forEach { arrMatch ->
            val inner = Regex("\\(([^()\\\\]{1,120})\\)").findAll(arrMatch.groupValues[1])
                .map { it.groupValues[1] }
                .joinToString("")
                .trim()
            if (inner.length >= 2 && inner.any { it.isLetterOrDigit() }) out.add(inner)
        }
    }

    private fun tryInflate(input: ByteArray): String? {
        return try {
            val inflater = Inflater()
            inflater.setInput(input)
            val baos = ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var guard = 0
            while (!inflater.finished() && guard < 128) {
                val count = inflater.inflate(buffer)
                if (count <= 0) break
                baos.write(buffer, 0, count)
                guard++
            }
            inflater.end()
            if (baos.size() > 0) baos.toString("ISO-8859-1") else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Writes a standards-compliant OOXML (.xlsx) ZIP archive readable by Excel, Google Sheets, and TeleVault.
     */
    private fun writeXlsxWorkbook(sheets: List<SpreadsheetSheet>, outputFile: File) {
        outputFile.parentFile?.mkdirs()
        val sheet = sheets.firstOrNull() ?: SpreadsheetSheet("Sheet1", emptyList())

        ZipOutputStream(FileOutputStream(outputFile)).use { zos ->
            putZipText(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )

            putZipText(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            putZipText(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            val safeSheetName = escapeXml(sheet.name.take(31).ifBlank { "Sheet1" })
            putZipText(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="$safeSheetName" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )

            putZipText(
                zos,
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
  <fills count="1"><fill><patternFill patternType="none"/></fill></fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>
</styleSheet>"""
            )

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                sheet.rows.forEachIndexed { rowIdx, cols ->
                    val excelRowNum = rowIdx + 1
                    append("""<row r="$excelRowNum">""")
                    cols.forEachIndexed { colIdx, value ->
                        val cellRef = "${columnLetter(colIdx)}$excelRowNum"
                        val numeric = value.toDoubleOrNull()
                        if (numeric != null && !value.startsWith("0") && value.length < 15) {
                            append("""<c r="$cellRef"><v>$numeric</v></c>""")
                        } else {
                            append("""<c r="$cellRef" t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>""")
                        }
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            putZipText(zos, "xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun putZipText(zos: ZipOutputStream, entryName: String, content: String) {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    fun columnLetter(colIndex: Int): String {
        var n = colIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    /**
     * Extracts text lines from a PDF and outputs a clean .txt file.
     */
    suspend fun convertPdfToText(pdfFile: File, outputTxt: File): File = withContext(Dispatchers.IO) {
        val extractedRows = extractRowsFromPdf(pdfFile)
        val sb = StringBuilder()
        sb.append("Document: ").append(pdfFile.nameWithoutExtension).append("\n")
        sb.append("Extracted Text Content\n")
        sb.append("=".repeat(40)).append("\n\n")

        extractedRows.forEach { row ->
            val line = row.filter { it.isNotBlank() }.joinToString("  |  ")
            if (line.isNotBlank()) {
                sb.append(line).append("\n")
            }
        }

        outputTxt.parentFile?.mkdirs()
        outputTxt.writeText(sb.toString(), Charsets.UTF_8)
        outputTxt
    }

    /**
     * Converts a plain text file into a clean, paginated PDF document.
     */
    suspend fun convertTextToPdf(
        textFile: File,
        outputPdf: File,
        title: String? = null,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true
    ): File = withContext(Dispatchers.IO) {
        val content = textFile.readText(Charsets.UTF_8)
        convertRawTextToPdf(content, outputPdf, title ?: textFile.nameWithoutExtension, paperSize, includePageNumbers)
    }

    /**
     * Renders raw text into a paginated PDF document.
     */
    suspend fun convertRawTextToPdf(
        text: String,
        outputPdf: File,
        docTitle: String,
        paperSize: DocumentPaperSize = DocumentPaperSize.A4,
        includePageNumbers: Boolean = true
    ): File = withContext(Dispatchers.IO) {
        outputPdf.parentFile?.mkdirs()
        val pdfDocument = PdfDocument()
        try {
            val pageW = paperSize.widthPt
            val pageH = paperSize.heightPt
            val margin = 50f
            val contentW = pageW - margin * 2

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 22f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1.5f
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#334155")
                textSize = 13f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                textSize = 10f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }

            val lineHeight = 20f
            val lines = mutableListOf<String>()

            text.lines().forEach { rawLine ->
                if (rawLine.isBlank()) {
                    lines.add("")
                } else {
                    var remaining = rawLine
                    while (remaining.isNotEmpty()) {
                        val charsCount = bodyPaint.breakText(remaining, true, contentW, null)
                        if (charsCount <= 0) break
                        lines.add(remaining.substring(0, charsCount))
                        remaining = remaining.substring(charsCount)
                    }
                }
            }

            val topHeaderSpace = 80f
            val bottomFooterSpace = 50f
            val usableH = pageH - topHeaderSpace - bottomFooterSpace
            val linesPerPage = (usableH / lineHeight).toInt().coerceAtLeast(1)
            val totalPages = max(1, (lines.size + linesPerPage - 1) / linesPerPage)

            for (pageIdx in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                // Header
                canvas.drawText(docTitle.take(50), margin, margin + 20f, titlePaint)
                canvas.drawLine(margin, margin + 34f, pageW - margin, margin + 34f, dividerPaint)

                // Body lines
                val startIdx = pageIdx * linesPerPage
                val endIdx = min(lines.size, startIdx + linesPerPage)
                var y = topHeaderSpace + 16f
                for (l in startIdx until endIdx) {
                    canvas.drawText(lines[l], margin, y, bodyPaint)
                    y += lineHeight
                }

                // Footer
                if (includePageNumbers) {
                    val footerText = "Page ${pageIdx + 1} of $totalPages"
                    canvas.drawText(footerText, pageW / 2f - footerPaint.measureText(footerText) / 2f, pageH - 25f, footerPaint)
                }

                pdfDocument.finishPage(page)
            }

            FileOutputStream(outputPdf).use { fos -> pdfDocument.writeTo(fos) }
            outputPdf
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Converts a spreadsheet (.xlsx) into clean CSV text.
     */
    suspend fun convertSpreadsheetToCsv(spreadsheetFile: File, outputCsv: File): File = withContext(Dispatchers.IO) {
        val workbook = parseSpreadsheet(spreadsheetFile)
        val rows = workbook.sheets.firstOrNull()?.rows ?: emptyList()
        outputCsv.parentFile?.mkdirs()
        val sb = StringBuilder()
        rows.forEach { row ->
            val escapedCols = row.map { col ->
                if (col.contains(",") || col.contains("\"") || col.contains("\n") || col.contains("\r")) {
                    "\"${col.replace("\"", "\"\"")}\""
                } else {
                    col
                }
            }
            sb.append(escapedCols.joinToString(",")).append("\n")
        }
        outputCsv.writeText(sb.toString(), Charsets.UTF_8)
        outputCsv
    }

    /**
     * Converts a CSV file into a genuine Excel (.xlsx) workbook.
     */
    suspend fun convertCsvToXlsx(csvFile: File, outputXlsx: File): File = withContext(Dispatchers.IO) {
        val workbook = parseSpreadsheet(csvFile)
        writeXlsxWorkbook(workbook.sheets, outputXlsx)
        outputXlsx
    }
}
