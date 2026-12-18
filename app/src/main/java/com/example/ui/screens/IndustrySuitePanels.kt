package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BarcodeType
import com.example.model.DocKind
import com.example.model.FulfillmentStatus
import com.example.model.IndustryModuleType
import com.example.model.IndustryRecord
import com.example.model.Invoice
import com.example.model.InvoiceStatus
import com.example.model.OnlineOrder
import com.example.model.OnlineOrderPaymentStatus
import com.example.model.PaymentMethod
import com.example.model.PoOrderKind
import com.example.model.Product
import com.example.model.PurchaseOrder
import com.example.model.RetailDomainLogic
import com.example.model.Supplier
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDate
import com.example.ui.components.formatMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcommerceSuitePanel(
    products: List<Product>,
    invoices: List<Invoice>,
    customerOnlineOrders: List<OnlineOrder> = emptyList(),
    currency: String,
    isBusy: Boolean,
    onOpenOrderDialog: (Product) -> Unit,
    onAdvanceOrder: (Invoice, FulfillmentStatus) -> Unit,
    onProcessReturn: (Invoice, String) -> Unit,
    onSyncOnlineStore: () -> Unit = {},
    onPreviewOnlineStore: () -> Unit = {},
    onResetProductList: () -> Unit = {},
    onAdvanceCustomerOnlineOrder: (OnlineOrder, FulfillmentStatus, Boolean) -> Unit = { _, _, _ -> }
) {
    val onlineProducts = remember(products) { products.filter { it.publishedOnline && !it.recalled } }
    val onlineOrders = remember(invoices) { invoices.filter { it.docKindEnum() == DocKind.ONLINE_ORDER } }
    var showResetConfirm by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Public Customer Online Storefront (${onlineProducts.size} Live SKUs)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Products marked Online appear automatically in Buy Online mode. Customers pay via UPI QR or Cash on Delivery.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onSyncOnlineStore,
                            enabled = !isBusy && products.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Publish / Sync All")
                        }
                        OutlinedButton(onClick = onPreviewOnlineStore) {
                            Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview Live Store")
                        }
                        if (products.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showResetConfirm = true },
                                enabled = !isBusy
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reset List (0)", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "Incoming Customer Online Orders (${customerOnlineOrders.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (customerOnlineOrders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LocalShipping,
                    title = "No Customer Online Orders Yet",
                    subtitle = "Orders placed by customers from Shop Online mode appear here in real time."
                )
            }
        } else {
            items(customerOnlineOrders, key = { it.id }) { ord ->
                val f = ord.fulfillmentEnum()
                val next = RetailDomainLogic.nextOnlineOrderStatus(f)
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ord.orderNumber} • ${ord.customerName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${ord.customerPhone} • ${ord.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
                                Text("${ord.itemSummary} • ${formatMoney(ord.totalAmount, currency)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Payment: ${ord.paymentStatusEnum().label}" +
                                        if (ord.upiTransactionRef.isNotBlank()) " (UTR: ${ord.upiTransactionRef})" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(f.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (next != null) {
                                Button(
                                    onClick = { onAdvanceCustomerOnlineOrder(ord, next, false) },
                                    enabled = !isBusy
                                ) {
                                    Text(if (!ord.syncedToSellerLedger && next == FulfillmentStatus.PACKED) "Accept & Pack" else "Mark ${next.label}")
                                }
                            }
                            if (ord.paymentStatusEnum() == OnlineOrderPaymentStatus.PENDING_VERIFY && f != FulfillmentStatus.CANCELLED) {
                                OutlinedButton(
                                    onClick = { onAdvanceCustomerOnlineOrder(ord, f, true) },
                                    enabled = !isBusy
                                ) {
                                    Text("Verify UPI Paid")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Published Storefront SKUs (${onlineProducts.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (onlineProducts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.ShoppingBag,
                    title = "No Published Online SKUs",
                    subtitle = "Tap 'Online' on any product in Inventory or enable it in Industry Attributes."
                )
            }
        } else {
            items(onlineProducts, key = { it.id }) { p ->
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${formatMoney(p.sellingPrice, currency)} • Avail: ${p.availableQty.toInt()} ${p.unit}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedButton(
                            onClick = { onOpenOrderDialog(p) },
                            enabled = p.availableQty > 0.0 && !isBusy
                        ) {
                            Text("Test Order")
                        }
                    }
                }
            }
        }

        if (onlineOrders.isNotEmpty()) {
            item {
                Text("Synced Store Invoices (${onlineOrders.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(onlineOrders, key = { it.id }) { ord ->
                val f = ord.fulfillmentEnum()
                val next = RetailDomainLogic.nextOnlineOrderStatus(f)
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ord.invoiceNumber} • ${ord.customerName}", style = MaterialTheme.typography.titleSmall)
                                Text("${ord.itemSummary} • ${formatMoney(ord.totalAmount, currency)}", style = MaterialTheme.typography.bodySmall)
                                if (ord.notes.isNotBlank()) Text(ord.notes, style = MaterialTheme.typography.labelSmall)
                            }
                            StatusPill(f.label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (next != null) {
                                Button(onClick = { onAdvanceOrder(ord, next) }, enabled = !isBusy) {
                                    Text("Mark ${next.label}")
                                }
                            }
                            if (ord.statusEnum() == InvoiceStatus.PAID && f != FulfillmentStatus.RETURNED) {
                                OutlinedButton(onClick = { onProcessReturn(ord, "E-commerce return request") }, enabled = !isBusy) {
                                    Text("Online Return")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset Product List to Empty?") },
            text = { Text("Removes all ${products.size} products from your Catalog, POS, and Online Storefront so there are 0 items.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetProductList()
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Reset (0 Items)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun IndustryRecordSuitePanel(
    title: String,
    subtitle: String,
    types: List<IndustryModuleType>,
    records: List<IndustryRecord>,
    currency: String,
    isBusy: Boolean,
    onOpenAddRecord: (IndustryModuleType) -> Unit,
    onUpdateStatus: (IndustryRecord, String) -> Unit,
    extraHeaderContent: (@Composable () -> Unit)? = null
) {
    val filtered = remember(records, types) { records.filter { it.moduleEnum() in types } }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.take(3).forEach { t ->
                        OutlinedButton(onClick = { onOpenAddRecord(t) }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(t.label.split(" ").take(2).joinToString(" "))
                        }
                    }
                }
            }
        }
        if (extraHeaderContent != null) {
            item { extraHeaderContent() }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Restaurant,
                    title = "No $title Records Yet",
                    subtitle = "Use the action buttons above to create real operational records saved in Firestore."
                )
            }
        } else {
            items(filtered, key = { it.id }) { rec ->
                val nextStatus = nextStatusForRecord(rec.moduleEnum(), rec.status)
                Card(shape = RoundedCornerShape(14.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${rec.title} (${rec.code.ifBlank { rec.moduleEnum().name }})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    listOfNotNull(
                                        rec.moduleEnum().label,
                                        rec.primaryRef.takeIf { it.isNotBlank() },
                                        rec.secondaryRef.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (rec.notes.isNotBlank()) Text(rec.notes, style = MaterialTheme.typography.labelSmall)
                            }
                            StatusPill(rec.status, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Qty ${rec.quantity.toInt()} • ${formatMoney(rec.amount, currency)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            if (nextStatus != null) {
                                OutlinedButton(onClick = { onUpdateStatus(rec, nextStatus) }, enabled = !isBusy) {
                                    Text("→ $nextStatus")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PharmacyTextileElectronicsPanel(
    products: List<Product>,
    records: List<IndustryRecord>,
    currency: String,
    isBusy: Boolean,
    onOpenAddRxOrRecall: (IndustryModuleType) -> Unit,
    onToggleProductRecall: (Product) -> Unit,
    onUpdateRecordStatus: (IndustryRecord, String) -> Unit
) {
    val now = System.currentTimeMillis()
    val rxRecords = remember(records) {
        records.filter { it.moduleEnum() == IndustryModuleType.PHARMACY_RX || it.moduleEnum() == IndustryModuleType.PHARMACY_RECALL }
    }
    val variantOrSerialSkus = remember(products) {
        products.filter {
            it.rxRequired || it.recalled || it.sizeAttr.isNotBlank() || it.colorAttr.isNotBlank() ||
                it.serialNumbers.isNotBlank() || it.warrantyMonths > 0L || it.expiryEpochMs > 0L
        }.ifEmpty { products }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onOpenAddRxOrRecall(IndustryModuleType.PHARMACY_RX) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.LocalPharmacy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Rx Dispense")
                }
                OutlinedButton(onClick = { onOpenAddRxOrRecall(IndustryModuleType.PHARMACY_RECALL) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Log Batch Recall")
                }
            }
        }

        if (rxRecords.isNotEmpty()) {
            item { Text("Pharmacy Rx & Recall Log (${rxRecords.size})", style = MaterialTheme.typography.titleMedium) }
            items(rxRecords, key = { it.id }) { rec ->
                val next = nextStatusForRecord(rec.moduleEnum(), rec.status)
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rec.title} (${rec.code})", style = MaterialTheme.typography.titleSmall)
                            Text("${rec.primaryRef} • ${rec.secondaryRef}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (next != null) {
                            OutlinedButton(onClick = { onUpdateRecordStatus(rec, next) }, enabled = !isBusy) {
                                Text(next)
                            }
                        } else {
                            StatusPill(rec.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Pharmacy Batches, Textile Variants & Serials (${variantOrSerialSkus.size})", style = MaterialTheme.typography.titleMedium)
            }
        }
        items(variantOrSerialSkus, key = { it.id }) { p ->
            val daysLeft = if (p.expiryEpochMs > 0L) ((p.expiryEpochMs - now) / 86_400_000L).toInt() else null
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "SKU ${p.sku} • Batch ${p.batchNumber.ifBlank { "-" }} • Stock ${p.stockQty.toInt()}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (p.recalled) {
                            StatusPill("RECALLED", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        } else if (p.rxRequired) {
                            StatusPill("Rx", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }
                    if (p.sizeAttr.isNotBlank() || p.colorAttr.isNotBlank()) {
                        Text("Textile Variant: Size ${p.sizeAttr.ifBlank { "-" }} • Color ${p.colorAttr.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (p.warrantyMonths > 0L || p.serialNumbers.isNotBlank()) {
                        Text("Electronics: ${p.warrantyMonths}m Warranty • Serials: ${p.serialNumbers.ifBlank { "Unassigned" }}", style = MaterialTheme.typography.labelSmall)
                    }
                    if (daysLeft != null) {
                        Text(
                            "Expiry: ${formatDate(p.expiryEpochMs)} ($daysLeft days)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (daysLeft <= 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(formatMoney(p.sellingPrice, currency), style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = { onToggleProductRecall(p) }, enabled = !isBusy) {
                            Text(if (p.recalled) "Clear Batch Recall" else "Recall Batch")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerticalsAndFranchisePanel(
    products: List<Product>,
    suppliers: List<Supplier>,
    purchaseOrders: List<PurchaseOrder>,
    records: List<IndustryRecord>,
    currency: String,
    isBusy: Boolean,
    onOpenAddRecord: (IndustryModuleType) -> Unit,
    onUpdateStatus: (IndustryRecord, String) -> Unit,
    onQuickCentralPo: (Supplier, Product) -> Unit
) {
    val verticalTypes = listOf(
        IndustryModuleType.EDUCATION,
        IndustryModuleType.CLINIC,
        IndustryModuleType.SALON,
        IndustryModuleType.RENTAL,
        IndustryModuleType.AGRICULTURE,
        IndustryModuleType.LOGISTICS,
        IndustryModuleType.FRANCHISE
    )
    var selectedFilter by remember { mutableStateOf<IndustryModuleType?>(null) }
    val filtered = remember(records, selectedFilter) {
        val all = records.filter { it.moduleEnum() in verticalTypes }
        if (selectedFilter == null) all else all.filter { it.moduleEnum() == selectedFilter }
    }
    val centralPos = remember(purchaseOrders) {
        purchaseOrders.filter { it.centralProcurement || it.orderKindEnum() == PoOrderKind.CENTRAL_PO }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Verticals (Education, Clinic, Salon, Rental, Agri, Logistics) & Franchise", style = MaterialTheme.typography.titleMedium)
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedFilter == null, onClick = { selectedFilter = null }, label = { Text("All") })
                verticalTypes.forEach { t ->
                    FilterChip(
                        selected = selectedFilter == t,
                        onClick = { selectedFilter = t },
                        label = { Text(t.label.split(" ").first()) }
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onOpenAddRecord(selectedFilter ?: IndustryModuleType.EDUCATION) }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add ${(selectedFilter ?: IndustryModuleType.EDUCATION).label.split(" ").first()} Record")
                }
                if (suppliers.isNotEmpty() && products.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { onQuickCentralPo(suppliers.first(), products.first()) },
                        enabled = !isBusy
                    ) {
                        Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Central Bulk PO")
                    }
                }
            }
        }
        if (centralPos.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Central Procurement Orders: ${centralPos.size}", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(formatMoney(centralPos.sumOf { it.totalAmount }, currency), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Factory,
                    title = "No Vertical / Franchise Records Yet",
                    subtitle = "Create Education batches, Clinic visits, Salon appointments, Equipment rentals, Agri mandi lots, Logistics waybills, or Franchise resellers."
                )
            }
        } else {
            items(filtered, key = { it.id }) { rec ->
                val next = nextStatusForRecord(rec.moduleEnum(), rec.status)
                Card(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${rec.moduleEnum().label}: ${rec.title}", style = MaterialTheme.typography.titleSmall)
                            Text("${rec.code} • ${rec.primaryRef} • ${formatMoney(rec.amount, currency)}", style = MaterialTheme.typography.bodySmall)
                            if (rec.notes.isNotBlank()) Text(rec.notes, style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(rec.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                            if (next != null) {
                                OutlinedButton(onClick = { onUpdateStatus(rec, next) }, enabled = !isBusy) {
                                    Text("→ $next")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun nextStatusForRecord(type: IndustryModuleType, status: String): String? = when (type) {
    IndustryModuleType.RESTAURANT_KOT -> when (status) {
        "OPEN", "NEW" -> "PREPARING"
        "PREPARING" -> "READY"
        "READY" -> "SERVED"
        else -> null
    }
    IndustryModuleType.RESTAURANT_TABLE -> if (status == "OCCUPIED") "AVAILABLE" else "OCCUPIED"
    IndustryModuleType.HOTEL_BOOKING -> when (status) {
        "OPEN", "BOOKED" -> "CHECKED_IN"
        "CHECKED_IN" -> "CHECKED_OUT"
        else -> null
    }
    IndustryModuleType.HOTEL_HOUSEKEEPING -> if (status != "CLEANED") "CLEANED" else null
    IndustryModuleType.PHARMACY_RX -> if (status != "DISPENSED") "DISPENSED" else null
    IndustryModuleType.MFG_WORK_ORDER -> when (status) {
        "OPEN", "PLANNED" -> "IN_PRODUCTION"
        "IN_PRODUCTION" -> "COMPLETED"
        else -> null
    }
    IndustryModuleType.MFG_QC -> if (status == "OPEN" || status == "PENDING") "PASSED" else null
    IndustryModuleType.LOGISTICS -> when (status) {
        "OPEN", "DISPATCHED" -> "IN_TRANSIT"
        "IN_TRANSIT" -> "DELIVERED"
        else -> null
    }
    IndustryModuleType.RENTAL -> if (status != "RETURNED") "RETURNED" else null
    else -> if (status == "OPEN") "COMPLETED" else null
}
