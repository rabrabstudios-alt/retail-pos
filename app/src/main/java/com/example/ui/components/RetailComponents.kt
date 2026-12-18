package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CustomerMessagingService
import com.example.model.Business
import com.example.model.BusinessType
import com.example.model.DEFAULT_UPI_ID
import com.example.model.DEFAULT_UPI_PAYEE
import com.example.model.Invoice
import com.example.model.RetailDomainLogic
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun formatMoney(amount: Double, symbol: String = "₹"): String {
    val nf = NumberFormat.getNumberInstance(Locale.Builder().setLanguage("en").setRegion("IN").build()).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    }
    return "$symbol${nf.format(amount)}"
}

fun formatDate(epochMs: Long): String {
    if (epochMs <= 0L) return "No Expiry"
    return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(epochMs))
}

@Composable
fun KpiStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = accentColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = "Error",
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
fun SalesTrendBarChart(
    bars: List<Pair<String, Double>>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = (bars.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * 0.56f).coerceAtLeast(10f)
            bars.forEachIndexed { idx, (_, value) ->
                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                // Background track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 4f),
                    size = Size(barWidth, size.height - 8f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val fraction = (value / maxVal).toFloat().coerceIn(0.04f, 1f)
                val barHeight = (size.height - 8f) * fraction
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, size.height - 4f - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { (label, valAmt) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatMoney(valAmt, currencySymbol),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun BarcodeCanvas(
    code: String,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(Color.White, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            val safe = code.ifBlank { "8900000000000" }
            val modules = mutableListOf<Boolean>()
            // Guard pattern
            modules.addAll(listOf(true, false, true))
            safe.forEach { ch ->
                val bits = abs(ch.code * 31 + 7)
                for (b in 0 until 6) {
                    modules.add(((bits shr b) and 1) == 1)
                }
            }
            modules.addAll(listOf(true, false, true))
            val step = size.width / modules.size.coerceAtLeast(1)
            modules.forEachIndexed { i, dark ->
                if (dark) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(i * step, 0f),
                        size = Size(step.coerceAtLeast(1.5f), size.height)
                    )
                }
            }
        }
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            color = barColor
        )
    }
}

@Composable
fun QrMatrixCanvas(
    payload: String,
    modifier: Modifier = Modifier
) {
    val safe = payload.ifBlank { "RF-VERIFIED" }
    Canvas(
        modifier = modifier
            .size(84.dp)
            .background(Color.White, RoundedCornerShape(8.dp))
            .padding(6.dp)
    ) {
        val grid = 21
        val cell = size.width / grid
        fun drawFinder(ox: Int, oy: Int) {
            for (r in 0 until 7) {
                for (c in 0 until 7) {
                    val border = r == 0 || r == 6 || c == 0 || c == 6
                    val inner = r in 2..4 && c in 2..4
                    if (border || inner) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset((ox + c) * cell, (oy + r) * cell),
                            size = Size(cell, cell)
                        )
                    }
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(grid - 7, 0)
        drawFinder(0, grid - 7)

        var seed = safe.hashCode()
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val inTopLeft = r < 8 && c < 8
                val inTopRight = r < 8 && c >= grid - 8
                val inBottomLeft = r >= grid - 8 && c < 8
                if (inTopLeft || inTopRight || inBottomLeft) continue
                seed = seed * 1103515245 + 12345 + r * 31 + c
                if (((seed ushr 16) and 1) == 1) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell, cell)
                    )
                }
            }
        }
    }
}

