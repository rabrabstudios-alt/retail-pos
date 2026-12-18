package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.Business
import com.example.model.DEFAULT_UPI_ID
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.InvoiceStatus
import com.example.model.InvoiceTemplate
import com.example.model.PrintPaperSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object InvoicePdfPrinter {

    private data class Palette(
        val headerBg: Int,
        val headerText: Int,
        val accent: Int,
        val tableHeaderBg: Int,
        val tableHeaderText: Int,
        val totalBoxBg: Int,
        val totalBoxText: Int,
        val border: Int,
        val subtleBg: Int
    )

    private fun paletteFor(template: InvoiceTemplate): Palette = when (template) {
        InvoiceTemplate.PREMIUM_GREEN_ORANGE -> Palette(
            headerBg = Color.rgb(20, 83, 45),
            headerText = Color.WHITE,
            accent = Color.rgb(249, 115, 22),
            tableHeaderBg = Color.rgb(22, 163, 74),
            tableHeaderText = Color.WHITE,
            totalBoxBg = Color.rgb(20, 83, 45),
            totalBoxText = Color.WHITE,
            border = Color.rgb(209, 221, 214),
            subtleBg = Color.rgb(240, 253, 244)
        )
        InvoiceTemplate.MODERN_MINIMAL -> Palette(
            headerBg = Color.rgb(248, 250, 249),
            headerText = Color.rgb(17, 24, 39),
            accent = Color.rgb(22, 163, 74),
            tableHeaderBg = Color.rgb(17, 24, 39),
            tableHeaderText = Color.WHITE,
            totalBoxBg = Color.rgb(243, 244, 246),
            totalBoxText = Color.rgb(17, 24, 39),
            border = Color.rgb(209, 213, 219),
            subtleBg = Color.rgb(249, 250, 251)
        )
        InvoiceTemplate.THERMAL_COMPACT -> Palette(
            headerBg = Color.WHITE,
            headerText = Color.BLACK,
            accent = Color.BLACK,
            tableHeaderBg = Color.rgb(229, 231, 235),
            tableHeaderText = Color.BLACK,
            totalBoxBg = Color.rgb(243, 244, 246),
            totalBoxText = Color.BLACK,
            border = Color.rgb(156, 163, 175),
            subtleBg = Color.WHITE
        )
    }

    suspend fun generateInvoicePdfFile(
        context: Context,
        invoice: Invoice,
        business: Business?,
        template: InvoiceTemplate,
        paperSize: PrintPaperSize
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeNum = invoice.invoiceNumber.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            val file = File(dir, "SANTRIX_${safeNum}_${paperSize.name}.pdf")
            val pdfBytes = buildPdfBytes(context, invoice, business, template, paperSize)
            FileOutputStream(file).use { it.write(pdfBytes) }
            file
        }
    }

    suspend fun writeInvoicePdfToUri(
        context: Context,
        uri: Uri,
        invoice: Invoice,
        business: Business?,
        template: InvoiceTemplate,
        paperSize: PrintPaperSize
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pdfBytes = buildPdfBytes(context, invoice, business, template, paperSize)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(pdfBytes)
                out.flush()
            } ?: throw IllegalStateException("Unable to open destination output stream.")
            Unit
        }
    }

    fun buildPdfBytes(
        context: Context?,
        invoice: Invoice,
        business: Business?,
        template: InvoiceTemplate,
        paperSize: PrintPaperSize
    ): ByteArray {
        val logoBitmap = context?.let {
            runCatching { BitmapFactory.decodeResource(it.resources, R.drawable.img_santrix_lockup) }.getOrNull()
        }
        val upiQrBitmap = context?.let {
            val useOfficial = business?.effectiveUpiId()?.equals(DEFAULT_UPI_ID, ignoreCase = true) ?: true
            if (useOfficial) {
                runCatching { BitmapFactory.decodeResource(it.resources, R.drawable.img_upi_qr_siva) }.getOrNull()
            } else null
        }
        val pdf = PdfDocument()
        try {
            if (paperSize == PrintPaperSize.A4) {
                renderA4Invoice(pdf, invoice, business, template, logoBitmap, upiQrBitmap)
            } else {
                renderThermalInvoice(pdf, invoice, business, paperSize, logoBitmap, upiQrBitmap)
            }
            val bos = ByteArrayOutputStream()
            pdf.writeTo(bos)
            return bos.toByteArray()
        } finally {
            pdf.close()
        }
    }

    private fun renderA4Invoice(
        pdf: PdfDocument,
        invoice: Invoice,
        business: Business?,
        template: InvoiceTemplate,
        logo: Bitmap?,
        upiQr: Bitmap?
    ) {
        val w = PrintPaperSize.A4.widthPt
        val h = PrintPaperSize.A4.heightPt
        val margin = 32f
        val contentWidth = w - margin * 2
        val pal = paletteFor(template)
        val curr = business?.currencySymbol?.ifBlank { "₹" } ?: "₹"
        val shopName = business?.name?.ifBlank { "SANTRIX" } ?: "SANTRIX"
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            .format(invoice.createdAt?.toDate() ?: Date())
        val items = invoice.parsedItems()

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, pageNum).create())
        var canvas = page.canvas

        val bgPaint = Paint().apply { color = pal.headerBg; style = Paint.Style.FILL }
        val accentPaint = Paint().apply { color = pal.accent; style = Paint.Style.FILL }
        val borderPaint = Paint().apply { color = pal.border; style = Paint.Style.STROKE; strokeWidth = 1f }
        val subtlePaint = Paint().apply { color = pal.subtleBg; style = Paint.Style.FILL }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.headerText
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (template == InvoiceTemplate.PREMIUM_GREEN_ORANGE) Color.rgb(220, 252, 231) else Color.rgb(75, 85, 99)
            textSize = 9.5f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(17, 24, 39)
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 41, 55)
            textSize = 9.5f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(107, 114, 128)
            textSize = 8.5f
        }
        val rightPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }

        // Top Header Band
        val headerRect = RectF(margin, 28f, w - margin, 116f)
        canvas.drawRoundRect(headerRect, 10f, 10f, bgPaint)
        if (template == InvoiceTemplate.MODERN_MINIMAL) {
            canvas.drawRoundRect(headerRect, 10f, 10f, borderPaint)
        }
        canvas.drawRect(margin, 112f, w - margin, 116f, accentPaint)

        var leftX = margin + 14f
        if (logo != null) {
            val logoBoxW = 108f
            val logoBoxH = 52f
            val logoTop = 39f
            val logoBg = RectF(leftX, logoTop, leftX + logoBoxW, logoTop + logoBoxH)
            canvas.drawRoundRect(logoBg, 8f, 8f, Paint().apply { color = Color.WHITE; style = Paint.Style.FILL })
            val aspect = logo.width.toFloat() / logo.height.toFloat().coerceAtLeast(1f)
            val maxW = logoBoxW - 6f
            val maxH = logoBoxH - 6f
            var drawW = maxW
            var drawH = drawW / aspect
            if (drawH > maxH) {
                drawH = maxH
                drawW = drawH * aspect
            }
            val dx = leftX + (logoBoxW - drawW) / 2f
            val dy = logoTop + (logoBoxH - drawH) / 2f
            val logoDest = RectF(dx, dy, dx + drawW, dy + drawH)
            canvas.drawBitmap(logo, null, logoDest, null)
            leftX += logoBoxW + 12f
        }
        canvas.drawText("SANTRIX  •  ${shopName.uppercase()}", leftX, 54f, titlePaint)
        canvas.drawText(
            business?.address?.ifBlank { "Retail Billing Counter" } ?: "Retail Billing Counter",
            leftX, 70f, headerSubPaint
        )
        canvas.drawText(
            "Tel: ${business?.phone?.ifBlank { "N/A" } ?: "N/A"}   |   GSTIN: ${business?.gstin?.ifBlank { "Unregistered" } ?: "Unregistered"}",
            leftX, 85f, headerSubPaint
        )

        val invBadgePaint = Paint(titlePaint).apply {
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
        }
        val invSubRight = Paint(headerSubPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("TAX INVOICE", w - margin - 14f, 50f, invBadgePaint)
        canvas.drawText(invoice.invoiceNumber, w - margin - 14f, 66f, invBadgePaint)
        canvas.drawText(dateStr, w - margin - 14f, 82f, invSubRight)
        canvas.drawText("Cashier: ${invoice.cashierName.ifBlank { invoice.counterName }}", w - margin - 14f, 97f, invSubRight)

        // Customer & Billing Meta Strip
        var y = 130f
        val infoBox = RectF(margin, y, w - margin, y + 60f)
        canvas.drawRoundRect(infoBox, 8f, 8f, subtlePaint)
        canvas.drawRoundRect(infoBox, 8f, 8f, borderPaint)

        canvas.drawText("CUSTOMER DETAILS", margin + 12f, y + 16f, mutedPaint)
        canvas.drawText(invoice.customerName.ifBlank { "Walk-in Customer" }, margin + 12f, y + 31f, boldPaint)
        val custPhone = invoice.customerPhone.ifBlank { "Not provided" }
        val custIdLabel = invoice.customerId.take(10).ifBlank { "WALK-IN" }
        canvas.drawText("Mobile: $custPhone  |  ID: $custIdLabel", margin + 12f, y + 46f, bodyPaint)

        val membership = invoice.customerMembership.ifBlank { "Standard" }
        canvas.drawText("LOYALTY & COUNTER", w / 2f + 10f, y + 16f, mutedPaint)
        canvas.drawText("Status: $membership  |  Points Bal: ${invoice.loyaltyNewPoints} pts", w / 2f + 10f, y + 31f, boldPaint)
        canvas.drawText("Counter: ${invoice.counterName}  |  Payment: ${invoice.paymentMethod}", w / 2f + 10f, y + 46f, bodyPaint)

        y += 74f

        // Table columns: Sl, Item, Cat, Qty, Rate, Disc, GST, Total
        val colX = floatArrayOf(
            margin + 6f,       // Sl
            margin + 30f,      // Product
            margin + 205f,     // Category
            margin + 295f,     // Qty (Right)
            margin + 350f,     // Rate (Right)
            margin + 405f,     // Disc (Right)
            margin + 455f,     // GST (Right)
            w - margin - 6f    // Total (Right)
        )

        fun drawTableHeader(atY: Float): Float {
            val thRect = RectF(margin, atY, w - margin, atY + 24f)
            canvas.drawRoundRect(thRect, 5f, 5f, Paint().apply { color = pal.tableHeaderBg; style = Paint.Style.FILL })
            val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = pal.tableHeaderText
                textSize = 8.8f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
            val textY = atY + 15.5f
            canvas.drawText("#", colX[0], textY, thPaint)
            canvas.drawText("Product Name", colX[1], textY, thPaint)
            canvas.drawText("Category", colX[2], textY, thPaint)
            canvas.drawText("Qty", colX[3], textY, thRight)
            canvas.drawText("Rate", colX[4], textY, thRight)
            canvas.drawText("Disc", colX[5], textY, thRight)
            canvas.drawText("GST%", colX[6], textY, thRight)
            canvas.drawText("Total", colX[7], textY, thRight)
            return atY + 28f
        }

        y = drawTableHeader(y)
        val rowH = 22f
        items.forEachIndexed { idx, item ->
            if (y > h - 190f) {
                pdf.finishPage(page)
                pageNum += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, pageNum).create())
                canvas = page.canvas
                y = 36f
                y = drawTableHeader(y)
            }
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y - 3f, w - margin, y + rowH - 3f, subtlePaint)
            }
            val textY = y + 12f
            canvas.drawText("${idx + 1}", colX[0], textY, mutedPaint)
            canvas.drawText(item.name.take(30), colX[1], textY, boldPaint)
            canvas.drawText(item.category.ifBlank { "Retail" }.take(14), colX[2], textY, mutedPaint)
            canvas.drawText(formatQty(item.qty), colX[3], textY, rightPaint)
            canvas.drawText(formatAmt(item.unitPrice), colX[4], textY, rightPaint)
            canvas.drawText(if (item.discountAmount > 0.0) formatAmt(item.discountAmount) else "-", colX[5], textY, rightPaint)
            canvas.drawText("${formatQty(item.gstPercent)}%", colX[6], textY, rightPaint)
            canvas.drawText(formatAmt(item.lineTotal), colX[7], textY, rightBoldPaint)
            canvas.drawLine(margin, y + rowH - 3f, w - margin, y + rowH - 3f, borderPaint)
            y += rowH
        }

        if (y > h - 185f) {
            pdf.finishPage(page)
            pageNum += 1
            page = pdf.startPage(PdfDocument.PageInfo.Builder(w, h, pageNum).create())
            canvas = page.canvas
            y = 40f
        } else {
            y += 14f
        }

        // Bottom Left: Loyalty Points + Payment Details; Bottom Right: Financial Summary
        val summaryLeftX = margin + contentWidth * 0.50f
        val leftBox = RectF(margin, y, summaryLeftX - 12f, y + 120f)
        canvas.drawRoundRect(leftBox, 8f, 8f, subtlePaint)
        canvas.drawRoundRect(leftBox, 8f, 8f, borderPaint)

        var ly = y + 18f
        canvas.drawText("LOYALTY & PAYMENT BREAKDOWN", margin + 12f, ly, boldPaint)
        ly += 16f
        canvas.drawText("Previous Points: ${invoice.loyaltyPrevPoints} pts", margin + 12f, ly, bodyPaint)
        ly += 14f
        canvas.drawText("Earned Today: +${invoice.loyaltyPointsEarned} pts   |   Redeemed: -${invoice.loyaltyPointsRedeemed} pts", margin + 12f, ly, bodyPaint)
        ly += 14f
        canvas.drawText("New Points Balance: ${invoice.loyaltyNewPoints} pts", margin + 12f, ly, boldPaint)
        ly += 18f
        val paidAmt = when {
            invoice.amountPaid > 0.0 -> invoice.amountPaid
            invoice.statusEnum() == InvoiceStatus.PAID && invoice.balanceAmount <= 0.001 -> invoice.totalAmount
            else -> 0.0
        }
        canvas.drawText("Payment Mode: ${invoice.paymentMethod}  (${invoice.status})", margin + 12f, ly, bodyPaint)
        ly += 14f
        canvas.drawText("Amount Paid: $curr${formatAmt(paidAmt)}   |   Balance: $curr${formatAmt(invoice.balanceAmount)}", margin + 12f, ly, boldPaint)

        val rightBox = RectF(summaryLeftX, y, w - margin, y + 132f)
        canvas.drawRoundRect(rightBox, 8f, 8f, Paint().apply { color = Color.WHITE; style = Paint.Style.FILL })
        canvas.drawRoundRect(rightBox, 8f, 8f, borderPaint)

        var sy = y + 18f
        val labelX = summaryLeftX + 12f
        val valX = w - margin - 12f

        fun drawSummaryRow(label: String, value: String, bold: Boolean = false) {
            canvas.drawText(label, labelX, sy, if (bold) boldPaint else bodyPaint)
            canvas.drawText(value, valX, sy, if (bold) rightBoldPaint else rightPaint)
            sy += 15f
        }

        drawSummaryRow("Subtotal", "$curr${formatAmt(invoice.subtotal)}")
        if (invoice.itemDiscountTotal > 0.0) {
            drawSummaryRow("Item-wise Discount", "-$curr${formatAmt(invoice.itemDiscountTotal)}")
        }
        val overallDisc = if (invoice.overallDiscountAmount > 0.0) invoice.overallDiscountAmount else max(0.0, invoice.discountAmount - invoice.itemDiscountTotal)
        if (overallDisc > 0.0) {
            drawSummaryRow("Overall / Loyalty Disc", "-$curr${formatAmt(overallDisc)}")
        }
        drawSummaryRow("GST / Tax (CGST+SGST)", "$curr${formatAmt(invoice.gstAmount)}")
        if (kotlin.math.abs(invoice.roundOffAmount) >= 0.005) {
            val sign = if (invoice.roundOffAmount >= 0) "+" else "-"
            drawSummaryRow("Round-Off", "$sign$curr${formatAmt(kotlin.math.abs(invoice.roundOffAmount))}")
        }

        val totalStrip = RectF(summaryLeftX + 6f, sy - 6f, w - margin - 6f, sy + 24f)
        canvas.drawRoundRect(totalStrip, 6f, 6f, Paint().apply { color = pal.totalBoxBg; style = Paint.Style.FILL })
        val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pal.totalBoxText
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val grandValPaint = Paint(grandLabelPaint).apply { textAlign = Paint.Align.RIGHT; textSize = 13.5f }
        canvas.drawText("GRAND TOTAL", summaryLeftX + 14f, sy + 13f, grandLabelPaint)
        canvas.drawText("$curr${formatAmt(invoice.totalAmount)}", valX - 4f, sy + 14f, grandValPaint)

        val storeUpiId = business?.effectiveUpiId() ?: DEFAULT_UPI_ID
        val storeUpiPayee = business?.effectiveUpiPayeeName() ?: com.example.model.DEFAULT_UPI_PAYEE
        val upiY = y + 138f
        if (upiY + 86f < h - 36f) {
            val qrBox = RectF(margin, upiY, w - margin, upiY + 84f)
            canvas.drawRoundRect(qrBox, 8f, 8f, subtlePaint)
            canvas.drawRoundRect(qrBox, 8f, 8f, borderPaint)
            var tx = margin + 12f
            if (upiQr != null) {
                val qrDest = RectF(margin + 10f, upiY + 6f, margin + 62f, upiY + 78f)
                canvas.drawBitmap(upiQr, null, qrDest, null)
                tx += 64f
            }
            canvas.drawText("SCAN & PAY WITH ANY UPI APP", tx, upiY + 26f, boldPaint)
            canvas.drawText("Payee: $storeUpiPayee   •   UPI ID: $storeUpiId", tx, upiY + 44f, bodyPaint)
            canvas.drawText("Ref: ${invoice.invoiceNumber}   •   Amount: $curr${formatAmt(invoice.totalAmount)}", tx, upiY + 60f, mutedPaint)
        }

        // Footer
        val footerPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(
            "Thank you for shopping with SANTRIX • ${shopName} • Invoice Ref: ${invoice.invoiceNumber}",
            w / 2f, h - 26f, footerPaint
        )

        pdf.finishPage(page)
    }

    private fun renderThermalInvoice(
        pdf: PdfDocument,
        invoice: Invoice,
        business: Business?,
        paperSize: PrintPaperSize,
        logo: Bitmap?,
        upiQr: Bitmap?
    ) {
        val w = paperSize.widthPt
        val is58 = paperSize == PrintPaperSize.THERMAL_58MM
        val margin = if (is58) 8f else 11f
        val items = invoice.parsedItems()
        val estHeight = (540 + items.size * 34 +
            (if (upiQr != null) 140 else 0) +
            (if (invoice.customerId.isNotBlank()) 65 else 0) +
            (if (invoice.discountAmount > 0.0) 20 else 0)).coerceAtLeast(640)
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(w, estHeight, 1).create())
        val canvas = page.canvas

        val curr = business?.currencySymbol?.ifBlank { "Rs." } ?: "Rs."
        val shopName = business?.name?.ifBlank { "SANTRIX" } ?: "SANTRIX"
        val dateStr = SimpleDateFormat("dd/MM/yy hh:mm a", Locale.getDefault())
            .format(invoice.createdAt?.toDate() ?: Date())

        val centerBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (is58) 10.5f else 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val centerSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = if (is58) 7f else 8f
            textAlign = Paint.Align.CENTER
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = if (is58) 7.5f else 8.5f
        }
        val boldPaint = Paint(textPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(textPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
        val dashPaint = Paint().apply {
            color = Color.DKGRAY
            strokeWidth = 0.8f
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }

        var y = 16f
        if (logo != null) {
            val aspect = logo.width.toFloat() / logo.height.toFloat().coerceAtLeast(1f)
            val drawW = if (is58) 88f else 112f
            val drawH = drawW / aspect
            val cx = w / 2f
            canvas.drawBitmap(logo, null, RectF(cx - drawW / 2f, y, cx + drawW / 2f, y + drawH), null)
            y += drawH + 10f
        }
        canvas.drawText("SANTRIX • $shopName", w / 2f, y, centerBold)
        y += 11f
        if (!business?.address.isNullOrBlank()) {
            canvas.drawText(business.address.take(if (is58) 28 else 38), w / 2f, y, centerSmall)
            y += 9f
        }
        canvas.drawText("Ph: ${business?.phone?.ifBlank { "-" } ?: "-"} | GSTIN: ${business?.gstin?.ifBlank { "N/A" } ?: "N/A"}", w / 2f, y, centerSmall)
        y += 8f
        canvas.drawLine(margin, y, w - margin, y, dashPaint)
        y += 11f

        canvas.drawText("Bill: ${invoice.invoiceNumber}", margin, y, boldPaint)
        canvas.drawText(dateStr, w - margin, y, rightPaint)
        y += 10f
        canvas.drawText("Cust: ${invoice.customerName.ifBlank { "Walk-in" }.take(20)}", margin, y, textPaint)
        canvas.drawText(invoice.customerPhone.take(14), w - margin, y, rightPaint)
        y += 10f
        canvas.drawText("Cashier: ${invoice.cashierName.ifBlank { invoice.counterName }.take(18)}", margin, y, textPaint)
        canvas.drawText(invoice.paymentMethod, w - margin, y, rightBold)
        y += 7f
        canvas.drawLine(margin, y, w - margin, y, dashPaint)
        y += 11f

        canvas.drawText("ITEM", margin, y, boldPaint)
        canvas.drawText("QTY x RATE", w * 0.65f, y, rightBold)
        canvas.drawText("AMT", w - margin, y, rightBold)
        y += 6f
        canvas.drawLine(margin, y, w - margin, y, dashPaint)
        y += 11f

        items.forEach { item ->
            canvas.drawText(item.name.take(if (is58) 24 else 32), margin, y, boldPaint)
            y += 10f
            val meta = "${formatQty(item.qty)} x ${formatAmt(item.unitPrice)}" +
                (if (item.discountAmount > 0.0) " -${formatAmt(item.discountAmount)}" else "") +
                " (${formatQty(item.gstPercent)}%)"
            canvas.drawText(meta, margin + 4f, y, textPaint)
            canvas.drawText(formatAmt(item.lineTotal), w - margin, y, rightBold)
            y += 12f
        }

        canvas.drawLine(margin, y - 3f, w - margin, y - 3f, dashPaint)
        y += 9f
        fun tRow(k: String, v: String, bold: Boolean = false) {
            canvas.drawText(k, margin, y, if (bold) boldPaint else textPaint)
            canvas.drawText(v, w - margin, y, if (bold) rightBold else rightPaint)
            y += 11f
        }
        tRow("Subtotal", "$curr${formatAmt(invoice.subtotal)}")
        if (invoice.discountAmount > 0.0) tRow("Discount", "-$curr${formatAmt(invoice.discountAmount)}")
        tRow("GST Tax", "$curr${formatAmt(invoice.gstAmount)}")
        if (kotlin.math.abs(invoice.roundOffAmount) >= 0.005) {
            val s = if (invoice.roundOffAmount >= 0) "+" else "-"
            tRow("Round-Off", "$s$curr${formatAmt(kotlin.math.abs(invoice.roundOffAmount))}")
        }
        y += 2f
        canvas.drawLine(margin, y - 6f, w - margin, y - 6f, dashPaint)
        val totalP = Paint(boldPaint).apply { textSize = if (is58) 10f else 11.5f }
        val totalR = Paint(totalP).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("TOTAL", margin, y + 4f, totalP)
        canvas.drawText("$curr${formatAmt(invoice.totalAmount)}", w - margin, y + 4f, totalR)
        y += 16f

        if (invoice.customerId.isNotBlank()) {
            canvas.drawLine(margin, y - 4f, w - margin, y - 4f, dashPaint)
            y += 8f
            tRow("Prev Points", "${invoice.loyaltyPrevPoints} pts")
            tRow("Earned / Used", "+${invoice.loyaltyPointsEarned} / -${invoice.loyaltyPointsRedeemed}")
            tRow("Total Points", "${invoice.loyaltyNewPoints} pts", bold = true)
        }
        y += 6f
        val storeUpiId = business?.effectiveUpiId() ?: DEFAULT_UPI_ID
        val storeUpiPayee = business?.effectiveUpiPayeeName() ?: com.example.model.DEFAULT_UPI_PAYEE
        canvas.drawLine(margin, y, w - margin, y, dashPaint)
        y += 10f
        canvas.drawText("UPI: $storeUpiPayee ($storeUpiId)", w / 2f, y, centerSmall)
        y += 6f
        if (upiQr != null) {
            val qrW = if (is58) 64f else 82f
            val qrH = if (is58) 88f else 112f
            val cx = w / 2f
            canvas.drawBitmap(upiQr, null, RectF(cx - qrW / 2f, y, cx + qrW / 2f, y + qrH), null)
            y += qrH + 10f
        } else {
            y += 6f
        }
        canvas.drawText("Thank you! Visit Again!", w / 2f, y, centerBold)
        pdf.finishPage(page)
    }

    fun printInvoice(
        context: Context,
        invoice: Invoice,
        business: Business?,
        template: InvoiceTemplate,
        paperSize: PrintPaperSize
    ) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val jobName = "SANTRIX_${invoice.invoiceNumber}_${paperSize.name}"
        val adapter = object : PrintDocumentAdapter() {
            private var cachedBytes: ByteArray? = null

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                cachedBytes = buildPdfBytes(context, invoice, business, template, paperSize)
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    val bytes = cachedBytes ?: buildPdfBytes(context, invoice, business, template, paperSize)
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(
                when (paperSize) {
                    PrintPaperSize.A4 -> PrintAttributes.MediaSize.ISO_A4
                    PrintPaperSize.THERMAL_80MM -> PrintAttributes.MediaSize("THERMAL_80MM", "80mm Thermal", 3150, 11000)
                    PrintPaperSize.THERMAL_58MM -> PrintAttributes.MediaSize("THERMAL_58MM", "58mm Thermal", 2280, 10000)
                }
            )
            .build()
        printManager.print(jobName, adapter, attrs)
    }

    fun sharePdfIntent(
        context: Context,
        file: File,
        chooserTitle: String,
        caption: String? = null,
        preferWhatsApp: Boolean = false
    ): Boolean {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            if (!caption.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (preferWhatsApp) {
            val waIntent = Intent(baseIntent).apply { setPackage("com.whatsapp") }
            if (waIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(waIntent)
                return true
            }
        }
        val chooser = Intent.createChooser(baseIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        return true
    }

    private fun formatAmt(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun formatQty(qty: Double): String =
        if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format(Locale.US, "%.2f", qty)
}
