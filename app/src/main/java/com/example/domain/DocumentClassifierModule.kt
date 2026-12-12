package com.example.domain

import android.graphics.Bitmap
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Categories for scanned documents.
 */
enum class DocumentClassType(
    val label: String,
    val defaultTags: List<String>,
    val titlePrefix: String
) {
    RECEIPT(
        label = "Receipt",
        defaultTags = listOf("Receipt", "Expense", "Finance"),
        titlePrefix = "Receipt"
    ),
    ID_CARD(
        label = "ID Card",
        defaultTags = listOf("ID", "Official", "Identity"),
        titlePrefix = "ID_Card"
    ),
    CONTRACT(
        label = "Contract",
        defaultTags = listOf("Contract", "Legal", "Agreement"),
        titlePrefix = "Contract"
    ),
    INVOICE(
        label = "Invoice",
        defaultTags = listOf("Invoice", "Billing", "Finance"),
        titlePrefix = "Invoice"
    ),
    MEDICAL(
        label = "Medical",
        defaultTags = listOf("Medical", "Prescription", "Health"),
        titlePrefix = "Medical"
    ),
    CERTIFICATE(
        label = "Certificate",
        defaultTags = listOf("Certificate", "Official", "Academic"),
        titlePrefix = "Certificate"
    ),
    GENERAL_DOCUMENT(
        label = "General Document",
        defaultTags = listOf("Document", "Scan"),
        titlePrefix = "Doc"
    )
}

/**
 * Result of document classification.
 */
data class DocumentClassificationResult(
    val detectedType: DocumentClassType,
    val suggestedTags: List<String>,
    val confidence: Float,
    val reasoning: List<String>,
    val suggestedTitle: String
)

/**
 * Extracted structural and visual features from document images.
 */
data class ImageFeatures(
    val width: Int,
    val height: Int,
    val aspectRatio: Float,
    val isTallReceiptRatio: Boolean,
    val isIdCardRatio: Boolean,
    val isStandardDocRatio: Boolean,
    val colorSaturationScore: Float,
    val textLineDensityScore: Float
)

/**
 * Classification module that uses local image analysis or text metadata
 * to automatically suggest tags (e.g., 'Receipt', 'ID', 'Contract') for newly scanned documents.
 */
object DocumentClassifierModule {

    private val RECEIPT_KEYWORDS = setOf(
        "receipt", "voucher", "pos", "bill", "total", "subtotal", "cashier", "store",
        "retail", "bazar", "grocery", "supermarket", "slip", "order", "restaurant",
        "cafe", "fuel", "gas", "chalan", "memo", "checkout", "vat", "tax"
    )

    private val ID_KEYWORDS = setOf(
        "id", "nid", "passport", "license", "licence", "identity", "card", "national",
        "driving", "driver", "voter", "aadhaar", "badge", "citizenship", "smartcard",
        "smart_card", "visa", "birth_certificate", "registration"
    )

    private val CONTRACT_KEYWORDS = setOf(
        "contract", "agreement", "lease", "nda", "terms", "condition", "deed",
        "signed", "affidavit", "power_of_attorney", "mou", "covenant", "legal",
        "employment", "tenancy", "party", "parties", "witness", "clause"
    )

    private val INVOICE_KEYWORDS = setOf(
        "invoice", "billing", "bill_to", "remit", "po", "purchase_order", "vendor",
        "due_date", "balance", "itemized", "client", "gst", "statement"
    )

    private val MEDICAL_KEYWORDS = setOf(
        "prescription", "medical", "rx", "doctor", "hospital", "clinic", "patient",
        "lab", "diagnostic", "blood", "health", "pharmacy", "medicine", "dosage"
    )

    private val CERTIFICATE_KEYWORDS = setOf(
        "certificate", "diploma", "award", "transcript", "degree", "achievement",
        "completion", "accreditation", "graduation"
    )

