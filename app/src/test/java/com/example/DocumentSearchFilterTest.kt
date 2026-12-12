package com.example

import com.example.data.model.FileCategory
import com.example.data.model.VaultFile
import com.example.data.model.VaultFilterCriteria
import com.example.domain.VaultFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentSearchFilterTest {

    private val sampleFiles = listOf(
        VaultFile(
            id = "doc1",
            name = "Tax_Return_2024.pdf",
            folderPath = "/Scans",
            category = FileCategory.PDF.name,
            mimeType = "application/pdf",
            sizeBytes = 1024 * 500,
            contentSnippet = "Official tax calculation and receipts",
            tagsCsv = "tax, finance, official, 2024"
        ),
        VaultFile(
            id = "doc2",
            name = "Office_Lease_Agreement.docx",
            folderPath = "/Documents",
            category = FileCategory.DOCUMENT.name,
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            sizeBytes = 1024 * 250,
            contentSnippet = "Commercial lease terms between landlord and tenant",
            tagsCsv = "legal, contract, finance"
        ),
        VaultFile(
            id = "doc3",
            name = "Grocery_Receipt_May.jpg",
            folderPath = "/Scans/Receipts",
            category = FileCategory.PHOTO.name,
            mimeType = "image/jpeg",
            sizeBytes = 1024 * 120,
            contentSnippet = "Store receipt total $42.50",
            tagsCsv = "receipt, finance"
        ),
        VaultFile(
            id = "doc4",
            name = "Company_Presentation.pptx",
            folderPath = "/Documents",
            category = FileCategory.DOCUMENT.name,
            mimeType = "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            sizeBytes = 1024 * 2048,
            contentSnippet = "Q3 marketing strategy overview",
            tagsCsv = "work, presentation"
        ),
        VaultFile(
            id = "media1",
            name = "Family_Vacation_Sunset.png",
            folderPath = "/Photos",
            category = FileCategory.PHOTO.name,
            mimeType = "image/png",
            sizeBytes = 1024 * 1024,
            tagsCsv = "vacation, family"
        ),
        VaultFile(
            id = "app1",
            name = "Update_Installer.apk",
            folderPath = "/Downloads",
            category = FileCategory.OTHER.name,
            mimeType = "application/vnd.android.package-archive",
            sizeBytes = 1024 * 1024 * 15,
            tagsCsv = "software"
        )
    )

    @Test
    fun testSearchByDocumentName() {
        val results = VaultFilterEngine.filterAndSort(
            files = sampleFiles,
            criteria = VaultFilterCriteria(),
            currentPath = "/",
            searchQuery = "Tax_Return"
        )
        assertEquals(1, results.size)
        assertEquals("doc1", results[0].id)
    }

    @Test
    fun testSearchByExtension() {
        val results = VaultFilterEngine.filterAndSort(
            files = sampleFiles,
            criteria = VaultFilterCriteria(),
            currentPath = "/",
            searchQuery = ".pdf"
        )
        assertEquals(1, results.size)
        assertEquals("Tax_Return_2024.pdf", results[0].name)
    }

    @Test
    fun testSearchByContentTagPrefix() {
        // Query starting with # should strip # and match against tag
        val results = VaultFilterEngine.filterAndSort(
            files = sampleFiles,
            criteria = VaultFilterCriteria(),
            currentPath = "/",
            searchQuery = "#legal"
        )
        assertEquals(1, results.size)
        assertEquals("doc2", results[0].id)
    }

    @Test
    fun testConjunctionMultiTagFilter() {
        // Must match both "finance" AND "tax"
        val criteria = VaultFilterCriteria(
            selectedTags = setOf("finance", "tax")
        )
        val results = VaultFilterEngine.filterAndSort(
            files = sampleFiles,
            criteria = criteria,
            currentPath = "/",
            searchQuery = ""
        )
        assertEquals(1, results.size)
        assertEquals("doc1", results[0].id)
    }

    @Test
    fun testSingleTagFilterMatchesAllOccurrences() {
        val criteria = VaultFilterCriteria(
            selectedTags = setOf("finance")
        )
        val results = VaultFilterEngine.filterAndSort(
            files = sampleFiles,
            criteria = criteria,
            currentPath = "/",
            searchQuery = ""
        )
        // doc1 (tax, finance), doc2 (legal, contract, finance), doc3 (receipt, finance)
        assertEquals(3, results.size)
        val ids = results.map { it.id }.toSet()
        assertTrue(ids.contains("doc1"))
        assertTrue(ids.contains("doc2"))
        assertTrue(ids.contains("doc3"))
    }

    @Test
    fun testDocumentsOnlyFilter() {
        val criteria = VaultFilterCriteria(
            onlyDocuments = true
        )
        val results = VaultFilterEngine.filterAndSort(
            files = sampleFiles,
            criteria = criteria,
            currentPath = "/",
            searchQuery = ""
        )
        // Should include doc1 (.pdf), doc2 (.docx), doc3 (in /Scans/Receipts), doc4 (.pptx)
        // Should exclude media1 (in /Photos) and app1 (.apk)
        val ids = results.map { it.id }.toSet()
        assertTrue(ids.contains("doc1"))
        assertTrue(ids.contains("doc2"))
        assertTrue(ids.contains("doc3"))
        assertTrue(ids.contains("doc4"))
        assertFalse(ids.contains("media1"))
        assertFalse(ids.contains("app1"))
    }

    @Test
    fun testTagOccurrencesCount() {
        val counts = mutableMapOf<String, Int>()
        sampleFiles.forEach { file ->
            file.tags.forEach { tag ->
                counts[tag] = (counts[tag] ?: 0) + 1
            }
        }

        assertEquals(3, counts["finance"])
        assertEquals(1, counts["tax"])
        assertEquals(1, counts["legal"])
        assertEquals(1, counts["receipt"])
    }

    @Test
    fun testActiveFilterCountComputation() {
        val criteria = VaultFilterCriteria(
            onlyDocuments = true,
            selectedTags = setOf("finance", "tax"),
            searchEntireVault = true
        )
        // 1 (onlyDocuments) + 2 (selectedTags.size) + 1 (searchEntireVault) = 4
        assertEquals(4, criteria.activeFilterCount)
        assertFalse(criteria.isDefault)
    }
}
