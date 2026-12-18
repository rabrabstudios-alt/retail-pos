package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.model.BarcodeType
import com.example.model.Business
import com.example.model.FulfillmentStatus
import com.example.model.IndustryModuleType
import com.example.model.IndustryRecord
import com.example.model.Invoice
import com.example.model.OnlineOrder
import com.example.model.PaymentMethod
import com.example.model.PoOrderKind
import com.example.model.Product
import com.example.model.PurchaseOrder
import com.example.model.Supplier
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.formatMoney

private enum class SuiteTab(val label: String, val moduleKey: String) {
    ECOMMERCE("E-Commerce", "ECOMMERCE"),
    RESTAURANT("Restaurant KDS", "RESTAURANT"),
    HOTEL("Hotel & Rooms", "HOTEL"),
    PHARMACY_VARIANTS("Rx / Variants / Serials", "PHARMACY"),
    MANUFACTURING("Manufacturing & BOM", "MANUFACTURING"),
    VERTICALS("Verticals & Franchise", "VERTICALS")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IndustrySuiteScreen(
    business: Business?,
    productsState: UiState<List<Product>>,
    invoicesState: UiState<List<Invoice>>,
    suppliersState: UiState<List<Supplier>>,
    purchaseOrdersState: UiState<List<PurchaseOrder>>,
    industryRecordsState: UiState<List<IndustryRecord>>,
    isBusy: Boolean,
    onSaveIndustryRecord: (
        moduleType: IndustryModuleType,
        title: String,
        code: String,
        status: String,
        primaryRef: String,
        secondaryRef: String,
        amount: Double,
        quantity: Double,
        notes: String
    ) -> Unit,
    onUpdateIndustryStatus: (IndustryRecord, String) -> Unit,
    onPlaceOnlineOrder: (Product, Double, String, String, PaymentMethod) -> Unit,
    onAdvanceOnlineOrder: (Invoice, FulfillmentStatus) -> Unit,
    onProcessReturn: (Invoice, String) -> Unit,
    onToggleProductRecall: (Product) -> Unit,
    onCreateCentralPo: (Supplier, Product, Double, Double, PoOrderKind, Double, Boolean, String) -> Unit,
    customerOnlineOrders: List<OnlineOrder> = emptyList(),
    onSyncOnlineStore: () -> Unit = {},
    onPreviewOnlineStore: () -> Unit = {},
    onResetProductList: () -> Unit = {},
    onAdvanceCustomerOnlineOrder: (OnlineOrder, FulfillmentStatus, Boolean) -> Unit = { _, _, _ -> }
) {
    val strings = LocalAppStrings.current
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val invoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val suppliers = (suppliersState as? UiState.Success)?.data ?: emptyList()
    val purchaseOrders = (purchaseOrdersState as? UiState.Success)?.data ?: emptyList()
    val records = (industryRecordsState as? UiState.Success)?.data ?: emptyList()
    val currency = business?.currencySymbol ?: "₹"

    var showAllSuites by remember { mutableStateOf(true) }
    val enabled = business?.enabledModules.orEmpty()
    val visibleTabs = remember(enabled, showAllSuites) {
        if (showAllSuites || enabled.isEmpty()) SuiteTab.entries
        else SuiteTab.entries.filter { tab ->
            tab.moduleKey in enabled ||
                (tab == SuiteTab.PHARMACY_VARIANTS && ("TEXTILE" in enabled || "ELECTRONICS" in enabled)) ||
                (tab == SuiteTab.VERTICALS && "FRANCHISE" in enabled)
        }.ifEmpty { SuiteTab.entries }
    }

    var selectedIndex by remember(visibleTabs) { mutableIntStateOf(0) }
    val safeIndex = selectedIndex.coerceIn(0, (visibleTabs.size - 1).coerceAtLeast(0))
    val activeTab = visibleTabs[safeIndex]

    var orderProduct by remember { mutableStateOf<Product?>(null) }
    var creatingType by remember { mutableStateOf<IndustryModuleType?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.modulesTitle, style = MaterialTheme.typography.titleMedium)
            FilterChip(
                selected = showAllSuites,
                onClick = { showAllSuites = !showAllSuites },
                label = { Text(if (showAllSuites) "All Suites" else "Enabled Only") }
            )
        }

