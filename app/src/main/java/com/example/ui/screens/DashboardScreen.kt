package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Discount
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLocale
import com.example.core.LocalAppStrings
import com.example.core.ReportExportService
import com.example.core.ThemeMode
import com.example.model.Branch
import com.example.model.Business
import com.example.model.Customer
import com.example.model.IndustryRecord
import com.example.model.Invoice
import com.example.model.InvoiceStatus
import com.example.model.LedgerEntry
import com.example.model.OfflineQueuedBill
import com.example.model.PoStatus
import com.example.model.Product
import com.example.model.PurchaseOrder
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.InvoicePreviewAndPrintDialog
import com.example.ui.components.KpiStatCard
import com.example.ui.components.SalesTrendBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDate
import com.example.ui.components.formatMoney
import com.example.ui.theme.RetailGoOrange
import java.util.Calendar

private data class TopProductSummary(
    val name: String,
    val qty: Double,
    val revenue: Double
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    businessesState: UiState<List<Business>>,
    activeBusiness: Business?,
    branchesState: UiState<List<Branch>>,
    activeBranch: Branch?,
    productsState: UiState<List<Product>>,
    invoicesState: UiState<List<Invoice>>,
    customersState: UiState<List<Customer>>,
    purchaseOrdersState: UiState<List<PurchaseOrder>>,
    ledgerState: UiState<List<LedgerEntry>>,
    industryRecordsState: UiState<List<IndustryRecord>>,
    offlineQueue: List<OfflineQueuedBill>,
    activeRole: StaffRole,
    themeMode: ThemeMode,
    appLocale: AppLocale,
    isBusy: Boolean,
    onSelectBusiness: (String) -> Unit,
    onSelectBranch: (String) -> Unit,
    onSelectRole: (StaffRole) -> Unit,
    onSelectLocale: (AppLocale) -> Unit,
    onCycleTheme: () -> Unit,
    onOpenNewBusiness: () -> Unit,
    onOpenEditBusiness: () -> Unit = {},
    onNavigatePos: () -> Unit,
    onNavigateInventory: () -> Unit,
    onNavigateModules: () -> Unit,
    onNavigateAi: () -> Unit,
    onNavigateMessagingSettings: () -> Unit,
    onCancelInvoice: (Invoice, String) -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onExportBackup: () -> Unit,
    onSignOut: () -> Unit,
    pendingOnlineOrderCount: Int = 0,
    onSwitchToCustomerShop: () -> Unit = {},
    onPublishOnlineStore: () -> Unit = {},
    onQuickSellProduct: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val businesses = (businessesState as? UiState.Success)?.data ?: emptyList()
    val branches = (branchesState as? UiState.Success)?.data ?: emptyList()
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val invoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val customers = (customersState as? UiState.Success)?.data ?: emptyList()
    val pos = (purchaseOrdersState as? UiState.Success)?.data ?: emptyList()
    val ledger = (ledgerState as? UiState.Success)?.data ?: emptyList()
    val industryRecords = (industryRecordsState as? UiState.Success)?.data ?: emptyList()
    val currency = activeBusiness?.currencySymbol ?: "₹"

    var showBizMenu by remember { mutableStateOf(false) }
    var showBranchMenu by remember { mutableStateOf(false) }
    var showLocaleMenu by remember { mutableStateOf(false) }
    var showRoleDialog by remember { mutableStateOf(false) }
    var selectedInvoicePreview by remember { mutableStateOf<Invoice?>(null) }

    val startOfTodayMs = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val paidInvoices = remember(invoices) { invoices.filter { it.statusEnum() == InvoiceStatus.PAID } }
    val todayPaidInvoices = remember(paidInvoices, startOfTodayMs) {
        paidInvoices.filter { (it.createdAt?.toDate()?.time ?: System.currentTimeMillis()) >= startOfTodayMs }
    }
    val todaySales = remember(todayPaidInvoices) { todayPaidInvoices.sumOf { it.totalAmount } }
    val totalDiscountsGiven = remember(paidInvoices) { paidInvoices.sumOf { it.discountAmount } }
    val loyaltyPointsIssued = remember(paidInvoices) { paidInvoices.sumOf { it.loyaltyPointsEarned } }
    val heldCount = remember(invoices) { invoices.count { it.statusEnum() == InvoiceStatus.HELD } }
    val totalRevenue = remember(paidInvoices) { paidInvoices.sumOf { it.totalAmount } }
    val totalGst = remember(paidInvoices) { paidInvoices.sumOf { it.gstAmount } }
    val lowStockProducts = remember(products) { products.filter { it.isLowStock } }
    val recalledCount = remember(products) { products.count { it.recalled } }
    val nowMs = System.currentTimeMillis()
    val expiringProducts = remember(products) {
        products.filter { it.expiryEpochMs > 0L && (it.expiryEpochMs - nowMs) <= 30L * 86_400_000L }
    }
    val openPoCount = remember(pos) { pos.count { it.statusEnum() == PoStatus.ORDERED || it.statusEnum() == PoStatus.DRAFT } }
    val acctSummary = remember(ledger, invoices) { RetailDomainLogic.computeAccountingSummary(ledger, invoices) }

    val topSellingProducts = remember(paidInvoices) {
        val map = linkedMapOf<String, TopProductSummary>()
        paidInvoices.forEach { inv ->
            inv.parsedItems().forEach { item ->
                val key = item.name.ifBlank { item.sku }
                val prev = map[key]
                map[key] = TopProductSummary(
                    name = key,
                    qty = (prev?.qty ?: 0.0) + item.qty,
                    revenue = (prev?.revenue ?: 0.0) + item.lineTotal
                )
            }
        }
        map.values.sortedByDescending { it.revenue }.take(5)
    }

    val paymentMixBars = remember(paidInvoices) {
        listOf(
            "Cash" to paidInvoices.sumOf { it.cashAmount },
            "UPI" to paidInvoices.sumOf { it.upiAmount },
            "Card" to paidInvoices.sumOf { it.cardAmount },
            "Wallet" to paidInvoices.sumOf { it.walletAmount }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row: RETAIL GO Logo + Tenant, Branch, Role, Language, Theme, Settings, Sign Out
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                color = androidx.compose.ui.graphics.Color.White,
                                shape = RoundedCornerShape(12.dp),
                                tonalElevation = 1.dp
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_santrix_lockup),
                                    contentDescription = "SANTRIX Brand Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .height(40.dp)
                                        .aspectRatio(720f / 333f)
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeBusiness?.name ?: "SANTRIX",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "SANTRIX • ${activeBusiness?.typeEnum()?.label ?: "Smart Retail. Limitless Growth."} • ${activeBusiness?.templateEnum()?.label ?: "Premium Invoice"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showLocaleMenu = true }, modifier = Modifier.testTag("locale_menu_button")) {
                                Icon(Icons.Default.Translate, contentDescription = strings.languageLabel)
                                DropdownMenu(expanded = showLocaleMenu, onDismissRequest = { showLocaleMenu = false }) {
                                    AppLocale.entries.forEach { loc ->
                                        DropdownMenuItem(
                                            text = { Text("${loc.nativeLabel} (${loc.code.uppercase()})") },
                                            onClick = {
                                                onSelectLocale(loc)
                                                showLocaleMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = onCycleTheme, modifier = Modifier.testTag("theme_toggle_button")) {
                                Icon(
                                    imageVector = if (themeMode == ThemeMode.DARK) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = "Switch Theme (${themeMode.label})"
                                )
                            }
                            IconButton(onClick = onSignOut, modifier = Modifier.testTag("sign_out_button")) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign out"
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { showBizMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Business, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(activeBusiness?.name ?: "Select Store", style = MaterialTheme.typography.labelLarge)
                            }
                            DropdownMenu(expanded = showBizMenu, onDismissRequest = { showBizMenu = false }) {
                                businesses.forEach { b ->
                                    DropdownMenuItem(
                                        text = { Text("${b.name} (${b.typeEnum().label})") },
                                        onClick = {
                                            onSelectBusiness(b.id)
                                            showBizMenu = false
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("+ Register New Store") },
                                    leadingIcon = { Icon(Icons.Default.AddBusiness, contentDescription = null) },
                                    onClick = {
                                        showBizMenu = false
                                        onOpenNewBusiness()
                                    }
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clickable { showBranchMenu = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Store, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(activeBranch?.name ?: "All Branches", style = MaterialTheme.typography.labelLarge)
                            }
                            DropdownMenu(expanded = showBranchMenu, onDismissRequest = { showBranchMenu = false }) {
                                branches.forEach { br ->
                                    DropdownMenuItem(
                                        text = { Text("${br.name} (${br.typeEnum().label})") },
                                        onClick = {
                                            onSelectBranch(br.id)
                                            showBranchMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        FilterChip(
                            selected = true,
                            onClick = { showRoleDialog = true },
                            label = { Text("Role: ${activeRole.label}") },
                            leadingIcon = {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        )

                        FilterChip(
                            selected = false,
                            onClick = onSwitchToCustomerShop,
                            label = { Text("Buy Online (Market)") },
                            leadingIcon = {
                                Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("switch_to_customer_shop_button")
                        )
                    }
                }
            }
        }

        if (businessesState is UiState.Loading) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
            }
        } else if (businessesState is UiState.Error) {
            item { ErrorBanner(businessesState.message) }
        } else if (activeBusiness == null) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AddBusiness,
                    title = "Welcome to SANTRIX",
                    subtitle = "No store profile is loaded on this Google account yet. Resetting product items never deletes store profiles — if you registered Siva Supermarket under another Google email, sign out & switch accounts above, or create your Store Profile now.",
                    actionLabel = "Create Store Profile",
                    onAction = onOpenNewBusiness
                )
            }
        } else {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Store Profile • ${activeBusiness.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activeBusiness.typeEnum().label} • Branch: ${activeBranch?.name ?: "Main Store"}" +
                                        if (businesses.size > 1) " • ${businesses.size} Stores" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (activeRole.canManageSettings) {
                                OutlinedButton(
                                    onClick = onOpenEditBusiness,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("edit_business_profile_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Edit Profile")
                                }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (activeBusiness.phone.isNotBlank()) {
                                Text("Ph: ${activeBusiness.phone}", style = MaterialTheme.typography.labelMedium)
                            }
                            if (activeBusiness.gstin.isNotBlank()) {
                                Text("GSTIN: ${activeBusiness.gstin}", style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                "UPI: ${activeBusiness.effectiveUpiPayeeName()} (${activeBusiness.effectiveUpiId()})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (activeBusiness.address.isNotBlank()) {
                            Text(
                                text = "Address: ${activeBusiness.address}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                val modeDesc = when (activeRole) {
                    StaffRole.CASHIER -> "Cashier Mode: Fast Voice/Barcode/Scale POS, Customer Loyalty, Thermal Print & Receipts"
                    StaffRole.INVENTORY_STAFF -> "Inventory Staff Mode: Bin Locations, FIFO/FEFO Ageing, Stocktake & Batch Recalls"
                    else -> "${activeRole.label} • Total Sales ${formatMoney(totalRevenue, currency)} • Net Profit ${formatMoney(acctSummary.netProfit, currency)}"
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${activeRole.label} Workspace", style = MaterialTheme.typography.titleSmall)
                            Text(modeDesc, style = MaterialTheme.typography.bodySmall)
                        }
                        if (offlineQueue.isNotEmpty()) {
                            Button(onClick = onSyncOfflineQueue) {
                                Text("Sync ${offlineQueue.size}")
                            }
                        } else if (activeRole.canManageSettings) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = onPublishOnlineStore, enabled = !isBusy) {
                                    Text("Publish Store")
                                }
                                TextButton(onClick = onOpenNewBusiness) { Text("+ Store") }
                            }
                        }
                    }
                }
            }

            if (pendingOnlineOrderCount > 0) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEDD5)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = RetailGoOrange
                                )
                                Column {
                                    Text(
                                        text = "$pendingOnlineOrderCount New Customer Online Order(s)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF9A3412)
                                    )
                                    Text(
                                        text = "Tap to accept, pack & sync stock/ledger.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF9A3412)
                                    )
                                }
                            }
                            Button(onClick = onNavigateModules) {
                                Text("View Orders")
                            }
                        }
                    }
                }
            }

            // RETAIL GO KPI Grid (Today's Sales/Bills, Customers/Loyalty, Catalog/Low-Stock, Discounts/GST)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiStatCard(
                            title = "Today's Sales",
                            value = formatMoney(todaySales, currency),
                            subtitle = "${todayPaidInvoices.size} today bills • $heldCount held",
                            icon = Icons.Default.PointOfSale,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigatePos
                        )
                        KpiStatCard(
                            title = "Customers & Loyalty",
                            value = "${customers.size} Members",
                            subtitle = "+$loyaltyPointsIssued pts issued",
                            icon = Icons.Default.Stars,
                            accentColor = RetailGoOrange,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateMessagingSettings
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiStatCard(
                            title = "Products & Stock",
                            value = "${products.size} SKUs",
                            subtitle = "${lowStockProducts.size} low stock • $openPoCount PO",
                            icon = Icons.Default.Inventory2,
                            accentColor = if (lowStockProducts.isNotEmpty() || recalledCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                            onClick = onNavigateInventory
                        )
                        KpiStatCard(
                            title = "Discounts & GST",
                            value = formatMoney(totalDiscountsGiven, currency),
                            subtitle = "GST ${formatMoney(totalGst, currency)} • ${expiringProducts.size} exp",
                            icon = Icons.Default.Discount,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Quick Actions + Messaging & Template Settings + Exports
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeRole.canAccessPos) {
                        Button(
                            onClick = onNavigatePos,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("dash_pos_button")
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.openPos)
                        }
                    }
                    if (activeRole.canEditInventory) {
                        OutlinedButton(
                            onClick = onQuickSellProduct,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("dash_quick_sell_button")
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("+ Sell Online")
                        }
                    }
                    OutlinedButton(
                        onClick = onNavigateMessagingSettings,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("dash_messaging_settings_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Templates & Messaging")
                    }
                    OutlinedButton(
                        onClick = onNavigateModules,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("dash_suite_button")
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.navModules)
                    }
                    OutlinedButton(
                        onClick = onNavigateAi,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("dash_ai_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.aiForecast)
                    }
                    if (activeRole.canViewAccounting) {
                        OutlinedButton(
                            onClick = {
                                val lines = listOf(
                                    "SANTRIX Executive Summary: ${activeBusiness.name}",
                                    "Today's Sales: ${formatMoney(todaySales, currency)} (${todayPaidInvoices.size} bills)",
                                    "Gross Sales: ${formatMoney(totalRevenue, currency)}",
                                    "Total Discounts Given: ${formatMoney(totalDiscountsGiven, currency)}",
                                    "Loyalty Points Issued: $loyaltyPointsIssued pts",
                                    "GST Collected: ${formatMoney(totalGst, currency)}",
                                    "Net Profit: ${formatMoney(acctSummary.netProfit, currency)}",
                                    "Cash Drawer: ${formatMoney(acctSummary.cashBalance, currency)}",
                                    "Bank + UPI: ${formatMoney(acctSummary.bankAndUpiBalance, currency)}"
                                )
                                ReportExportService.generateAndSharePdf(
                                    context, "santrix_executive_summary.pdf",
                                    "SANTRIX • ${activeBusiness.name}", "Executive Summary", lines, "Export Executive PDF"
                                )
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportPdf)
                        }
                    }
                    if (activeRole.canManageSettings) {
                        OutlinedButton(onClick = onExportBackup, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.backupJson)
                        }
                    }
                }
            }

            // Top-Selling Products
            if (topSellingProducts.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Top-Selling Products", style = MaterialTheme.typography.titleMedium)
                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                            topSellingProducts.forEachIndexed { idx, tp ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${idx + 1}. ${tp.name}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text(
                                        "${tp.qty.toInt()} sold • ${formatMoney(tp.revenue, currency)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Payment Channel Breakdown Chart
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Payment Channel Mix (Cash / UPI / Card / Wallet)", style = MaterialTheme.typography.titleMedium)
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        if (paidInvoices.isEmpty()) {
                            Text(
                                text = "Complete your first POS checkout to visualize real-time Cash, UPI, Card, and Wallet volumes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            SalesTrendBarChart(bars = paymentMixBars, currencySymbol = currency)
                        }
                    }
                }
            }

            // Low Stock & Expiry Watch
            if (lowStockProducts.isNotEmpty() || expiringProducts.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Live Operational Alerts", style = MaterialTheme.typography.titleMedium)
                            lowStockProducts.take(4).forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Avail ${p.availableQty.toInt()} ${p.unit} (Bin ${p.binLocation.ifBlank { "Main" }})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = "REORDER",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            expiringProducts.take(4).forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.name} (Batch ${p.batchNumber.ifBlank { "N/A" }})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Expires: ${formatDate(p.expiryEpochMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    StatusPill(
                                        label = "FEFO RISK",
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Invoices Feed (tappable to open Print Preview / PDF / WhatsApp / SMS)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent Transactions (Tap to Print / Share)", style = MaterialTheme.typography.titleMedium)
                            Icon(Icons.Default.Receipt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        if (invoices.isEmpty()) {
                            Text(
                                "No transactions recorded yet for ${activeBusiness.name}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            invoices.take(8).forEach { inv ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedInvoicePreview = inv }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${inv.invoiceNumber} • ${inv.customerName.ifBlank { "Walk-in" }}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("${inv.docKindEnum().label} • ${inv.paymentMethod} • +${inv.loyaltyPointsEarned} pts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(formatMoney(inv.totalAmount, currency), style = MaterialTheme.typography.labelLarge)
                                            Text(inv.status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Icon(Icons.Default.Print, contentDescription = "Print Invoice", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedInvoicePreview != null) {
        InvoicePreviewAndPrintDialog(
            invoice = selectedInvoicePreview!!,
            business = activeBusiness,
            isBusy = isBusy,
            canCancelOrReturn = activeRole.canAccessPos,
            onCancelInvoice = onCancelInvoice,
            onDismiss = { selectedInvoicePreview = null }
        )
    }

    if (showRoleDialog) {
        AlertDialog(
            onDismissRequest = { showRoleDialog = false },
            title = { Text("Switch Role Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StaffRole.entries.forEach { r ->
                        Surface(
                            color = if (r == activeRole) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectRole(r)
                                    showRoleDialog = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(r.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    buildList {
                                        if (r.canAccessPos) add("POS")
                                        if (r.canEditInventory) add("Inventory")
                                        if (r.canManageProcurement) add("Procurement")
                                        if (r.canViewAccounting) add("Accounting")
                                        if (r.canManageSettings) add("Admin")
                                    }.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRoleDialog = false }) { Text("Close") }
            }
        )
    }
}
