package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ExcelWorkbookService
import com.example.core.LocalAppStrings
import com.example.core.ReportExportService
import com.example.model.BarcodeLookupResult
import com.example.model.BarcodeType
import com.example.model.Branch
import com.example.model.Business
import com.example.model.ImportedProductRow
import com.example.model.Invoice
import com.example.model.MovementType
import com.example.model.PoOrderKind
import com.example.model.PoStatus
import com.example.model.Product
import com.example.model.PurchaseOrder
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.StockMovement
import com.example.model.Supplier
import com.example.model.ThreeWayMatchStatus
import com.example.model.UiState
import com.example.ui.components.CameraBarcodeScannerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDate
import com.example.ui.components.formatMoney

private enum class CatalogFilter(val label: String) {
    ALL("All"),
    FIFO("FIFO"),
    FEFO("FEFO"),
    LOW_STOCK("Low Stock"),
    RECALLED("Recalled")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
    business: Business?,
    activeRole: StaffRole,
    branchesState: UiState<List<Branch>>,
    productsState: UiState<List<Product>>,
    invoicesState: UiState<List<Invoice>> = UiState.Success(emptyList()),
    movementsState: UiState<List<StockMovement>>,
    suppliersState: UiState<List<Supplier>>,
    purchaseOrdersState: UiState<List<PurchaseOrder>>,
    isBusy: Boolean,
    onSaveProduct: (
        existingId: String?,
        branchId: String,
        name: String,
        sku: String,
        barcode: String,
        skcCode: String,
        category: String,
        unit: String,
        variantLabel: String,
        costPrice: Double,
        sellingPrice: Double,
        gstPercent: Double,
        stockQty: Double,
        reorderLevel: Double,
        batchNumber: String,
        expiryEpochMs: Long
    ) -> Unit,
    onLookupBarcode: (String, (BarcodeLookupResult) -> Unit) -> Unit,
    onImportSpreadsheetRows: (List<ImportedProductRow>) -> Unit,
    onSyncAllSkcCodes: () -> Unit,
    onLogExcelExport: (String, String) -> Unit,
    onUpdateProductExtensions: (
        product: Product,
        binLocation: String,
        barcodeType: BarcodeType,
        weightBased: Boolean,
        publishedOnline: Boolean,
        recalled: Boolean,
        rxRequired: Boolean,
        warrantyMonths: Long,
        serialNumbers: String,
        sizeAttr: String,
        colorAttr: String,
        customAttributes: String
    ) -> Unit,
    onAdjustOrTransfer: (Product, MovementType, Double, String, String) -> Unit,
    onReserveOrReconcileStock: (Product, Double?, Double?, String?, String) -> Unit,
    onCreateSupplier: (String, String, String, String, String) -> Unit,
    onCreatePoAdvanced: (Supplier, Product, Double, Double, PoOrderKind, Double, Boolean, String) -> Unit,
    onConvertRfqToPo: (PurchaseOrder) -> Unit,
    onPerformThreeWayMatch: (PurchaseOrder, Double, Long) -> Unit,
    onReceiveGrn: (PurchaseOrder) -> Unit,
    onToggleProductOnlinePublish: (Product) -> Unit = {},
    onSyncOnlineStore: () -> Unit = {},
    onDeleteProduct: (Product) -> Unit = {},
    onResetProductList: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Catalog", strings.warehouseBins, strings.supplierRfq, "Movements")
    val currency = business?.currencySymbol ?: "₹"