        PrimaryScrollableTabRow(selectedTabIndex = safeIndex, edgePadding = 12.dp) {
            visibleTabs.forEachIndexed { idx, tab ->
                Tab(selected = safeIndex == idx, onClick = { selectedIndex = idx }, text = { Text(tab.label) })
            }
        }

        if (business == null) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Default.Apps,
                    title = "No Active Business",
                    subtitle = "Create or select a business on the Home tab to run vertical industry extensions."
                )
            }
            return
        }

        when (activeTab) {
            SuiteTab.ECOMMERCE -> EcommerceSuitePanel(
                products = products,
                invoices = invoices,
                customerOnlineOrders = customerOnlineOrders,
                currency = currency,
                isBusy = isBusy,
                onOpenOrderDialog = { orderProduct = it },
                onAdvanceOrder = onAdvanceOnlineOrder,
                onProcessReturn = onProcessReturn,
                onSyncOnlineStore = onSyncOnlineStore,
                onPreviewOnlineStore = onPreviewOnlineStore,
                onResetProductList = onResetProductList,
                onAdvanceCustomerOnlineOrder = onAdvanceCustomerOnlineOrder
            )

            SuiteTab.RESTAURANT -> IndustryRecordSuitePanel(
                title = "Restaurant KDS, Tables & Recipes",
                subtitle = "Live Kitchen Display tickets (NEW → PREPARING → READY → SERVED), dining table occupancy, and recipe costing.",
                types = listOf(IndustryModuleType.RESTAURANT_KOT, IndustryModuleType.RESTAURANT_TABLE, IndustryModuleType.RESTAURANT_RECIPE),
                records = records,
                currency = currency,
                isBusy = isBusy,
                onOpenAddRecord = { creatingType = it },
                onUpdateStatus = onUpdateIndustryStatus
            )

            SuiteTab.HOTEL -> IndustryRecordSuitePanel(
                title = "Hotel Reservations, Rooms & Housekeeping",
                subtitle = "Guest check-ins, room availability, and housekeeping readiness.",
                types = listOf(IndustryModuleType.HOTEL_BOOKING, IndustryModuleType.HOTEL_ROOM, IndustryModuleType.HOTEL_HOUSEKEEPING),
                records = records,
                currency = currency,
                isBusy = isBusy,
                onOpenAddRecord = { creatingType = it },
                onUpdateStatus = onUpdateIndustryStatus
            )

            SuiteTab.PHARMACY_VARIANTS -> PharmacyTextileElectronicsPanel(
                products = products,
                records = records,
                currency = currency,
                isBusy = isBusy,
                onOpenAddRxOrRecall = { creatingType = it },
                onToggleProductRecall = onToggleProductRecall,
                onUpdateRecordStatus = onUpdateIndustryStatus
            )

            SuiteTab.MANUFACTURING -> IndustryRecordSuitePanel(
                title = "Manufacturing BOM, Work Orders & QC",
                subtitle = "Bills of Materials, production tracking, quality control checks, and MRP shortage alerts.",
                types = listOf(IndustryModuleType.MFG_WORK_ORDER, IndustryModuleType.MFG_BOM, IndustryModuleType.MFG_QC),
                records = records,
                currency = currency,
                isBusy = isBusy,
                onOpenAddRecord = { creatingType = it },
                onUpdateStatus = onUpdateIndustryStatus,
                extraHeaderContent = {
                    val lowMaterials = products.filter { it.isLowStock }
                    if (lowMaterials.isNotEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                Text("MRP Material Requirement Alert (${lowMaterials.size} SKUs)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    lowMaterials.take(4).joinToString(", ") { "${it.name} (${it.availableQty.toInt()})" },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            )

            SuiteTab.VERTICALS -> VerticalsAndFranchisePanel(
                products = products,
                suppliers = suppliers,
                purchaseOrders = purchaseOrders,
                records = records,
                currency = currency,
                isBusy = isBusy,
                onOpenAddRecord = { creatingType = it },
                onUpdateStatus = onUpdateIndustryStatus,
                onQuickCentralPo = { sup, prod ->
                    onCreateCentralPo(sup, prod, 50.0, prod.costPrice, PoOrderKind.CENTRAL_PO, 50.0 * prod.costPrice, true, "Franchise central hub replenishment")
                }
            )
        }
    }

    if (orderProduct != null) {
        val target = orderProduct!!
        OnlineOrderDialog(
            product = target,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { orderProduct = null },
            onSubmit = { qty, custName, addr, method ->
                onPlaceOnlineOrder(target, qty, custName, addr, method)
                orderProduct = null
            }
        )
    }

    if (creatingType != null) {
        val mod = creatingType!!
        IndustryRecordCreateDialog(
            moduleType = mod,
            isBusy = isBusy,
            onDismiss = { creatingType = null },
            onSave = { title, code, pRef, sRef, amt, qty, notes ->
                val initStatus = when (mod) {
                    IndustryModuleType.RESTAURANT_KOT -> "NEW"
                    IndustryModuleType.RESTAURANT_TABLE -> "OCCUPIED"
                    IndustryModuleType.HOTEL_BOOKING -> "BOOKED"
                    IndustryModuleType.HOTEL_HOUSEKEEPING -> "DIRTY"
                    IndustryModuleType.MFG_WORK_ORDER -> "PLANNED"
                    IndustryModuleType.MFG_QC -> "PENDING"
                    IndustryModuleType.LOGISTICS -> "DISPATCHED"
                    else -> "OPEN"
                }
                onSaveIndustryRecord(mod, title, code, initStatus, pRef, sRef, amt, qty, notes)
                creatingType = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnlineOrderDialog(
    product: Product,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (qty: Double, customerName: String, address: String, paymentMethod: PaymentMethod) -> Unit
) {
    var qty by remember { mutableStateOf("1") }
    var customer by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf(PaymentMethod.UPI) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Place Online Storefront Order") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${product.name} • ${formatMoney(product.sellingPrice, currency)} / ${product.unit}", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = customer, onValueChange = { customer = it }, label = { Text("Customer Name *") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Delivery Address *") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(PaymentMethod.UPI, PaymentMethod.CARD, PaymentMethod.CASH, PaymentMethod.WALLET).forEach { pm ->
                        FilterChip(selected = payment == pm, onClick = { payment = pm }, label = { Text(pm.label) })
                    }
                }
            }
        },
        confirmButton = {
            val q = qty.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onSubmit(q, customer, address, payment) },
                enabled = q > 0.0 && q <= product.availableQty && customer.isNotBlank() && address.isNotBlank() && !isBusy
            ) { Text("Confirm Order") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun IndustryRecordCreateDialog(
    moduleType: IndustryModuleType,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, code: String, primaryRef: String, secondaryRef: String, amount: Double, quantity: Double, notes: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("${moduleType.name.take(3)}-${(100..999).random()}") }
    var primaryRef by remember { mutableStateOf("") }
    var secondaryRef by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("0") }
    var qty by remember { mutableStateOf("1") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New ${moduleType.label}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title / Item / Guest / Patient *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Ref Code") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.7f))
                }
                OutlinedTextField(value = primaryRef, onValueChange = { primaryRef = it }, label = { Text("Primary Ref (Table/Room/Doctor/Route)") }, singleLine = true)
                OutlinedTextField(value = secondaryRef, onValueChange = { secondaryRef = it }, label = { Text("Secondary Ref (Batch/Partner/Stylist)") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Cost / Fee Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Instructions / Notes") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, code, primaryRef, secondaryRef, amount.toDoubleOrNull() ?: 0.0, qty.toDoubleOrNull() ?: 1.0, notes)
                },
                enabled = title.isNotBlank() && !isBusy
            ) { Text("Create Record") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
