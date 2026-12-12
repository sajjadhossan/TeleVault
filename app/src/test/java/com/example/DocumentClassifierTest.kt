package com.example

import com.example.domain.DocumentClassType
import com.example.domain.DocumentClassifierModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentClassifierTest {

    @Test
    fun testReceiptClassificationByMetadata() {
        val result = DocumentClassifierModule.classifyDocument(
            textMetadata = "Walmart_Store_Receipt_Total_45.jpg"
        )
        assertEquals(DocumentClassType.RECEIPT, result.detectedType)
        assertTrue(result.suggestedTags.contains("Receipt"))
        assertTrue(result.suggestedTags.contains("Expense"))
        assertTrue(result.confidence >= 0.70f)
        assertFalse(result.reasoning.isEmpty())
    }

    @Test
    fun testReceiptClassificationByTallAspectRatio() {
        // Receipt typically has height much larger than width (aspect ratio >= 2.10)
        val result = DocumentClassifierModule.classifyDocument(
            imageWidth = 400,
            imageHeight = 1100, // Ratio 2.75
            textMetadata = "Scan_Document_992"
        )
        assertEquals(DocumentClassType.RECEIPT, result.detectedType)
        assertTrue(result.suggestedTags.contains("Receipt"))
        assertTrue(result.suggestedTags.contains("Voucher"))
    }

    @Test
    fun testIdCardClassificationByMetadata() {
        val result = DocumentClassifierModule.classifyDocument(
            textMetadata = "National_ID_Card_Driver_License.jpg"
        )
        assertEquals(DocumentClassType.ID_CARD, result.detectedType)
        assertTrue(result.suggestedTags.contains("ID"))
        assertTrue(result.suggestedTags.contains("Official"))
        assertTrue(result.confidence >= 0.70f)
    }

    @Test
    fun testIdCardClassificationByIsoAspectRatio() {
        // Standard ISO ID-1 card is 85.6mm x 53.98mm = ~1.585 aspect ratio
        val result = DocumentClassifierModule.classifyDocument(
            imageWidth = 856,
            imageHeight = 540,
            textMetadata = "Scanned_Item"
        )
        assertEquals(DocumentClassType.ID_CARD, result.detectedType)
        assertTrue(result.suggestedTags.contains("ID"))
        assertTrue(result.suggestedTags.contains("Identity"))
    }

    @Test
    fun testContractClassificationByMetadata() {
        val result = DocumentClassifierModule.classifyDocument(
            textMetadata = "Office_Lease_Agreement_Contract_Signed.pdf"
        )
        assertEquals(DocumentClassType.CONTRACT, result.detectedType)
        assertTrue(result.suggestedTags.contains("Contract"))
        assertTrue(result.suggestedTags.contains("Legal"))
        assertTrue(result.suggestedTags.contains("Agreement"))
        assertTrue(result.suggestedTags.contains("Signed"))
        assertTrue(result.confidence >= 0.70f)
    }

    @Test
    fun testInvoiceClassificationByMetadata() {
        val result = DocumentClassifierModule.classifyDocument(
            textMetadata = "Vendor_Billing_Invoice_PO102.pdf"
        )
        assertEquals(DocumentClassType.INVOICE, result.detectedType)
        assertTrue(result.suggestedTags.contains("Invoice"))
        assertTrue(result.suggestedTags.contains("Billing"))
    }

    @Test
    fun testMedicalClassificationByMetadata() {
        val result = DocumentClassifierModule.classifyDocument(
            textMetadata = "Doctor_Prescription_Lab_Diagnostic.jpg"
        )
        assertEquals(DocumentClassType.MEDICAL, result.detectedType)
        assertTrue(result.suggestedTags.contains("Medical"))
        assertTrue(result.suggestedTags.contains("Prescription"))
    }

    @Test
    fun testCertificateClassificationByMetadata() {
        val result = DocumentClassifierModule.classifyDocument(
            textMetadata = "Graduation_Diploma_Degree_Certificate.pdf"
        )
        assertEquals(DocumentClassType.CERTIFICATE, result.detectedType)
        assertTrue(result.suggestedTags.contains("Certificate"))
        assertTrue(result.suggestedTags.contains("Academic"))
    }

    @Test
    fun testGeneralDocumentFallback() {
        val result = DocumentClassifierModule.classifyDocument(
            textMetadata = "Untitled_Paper_Scan_55"
        )
        assertEquals(DocumentClassType.GENERAL_DOCUMENT, result.detectedType)
        assertTrue(result.suggestedTags.contains("Document"))
        assertTrue(result.suggestedTags.contains("Scan"))
    }

    @Test
    fun testHybridBoostedConfidence() {
        // When both aspect ratio (e.g. ID card ratio) AND metadata ("passport") match
        val result = DocumentClassifierModule.classifyDocument(
            imageWidth = 856,
            imageHeight = 540,
            textMetadata = "User_Passport_Identity_Card.jpg"
        )
        assertEquals(DocumentClassType.ID_CARD, result.detectedType)
        assertTrue(result.confidence >= 0.90f)
        assertTrue(result.suggestedTags.contains("ID"))
        assertTrue(result.suggestedTags.contains("Passport"))
    }
}
