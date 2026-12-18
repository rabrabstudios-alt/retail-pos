package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.CustomerMessagingService
import com.example.core.InvoicePdfPrinter
import com.example.model.BillCompletionResult
import com.example.model.Business
import com.example.model.CustomerMessageLog
import com.example.model.Invoice
import com.example.model.InvoiceStatus
import com.example.model.InvoiceTemplate
import com.example.model.MessageChannel
import com.example.model.MessageDeliveryStatus
import com.example.model.PaymentMethod
import com.example.model.PrintPaperSize
import com.example.model.RetailDomainLogic
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoicePreviewAndPrintDialog(
    invoice: Invoice,
    business: Business?,
    isBusy: Boolean = false,
    canCancelOrReturn: Boolean = false,
    onCancelInvoice: ((Invoice, String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTemplate by remember(invoice.id, business?.invoiceTemplate) {
        mutableStateOf(
            if (invoice.templateStyle.isNotBlank()) {
                when (invoice.templateStyle) {
                    "CLASSIC" -> InvoiceTemplate.PREMIUM_GREEN_ORANGE
                    "MODERN_GST" -> InvoiceTemplate.MODERN_MINIMAL
                    else -> com.example.model.safeEnum(invoice.templateStyle, business?.templateEnum() ?: InvoiceTemplate.PREMIUM_GREEN_ORANGE)
                }
            } else {
                business?.templateEnum() ?: InvoiceTemplate.PREMIUM_GREEN_ORANGE
            }
        )
    }
    var selectedPaper by remember(selectedTemplate) {
        mutableStateOf(
            if (selectedTemplate == InvoiceTemplate.THERMAL_COMPACT) PrintPaperSize.THERMAL_80MM else PrintPaperSize.A4
        )
    }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var showCancelConfirm by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                InvoicePdfPrinter.writeInvoicePdfToUri(context, uri, invoice, business, selectedTemplate, selectedPaper)
                    .onSuccess { statusNotice = "PDF saved successfully (${selectedPaper.label})." }
                    .onFailure { err -> statusNotice = err.localizedMessage ?: "PDF save failed." }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("SANTRIX Print Preview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${invoice.invoiceNumber} • ${selectedTemplate.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_invoice_preview")) {
                        Icon(Icons.Default.Close, contentDescription = "Close invoice preview")
                    }
                }

                // Template + Paper Selector
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InvoiceTemplate.entries.forEach { tpl ->
                        FilterChip(
                            selected = selectedTemplate == tpl,
                            onClick = { selectedTemplate = tpl },
                            label = { Text(tpl.label) }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PrintPaperSize.entries.forEach { paper ->
                        FilterChip(
                            selected = selectedPaper == paper,
                            onClick = { selectedPaper = paper },
                            label = { Text(paper.label) }
                        )
                    }
                }

                if (statusNotice != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusNotice!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Live Invoice Preview Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    InvoiceVisualSheet(
                        invoice = invoice,
                        business = business,
                        template = selectedTemplate,
                        paperSize = selectedPaper
                    )
                }

                // Action Bar: Print, Download PDF, WhatsApp PDF, SMS, Cancel
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            InvoicePdfPrinter.printInvoice(context, invoice, business, selectedTemplate, selectedPaper)
                        },
                        modifier = Modifier.testTag("invoice_print_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Print ${selectedPaper.label}")
                    }
                    OutlinedButton(
                        onClick = {
                            val safeNum = invoice.invoiceNumber.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                            savePdfLauncher.launch("SANTRIX_${safeNum}.pdf")
                        },
                        modifier = Modifier.testTag("invoice_download_pdf_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Save PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                InvoicePdfPrinter.generateInvoicePdfFile(context, invoice, business, selectedTemplate, selectedPaper)
                                    .onSuccess { file ->
                                        val msg = CustomerMessagingService.buildWhatsAppBillMessage(
                                            business = business,
                                            customerName = invoice.customerName,
                                            billNumber = invoice.invoiceNumber,
                                            billDateEpochMs = invoice.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                            totalAmount = invoice.totalAmount,
                                            paymentMethod = invoice.paymentMethod,
                                            pointsEarned = invoice.loyaltyPointsEarned,
                                            previousPoints = invoice.loyaltyPrevPoints,
                                            totalPoints = invoice.loyaltyNewPoints
                                        )
                                        InvoicePdfPrinter.sharePdfIntent(
                                            context = context,
                                            file = file,
                                            chooserTitle = "Share Invoice on WhatsApp",
                                            caption = msg,
                                            preferWhatsApp = true
                                        )
                                    }
                                    .onFailure { statusNotice = it.localizedMessage ?: "PDF generation failed" }
                            }
                        },
                        modifier = Modifier.testTag("invoice_whatsapp_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            val smsText = CustomerMessagingService.buildSmsBillMessage(
                                business = business,
                                customerName = invoice.customerName,
                                billNumber = invoice.invoiceNumber,
                                billDateEpochMs = invoice.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                totalAmount = invoice.totalAmount,
                                paymentMethod = invoice.paymentMethod,
                                pointsEarned = invoice.loyaltyPointsEarned,
                                previousPoints = invoice.loyaltyPrevPoints,
                                totalPoints = invoice.loyaltyNewPoints
                            )
                            CustomerMessagingService.openSmsComposerIntent(context, invoice.customerPhone, smsText)
                        },
                        modifier = Modifier.testTag("invoice_sms_button")
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("SMS")
                    }
                    if (canCancelOrReturn && onCancelInvoice != null && invoice.statusEnum() == InvoiceStatus.PAID) {
                        OutlinedButton(
                            onClick = { showCancelConfirm = true },
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cancel & Reverse")
                        }
                    }
                }
            }
        }
    }

    if (showCancelConfirm && onCancelInvoice != null) {
        var reason by remember { mutableStateOf("Cancelled by cashier") }
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Cancel ${invoice.invoiceNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Restores stock to inventory, posts refund entry, and automatically reverses ${invoice.loyaltyPointsEarned} earned / ${invoice.loyaltyPointsRedeemed} redeemed loyalty points.")
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Cancellation Reason") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelInvoice(invoice, reason)
                        showCancelConfirm = false
                        onDismiss()
                    },
                    enabled = !isBusy
                ) { Text("Confirm Cancellation") }
            },
            dismissButton = { TextButton(onClick = { showCancelConfirm = false }) { Text("Keep Bill") } }
        )
    }
}

