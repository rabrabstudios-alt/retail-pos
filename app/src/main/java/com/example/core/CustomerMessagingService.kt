package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.model.Business
import com.example.model.DEFAULT_SMS_TEMPLATE
import com.example.model.DEFAULT_WHATSAPP_TEMPLATE
import com.example.model.MessageChannel
import com.example.model.MessageDeliveryStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class MessageDispatchResult(
    val status: MessageDeliveryStatus,
    val providerMessageId: String = "",
    val errorMessage: String = ""
)

object CustomerMessagingService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun formatBillMessage(
        template: String,
        customerName: String,
        shopName: String,
        shopPhone: String,
        billNumber: String,
        billDateEpochMs: Long,
        totalAmount: Double,
        paymentMethod: String,
        pointsEarned: Long,
        previousPoints: Long,
        totalPoints: Long
    ): String {
        val dateText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            .format(Date(if (billDateEpochMs > 0L) billDateEpochMs else System.currentTimeMillis()))
        val amountText = String.format(Locale.US, "%.2f", totalAmount)
        return template
            .replace("{{customer_name}}", customerName.ifBlank { "Valued Customer" })
            .replace("{{shop_name}}", shopName.ifBlank { "SANTRIX" })
            .replace("{{bill_number}}", billNumber)
            .replace("{{bill_date}}", dateText)
            .replace("{{total_amount}}", amountText)
            .replace("{{payment_method}}", paymentMethod)
            .replace("{{points_earned}}", pointsEarned.toString())
            .replace("{{previous_points}}", previousPoints.toString())
            .replace("{{total_points}}", totalPoints.toString())
            .replace("{{shop_phone}}", shopPhone.ifBlank { "Store Helpdesk" })
    }

    fun buildWhatsAppBillMessage(
        business: Business?,
        customerName: String,
        billNumber: String,
        billDateEpochMs: Long,
        totalAmount: Double,
        paymentMethod: String,
        pointsEarned: Long,
        previousPoints: Long,
        totalPoints: Long
    ): String {
        val tpl = business?.whatsappTemplateText?.takeIf { it.isNotBlank() } ?: DEFAULT_WHATSAPP_TEMPLATE
        return formatBillMessage(
            template = tpl,
            customerName = customerName,
            shopName = business?.name?.ifBlank { "SANTRIX" } ?: "SANTRIX",
            shopPhone = business?.phone.orEmpty(),
            billNumber = billNumber,
            billDateEpochMs = billDateEpochMs,
            totalAmount = totalAmount,
            paymentMethod = paymentMethod,
            pointsEarned = pointsEarned,
            previousPoints = previousPoints,
            totalPoints = totalPoints
        )
    }

    fun buildSmsBillMessage(
        business: Business?,
        customerName: String,
        billNumber: String,
        billDateEpochMs: Long,
        totalAmount: Double,
        paymentMethod: String,
        pointsEarned: Long,
        previousPoints: Long,
        totalPoints: Long
    ): String {
        val tpl = business?.smsTemplateText?.takeIf { it.isNotBlank() } ?: DEFAULT_SMS_TEMPLATE
        return formatBillMessage(
            template = tpl,
            customerName = customerName,
            shopName = business?.name?.ifBlank { "SANTRIX" } ?: "SANTRIX",
            shopPhone = business?.phone.orEmpty(),
            billNumber = billNumber,
            billDateEpochMs = billDateEpochMs,
            totalAmount = totalAmount,
            paymentMethod = paymentMethod,
            pointsEarned = pointsEarned,
            previousPoints = previousPoints,
            totalPoints = totalPoints
        )
    }

    fun buildOnlineOrderSmsMessage(
        business: Business?,
        customerName: String,
        orderNumber: String,
        statusLabel: String,
        totalAmount: Double,
        paymentMethodLabel: String
    ): String {
        val shopName = business?.name?.ifBlank { "SANTRIX" } ?: "SANTRIX"
        val shopPhone = business?.phone?.takeIf { it.isNotBlank() }?.let { " Helpdesk: $it" }.orEmpty()
        val amountText = String.format(Locale.US, "%.2f", totalAmount)
        return "Dear ${customerName.ifBlank { "Customer" }}, your $shopName order $orderNumber (Rs $amountText via $paymentMethodLabel) is now: $statusLabel.$shopPhone"
    }

    fun isValidRelayEndpoint(url: String): Boolean {
        val clean = url.trim()
        if (!clean.startsWith("https://") && !clean.startsWith("http://")) return false
        return runCatching {
            val host = java.net.URI(clean).host
            !host.isNullOrBlank()
        }.getOrDefault(false)
    }

    internal fun parseRelayResponse(httpCode: Int, rawBody: String): MessageDispatchResult {
        if (httpCode !in 200..299) {
            return MessageDispatchResult(
                status = MessageDeliveryStatus.FAILED,
                errorMessage = "Gateway HTTP $httpCode: ${rawBody.take(140)}"
            )
        }
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("{")) {
            val json = runCatching { JSONObject(trimmed) }.getOrNull()
            if (json != null) {
                val explicitFail = (json.has("return") && !json.optBoolean("return", true)) ||
                    (json.has("ok") && !json.optBoolean("ok", true)) ||
                    (json.has("success") && !json.optBoolean("success", true)) ||
                    json.optString("status").lowercase(Locale.US) in setOf("error", "failed", "rejected")
                val errDetail = json.optString("error")
                    .ifBlank { json.optString("message") }
                    .ifBlank { json.optString("detail") }
                if (explicitFail) {
                    return MessageDispatchResult(
                        status = MessageDeliveryStatus.FAILED,
                        errorMessage = errDetail.ifBlank { "SMS gateway rejected delivery request." }.take(180)
                    )
                }
                val parsedId = json.optString("messageId")
                    .ifBlank { json.optString("id") }
                    .ifBlank { json.optString("sid") }
                    .ifBlank { json.optString("request_id") }
                    .ifBlank { json.optString("requestId") }
                    .ifBlank { json.optJSONArray("messages")?.optJSONObject(0)?.optString("id").orEmpty() }
                    .ifBlank { json.optJSONObject("data")?.optString("id").orEmpty() }
                if (json.has("error") && errDetail.isNotBlank() && parsedId.isBlank()) {
                    return MessageDispatchResult(
                        status = MessageDeliveryStatus.FAILED,
                        errorMessage = errDetail.take(180)
                    )
                }
                return MessageDispatchResult(
                    status = MessageDeliveryStatus.SENT,
                    providerMessageId = parsedId.ifBlank { "HTTP_$httpCode" }
                )
            }
        }
        return MessageDispatchResult(
            status = MessageDeliveryStatus.SENT,
            providerMessageId = "HTTP_$httpCode"
        )
    }

    suspend fun dispatchViaRelayApi(
        relayUrl: String,
        channel: MessageChannel,
        customerPhone: String,
        customerName: String,
        invoiceNumber: String,
        messageBody: String,
        consentVerified: Boolean,
        templateKind: String = "INVOICE",
        shopName: String = "",
        senderId: String = ""
    ): MessageDispatchResult = withContext(Dispatchers.IO) {
        if (!consentVerified) {
            return@withContext MessageDispatchResult(
                status = MessageDeliveryStatus.FAILED,
                errorMessage = "Customer has opted out of ${channel.label} messages."
            )
        }
        val cleanPhone = normalizePhoneForApi(customerPhone)
        if (cleanPhone.length < 8) {
            return@withContext MessageDispatchResult(
                status = MessageDeliveryStatus.FAILED,
                errorMessage = "Valid customer mobile number required."
            )
        }
        val cleanUrl = relayUrl.trim()
        if (!isValidRelayEndpoint(cleanUrl)) {
            return@withContext MessageDispatchResult(
                status = MessageDeliveryStatus.FAILED,
                errorMessage = "${channel.label} Gateway relay URL is not configured in Message Settings."
            )
        }
        runCatching {
            val payload = JSONObject().apply {
                put("channel", channel.name)
                put("to", cleanPhone)
                put("customerName", customerName)
                put("invoiceNumber", invoiceNumber)
                put("message", messageBody)
                put("templateKind", templateKind)
                if (shopName.isNotBlank()) put("shopName", shopName.trim())
                if (senderId.isNotBlank()) put("senderId", senderId.trim())
            }.toString()
            val req = Request.Builder()
                .url(cleanUrl)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty()
                parseRelayResponse(resp.code, rawBody)
            }
        }.getOrElse { err ->
            MessageDispatchResult(
                status = MessageDeliveryStatus.FAILED,
                errorMessage = err.localizedMessage ?: "Network relay request failed"
            )
        }
    }

    fun openWhatsAppChatIntent(context: Context, phone: String, messageBody: String): Boolean {
        val digits = normalizePhoneForWa(phone)
        val encoded = URLEncoder.encode(messageBody, "UTF-8")
        val uri = if (digits.length >= 8) {
            Uri.parse("https://wa.me/$digits?text=$encoded")
        } else {
            null
        }
        return if (uri != null) {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                openGenericTextShare(context, messageBody, "Share via WhatsApp")
            }
        } else {
            openGenericTextShare(context, messageBody, "Share via WhatsApp")
        }
    }

    fun openSmsComposerIntent(context: Context, phone: String, messageBody: String): Boolean {
        val cleanPhone = phone.trim().replace(Regex("[^0-9+]"), "")
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanPhone")).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
            true
        } else {
            openGenericTextShare(context, messageBody, "Send SMS")
        }
    }

    private fun openGenericTextShare(context: Context, text: String, title: String): Boolean {
        return runCatching {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(share, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        }.getOrDefault(false)
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun normalizePhoneForApi(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "91$digits"
            else -> digits
        }
    }

    private fun normalizePhoneForWa(raw: String): String = normalizePhoneForApi(raw)
}
