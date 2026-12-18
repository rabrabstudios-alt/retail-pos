package com.example.data

import android.util.Log
import com.example.model.AiIntelligenceReport
import com.example.model.BarcodeLookupResult
import com.example.model.Branch
import com.example.model.Business
import com.example.model.BusinessType
import com.example.model.Customer
import com.example.model.Invoice
import com.example.model.InvoiceStatus
import com.example.model.LedgerEntry
import com.example.model.Product
import com.example.model.RetailDomainLogic
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "AiBusinessRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiBusinessRepository {

    private val systemPrompt = content {
        text(
            "You are SANTRIX BI, a senior retail ERP, POS, inventory, and financial analyst. " +
                "Always ground every number, SKU, forecast, and anomaly alert strictly in the verified " +
                "Firestore business snapshot provided in the prompt. Never fabricate revenue or stock numbers. " +
                "Be concise, structured, and actionable."
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val reportSchema = Schema.obj(
        properties = mapOf(
            "executiveSummary" to Schema.string(description = "2-3 sentence summary of verified sales, margin, and operational health."),
            "salesForecast" to Schema.string(description = "Short-term sales trajectory and peak counter/payment trend based on invoices."),
            "inventoryForecast" to Schema.string(description = "Inventory velocity and specific SKUs requiring reorder."),
            "expiryRisks" to Schema.array(
                items = Schema.string(),
                description = "Products nearing expiry or already expired with suggested markdown/action."
            ),
            "unusualAlerts" to Schema.array(
                items = Schema.string(),
                description = "Unusual transaction patterns, high discounts, returns, or stock anomalies."
            ),
            "recommendedActions" to Schema.array(
                items = Schema.string(),
                description = "Top 3 concrete operational steps the manager should take today."
            )
        )
    )

    private fun reportConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = reportSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryChatModel by lazy {
        createChatModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            systemInstruction = systemPrompt,
            generationConfig = reportConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackReportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            systemInstruction = systemPrompt,
            generationConfig = reportConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val productEnrichSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Concise commercial retail product name without hype."),
            "category" to Schema.string(description = "Retail department such as Beverages, Dairy, Staples, Snacks, Personal Care, Electronics, Apparel, or Pharmacy."),
            "brand" to Schema.string(description = "Likely manufacturer or brand name if inferable, otherwise General."),
            "unit" to Schema.string(description = "Short selling unit such as pcs, pack, bottle, box, kg, or strip."),
            "variantLabel" to Schema.string(description = "Pack size or variant such as 500ml, 1kg, Size M, or Standard."),
            "gstPercent" to Schema.double(description = "Standard Indian GST slab rate such as 0, 5, 12, or 18."),
            "suggestedPrice" to Schema.double(description = "Typical MRP / retail selling price as a positive number."),
            "suggestedCost" to Schema.double(description = "Typical wholesale purchase cost (around 75-82% of selling price).")
        )
    )

    private fun productEnrichConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = productEnrichSchema
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryProductEnrichModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = productEnrichConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackProductEnrichModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = productEnrichConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildBusinessSnapshotContext(
        business: Business?,
        branches: List<Branch>,
        products: List<Product>,
        invoices: List<Invoice>,
        customers: List<Customer>,
        ledger: List<LedgerEntry>
    ): String {
        if (business == null) return "No active business workspace selected."
        val paidInvoices = invoices.filter { it.statusEnum() == InvoiceStatus.PAID }
        val returnedInvoices = invoices.filter { it.statusEnum() == InvoiceStatus.RETURNED }
        val totalRevenue = paidInvoices.sumOf { it.totalAmount }
        val totalGst = paidInvoices.sumOf { it.gstAmount }
        val totalDiscounts = paidInvoices.sumOf { it.discountAmount }
        val lowStock = products.filter { it.isLowStock }
        val now = System.currentTimeMillis()
        val expiringSoon = products.filter { it.expiryEpochMs > 0L && (it.expiryEpochMs - now) <= 30L * 86_400_000L }

        val sb = StringBuilder()
        sb.appendLine("BUSINESS: ${business.name} | Type: ${business.businessType} | Currency: ${business.currencySymbol} | GSTIN: ${business.gstin.ifBlank { "N/A" }} | Modules: ${business.enabledModules.joinToString()}")
        sb.appendLine("BRANCHES (${branches.size}): ${branches.joinToString { "${it.name} (${it.branchType})" }}")
        sb.appendLine("INVOICE SUMMARY: Paid=${paidInvoices.size}, Held=${invoices.count { it.statusEnum() == InvoiceStatus.HELD }}, Quotes=${invoices.count { it.statusEnum() == InvoiceStatus.QUOTATION }}, OnlineOrders=${invoices.count { it.docKind == "ONLINE_ORDER" }}, Returned=${returnedInvoices.size}, GrossRevenue=${business.currencySymbol}${String.format(Locale.US, "%.2f", totalRevenue)}, GST=${String.format(Locale.US, "%.2f", totalGst)}, Discounts=${String.format(Locale.US, "%.2f", totalDiscounts)}")
        sb.appendLine("PRODUCTS (${products.size}):")
        products.take(40).forEach { p ->
            val expDays = if (p.expiryEpochMs > 0L) ((p.expiryEpochMs - now) / 86_400_000L).toString() + "d" else "none"
            sb.appendLine("- ${p.name} [${p.sku}] bin=${p.binLocation.ifBlank { "UNASSIGNED" }} stock=${p.stockQty} (res=${p.reservedQty}) ${p.unit}, reorder=${p.reorderLevel}, cost=${p.costPrice}, price=${p.sellingPrice}, damaged=${p.damagedQty}, recalled=${p.recalled}, expiryIn=$expDays")
        }
        sb.appendLine("LOW STOCK (${lowStock.size}): ${lowStock.joinToString { "${it.name} (${it.availableQty}/${it.reorderLevel})" }}")
        sb.appendLine("EXPIRY WATCH (${expiringSoon.size}): ${expiringSoon.joinToString { "${it.name} batch=${it.batchNumber}" }}")
        sb.appendLine("RECENT INVOICES (latest 15):")
        invoices.take(15).forEach { inv ->
            sb.appendLine("- ${inv.invoiceNumber} [${inv.docKind}/${inv.status}] ${inv.paymentMethod} total=${inv.totalAmount} disc=${inv.discountAmount} counter=${inv.counterName} approval=${inv.approvalStatus} items=${inv.itemSummary}")
        }
        sb.appendLine("CUSTOMERS (${customers.size}): Top=${customers.take(5).joinToString { "${it.name}(${it.tier}/${it.segment}, pts=${it.loyaltyPoints}, wallet=${it.walletBalance}, spent=${it.totalSpent})" }}")
        sb.appendLine("LEDGER (${ledger.size} entries): Recent=${ledger.take(10).joinToString { "${it.accountType}:${it.entryType}=${it.amount}(${it.category})" }}")
        return sb.toString()
    }

    suspend fun generateIntelligenceReport(snapshotContext: String): AiIntelligenceReport {
        val prompt = """
            Analyze this verified live SANTRIX ERP & POS data snapshot and produce a structured business intelligence report.
            If some sections have zero issues (for example no expiring products), explicitly state that no risks were detected from current data.
            
            DATA SNAPSHOT:
            $snapshotContext
        """.trimIndent()

        val rawJson = runWithFallback(primaryReportModel, fallbackReportModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (rawJson.isBlank()) throw IllegalStateException("AI model returned an empty intelligence report.")

        val obj = JSONObject(rawJson)
        fun arr(key: String): List<String> {
            val ja = obj.optJSONArray(key) ?: return emptyList()
            return (0 until ja.length()).mapNotNull { ja.optString(it).takeIf { s -> s.isNotBlank() } }
        }
        return AiIntelligenceReport(
            executiveSummary = obj.optString("executiveSummary"),
            salesForecast = obj.optString("salesForecast"),
            inventoryForecast = obj.optString("inventoryForecast"),
            expiryRisks = arr("expiryRisks"),
            unusualAlerts = arr("unusualAlerts"),
            recommendedActions = arr("recommendedActions")
        )
    }

    fun streamAssistantReply(
        userQuestion: String,
        snapshotContext: String,
        history: List<Content>
    ): Flow<String> = flow {
        val groundedPrompt = """
            VERIFIED BUSINESS DATA SNAPSHOT:
            $snapshotContext
            
            USER QUESTION:
            $userQuestion
        """.trimIndent()

        val fullReply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val sb = StringBuilder()
            chat.sendMessageStream(groundedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    emit(sb.toString())
                }
            }
            sb.toString()
        }
        if (fullReply.isBlank()) {
            throw IllegalStateException("AI assistant returned an empty response.")
        }
    }

    suspend fun enrichProductFromBarcode(
        barcode: String,
        businessType: BusinessType,
        defaultGst: Double
    ): BarcodeLookupResult? {
        val clean = barcode.trim()
        if (clean.isEmpty()) return null
        val prompt = """
            Identify or classify a retail catalog item for barcode "$clean" in a ${businessType.label} store.
            Use standard barcode prefix cues (e.g., 890 = India GS1 retail, 978 = Books, 50/54/00-09 = FMCG/Global) if recognizable;
            otherwise infer a clean, realistic category, unit, GST slab (default $defaultGst%), and starter SKU template for this store type.
            Do NOT claim certainty if prefix is unknown—provide clean, concise fields ready for the cashier to review.
        """.trimIndent()

        return try {
            val rawJson = runWithFallback(primaryProductEnrichModel, fallbackProductEnrichModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
            if (rawJson.isBlank()) return null
            val obj = JSONObject(rawJson)
            val name = obj.optString("name").trim().ifBlank { "Item $clean" }.take(120)
            val category = obj.optString("category").trim().ifBlank { "General" }.take(50)
            val brand = obj.optString("brand").trim().take(40)
            val unit = obj.optString("unit").trim().ifBlank { "pcs" }.take(20)
            val variant = obj.optString("variantLabel").trim().take(60)
            val gst = obj.optDouble("gstPercent", defaultGst).takeIf { !it.isNaN() }?.coerceIn(0.0, 40.0) ?: defaultGst
            val sell = obj.optDouble("suggestedPrice", 99.0).takeIf { !it.isNaN() && it > 0.0 } ?: 99.0
            val cost = obj.optDouble("suggestedCost", sell * 0.78).takeIf { !it.isNaN() && it >= 0.0 } ?: (sell * 0.78)
            val sku = "SKU-${clean.takeLast(6).uppercase().ifBlank { "NEW" }}"
            val skc = RetailDomainLogic.generateSkcCode(category, clean, sku)
            BarcodeLookupResult(
                barcode = clean,
                name = name,
                sku = sku,
                skcCode = skc,
                category = category,
                unit = unit,
                variantLabel = if (brand.isNotBlank() && !variant.contains(brand, ignoreCase = true)) {
                    "$brand $variant".trim().take(60)
                } else variant,
                suggestedCost = kotlin.math.round(cost * 100.0) / 100.0,
                suggestedPrice = kotlin.math.round(sell * 100.0) / 100.0,
                gstPercent = gst,
                brand = brand,
                sourceLabel = "AI Auto-Fill",
                alreadyInCatalog = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Barcode AI enrichment unavailable for $clean", e)
            null
        }
    }
}

