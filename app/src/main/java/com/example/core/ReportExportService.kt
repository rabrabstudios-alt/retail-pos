package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.Business
import com.example.model.Invoice
import com.example.model.LedgerEntry
import com.example.model.Product
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExportService {

    fun buildUtf8BomCsv(headers: List<String>, rows: List<List<String>>): String {
        val sb = StringBuilder("\uFEFF")
        sb.append(headers.joinToString(",") { escapeCsv(it) }).append('\n')
        for (row in rows) {
            sb.append(row.joinToString(",") { escapeCsv(it) }).append('\n')
        }
        return sb.toString()
    }

    private fun escapeCsv(cell: String): String {
        val needsQuote = cell.contains(',') || cell.contains('"') || cell.contains('\n') || cell.contains('\r')
        val clean = cell.replace("\"", "\"\"")
        return if (needsQuote) "\"$clean\"" else clean
    }

    fun buildProductsAgeingCsv(business: Business?, products: List<Product>): String {
        val now = System.currentTimeMillis()
        val headers = listOf("SKU", "Name", "Category", "Bin", "Stock", "Reserved", "Cost", "SellPrice", "GST%", "Batch", "AgeDays", "ExpiryEpochMs")
        val rows = products.map { p ->
            val ageDays = p.createdAt?.toDate()?.let { ((now - it.time) / 86_400_000L).coerceAtLeast(0L) } ?: 0L
            listOf(
                p.sku, p.name, p.category, p.binLocation,
                p.stockQty.toString(), p.reservedQty.toString(),
                p.costPrice.toString(), p.sellingPrice.toString(), p.gstPercent.toString(),
                p.batchNumber, ageDays.toString(), p.expiryEpochMs.toString()
            )
        }
        return buildUtf8BomCsv(headers, rows)
    }

    fun buildFinancialLedgerCsv(ledger: List<LedgerEntry>): String {
        val headers = listOf("Account", "EntryType", "Category", "Amount", "Reference", "Description", "Reconciled")
        val rows = ledger.map { e ->
            listOf(
                e.accountEnum().label,
                e.entryEnum().name,
                e.category,
                e.amount.toString(),
                e.reference,
                e.description,
                if (e.reconciled) "YES" else "NO"
            )
        }
        return buildUtf8BomCsv(headers, rows)
    }

    fun buildInvoicesCsv(invoices: List<Invoice>): String {
        val headers = listOf("InvoiceNumber", "DocKind", "Status", "Counter", "Customer", "Payment", "Subtotal", "GST", "Discount", "Total")
        val rows = invoices.map { i ->
            listOf(
                i.invoiceNumber, i.docKind, i.status, i.counterName, i.customerName,
                i.paymentMethod, i.subtotal.toString(), i.gstAmount.toString(), i.discountAmount.toString(), i.totalAmount.toString()
            )
        }
        return buildUtf8BomCsv(headers, rows)
    }

    fun writeAndShareTextFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content, Charsets.UTF_8)
        shareFile(context, file, mimeType, chooserTitle)
        file
    }

    fun generateAndSharePdf(
        context: Context,
        fileName: String,
        title: String,
        subtitle: String,
        lines: List<String>,
        chooserTitle: String
    ): Result<File> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f

        val titlePaint = Paint().apply {
            color = Color.rgb(11, 59, 54)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.MONOSPACE
        }
        val dividerPaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = 52f

        fun drawHeader() {
            canvas.drawText(title, margin, y, titlePaint)
            y += 18f
            canvas.drawText(subtitle, margin, y, subPaint)
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
            y += 20f
        }

        drawHeader()
        for (rawLine in lines) {
            val chunks = rawLine.chunked(78).ifEmpty { listOf("") }
            for (chunk in chunks) {
                if (y > pageHeight - 48f) {
                    pdf.finishPage(page)
                    pageNum += 1
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    page = pdf.startPage(pageInfo)
                    canvas = page.canvas
                    y = 52f
                    drawHeader()
                }
                canvas.drawText(chunk, margin, y, bodyPaint)
                y += 16f
            }
        }
        pdf.finishPage(page)

        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()

        shareFile(context, file, "application/pdf", chooserTitle)
        file
    }

    fun buildInvoicePdfLines(invoice: Invoice, business: Business?): List<String> {
        val curr = business?.currencySymbol ?: "Rs."
        val dateStr = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
            .format(invoice.createdAt?.toDate() ?: Date())
        val lines = mutableListOf(
            "Document : ${invoice.invoiceNumber} (${invoice.docKind})",
            "Template : ${business?.templateEnum()?.label ?: "Premium Invoice"}",
            "Date     : $dateStr",
            "Counter  : ${invoice.counterName}",
            "Customer : ${invoice.customerName.ifBlank { "Walk-in" }}",
            "GSTIN    : ${business?.gstin?.ifBlank { "Unregistered" } ?: "N/A"}",
            "------------------------------------------------------------------------",
            "ITEM                                     QTY     RATE      GST    TOTAL"
        )
        invoice.parsedItems().forEach { item ->
            val name = item.name.take(36).padEnd(37)
            val qty = String.format(Locale.US, "%6.2f", item.qty)
            val rate = String.format(Locale.US, "%8.2f", item.unitPrice)
            val gst = String.format(Locale.US, "%6.1f%%", item.gstPercent)
            val tot = String.format(Locale.US, "%9.2f", item.lineTotal)
            lines.add("$name $qty $rate $gst $tot")
        }
        lines.add("------------------------------------------------------------------------")
        lines.add(String.format(Locale.US, "Subtotal : %s %.2f", curr, invoice.subtotal))
        lines.add(String.format(Locale.US, "CGST     : %s %.2f", curr, invoice.gstAmount / 2.0))
        lines.add(String.format(Locale.US, "SGST     : %s %.2f", curr, invoice.gstAmount / 2.0))
        if (invoice.discountAmount > 0.0) {
            lines.add(String.format(Locale.US, "Discount : -%s %.2f", curr, invoice.discountAmount))
        }
        lines.add(String.format(Locale.US, "TOTAL    : %s %.2f", curr, invoice.totalAmount))
        if (invoice.depositPaid > 0.0) {
            lines.add(String.format(Locale.US, "Deposit  : %s %.2f (Bal: %s %.2f)", curr, invoice.depositPaid, curr, (invoice.totalAmount - invoice.depositPaid).coerceAtLeast(0.0)))
        }
        lines.add("Payment  : ${invoice.paymentMethod} | Status: ${invoice.status}")
        lines.add("Verify   : RF-${invoice.id.take(10).uppercase()}-${invoice.invoiceNumber}")
        return lines
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
