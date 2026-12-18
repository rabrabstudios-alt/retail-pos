package com.example.data

import com.example.model.BarcodeLookupResult
import com.example.model.Business
import com.example.model.BusinessType
import com.example.model.Product
import com.example.model.RetailDomainLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Multi-tier barcode resolution service:
 * 1. Active Business Firestore catalog (Barcode / SKU / SKC)
 * 2. OpenFoodFacts v2 public REST API
 * 3. UPCitemdb public lookup API
 * 4. Firebase AI Logic structured product classification
 */
object BarcodeLookupService {

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    suspend fun lookupProductDetails(
        rawCode: String,
        catalog: List<Product>,
        business: Business?,
        aiRepo: AiBusinessRepository
    ): BarcodeLookupResult {
        val code = rawCode.trim()
        if (code.isEmpty()) {
            return BarcodeLookupResult(barcode = "", sourceLabel = "Empty")
        }

        // 1. Check active business catalog first
        val existing = catalog.firstOrNull {
            it.barcode.equals(code, ignoreCase = true) ||
                it.sku.equals(code, ignoreCase = true) ||
                (it.skcCode.isNotBlank() && it.skcCode.equals(code, ignoreCase = true))
        }
        if (existing != null) {
            val resolvedSkc = existing.skcCode.ifBlank {
                RetailDomainLogic.generateSkcCode(existing.category, existing.barcode, existing.sku)
            }
            return BarcodeLookupResult(
                barcode = existing.barcode,
                name = existing.name,
                sku = existing.sku,
                skcCode = resolvedSkc,
                category = existing.category,
                unit = existing.unit,
                variantLabel = existing.variantLabel,
                suggestedCost = existing.costPrice,
                suggestedPrice = existing.sellingPrice,
                gstPercent = existing.gstPercent,
                brand = existing.variantLabel,
                sourceLabel = "SANTRIX Catalog",
                alreadyInCatalog = true
            )
        }

        val defaultGst = business?.defaultTaxPercent ?: 5.0
        val bizType = business?.typeEnum() ?: BusinessType.SUPERMARKET
        val isNumericGtin = code.length in 8..14 && code.all { it.isDigit() }

        if (isNumericGtin) {
            // 2. OpenFoodFacts API v2 lookup
            val offHit = fetchFromOpenFoodFacts(code, defaultGst)
            if (offHit != null) return offHit

            // 3. UPCitemdb trial lookup fallback
            val upcHit = fetchFromUpcItemDb(code, defaultGst)
            if (upcHit != null) return upcHit
        }

        // 4. Gemini AI enrichment fallback
        val aiHit = aiRepo.enrichProductFromBarcode(code, bizType, defaultGst)
        if (aiHit != null) return aiHit

        // 5. Offline deterministic template fallback with auto SKU & SKC
        val cleanTag = code.replace(Regex("[^A-Za-z0-9]"), "").takeLast(6).uppercase().ifBlank { "NEW" }
        val category = defaultCategoryForBusiness(bizType)
        val sku = "SKU-$cleanTag"
        return BarcodeLookupResult(
            barcode = code.take(40),
            name = "",
            sku = sku,
            skcCode = RetailDomainLogic.generateSkcCode(category, code, sku),
            category = category,
            unit = "pcs",
            variantLabel = "",
            suggestedCost = 0.0,
            suggestedPrice = 0.0,
            gstPercent = defaultGst,
            brand = "",
            sourceLabel = "Barcode Template + SKC",
            alreadyInCatalog = false
        )
    }