    val branches = (branchesState as? UiState.Success)?.data ?: emptyList()
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val invoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val movements = (movementsState as? UiState.Success)?.data ?: emptyList()
    val suppliers = (suppliersState as? UiState.Success)?.data ?: emptyList()
    val pos = (purchaseOrdersState as? UiState.Success)?.data ?: emptyList()

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var scannedPrefill by remember { mutableStateOf<BarcodeLookupResult?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }
    var showInventoryScanner by remember { mutableStateOf(false) }
    var extendingProduct by remember { mutableStateOf<Product?>(null) }
    var barcodeProduct by remember { mutableStateOf<Product?>(null) }
    var adjustProduct by remember { mutableStateOf<Product?>(null) }
    var binProduct by remember { mutableStateOf<Product?>(null) }
    var showSupplierDialog by remember { mutableStateOf(false) }
    var showPoDialog by remember { mutableStateOf(false) }
    var matchPo by remember { mutableStateOf<PurchaseOrder?>(null) }
    var showResetCatalogDialog by remember { mutableStateOf(false) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }
    var search by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(CatalogFilter.ALL) }
    var excelNotice by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val saveXlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(ExcelWorkbookService.MIME_XLSX)
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val res = withContext(Dispatchers.IO) {
                    val bytes = ExcelWorkbookService.buildXlsxBytes(business, products, invoices)
                    ExcelWorkbookService.writeXlsxToUri(context, uri, bytes)
                }
                res.onSuccess {
                    excelNotice = "Saved ${products.size} SKC products & ${invoices.size} bills to Excel (.xlsx) storage."
                    onLogExcelExport("EXCEL_SAVED_DEVICE", "Exported ${products.size} SKC products & ${invoices.size} bills to .xlsx")
                }.onFailure { err ->
                    excelNotice = "Excel save error: ${err.localizedMessage}"
                }
            }
        }
    }

    val importSpreadsheetLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val mime = context.contentResolver.getType(uri).orEmpty()
                        val name = uri.lastPathSegment.orEmpty()
                        val isXlsx = mime.contains("spreadsheetml") || name.endsWith(".xlsx", ignoreCase = true)
                        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: ByteArray(0)
                        ExcelWorkbookService.parseSpreadsheetBytes(rawBytes, hintIsXlsx = isXlsx)
                    }
                }
                res.onSuccess { rows ->
                    if (rows.isEmpty()) {
                        excelNotice = "No product rows detected in selected spreadsheet."
                    } else {
                        excelNotice = "Importing ${rows.size} SKC rows from Excel/CSV..."
                        onImportSpreadsheetRows(rows)
                    }
                }.onFailure { err ->
                    excelNotice = "Spreadsheet read failed: ${err.localizedMessage}"
                }
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            when {
                selectedTab == 0 && activeRole.canEditInventory && business != null -> {
                    FloatingActionButton(
                        onClick = { editingProduct = null; scannedPrefill = null; showProductDialog = true },
                        modifier = Modifier.testTag("add_product_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add product")
                    }
                }
                selectedTab == 2 && activeRole.canManageProcurement && business != null -> {
                    FloatingActionButton(
                        onClick = { if (suppliers.isEmpty()) showSupplierDialog = true else showPoDialog = true },
                        modifier = Modifier.testTag("add_po_fab")
                    ) {
                        Icon(Icons.Default.LocalShipping, contentDescription = "Create PO or RFQ")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, maxLines = 1) }
                    )
                }
            }

            if (business == null) {
                Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    EmptyStateCard(
                        icon = Icons.Default.Inventory2,
                        title = "No Active Business",
                        subtitle = "Create or select a business on the Home tab to manage SKUs, warehouse bins, and procurement."
                    )
                }
                return@Scaffold
            }

            when (selectedTab) {
                // 0: Catalog with Camera Scan + SKC + Excel (.xlsx) Storage + FIFO/FEFO filters
                0 -> {
                    val filtered = remember(products, search, filterMode) {
                        val q = search.trim()
                        val searched = if (q.isEmpty()) products else products.filter {
                            it.name.contains(q, true) || it.sku.contains(q, true) ||
                                it.barcode.contains(q, true) || it.skcCode.contains(q, true) ||
                                it.binLocation.contains(q, true)
                        }
                        when (filterMode) {
                            CatalogFilter.ALL -> searched
                            CatalogFilter.FIFO -> searched.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                            CatalogFilter.FEFO -> searched.sortedBy { if (it.expiryEpochMs > 0L) it.expiryEpochMs else Long.MAX_VALUE }
                            CatalogFilter.LOW_STOCK -> searched.filter { it.isLowStock }
                            CatalogFilter.RECALLED -> searched.filter { it.recalled }
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = search,
                                onValueChange = { search = it },
                                placeholder = { Text("Search name, SKC, SKU, barcode, or bin...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (activeRole.canEditInventory) {
                                        IconButton(
                                            onClick = { showInventoryScanner = true },
                                            modifier = Modifier.testTag("inventory_camera_scan_btn")
                                        ) {
                                            Icon(Icons.Default.PhotoCamera, contentDescription = "Scan barcode to auto-fill product")
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CatalogFilter.entries.forEach { f ->
                                    FilterChip(
                                        selected = filterMode == f,
                                        onClick = { filterMode = f },
                                        label = { Text(f.label) }
                                    )
                                }
                            }
                        }
                        item {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (activeRole.canEditInventory) {
                                    OutlinedButton(
                                        onClick = { showInventoryScanner = true },
                                        modifier = Modifier.testTag("scan_autofill_btn")
                                    ) {
                                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Scan & Fill")
                                    }
                                    OutlinedButton(
                                        onClick = onSyncAllSkcCodes,
                                        enabled = !isBusy && products.isNotEmpty(),
                                        modifier = Modifier.testTag("sync_skc_btn")
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sync SKC")
                                    }
                                    OutlinedButton(
                                        onClick = onSyncOnlineStore,
                                        enabled = !isBusy && products.isNotEmpty(),
                                        modifier = Modifier.testTag("sync_online_store_btn")
                                    ) {
                                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Publish Online")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            importSpreadsheetLauncher.launch(
                                                arrayOf(
                                                    ExcelWorkbookService.MIME_XLSX,
                                                    "application/vnd.ms-excel",
                                                    "text/csv",
                                                    "text/comma-separated-values"
                                                )
                                            )
                                        },
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("import_excel_btn")
                                    ) {
                                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Import Excel")
                                    }
                                    if (products.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = { showResetCatalogDialog = true },
                                            enabled = !isBusy,
                                            modifier = Modifier.testTag("reset_product_list_button")
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteSweep,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("Reset List", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        saveXlsxLauncher.launch(ExcelWorkbookService.defaultWorkbookFilename(business.name))
                                    },
                                    enabled = products.isNotEmpty(),
                                    modifier = Modifier.testTag("save_xlsx_btn")
                                ) {
                                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save .xlsx")
                                }
                                OutlinedButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            val shareRes = withContext(Dispatchers.IO) {
                                                val bytes = ExcelWorkbookService.buildXlsxBytes(business, products, invoices)
                                                ExcelWorkbookService.shareXlsxFile(
                                                    context = context,
                                                    fileName = ExcelWorkbookService.defaultWorkbookFilename(business.name),
                                                    bytes = bytes,
                                                    chooserTitle = "Share Excel (.xlsx) Workbook"
                                                )
                                            }
                                            shareRes.onSuccess {
                                                onLogExcelExport("EXCEL_SHARED", "Shared .xlsx workbook (${products.size} SKC products)")
                                            }.onFailure { err ->
                                                excelNotice = "Excel share failed: ${err.localizedMessage}"
                                            }
                                        }
                                    },
                                    enabled = products.isNotEmpty(),
                                    modifier = Modifier.testTag("share_xlsx_btn")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share .xlsx")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val csv = ReportExportService.buildProductsAgeingCsv(business, filtered)
                                        ReportExportService.writeAndShareTextFile(
                                            context = context,
                                            fileName = "inventory_ageing_${business.id.take(6)}.csv",
                                            mimeType = "text/csv",
                                            content = csv,
                                            chooserTitle = strings.exportCsv
                                        )
                                    },
                                    enabled = filtered.isNotEmpty()
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("CSV")
                                }
                            }
                        }
                        if (excelNotice != null) {
                            item {
                                StatusPill(
                                    label = excelNotice!!,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        if (productsState is UiState.Error) {
                            item { ErrorBanner(productsState.message) }
                        } else if (products.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Inventory2,
                                    title = "Product List Empty (0 Items)",
                                    subtitle = "Your catalog has no items. Tap + to add a product, scan a barcode, or import from Excel.",
                                    actionLabel = if (activeRole.canEditInventory) "Add Product" else null,
                                    onAction = if (activeRole.canEditInventory) {
                                        { editingProduct = null; scannedPrefill = null; showProductDialog = true }
                                    } else null
                                )
                            }
                        } else if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.Inventory2,
                                    title = "No Matching SKUs",
                                    subtitle = "Adjust your search or filter chips to inspect catalog items."
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { p ->
                                val branchName = branches.firstOrNull { it.id == p.branchId }?.name ?: "Main"
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(p.name, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    "${p.sku} • $branchName • ${p.category}" +
                                                        if (p.binLocation.isNotBlank()) " • Bin ${p.binLocation}" else "",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row {
                                                IconButton(onClick = { barcodeProduct = p }) {
                                                    Icon(Icons.Default.QrCode2, contentDescription = "View Barcode & QR Label")
                                                }
                                                if (activeRole.canEditInventory) {
                                                    IconButton(onClick = { extendingProduct = p }) {
                                                        Icon(Icons.Default.Tune, contentDescription = "Industry & Bin Attributes")
                                                    }
                                                    IconButton(onClick = { editingProduct = p; showProductDialog = true }) {
                                                        Icon(Icons.Default.Edit, contentDescription = "Edit Product")
                                                    }
                                                    IconButton(
                                                        onClick = { deletingProduct = p },
                                                        modifier = Modifier.testTag("delete_product_${p.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Default.DeleteOutline,
                                                            contentDescription = "Delete Product",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            val displaySkc = p.skcCode.ifBlank {
                                                RetailDomainLogic.generateSkcCode(p.category, p.barcode, p.sku)
                                            }
                                            StatusPill(
                                                label = displaySkc,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            StatusPill(
                                                label = p.barcodeTypeEnum().label,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            if (activeRole.canEditInventory) {
                                                FilterChip(
                                                    selected = p.publishedOnline,
                                                    onClick = { onToggleProductOnlinePublish(p) },
                                                    enabled = !isBusy && !p.recalled,
                                                    label = { Text(if (p.publishedOnline) "Online ✓" else "Offline") }
                                                )
                                            } else if (p.publishedOnline) {
                                                StatusPill("Online", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                            }
                                            if (p.rxRequired) {
                                                StatusPill("Rx Only", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                            }
                                            if (p.recalled) {
                                                StatusPill("RECALLED", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                                            }
                                            if (p.sizeAttr.isNotBlank() || p.colorAttr.isNotBlank()) {
                                                StatusPill(
                                                    "${p.sizeAttr}/${p.colorAttr}".trim('/'),
                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (p.warrantyMonths > 0L) {
                                                StatusPill(
                                                    "${p.warrantyMonths}m Warranty",
                                                    MaterialTheme.colorScheme.surfaceVariant,
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Cost ${formatMoney(p.costPrice, currency)} → Sell ${formatMoney(p.sellingPrice, currency)} (GST ${p.gstPercent.toInt()}%)",
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                            StatusPill(
                                                label = "Avail ${p.availableQty.toInt()} / ${p.stockQty.toInt()} ${p.unit}",
                                                containerColor = if (p.isLowStock) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = if (p.isLowStock) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 1: Warehouse Bins, Stock Reservation, Inventory Ageing, FEFO & Physical Stocktake
                1 -> {
                    val now = System.currentTimeMillis()
                    val ageCounts = remember(products) {
                        val map = mutableMapOf("0-30d" to 0, "31-60d" to 0, "61-90d" to 0, "90+d" to 0)
                        products.forEach { p ->
                            val d = p.createdAt?.toDate()?.let { ((now - it.time) / 86_400_000L).coerceAtLeast(0L) } ?: 0L
                            val bucket = RetailDomainLogic.computeAgeBucket(d)
                            map[bucket] = (map[bucket] ?: 0) + 1
                        }
                        map
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Warehouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("Inventory Ageing & FEFO Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        ageCounts.forEach { (bucket, count) ->
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(bucket, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text("$count SKUs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (products.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.SwapHoriz,
                                    title = "No Inventory Batches",
                                    subtitle = "Add products in Catalog to assign warehouse bins, reserve stock, and perform physical stocktake."
                                )
                            }
                        } else {
                            items(
                                products.sortedBy { if (it.expiryEpochMs > 0L) it.expiryEpochMs else Long.MAX_VALUE },
                                key = { it.id }
                            ) { p ->
                                val branchName = branches.firstOrNull { it.id == p.branchId }?.name ?: "Main"
                                val daysLeft = if (p.expiryEpochMs > 0L) ((p.expiryEpochMs - now) / 86_400_000L).toInt() else null
                                val ageDays = p.createdAt?.toDate()?.let { ((now - it.time) / 86_400_000L).coerceAtLeast(0L) } ?: 0L
                                val ageBucket = RetailDomainLogic.computeAgeBucket(ageDays)
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(p.name, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "Branch: $branchName • Bin: ${p.binLocation.ifBlank { "Unassigned" }} • Batch: ${p.batchNumber.ifBlank { "Standard" }}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    "OnHand: ${p.stockQty.toInt()} • Reserved: ${p.reservedQty.toInt()} • Age: $ageBucket" +
                                                        (daysLeft?.let { " • Exp: ${formatDate(p.expiryEpochMs)} (${it}d)" } ?: ""),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (daysLeft != null && daysLeft <= 30) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        if (activeRole.canEditInventory) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(onClick = { binProduct = p }) {
                                                    Text(strings.stocktake)
                                                }
                                                OutlinedButton(onClick = { adjustProduct = p }) {
                                                    Text("Adjust / Transfer")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2: Supplier Portal, RFQ, Vendor Comparison, 3-Way Matching & Performance
                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Supplier Portal & SLA (${suppliers.size})", style = MaterialTheme.typography.titleMedium)
                                if (activeRole.canManageProcurement) {
                                    TextButton(onClick = { showSupplierDialog = true }) { Text("+ Add Supplier") }
                                }
                            }
                        }
                        if (suppliers.size >= 2) {
                            item {
                                val topRated = suppliers.maxByOrNull { it.rating * 100 + it.onTimePercent }
                                val fastest = suppliers.minByOrNull { it.leadTimeDays }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Column {
                                            Text("Vendor Comparison Matrix", style = MaterialTheme.typography.labelLarge)
                                            Text(
                                                "Best SLA: ${topRated?.name} (${topRated?.rating}★, ${topRated?.onTimePercent}% on-time) • Fastest Lead: ${fastest?.name} (${fastest?.leadTimeDays}d)",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (suppliers.isEmpty()) {
                            item {
                                Text("No suppliers registered yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            items(suppliers, key = { it.id }) { sup ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${sup.name} • ${sup.rating}★", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${sup.category.ifBlank { "General" }} • On-time ${sup.onTimePercent}% • Lead ${sup.leadTimeDays}d",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Text(
                                            "Payable: ${formatMoney(sup.balancePayable, currency)}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("RFQ, Central PO & 3-Way Match (${pos.size})", style = MaterialTheme.typography.titleMedium)
                                if (activeRole.canManageProcurement && suppliers.isNotEmpty() && products.isNotEmpty()) {
                                    TextButton(onClick = { showPoDialog = true }) { Text("+ New PO / RFQ") }
                                }
                            }
                        }
                        if (pos.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.LocalShipping,
                                    title = "No Purchase Orders or RFQs",
                                    subtitle = "Issue an RFQ quote or Purchase Order, receive GRN, and verify 3-way matching."
                                )
                            }
                        } else {
                            items(pos, key = { it.id }) { po ->
                                val matchEnum = po.matchStatusEnum()
                                val kindEnum = po.orderKindEnum()
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${po.poNumber} • ${po.supplierName}", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${kindEnum.label} • ${po.parsedItems().firstOrNull()?.let { "${it.qty.toInt()}x ${it.name}" } ?: ""} • ${formatMoney(po.totalAmount, currency)}",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            StatusPill(
                                                label = matchEnum.label,
                                                containerColor = when (matchEnum) {
                                                    ThreeWayMatchStatus.MATCHED -> MaterialTheme.colorScheme.primaryContainer
                                                    ThreeWayMatchStatus.VARIANCE -> MaterialTheme.colorScheme.errorContainer
                                                    ThreeWayMatchStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                contentColor = when (matchEnum) {
                                                    ThreeWayMatchStatus.MATCHED -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    ThreeWayMatchStatus.VARIANCE -> MaterialTheme.colorScheme.onErrorContainer
                                                    ThreeWayMatchStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Status: ${po.statusEnum().label}" + if (po.centralProcurement) " • Central Hub" else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (activeRole.canManageProcurement) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    if (po.statusEnum() == PoStatus.DRAFT || kindEnum == PoOrderKind.RFQ) {
                                                        OutlinedButton(onClick = { onConvertRfqToPo(po) }, enabled = !isBusy) {
                                                            Text("Convert RFQ→PO")
                                                        }
                                                    } else if (po.statusEnum() == PoStatus.ORDERED) {
                                                        Button(onClick = { onReceiveGrn(po) }, enabled = !isBusy) {
                                                            Text("Receive GRN")
                                                        }
                                                    } else if (po.statusEnum() == PoStatus.RECEIVED_GRN) {
                                                        OutlinedButton(onClick = { matchPo = po }, enabled = !isBusy) {
                                                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("3-Way Match")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3: Stock Movements Audit
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (movementsState is UiState.Error) {
                            item { ErrorBanner(movementsState.message) }
                        } else if (movements.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.SwapHoriz,
                                    title = "No Stock Movements",
                                    subtitle = "POS sales, GRN receipts, reservations, transfers, and stocktake adjustments appear here."
                                )
                            }
                        } else {
                            items(movements, key = { it.id }) { mov ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(mov.productName, style = MaterialTheme.typography.titleSmall)
                                            Text("${mov.typeEnum().label} • ${mov.note}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            val prefix = if (mov.deltaQty > 0) "+" else ""
                                            Text(
                                                "$prefix${mov.deltaQty.toInt()}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (mov.deltaQty >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                            )
                                            Text("Bal: ${mov.balanceAfter.toInt()}", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductDialog) {
        ProductEditorDialog(
            existing = editingProduct,
            prefillLookup = scannedPrefill,
            branches = branches,
            defaultGst = business?.defaultTaxPercent ?: 12.0,
            isBusy = isBusy,
            onLookupBarcode = onLookupBarcode,
            onDismiss = { showProductDialog = false; scannedPrefill = null },
            onSave = { brId, name, sku, barcode, skcCode, cat, unit, variant, cost, sell, gst, stock, reorder, batch, expMs, _ ->
                onSaveProduct(editingProduct?.id, brId, name, sku, barcode, skcCode, cat, unit, variant, cost, sell, gst, stock, reorder, batch, expMs)
                showProductDialog = false
                scannedPrefill = null
            }
        )
    }

    if (showInventoryScanner) {
        CameraBarcodeScannerDialog(
            title = "Scan Product Barcode to Auto-Fill",
            onDismiss = { showInventoryScanner = false },
            onBarcodeCaptured = { scannedCode ->
                showInventoryScanner = false
                onLookupBarcode(scannedCode) { lookupRes ->
                    val existingMatch = products.firstOrNull {
                        it.barcode.equals(lookupRes.barcode, ignoreCase = true) ||
                            (it.skcCode.isNotBlank() && it.skcCode.equals(lookupRes.skcCode, ignoreCase = true))
                    }
                    editingProduct = existingMatch
                    scannedPrefill = if (existingMatch == null) lookupRes else null
                    showProductDialog = true
                }
            }
        )
    }

    if (extendingProduct != null) {
        val target = extendingProduct!!
        ProductExtensionsDialog(
            product = target,
            isBusy = isBusy,
            onDismiss = { extendingProduct = null },
            onSave = { bin, bt, weight, online, recalled, rx, warranty, serials, size, color, custom ->
                onUpdateProductExtensions(target, bin, bt, weight, online, recalled, rx, warranty, serials, size, color, custom)
                extendingProduct = null
            }
        )
    }

    if (binProduct != null) {
        val target = binProduct!!
        BinAndStocktakeDialog(
            product = target,
            isBusy = isBusy,
            onDismiss = { binProduct = null },
            onSubmit = { resQty, physQty, bin, note ->
                onReserveOrReconcileStock(target, resQty, physQty, bin, note)
                binProduct = null
            }
        )
    }

    if (barcodeProduct != null) {
        BarcodeAndQrLabelDialog(
            product = barcodeProduct!!,
            currency = currency,
            onDismiss = { barcodeProduct = null }
        )
    }

    if (adjustProduct != null) {
        StockAdjustDialog(
            product = adjustProduct!!,
            branches = branches,
            isBusy = isBusy,
            onDismiss = { adjustProduct = null },
            onSubmit = { type, delta, targetBr, note ->
                onAdjustOrTransfer(adjustProduct!!, type, delta, targetBr, note)
                adjustProduct = null
            }
        )
    }

    if (showSupplierDialog) {
        SupplierDialog(
            isBusy = isBusy,
            onDismiss = { showSupplierDialog = false },
            onSave = { n, ph, em, gs, cat ->
                onCreateSupplier(n, ph, em, gs, cat)
                showSupplierDialog = false
            }
        )
    }

    if (showPoDialog && suppliers.isNotEmpty() && products.isNotEmpty()) {
        CreateAdvancedPoDialog(
            suppliers = suppliers,
            products = products,
            isBusy = isBusy,
            onDismiss = { showPoDialog = false },
            onSave = { sup, prod, qty, cost, kind, quote, central, notes ->
                onCreatePoAdvanced(sup, prod, qty, cost, kind, quote, central, notes)
                showPoDialog = false
            }
        )
    }

    if (matchPo != null) {
        val targetPo = matchPo!!
        ThreeWayMatchDialog(
            po = targetPo,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { matchPo = null },
            onSubmit = { billAmt, rating ->
                onPerformThreeWayMatch(targetPo, billAmt, rating)
                matchPo = null
            }
        )
    }

    if (showResetCatalogDialog) {
        AlertDialog(
            onDismissRequest = { showResetCatalogDialog = false },
            title = { Text("Reset Product List to Empty?") },
            text = {
                Text("This clears all ${products.size} product items from your Catalog, POS Billing, and Online Storefront so you start with 0 items.\n\nYour Store Profile (${business?.name ?: "your store"}), bills, customers, and UPI settings will NOT be removed.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetCatalogDialog = false
                        onResetProductList()
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_reset_product_list")
                ) {
                    Text("Reset (0 Items)")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetCatalogDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (deletingProduct != null) {
        val target = deletingProduct!!
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("Remove this item from Inventory, POS Billing, and Online Storefront.") },
            confirmButton = {
                Button(
                    onClick = {
                        deletingProduct = null
                        onDeleteProduct(target)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) { Text("Cancel") }
            }
        )
    }
}