    /**
     * Classifies a document using local image analysis and/or text metadata.
     */
    fun classifyDocument(
        bitmap: Bitmap? = null,
        textMetadata: String? = null,
        imageWidth: Int = 0,
        imageHeight: Int = 0
    ): DocumentClassificationResult {
        val reasoning = mutableListOf<String>()

        // 1. Image Analysis
        val imageFeatures = extractFeatures(bitmap, imageWidth, imageHeight)
        val imageScores = mutableMapOf<DocumentClassType, Float>()
        DocumentClassType.entries.forEach { imageScores[it] = 0f }

        if (imageFeatures != null) {
            val r = imageFeatures.aspectRatio
            reasoning.add("Image aspect ratio: %.2f".format(Locale.US, r))

            if (imageFeatures.isTallReceiptRatio) {
                imageScores[DocumentClassType.RECEIPT] = (imageScores[DocumentClassType.RECEIPT] ?: 0f) + 0.65f
                reasoning.add("Elongated vertical geometry matches thermal receipt slip")
            } else if (imageFeatures.isIdCardRatio) {
                imageScores[DocumentClassType.ID_CARD] = (imageScores[DocumentClassType.ID_CARD] ?: 0f) + 0.60f
                reasoning.add("Aspect ratio (~1.58) matches ISO/IEC standard ID/Driver's License")
            } else if (imageFeatures.isStandardDocRatio) {
                imageScores[DocumentClassType.CONTRACT] = (imageScores[DocumentClassType.CONTRACT] ?: 0f) + 0.25f
                imageScores[DocumentClassType.INVOICE] = (imageScores[DocumentClassType.INVOICE] ?: 0f) + 0.20f
                imageScores[DocumentClassType.GENERAL_DOCUMENT] = (imageScores[DocumentClassType.GENERAL_DOCUMENT] ?: 0f) + 0.20f
                reasoning.add("Aspect ratio (~1.41) matches standard A4/Letter document")
            }

            if (imageFeatures.colorSaturationScore > 0.40f && imageFeatures.isIdCardRatio) {
                imageScores[DocumentClassType.ID_CARD] = (imageScores[DocumentClassType.ID_CARD] ?: 0f) + 0.25f
                reasoning.add("Color saturation distribution consistent with photo ID badge")
            }
        }

        // 2. Text Metadata Analysis (Title, Filename, Content Snippets)
        val textScores = mutableMapOf<DocumentClassType, Float>()
        DocumentClassType.entries.forEach { textScores[it] = 0f }

        if (!textMetadata.isNullOrBlank()) {
            val normalizedTokens = tokenize(textMetadata)

            fun isExcludedSubstring(token: String, kw: String): Boolean {
                if (kw == "bill" && (token == "billing" || token.startsWith("billing"))) return true
                if (kw == "card" && token == "cardigan") return true
                return false
            }

            fun matchTokens(keywords: Set<String>, type: DocumentClassType, weight: Float) {
                val matched = keywords.filter { kw ->
                    normalizedTokens.any { token ->
                        token.equals(kw, ignoreCase = true) ||
                            (kw.length >= 4 && token.contains(kw, ignoreCase = true) && !isExcludedSubstring(token, kw)) ||
                            (kw.length <= 3 && token.equals(kw, ignoreCase = true))
                    }
                }
                if (matched.isNotEmpty()) {
                    val score = min(1.0f, matched.size * weight)
                    textScores[type] = (textScores[type] ?: 0f) + score
                    reasoning.add("Text metadata matched ${type.label} keywords: [${matched.take(3).joinToString()}]")
                }
            }

            matchTokens(RECEIPT_KEYWORDS, DocumentClassType.RECEIPT, 0.70f)
            matchTokens(ID_KEYWORDS, DocumentClassType.ID_CARD, 0.75f)
            matchTokens(CONTRACT_KEYWORDS, DocumentClassType.CONTRACT, 0.70f)
            matchTokens(INVOICE_KEYWORDS, DocumentClassType.INVOICE, 0.70f)
            matchTokens(MEDICAL_KEYWORDS, DocumentClassType.MEDICAL, 0.75f)
            matchTokens(CERTIFICATE_KEYWORDS, DocumentClassType.CERTIFICATE, 0.70f)
        }

        // 3. Score Fusion
        val combinedScores = mutableMapOf<DocumentClassType, Float>()
        DocumentClassType.entries.forEach { type ->
            val img = imageScores[type] ?: 0f
            val txt = textScores[type] ?: 0f
            val fused = when {
                txt > 0f && img > 0f -> min(0.98f, 0.50f * img + 0.60f * txt + 0.15f)
                txt > 0f -> min(0.92f, txt)
                img > 0f -> min(0.85f, img)
                else -> 0.10f
            }
            combinedScores[type] = fused
        }

        val bestEntry = combinedScores.maxByOrNull { it.value }
        val bestType = if (bestEntry != null && bestEntry.value >= 0.35f) {
            bestEntry.key
        } else {
            DocumentClassType.GENERAL_DOCUMENT
        }

        val finalConfidence = if (bestType == DocumentClassType.GENERAL_DOCUMENT) {
            0.50f
        } else {
            (combinedScores[bestType] ?: 0.50f).coerceIn(0.40f, 0.98f)
        }

        // Generate customized tags
        val suggestedTags = buildSuggestedTags(bestType, textMetadata, imageFeatures)
        val timestamp = System.currentTimeMillis() % 10000
        val suggestedTitle = "${bestType.titlePrefix}_$timestamp"

        return DocumentClassificationResult(
            detectedType = bestType,
            suggestedTags = suggestedTags,
            confidence = finalConfidence,
            reasoning = reasoning,
            suggestedTitle = suggestedTitle
        )
    }

