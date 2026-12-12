package com.example

import com.example.domain.DocumentPaperSize
import com.example.domain.FormatConverterEngine
import com.example.domain.PdfQuality
import com.example.ui.screens.ConversionCategoryTab
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.zip.ZipInputStream

class FormatConversionUtilityTest {

    private lateinit var testDir: File

    @Before
    fun setup() {
        testDir = File(System.getProperty("java.io.tmpdir"), "format_conv_test_${System.currentTimeMillis()}").apply { mkdirs() }
    }

    @After
    fun cleanup() {
        testDir.deleteRecursively()
    }

    @Test
    fun testColumnLetterMapping() {
        assertEquals("A", FormatConverterEngine.columnLetter(0))
        assertEquals("B", FormatConverterEngine.columnLetter(1))
        assertEquals("Z", FormatConverterEngine.columnLetter(25))
        assertEquals("AA", FormatConverterEngine.columnLetter(26))
        assertEquals("AB", FormatConverterEngine.columnLetter(27))
    }

    @Test
    fun testConvertSpreadsheetToCsv() = runBlocking {
        val sourceCsv = File(testDir, "test_input.csv").apply {
            writeText("Name,Amount,Notes\nAlpha,100,\"Comma, inside\"\nBeta,250,Simple text\n")
        }

        val outputCsv = File(testDir, "exported.csv")
        FormatConverterEngine.convertSpreadsheetToCsv(sourceCsv, outputCsv)

        assertTrue("Output CSV must exist", outputCsv.exists())
        val lines = outputCsv.readLines()
        assertTrue("Output CSV must have lines", lines.isNotEmpty())
        assertEquals("Name,Amount,Notes", lines[0])
        assertTrue("Values with comma should be quoted", lines[1].contains("\"Comma, inside\""))
    }

    @Test
    fun testConvertCsvToXlsxWorkbook() = runBlocking {
        val sourceCsv = File(testDir, "inventory.csv").apply {
            writeText("Item,Quantity,Unit Price\nWidget A,42,19.99\nGadget B,10,85.50\n")
        }

        val outputXlsx = File(testDir, "inventory.xlsx")
        FormatConverterEngine.convertCsvToXlsx(sourceCsv, outputXlsx)

        assertTrue("Output XLSX must exist and have content", outputXlsx.exists() && outputXlsx.length() > 0)

        // Verify it is a valid OOXML zip package
        val entryNames = mutableListOf<String>()
        ZipInputStream(outputXlsx.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryNames.add(entry.name)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        assertTrue("Must contain [Content_Types].xml", entryNames.contains("[Content_Types].xml"))
        assertTrue("Must contain xl/workbook.xml", entryNames.contains("xl/workbook.xml"))
        assertTrue("Must contain xl/worksheets/sheet1.xml", entryNames.contains("xl/worksheets/sheet1.xml"))
        assertTrue("Must contain xl/styles.xml", entryNames.contains("xl/styles.xml"))
    }

    @Test
    fun testConversionCategoryTabFiltering() {
        val allTabs = ConversionCategoryTab.entries
        assertEquals(4, allTabs.size)
        assertTrue(allTabs.contains(ConversionCategoryTab.ALL))
        assertTrue(allTabs.contains(ConversionCategoryTab.IMAGE))
        assertTrue(allTabs.contains(ConversionCategoryTab.PDF))
        assertTrue(allTabs.contains(ConversionCategoryTab.TEXT))
    }

    @Test
    fun testPaperSizesAndQualityConfigurations() {
        assertEquals("A4 Standard", DocumentPaperSize.A4.label)
        assertEquals("US Letter", DocumentPaperSize.US_LETTER.label)
        assertEquals("Legal", DocumentPaperSize.LEGAL.label)
        assertEquals("Auto / Match Image", DocumentPaperSize.AUTO_FIT.label)

        assertEquals("High (300 DPI)", PdfQuality.HIGH.label)
        assertEquals("Standard (150 DPI)", PdfQuality.STANDARD.label)
        assertEquals("Compact (Email/WhatsApp)", PdfQuality.COMPACT.label)
    }

    @Test
    fun testParseSpreadsheetWorkbook() = runBlocking {
        val sampleCsv = File(testDir, "customers.csv").apply {
            writeText("Customer,City,Active\nAlice,Boston,Yes\nBob,Chicago,No\n")
        }

        val parsed = FormatConverterEngine.parseSpreadsheet(sampleCsv)
        assertNotNull(parsed)
        assertEquals("customers.csv", parsed.fileName)
        assertTrue(parsed.sheets.isNotEmpty())
        val rows = parsed.sheets.first().rows
        assertEquals(3, rows.size)
        assertEquals(listOf("Customer", "City", "Active"), rows[0])
        assertEquals(listOf("Alice", "Boston", "Yes"), rows[1])
        assertEquals(listOf("Bob", "Chicago", "No"), rows[2])
    }
}
