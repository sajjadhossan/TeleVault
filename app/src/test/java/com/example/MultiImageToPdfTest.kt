package com.example

import com.example.data.sync.TelegramCloudDocumentSyncWorker
import com.example.domain.DocumentPaperSize
import com.example.domain.FormatConverterEngine
import com.example.domain.PdfQuality
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MultiImageToPdfTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun convertMultipleImagesToPdf_rejectsEmptyImageList() {
        val outputPdf = File(tempFolder.root, "Empty_Document.pdf")

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                FormatConverterEngine.convertMultipleImagesToPdf(
                    imageFiles = emptyList(),
                    outputPdf = outputPdf
                )
            }
        }
    }

    @Test
    fun convertMultipleImagesToPdf_rejectsNonExistentFiles() {
        val nonExistent = File(tempFolder.root, "does_not_exist.jpg")
        val outputPdf = File(tempFolder.root, "Out.pdf")

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                FormatConverterEngine.convertMultipleImagesToPdf(
                    imageFiles = listOf(nonExistent),
                    outputPdf = outputPdf
                )
            }
        }
    }

    @Test
    fun documentPaperSizes_haveAccuratePrintDimensions() {
        assertEquals(1240, DocumentPaperSize.A4.widthPt)
        assertEquals(1754, DocumentPaperSize.A4.heightPt)
        assertEquals(1275, DocumentPaperSize.US_LETTER.widthPt)
        assertEquals(1650, DocumentPaperSize.US_LETTER.heightPt)
        assertEquals(1275, DocumentPaperSize.LEGAL.widthPt)
        assertEquals(2100, DocumentPaperSize.LEGAL.heightPt)
        assertEquals(0, DocumentPaperSize.AUTO_FIT.widthPt)
        assertEquals(0, DocumentPaperSize.AUTO_FIT.heightPt)
    }

    @Test
    fun pdfQualityPresets_scaleProperly() {
        assertEquals(1.0f, PdfQuality.HIGH.scale, 0.001f)
        assertEquals(95, PdfQuality.HIGH.jpegQuality)

        assertEquals(0.75f, PdfQuality.STANDARD.scale, 0.001f)
        assertEquals(80, PdfQuality.STANDARD.jpegQuality)

        assertEquals(0.50f, PdfQuality.COMPACT.scale, 0.001f)
        assertEquals(55, PdfQuality.COMPACT.jpegQuality)
    }

    @Test
    fun multiImagePdfSync_workDataPayload_containsExpectedParameters() {
        val targetChatId = -1009876543210L
        val workName = TelegramCloudDocumentSyncWorker.getUniqueWorkName(targetChatId)
        assertEquals("televault_doc_sync_-1009876543210", workName)

        val keys = listOf(
            TelegramCloudDocumentSyncWorker.KEY_TARGET_CHAT_ID,
            TelegramCloudDocumentSyncWorker.KEY_FOLDER_PATH,
            TelegramCloudDocumentSyncWorker.KEY_DOCUMENT_IDS,
            TelegramCloudDocumentSyncWorker.KEY_FORCE_RESYNC
        )

        assertEquals("target_chat_id", keys[0])
        assertEquals("folder_path", keys[1])
        assertEquals("document_ids", keys[2])
        assertEquals("force_resync", keys[3])
    }
}