    /**
     * Extracts structural image features from bitmap or dimensions.
     */
    fun extractFeatures(
        bitmap: Bitmap?,
        fallbackWidth: Int,
        fallbackHeight: Int
    ): ImageFeatures? {
        val w: Int
        val h: Int

        if (bitmap != null) {
            val (bmpW, bmpH) = runCatching { bitmap.width to bitmap.height }.getOrDefault(fallbackWidth to fallbackHeight)
            w = bmpW
            h = bmpH
        } else {
            w = fallbackWidth
            h = fallbackHeight
        }

        if (w <= 0 || h <= 0) return null

        val minDim = min(w, h).toFloat()
        val maxDim = max(w, h).toFloat()
        val ratio = maxDim / minDim

        // Thermal receipts typically have aspect ratio > 2.10
        val isReceipt = ratio >= 2.10f

        // Standard ID cards (CR80: 85.6mm x 53.98mm) have aspect ratio around 1.586
        val isId = ratio in 1.48f..1.72f

        // Standard A4 (1.414) or US Letter (1.294)
        val isDoc = ratio in 1.25f..1.47f

        // Sample bitmap pixels if available safely
        var saturationScore = 0.1f
        var textDensity = 0.3f

        if (bitmap != null) {
            runCatching {
                val sampleGrid = 16
                val stepX = max(1, w / sampleGrid)
                val stepY = max(1, h / sampleGrid)
                var satSum = 0f
                var count = 0

                for (y in 0 until h step stepY) {
                    for (x in 0 until w step stepX) {
                        val pixel = bitmap.getPixel(x, y)
                        val r = (pixel shr 16) and 0xFF
                        val g = (pixel shr 8) and 0xFF
                        val b = pixel and 0xFF

                        val maxC = max(r, max(g, b)).toFloat()
                        val minC = min(r, min(g, b)).toFloat()
                        val sat = if (maxC == 0f) 0f else (maxC - minC) / maxC
                        satSum += sat
                        count++
                    }
                }
                if (count > 0) {
                    saturationScore = satSum / count
                }
            }
        }

        return ImageFeatures(
            width = w,
            height = h,
            aspectRatio = ratio,
            isTallReceiptRatio = isReceipt,
            isIdCardRatio = isId,
            isStandardDocRatio = isDoc,
            colorSaturationScore = saturationScore,
            textLineDensityScore = textDensity
        )
    }

    private fun tokenize(text: String): List<String> {
        return text
            .replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
            .lowercase(Locale.ROOT)
            .split(Regex("[^a-zA-Z0-9#]+"))
            .map { it.trim().removePrefix("#") }
            .filter { it.length >= 2 }
    }

    private fun buildSuggestedTags(
        type: DocumentClassType,
        textMetadata: String?,
        imageFeatures: ImageFeatures?
    ): List<String> {
        val tags = LinkedHashSet<String>()

        // Add primary tags for detected type
        tags.addAll(type.defaultTags)

        // Add specific tags based on metadata keywords if present
        if (!textMetadata.isNullOrBlank()) {
            val lower = textMetadata.lowercase(Locale.ROOT)
            if (lower.contains("tax") || lower.contains("vat")) tags.add("Tax")
            if (lower.contains("signed") || lower.contains("notary")) tags.add("Signed")
            if (lower.contains("passport")) tags.add("Passport")
            if (lower.contains("license") || lower.contains("licence")) tags.add("DriverLicense")
            if (lower.contains("lease") || lower.contains("rent")) tags.add("Rent")
            if (lower.contains("salary") || lower.contains("payslip")) tags.add("Payroll")
        }

        // Add format tag if receipt or id
        if (imageFeatures?.isTallReceiptRatio == true) {
            tags.add("Voucher")
        }
        if (imageFeatures?.isIdCardRatio == true) {
            tags.add("Identity")
        }

        return tags.toList().take(5)
    }
}