@Composable
private fun InvoiceVisualSheet(
    invoice: Invoice,
    business: Business?,
    template: InvoiceTemplate,
    paperSize: PrintPaperSize
) {
    val curr = business?.currencySymbol?.ifBlank { "₹" } ?: "₹"
    val shopName = business?.name?.ifBlank { "SANTRIX" } ?: "SANTRIX"
    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        .format(invoice.createdAt?.toDate() ?: Date())
    val items = invoice.parsedItems()

    val isThermal = template == InvoiceTemplate.THERMAL_COMPACT || paperSize != PrintPaperSize.A4
    val isPremium = template == InvoiceTemplate.PREMIUM_GREEN_ORANGE && !isThermal

    val headerBg = when {
        isThermal -> Color.White
        isPremium -> RetailGoDeepGreen
        else -> Color(0xFFF3F4F6)
    }
    val headerFg = if (isPremium) Color.White else Color(0xFF111827)
    val accentColor = when {
        isThermal -> Color(0xFF111827)
        isPremium -> RetailGoOrange
        else -> RetailGoFreshGreen
    }
    val totalBg = when {
        isThermal -> Color(0xFFF3F4F6)
        isPremium -> RetailGoDeepGreen
        else -> Color(0xFF111827)
    }
    val totalFg = if (isThermal) Color(0xFF111827) else Color.White
    val sheetFont = if (isThermal) FontFamily.Monospace else FontFamily.Default

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isPremium) RetailGoDeepGreen.copy(alpha = 0.35f) else Color(0xFFD1D5DB)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_santrix_lockup),
                                contentDescription = "SANTRIX Logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .height(if (isThermal) 32.dp else 40.dp)
                                    .aspectRatio(720f / 333f)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "SANTRIX",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = sheetFont),
                                fontWeight = FontWeight.ExtraBold,
                                color = headerFg
                            )
                            Text(
                                text = shopName,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = sheetFont),
                                fontWeight = FontWeight.SemiBold,
                                color = headerFg.copy(alpha = 0.92f)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = invoice.docKindEnum().label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = sheetFont),
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Text(
                            text = invoice.invoiceNumber,
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = headerFg
                        )
                    }
                }
                Text(
                    text = "${business?.address?.ifBlank { "Main Retail Counter" } ?: "Main Retail Counter"} • Ph: ${business?.phone?.ifBlank { "N/A" } ?: "N/A"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = sheetFont),
                    color = headerFg.copy(alpha = 0.85f)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "GSTIN: ${business?.gstin?.ifBlank { "Unregistered" } ?: "Unregistered"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = sheetFont),
                        color = headerFg.copy(alpha = 0.85f)
                    )
                    Text(
                        text = "$dateStr • ${invoice.cashierName.ifBlank { invoice.counterName }}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = sheetFont),
                        color = headerFg.copy(alpha = 0.85f)
                    )
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(accentColor))

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Customer Block
                Surface(
                    color = if (isPremium) Color(0xFFF0FDF4) else Color(0xFFF9FAFB),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("BILL TO", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                            Text(
                                text = invoice.customerName.ifBlank { "Walk-in Customer" },
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = sheetFont),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF111827)
                            )
                            Text(
                                text = "Ph: ${invoice.customerPhone.ifBlank { "-" }} • ID: ${invoice.customerId.take(8).ifBlank { "WALK-IN" }}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = sheetFont),
                                color = Color(0xFF4B5563)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("MEMBERSHIP", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                            Text(
                                text = invoice.customerMembership.ifBlank { "Standard" },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = sheetFont),
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                            Text(
                                text = "Pts Bal: ${invoice.loyaltyNewPoints}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = sheetFont),
                                color = Color(0xFF111827)
                            )
                        }
                    }
                }

                // Product Table Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isPremium) RetailGoFreshGreen else Color(0xFF1F2937),
                            RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("#", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.width(20.dp))
                    Text("Item / Category", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.weight(1.4f))
                    Text("Qty x Rate", style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                    Text("GST/Disc", style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.weight(0.75f))
                    Text("Total", style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                }

                // Product Table Rows
                items.forEachIndexed { idx, item ->
                    val qtyLabel = if (item.qty % 1.0 == 0.0) item.qty.toInt().toString() else String.format(Locale.US, "%.2f", item.qty)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, Color(0xFFE5E7EB), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280), modifier = Modifier.width(20.dp))
                        Column(modifier = Modifier.weight(1.4f)) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = sheetFont),
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF111827),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.category.ifBlank { "Retail" },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF6B7280)
                            )
                        }
                        Text(
                            text = "$qtyLabel x ${formatMoney(item.unitPrice, curr)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = sheetFont),
                            textAlign = TextAlign.End,
                            color = Color(0xFF374151),
                            modifier = Modifier.weight(0.9f)
                        )
                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(0.75f)) {
                            Text("${item.gstPercent.toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color(0xFF374151))
                            if (item.discountAmount > 0.0) {
                                Text("-${formatMoney(item.discountAmount, curr)}", style = MaterialTheme.typography.labelSmall, color = RetailGoOrange)
                            }
                        }
                        Text(
                            text = formatMoney(item.lineTotal, curr),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End,
                            color = Color(0xFF111827),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFE5E7EB))

                // Summary Breakdown
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SheetSummaryLine("Subtotal", formatMoney(invoice.subtotal, curr), sheetFont)
                    if (invoice.itemDiscountTotal > 0.0) {
                        SheetSummaryLine("Item-wise Discount", "-${formatMoney(invoice.itemDiscountTotal, curr)}", sheetFont, accentColor)
                    }
                    val overall = if (invoice.overallDiscountAmount > 0.0) invoice.overallDiscountAmount else max(0.0, invoice.discountAmount - invoice.itemDiscountTotal)
                    if (overall > 0.0) {
                        SheetSummaryLine("Overall / Loyalty Discount", "-${formatMoney(overall, curr)}", sheetFont, accentColor)
                    }
                    SheetSummaryLine("GST (CGST + SGST)", formatMoney(invoice.gstAmount, curr), sheetFont)
                    if (abs(invoice.roundOffAmount) >= 0.005) {
                        val sign = if (invoice.roundOffAmount >= 0) "+" else "-"
                        SheetSummaryLine("Round-Off", "$sign${formatMoney(abs(invoice.roundOffAmount), curr)}", sheetFont)
                    }
                }

                // Prominent Grand Total Strip
                Surface(
                    color = totalBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GRAND TOTAL",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = sheetFont),
                            fontWeight = FontWeight.ExtraBold,
                            color = totalFg
                        )
                        Text(
                            text = formatMoney(invoice.totalAmount, curr),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isPremium) Color(0xFFFDE047) else totalFg
                        )
                    }
                }

                val paidAmt = if (invoice.amountPaid > 0.0) invoice.amountPaid else invoice.totalAmount
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "Paid (${invoice.paymentMethod}): ${formatMoney(paidAmt, curr)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF111827)
                    )
                    Text(
                        text = "Balance: ${formatMoney(invoice.balanceAmount, curr)} • ${invoice.status}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (invoice.balanceAmount > 0.0) RetailGoOrange else RetailGoFreshGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (invoice.customerId.isNotBlank()) {
                    Surface(
                        color = Color(0xFFFFF7ED),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, RetailGoOrange.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Prev: ${invoice.loyaltyPrevPoints} pts",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF7C2D12)
                            )
                            Text(
                                "Earned: +${invoice.loyaltyPointsEarned} | Used: -${invoice.loyaltyPointsRedeemed}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF9A3412)
                            )
                            Text(
                                "Bal: ${invoice.loyaltyNewPoints} pts",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = RetailGoDeepGreen
                            )
                        }
                    }
                }

                val storeUpiId = business?.effectiveUpiId() ?: com.example.model.DEFAULT_UPI_ID
                val storeUpiPayee = business?.effectiveUpiPayeeName() ?: com.example.model.DEFAULT_UPI_PAYEE
                val payAmountForQr = if (invoice.balanceAmount > 0.0) invoice.balanceAmount else invoice.totalAmount
                val upiUri = RetailDomainLogic.buildUpiPaymentUri(storeUpiId, storeUpiPayee, payAmountForQr, invoice.invoiceNumber)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (storeUpiId.equals(com.example.model.DEFAULT_UPI_ID, ignoreCase = true)) {
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFD1FAE5))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_upi_qr_siva),
                                contentDescription = "UPI QR $storeUpiId",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(width = 88.dp, height = 112.dp)
                            )
                        }
                    } else {
                        QrMatrixCanvas(payload = upiUri)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Scan & Pay • $storeUpiPayee",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = RetailGoDeepGreen
                        )
                        Text(
                            text = "UPI ID: $storeUpiId",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = Color(0xFF374151)
                        )
                        BarcodeCanvas(code = invoice.invoiceNumber, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetSummaryLine(
    label: String,
    value: String,
    fontFamily: FontFamily,
    valueColor: Color = Color(0xFF111827)
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontFamily = fontFamily), color = Color(0xFF4B5563))
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = valueColor, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaleSuccessDialog(
    completed: BillCompletionResult,
    invoice: Invoice?,
    business: Business?,
    messageLogs: List<CustomerMessageLog>,
    isBusy: Boolean,
    onSendWhatsAppApi: (BillCompletionResult, String) -> Unit,
    onSendSmsApi: (BillCompletionResult, String) -> Unit,
    onManualShareLogged: (BillCompletionResult, MessageChannel, String) -> Unit,
    onRetryMessage: (CustomerMessageLog) -> Unit,
    onViewInvoice: () -> Unit,
    onNewBill: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val curr = business?.currencySymbol?.ifBlank { "₹" } ?: "₹"
    var selectedPaper by remember { mutableStateOf(PrintPaperSize.A4) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }

    val waMessage = remember(completed, business) {
        CustomerMessagingService.buildWhatsAppBillMessage(
            business = business,
            customerName = completed.customerName,
            billNumber = completed.invoiceNumber,
            billDateEpochMs = System.currentTimeMillis(),
            totalAmount = completed.totalAmount,
            paymentMethod = completed.paymentMethod.label,
            pointsEarned = completed.pointsEarned,
            previousPoints = completed.previousPoints,
            totalPoints = completed.newTotalPoints
        )
    }
    val smsMessage = remember(completed, business) {
        CustomerMessagingService.buildSmsBillMessage(
            business = business,
            customerName = completed.customerName,
            billNumber = completed.invoiceNumber,
            billDateEpochMs = System.currentTimeMillis(),
            totalAmount = completed.totalAmount,
            paymentMethod = completed.paymentMethod.label,
            pointsEarned = completed.pointsEarned,
            previousPoints = completed.previousPoints,
            totalPoints = completed.newTotalPoints
        )
    }

    val billLogs = remember(messageLogs, completed.invoiceId) {
        messageLogs.filter { it.invoiceId == completed.invoiceId }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null && invoice != null) {
            scope.launch {
                InvoicePdfPrinter.writeInvoicePdfToUri(
                    context = context,
                    uri = uri,
                    invoice = invoice,
                    business = business,
                    template = business?.templateEnum() ?: InvoiceTemplate.PREMIUM_GREEN_ORANGE,
                    paperSize = selectedPaper
                )
                    .onSuccess { actionFeedback = "PDF downloaded (${selectedPaper.label})." }
                    .onFailure { actionFeedback = it.localizedMessage ?: "PDF download failed." }
            }
        }
    }

    Dialog(
        onDismissRequest = onNewBill,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 740.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Success Banner
                Surface(
                    color = RetailGoDeepGreen,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Sale Completed",
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Sale Completed!",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = formatMoney(completed.totalAmount, curr),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFDE047)
                        )
                        Text(
                            text = "Bill ${completed.invoiceNumber} • ${completed.paymentMethod.label} • ${completed.customerName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFDCFCE7),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (completed.paymentMethod == PaymentMethod.UPI ||
                    completed.paymentMethod == PaymentMethod.SPLIT ||
                    (invoice?.balanceAmount ?: 0.0) > 0.0
                ) {
                    UpiPaymentQrCard(
                        upiId = business?.effectiveUpiId() ?: com.example.model.DEFAULT_UPI_ID,
                        payeeName = business?.effectiveUpiPayeeName() ?: com.example.model.DEFAULT_UPI_PAYEE,
                        amount = if ((invoice?.balanceAmount ?: 0.0) > 0.0) invoice!!.balanceAmount else completed.totalAmount,
                        currency = curr,
                        note = completed.invoiceNumber,
                        compact = true
                    )
                }

                // Loyalty Points Summary Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF7ED)),
                    border = BorderStroke(1.dp, RetailGoOrange.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Stars, contentDescription = null, tint = RetailGoOrange, modifier = Modifier.size(18.dp))
                            Text("Loyalty Points Summary", style = MaterialTheme.typography.titleSmall, color = Color(0xFF7C2D12), fontWeight = FontWeight.Bold)
                        }
                        if (completed.customerId.isBlank()) {
                            Text(
                                "Walk-in sale — select or add a customer before checkout to earn loyalty points.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9A3412)
                            )
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Earned Today", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A3412))
                                    Text("+${completed.pointsEarned} pts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = RetailGoFreshGreen)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Previous", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A3412))
                                    Text("${completed.previousPoints} pts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF111827))
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("New Balance", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A3412))
                                    Text("${completed.newTotalPoints} pts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = RetailGoDeepGreen)
                                }
                            }
                            if (completed.pointsRedeemed > 0L) {
                                Text(
                                    "Redeemed on this bill: -${completed.pointsRedeemed} pts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RetailGoOrange
                                )
                            }
                        }
                    }
                }

                // Message Delivery Status & Retry Tracker
                if (billLogs.isNotEmpty() || business?.autoSendSmsMessage == true) {
                    Card(shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Customer Messaging Status", style = MaterialTheme.typography.titleSmall)
                                if (business?.autoSendSmsMessage == true) {
                                    Text(
                                        text = if (business.smsGatewayRelayUrl.isNotBlank()) "Auto-SMS Active" else "SMS URL Needed",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (business.smsGatewayRelayUrl.isNotBlank()) RetailGoFreshGreen else RetailGoOrange,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (billLogs.isEmpty() && business?.autoSendSmsMessage == true) {
                                Text(
                                    text = if (completed.customerPhone.isBlank()) {
                                        "Add a customer mobile number to dispatch automatic SMS."
                                    } else {
                                        "Dispatching automatic SMS via gateway..."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            billLogs.take(3).forEach { log ->
                                val st = log.statusEnum()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${log.channelEnum().label} • ${st.label}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                        if (log.errorMessage.isNotBlank()) {
                                            Text(log.errorMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        } else if (log.providerMessageId.isNotBlank()) {
                                            Text("Ref: ${log.providerMessageId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (st == MessageDeliveryStatus.FAILED) {
                                        OutlinedButton(onClick = { onRetryMessage(log) }, enabled = !isBusy) {
                                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Retry")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (actionFeedback != null) {
                    Text(actionFeedback!!, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }

                // Print Format Picker & Print/PDF Row
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrintPaperSize.entries.forEach { size ->
                        FilterChip(
                            selected = selectedPaper == size,
                            onClick = { selectedPaper = size },
                            label = { Text(size.label) }
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (invoice != null) {
                                InvoicePdfPrinter.printInvoice(
                                    context,
                                    invoice,
                                    business,
                                    business?.templateEnum() ?: InvoiceTemplate.PREMIUM_GREEN_ORANGE,
                                    selectedPaper
                                )
                            } else {
                                actionFeedback = "Invoice syncing; tap View Invoice in a moment."
                            }
                        },
                        modifier = Modifier.testTag("sale_success_print")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print Bill")
                    }
                    OutlinedButton(
                        onClick = {
                            val safeNum = completed.invoiceNumber.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
                            savePdfLauncher.launch("SANTRIX_$safeNum.pdf")
                        },
                        enabled = invoice != null,
                        modifier = Modifier.testTag("sale_success_download_pdf")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Download PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            if (!business?.whatsappApiRelayUrl.isNullOrBlank()) {
                                onSendWhatsAppApi(completed, waMessage)
                            } else {
                                val opened = CustomerMessagingService.openWhatsAppChatIntent(context, completed.customerPhone, waMessage)
                                if (opened) {
                                    onManualShareLogged(completed, MessageChannel.WHATSAPP, waMessage)
                                } else {
                                    actionFeedback = "No WhatsApp or share app available on this device."
                                }
                            }
                        },
                        modifier = Modifier.testTag("sale_success_whatsapp")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send WhatsApp")
                    }
                    OutlinedButton(
                        onClick = {
                            if (!business?.smsGatewayRelayUrl.isNullOrBlank()) {
                                onSendSmsApi(completed, smsMessage)
                            } else {
                                val opened = CustomerMessagingService.openSmsComposerIntent(context, completed.customerPhone, smsMessage)
                                if (opened) {
                                    onManualShareLogged(completed, MessageChannel.SMS, smsMessage)
                                } else {
                                    actionFeedback = "No SMS app available on this device."
                                }
                            }
                        },
                        modifier = Modifier.testTag("sale_success_sms")
                    ) {
                        Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send SMS")
                    }
                    OutlinedButton(
                        onClick = {
                            CustomerMessagingService.copyToClipboard(context, "SANTRIX Bill ${completed.invoiceNumber}", waMessage)
                            actionFeedback = "Bill summary copied to clipboard."
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                }

                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onViewInvoice,
                        enabled = invoice != null,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("sale_success_view_invoice")
                    ) {
                        Text("View Invoice")
                    }
                    Button(
                        onClick = onNewBill,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("sale_success_new_bill")
                    ) {
                        Text("New Bill")
                    }
                }
            }
        }
    }
}