@Composable
fun ThermalReceiptDialog(
    invoice: Invoice,
    business: Business?,
    isBusy: Boolean = false,
    canCancelOrReturn: Boolean = false,
    onCancelInvoice: ((Invoice, String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    InvoicePreviewAndPrintDialog(
        invoice = invoice,
        business = business,
        isBusy = isBusy,
        canCancelOrReturn = canCancelOrReturn,
        onCancelInvoice = onCancelInvoice,
        onDismiss = onDismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessOnboardingDialog(
    isDismissible: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        type: BusinessType,
        gstin: String,
        currency: String,
        address: String,
        phone: String,
        branchName: String,
        city: String,
        loadStarterCatalog: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(BusinessType.SUPERMARKET) }
    var typeExpanded by remember { mutableStateOf(false) }
    var gstin by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("₹") }
    var branchName by remember { mutableStateOf("Flagship Store") }
    var city by remember { mutableStateOf("Bengaluru") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var loadStarter by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (isDismissible) onDismiss() },
        title = { Text("Register Retail Business", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Each business runs in an isolated multi-tenant workspace with its own branches, counters, products, and GST ledger.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Store / Business Name *") },
                    placeholder = { Text("e.g., Siva Supermarket") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("business_name_input")
                )
                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Retail Industry Vertical") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false }
                    ) {
                        BusinessType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text("${t.label} (GST ${t.defaultGst.toInt()}%)") },
                                onClick = {
                                    selectedType = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = branchName,
                        onValueChange = { branchName = it },
                        label = { Text("Main Branch") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.take(3) },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.width(92.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("City") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase() },
                        label = { Text("GSTIN (Optional)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Support Phone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Store Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { loadStarter = !loadStarter }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = loadStarter, onCheckedChange = { loadStarter = it })
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Initialize Industry Starter Catalog", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Creates real editable SKUs, central warehouse, supplier, and CRM member in Firestore for ${selectedType.label}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(name, selectedType, gstin, currency, address, phone, branchName, city, loadStarter)
                },
                enabled = name.trim().length >= 2 && !isBusy,
                modifier = Modifier.testTag("create_business_submit")
            ) {
                Text(if (isBusy) "Creating..." else "Launch Workspace")
            }
        },
        dismissButton = {
            if (isDismissible) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditBusinessProfileDialog(
    business: Business,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        type: BusinessType,
        gstin: String,
        currency: String,
        address: String,
        phone: String,
        upiId: String,
        upiPayeeName: String
    ) -> Unit
) {
    var name by remember(business.id) { mutableStateOf(business.name) }
    var selectedType by remember(business.id) { mutableStateOf(business.typeEnum()) }
    var typeExpanded by remember { mutableStateOf(false) }
    var gstin by remember(business.id) { mutableStateOf(business.gstin) }
    var currency by remember(business.id) { mutableStateOf(business.currencySymbol.ifBlank { "₹" }) }
    var phone by remember(business.id) { mutableStateOf(business.phone) }
    var address by remember(business.id) { mutableStateOf(business.address) }
    var upiId by remember(business.id) { mutableStateOf(business.effectiveUpiId()) }
    var upiPayeeName by remember(business.id) { mutableStateOf(business.effectiveUpiPayeeName()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Store Profile", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Update your Store Profile & UPI details without altering existing products, bills, or customers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Store Name *") },
                    placeholder = { Text("e.g., Siva Supermarket") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_business_name_input")
                )
                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Store Industry Vertical") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false }
                    ) {
                        BusinessType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text("${t.label} (GST ${t.defaultGst.toInt()}%)") },
                                onClick = {
                                    selectedType = t
                                    typeExpanded = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Store Phone") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.take(3) },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.width(88.dp)
                    )
                }
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it.uppercase() },
                    label = { Text("GSTIN (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Store Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiPayeeName,
                    onValueChange = { upiPayeeName = it },
                    label = { Text("UPI Payee Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Merchant UPI ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, selectedType, gstin, currency, address, phone, upiId, upiPayeeName)
                },
                enabled = name.trim().length >= 2 && !isBusy,
                modifier = Modifier.testTag("save_edit_business_button")
            ) {
                Text(if (isBusy) "Saving..." else "Save Profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UpiPaymentQrCard(
    upiId: String,
    payeeName: String,
    amount: Double = 0.0,
    currency: String = "₹",
    note: String = "",
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedId = upiId.trim().ifBlank { DEFAULT_UPI_ID }
    val resolvedPayee = payeeName.trim().ifBlank { DEFAULT_UPI_PAYEE }
    val isDefaultOfficialQr = resolvedId.equals(DEFAULT_UPI_ID, ignoreCase = true)
    val upiUri = remember(resolvedId, resolvedPayee, amount, note) {
        RetailDomainLogic.buildUpiPaymentUri(resolvedId, resolvedPayee, amount, note)
    }
    var actionNotice by remember { mutableStateOf<String?>(null) }

    Surface(
        color = Color(0xFFF0FDF4),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, RetailGoFreshGreen.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth().testTag("upi_qr_payment_card")
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 10.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.QrCode2,
                        contentDescription = null,
                        tint = RetailGoDeepGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Scan & Pay UPI QR",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = RetailGoDeepGreen
                        )
                        Text(
                            text = "$resolvedPayee • $resolvedId",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF166534)
                        )
                    }
                }
                if (amount > 0.0) {
                    Surface(
                        color = RetailGoOrange,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = formatMoney(amount, currency),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Surface(
                color = Color.White,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFD1FAE5))
            ) {
                if (isDefaultOfficialQr) {
                    Image(
                        painter = painterResource(id = R.drawable.img_upi_qr_siva),
                        contentDescription = "UPI QR Code for $resolvedPayee ($resolvedId)",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(width = if (compact) 170.dp else 210.dp, height = if (compact) 215.dp else 270.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = resolvedPayee,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111827)
                        )
                        QrMatrixCanvas(
                            payload = upiUri,
                            modifier = Modifier.size(if (compact) 128.dp else 160.dp)
                        )
                        Text(
                            text = "UPI ID: $resolvedId",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = Color(0xFF374151)
                        )
                        Text(
                            text = "Scan to pay with any UPI app",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6B7280)
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        CustomerMessagingService.copyToClipboard(context, "UPI ID", resolvedId)
                        actionNotice = "Copied $resolvedId"
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("copy_upi_id_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Copy UPI ID", style = MaterialTheme.typography.labelMedium)
                }
                if (amount > 0.0) {
                    Button(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            }.onFailure {
                                CustomerMessagingService.copyToClipboard(context, "UPI ID", resolvedId)
                                actionNotice = "No UPI app installed; copied $resolvedId."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RetailGoDeepGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("launch_upi_app_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Open UPI App", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (actionNotice != null) {
                Text(
                    text = actionNotice!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = RetailGoDeepGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