    private suspend fun fetchFromOpenFoodFacts(barcode: String, defaultGst: Double): BarcodeLookupResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(barcode, "UTF-8")
                val req = Request.Builder()
                    .url("https://world.openfoodfacts.org/api/v2/product/$encoded.json?fields=product_name,product_name_en,brands,quantity,categories_tags_en")
                    .header("User-Agent", "SANTRIX-Android/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@runCatching null
                    val root = JSONObject(body)
                    if (root.optInt("status", 0) != 1) return@runCatching null
                    val prod = root.optJSONObject("product") ?: return@runCatching null
                    val rawName = prod.optString("product_name").ifBlank { prod.optString("product_name_en") }.trim()
                    if (rawName.isBlank()) return@runCatching null
                    val brand = prod.optString("brands").substringBefore(",").trim()
                    val qty = prod.optString("quantity").trim()
                    val cats = prod.optJSONArray("categories_tags_en")
                    val category = if (cats != null && cats.length() > 0) {
                        cats.optString(0)
                            .substringAfter(":")
                            .replace('-', ' ')
                            .replaceFirstChar { c -> c.uppercase() }
                            .take(50)
                            .ifBlank { "FMCG" }
                    } else "FMCG"

                    val fullName = if (brand.isNotBlank() && !rawName.contains(brand, ignoreCase = true)) {
                        "$brand $rawName".take(120)
                    } else rawName.take(120)
                    val unit = inferUnit(qty)
                    val sku = "SKU-${barcode.takeLast(6).uppercase()}"
                    val skc = RetailDomainLogic.generateSkcCode(category, barcode, sku)

                    BarcodeLookupResult(
                        barcode = barcode.take(40),
                        name = fullName,
                        sku = sku,
                        skcCode = skc,
                        category = category,
                        unit = unit,
                        variantLabel = qty.take(60),
                        suggestedCost = 0.0,
                        suggestedPrice = 0.0,
                        gstPercent = defaultGst,
                        brand = brand,
                        sourceLabel = "OpenFoodFacts",
                        alreadyInCatalog = false
                    )
                }
            }.getOrNull()
        }

    private suspend fun fetchFromUpcItemDb(barcode: String, defaultGst: Double): BarcodeLookupResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(barcode, "UTF-8")
                val req = Request.Builder()
                    .url("https://api.upcitemdb.com/prod/trial/lookup?upc=$encoded")
                    .header("User-Agent", "SANTRIX-Android/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@runCatching null
                    val root = JSONObject(body)
                    val items = root.optJSONArray("items") ?: return@runCatching null
                    if (items.length() == 0) return@runCatching null
                    val item = items.getJSONObject(0)
                    val title = item.optString("title").trim()
                    if (title.isBlank()) return@runCatching null
                    val brand = item.optString("brand").trim()
                    val category = item.optString("category")
                        .substringAfterLast(">")
                        .trim()
                        .ifBlank { "General" }
                        .take(50)
                    val highPrice = item.optDouble("highest_recorded_price", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
                    val lowPrice = item.optDouble("lowest_recorded_price", 0.0).takeIf { !it.isNaN() && it > 0.0 } ?: highPrice
                    val sku = "SKU-${barcode.takeLast(6).uppercase()}"
                    val skc = RetailDomainLogic.generateSkcCode(category, barcode, sku)

                    BarcodeLookupResult(
                        barcode = barcode.take(40),
                        name = title.take(120),
                        sku = sku,
                        skcCode = skc,
                        category = category,
                        unit = "pcs",
                        variantLabel = brand.take(60),
                        suggestedCost = if (lowPrice > 0.0) kotlin.math.round(lowPrice * 0.8 * 100.0) / 100.0 else 0.0,
                        suggestedPrice = kotlin.math.round(highPrice * 100.0) / 100.0,
                        gstPercent = defaultGst,
                        brand = brand,
                        sourceLabel = "UPCitemdb",
                        alreadyInCatalog = false
                    )
                }
            }.getOrNull()
        }

    private fun inferUnit(quantityStr: String): String {
        val lower = quantityStr.lowercase()
        return when {
            "ml" in lower || "l" in lower -> "bottle"
            "kg" in lower -> "kg"
            "g" in lower -> "pack"
            "tab" in lower || "cap" in lower -> "strip"
            else -> "pcs"
        }
    }

    private fun defaultCategoryForBusiness(type: BusinessType): String = when (type) {
        BusinessType.PHARMACY -> "Healthcare"
        BusinessType.TEXTILE -> "Apparel"
        BusinessType.ELECTRONICS -> "Electronics"
        BusinessType.BAKERY -> "Bakery"
        else -> "General"
    }
}
