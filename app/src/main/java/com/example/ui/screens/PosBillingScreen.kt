package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LocalAppStrings
import com.example.model.BarcodeLookupResult
import com.example.model.BarcodeType
import com.example.model.BillCompletionResult
import com.example.model.Branch
import com.example.model.Business
import com.example.model.CartEntry
import com.example.model.Customer
import com.example.model.CustomerMessageLog
import com.example.model.DocKind
import com.example.model.Invoice
import com.example.model.InvoiceStatus
import com.example.model.MessageChannel
import com.example.model.OfflineQueuedBill
import com.example.model.PaymentMethod
import com.example.model.Product
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.UiState
import com.example.ui.components.CameraBarcodeScannerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.InvoicePreviewAndPrintDialog
import com.example.ui.components.PosLiveBarcodeScannerPanel
import com.example.ui.components.PosScanFeedback
import com.example.ui.components.PosScanOutcome
import com.example.ui.components.SaleSuccessDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PosBillingScreen(
    business: Business?,
    activeBranch: Branch?,
    branches: List<Branch> = emptyList(),
    activeRole: StaffRole,
    activeCounter: String,
    productsState: UiState<List<Product>>,
    invoicesState: UiState<List<Invoice>>,
    customersState: UiState<List<Customer>>,
    messageHistoryState: UiState<List<CustomerMessageLog>>,
    offlineQueue: List<OfflineQueuedBill>,
    cart: List<CartEntry>,
    selectedCustomer: Customer?,
    couponCode: String,
    manualDiscount: Double,
    lastCompletedBill: BillCompletionResult?,
    isBusy: Boolean,
    onSelectCounter: (String) -> Unit,
    onAddToCart: (Product, Double) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onUpdateItemDiscount: (String, Double) -> Unit,
    onBarcodeLookup: (String) -> Boolean,
    onAutoGatherBarcode: (String, (BarcodeLookupResult) -> Unit) -> Unit,
    onSaveProduct: (
        existingId: String?,
        branchId: String,
        name: String,
        sku: String,
        barcode: String,
        skcCode: String,
        category: String,
        unit: String,
        variant: String,
        cost: Double,
        sell: Double,
        gst: Double,
        stock: Double,
        reorder: Double,
        batch: String,
        expiryMs: Long,
        addToCart: Boolean
    ) -> Unit,
    onSelectCustomer: (Customer?) -> Unit,
    onQuickCreateCustomer: (name: String, phone: String, email: String) -> Unit,
    onApplyCoupon: (String) -> Unit,
    onSetDiscount: (Double) -> Unit,
    onResumeHeldBill: (Invoice) -> Unit,
    onDeleteHeldBill: (String) -> Unit,
    onClearCart: () -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onDiscardOfflineBill: (String) -> Unit,
    onSendWhatsAppApi: (BillCompletionResult, String) -> Unit,
    onSendSmsApi: (BillCompletionResult, String) -> Unit,
    onManualShareLogged: (BillCompletionResult, MessageChannel, String) -> Unit,
    onRetryMessage: (CustomerMessageLog) -> Unit,
    onClearCompletedBill: () -> Unit,
    onCancelInvoice: (Invoice, String) -> Unit,
    onCheckout: (
        method: PaymentMethod,
        cash: Double,
        upi: Double,
        card: Double,
        wallet: Double,
        redeemPoints: Long,
        hold: Boolean,
        docKind: DocKind,
        depositPaid: Double,
        queueOffline: Boolean,
        notes: String,
        onComplete: (String) -> Unit
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    if (!activeRole.canAccessPos) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Default.PointOfSale,
                title = "POS Access Restricted",
                subtitle = "Current role '${activeRole.label}' does not have POS billing permissions. Switch role on the Dashboard if needed."
            )
        }
        return
    }

    val currency = business?.currencySymbol ?: "₹"
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val invoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val customers = (customersState as? UiState.Success)?.data ?: emptyList()
    val messageLogs = (messageHistoryState as? UiState.Success)?.data ?: emptyList()

    // O(1) barcode/SKU/SKC lookup index for fast scanning
    val quickCodeIndex = remember(products) {
        buildMap {
            products.forEach { p ->
                if (p.barcode.isNotBlank()) put(p.barcode.trim().uppercase(), p)
                if (p.sku.isNotBlank()) put(p.sku.trim().uppercase(), p)
                if (p.skcCode.isNotBlank()) put(p.skcCode.trim().uppercase(), p)
            }
        }
    }

    val heldAndQuotes = remember(invoices) {
        invoices.filter {
            val st = it.statusEnum()
            st == InvoiceStatus.HELD || st == InvoiceStatus.QUOTATION || st == InvoiceStatus.DEPOSIT
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var barcodeInput by remember { mutableStateOf("") }
    var scanMode by remember { mutableStateOf(BarcodeType.BARCODE) }
    var selectedCategory by remember { mutableStateOf("All") }
    var visibleLimit by remember { mutableIntStateOf(40) }
    var showCounterMenu by remember { mutableStateOf(false) }
    var showHeldSheet by remember { mutableStateOf(false) }
    var showOfflineSheet by remember { mutableStateOf(false) }
    var showMobileCartSheet by remember { mutableStateOf(false) }
    var isWideLayout by remember { mutableStateOf(false) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showLiveScanner by remember { mutableStateOf(false) }
    var showCameraScanner by remember { mutableStateOf(false) }
    var lastScanFeedback by remember { mutableStateOf<PosScanFeedback?>(null) }
    var autoFilledLookup by remember { mutableStateOf<BarcodeLookupResult?>(null) }
    var editingPosProduct by remember { mutableStateOf<Product?>(null) }
    var showPosProductEditor by remember { mutableStateOf(false) }
    var weighingProduct by remember { mutableStateOf<Product?>(null) }
    var previewInvoiceId by remember { mutableStateOf<String?>(null) }
    var voiceStatusMsg by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = showLiveScanner) { showLiveScanner = false }

    LaunchedEffect(searchQuery, selectedCategory) {
        delay(180)
        debouncedQuery = searchQuery.trim()
        visibleLimit = 40
    }

    fun triggerAutoGatherForCode(code: String) {
        onAutoGatherBarcode(code) { lookupRes ->
            if (lookupRes.alreadyInCatalog) {
                onBarcodeLookup(lookupRes.barcode)
                barcodeInput = ""
            } else {
                autoFilledLookup = lookupRes
                barcodeInput = ""
            }
        }
    }

    fun processLiveBarcodeScan(
        rawCode: String,
        openGatherOnMiss: Boolean,
        onOutcome: (PosScanOutcome) -> Unit = {}
    ) {
        val code = RetailDomainLogic.normalizeScanCode(rawCode)
        if (code.isEmpty() || isBusy) return
        val fastHit = quickCodeIndex[code]
            ?: RetailDomainLogic.matchProductByScannedCode(products, code)
        if (fastHit != null) {
            when {
                fastHit.recalled -> {
                    lastScanFeedback = PosScanFeedback(
                        code = code,
                        outcome = PosScanOutcome.RECALLED,
                        message = "RECALLED: ${fastHit.name}",
                        product = fastHit
                    )
                    onOutcome(PosScanOutcome.RECALLED)
                }
                fastHit.availableQty <= 0.0 -> {
                    lastScanFeedback = PosScanFeedback(
                        code = code,
                        outcome = PosScanOutcome.OUT_OF_STOCK,
                        message = "Out of stock: ${fastHit.name}",
                        product = fastHit
                    )
                    onOutcome(PosScanOutcome.OUT_OF_STOCK)
                }
                fastHit.weightBased || fastHit.unit.equals("kg", true) -> {
                    weighingProduct = fastHit
                    lastScanFeedback = PosScanFeedback(
                        code = code,
                        outcome = PosScanOutcome.WEIGHT_NEEDED,
                        message = "Enter weight: ${fastHit.name}",
                        product = fastHit
                    )
                    barcodeInput = ""
                    onOutcome(PosScanOutcome.WEIGHT_NEEDED)
                }
                else -> {
                    val alreadyInCart = cart.firstOrNull { it.product.id == fastHit.id }?.quantity ?: 0.0
                    if (alreadyInCart + 1.0 > fastHit.availableQty + 0.001) {
                        lastScanFeedback = PosScanFeedback(
                            code = code,
                            outcome = PosScanOutcome.OUT_OF_STOCK,
                            message = "Max stock reached: ${fastHit.name}",
                            product = fastHit
                        )
                        onOutcome(PosScanOutcome.OUT_OF_STOCK)
                    } else {
                        onAddToCart(fastHit, 1.0)
                        lastScanFeedback = PosScanFeedback(
                            code = code,
                            outcome = PosScanOutcome.ADDED,
                            message = "Added: ${fastHit.name}",
                            product = fastHit
                        )
                        barcodeInput = ""
                        onOutcome(PosScanOutcome.ADDED)
                    }
                }
            }
            return
        }
        if (openGatherOnMiss) {
            if (onBarcodeLookup(code)) {
                barcodeInput = ""
            } else {
                triggerAutoGatherForCode(code)
            }
        } else {
            lastScanFeedback = PosScanFeedback(
                code = code,
                outcome = PosScanOutcome.UNKNOWN,
                message = "Not in catalog — tap Add Item",
                product = null
            )
            onOutcome(PosScanOutcome.UNKNOWN)
        }
    }

    fun handlePosBarcodeOrGather(rawCode: String) {
        processLiveBarcodeScan(rawCode = rawCode, openGatherOnMiss = true)
    }

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                searchQuery = spoken
                voiceStatusMsg = null
            }
        }
    }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredProducts = remember(products, debouncedQuery, selectedCategory) {
        products.filter { p ->
            val matchCat = selectedCategory == "All" || p.category == selectedCategory
            val q = debouncedQuery
            val matchQuery = q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.sku.contains(q, ignoreCase = true) ||
                p.barcode.contains(q, ignoreCase = true) ||
                p.skcCode.contains(q, ignoreCase = true) ||
                p.serialNumbers.contains(q, ignoreCase = true)
            matchCat && matchQuery
        }
    }
    val pagedProducts = remember(filteredProducts, visibleLimit) {
        filteredProducts.take(visibleLimit)
    }

    val counterCount = (activeBranch?.counterCount ?: 3L).toInt().coerceIn(1, 12)
    val counters = remember(counterCount) { (1..counterCount).map { "Counter $it" } }

    val breakdown = remember(cart, manualDiscount, business?.invoiceRoundOffEnabled) {
        RetailDomainLogic.calculateBillBreakdown(
            cart = cart,
            overallDiscount = manualDiscount,
            redeemPoints = 0L,
            loyaltyPointValue = business?.loyaltyPointValue ?: 1.0,
            roundOffEnabled = business?.invoiceRoundOffEnabled ?: true
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp
        LaunchedEffect(isWide) { isWideLayout = isWide }

        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Stylish Branded RETAIL GO POS Header Strip
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(RetailGoDeepGreen, RetailGoFreshGreen)
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = Color.White,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_santrix_lockup),
                                        contentDescription = "SANTRIX",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .height(34.dp)
                                            .aspectRatio(720f / 333f)
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = business?.name?.ifBlank { "SANTRIX POS" } ?: "SANTRIX POS",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${activeBranch?.name ?: "Main Store"} • UPI QR Ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFDCFCE7),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    editingPosProduct = null
                                    autoFilledLookup = null
                                    showPosProductEditor = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RetailGoOrange,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("pos_add_product_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Product", fontWeight = FontWeight.Bold)
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box {
                                Surface(
                                    onClick = { showCounterMenu = true },
                                    color = Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Default.PointOfSale, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Text(activeCounter, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                DropdownMenu(expanded = showCounterMenu, onDismissRequest = { showCounterMenu = false }) {
                                    counters.forEach { c ->
                                        DropdownMenuItem(
                                            text = { Text(c) },
                                            onClick = { onSelectCounter(c); showCounterMenu = false }
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = { showHeldSheet = true },
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.RestorePage, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Text("Held (${heldAndQuotes.size})", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }

                            Surface(
                                onClick = { showOfflineSheet = true },
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.CloudOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Text("Sync (${offlineQueue.size})", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                }
                            }

                            Surface(
                                onClick = { showLiveScanner = !showLiveScanner },
                                color = if (showLiveScanner) RetailGoOrange else Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("pos_toggle_live_scan_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        Icons.Default.QrCodeScanner,
                                        contentDescription = if (showLiveScanner) "Hide live barcode scanner" else "Open live barcode scanner",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (showLiveScanner) "Scanning" else "Live Scan",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            if (!isWide) {
                                Surface(
                                    onClick = { showMobileCartSheet = true },
                                    color = Color.White,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("open_cart_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (cart.isNotEmpty()) {
                                                    Badge(containerColor = RetailGoOrange, contentColor = Color.White) {
                                                        Text("${cart.size}")
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.ShoppingBag, contentDescription = "Cart", tint = RetailGoDeepGreen, modifier = Modifier.size(16.dp))
                                        }
                                        Text(
                                            formatMoney(breakdown.grandTotal, currency),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = RetailGoDeepGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Voice Search + Barcode/QR/SKC Scanner Input
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name / SKU / IMEI...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = {
                                runCatching {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceSearch)
                                    }
                                    voiceLauncher.launch(intent)
                                }.onFailure {
                                    voiceStatusMsg = "Speech input unavailable on this device; type product name/SKU above."
                                }
                            }) {
                                Icon(Icons.Default.Mic, contentDescription = strings.voiceSearch)
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1.25f).testTag("pos_search_input")
                    )
                    OutlinedTextField(
                        value = barcodeInput,
                        onValueChange = { barcodeInput = it },
                        placeholder = { Text("Barcode / SKC") },
                        trailingIcon = {
                            Row {
                                IconButton(onClick = { handlePosBarcodeOrGather(barcodeInput) }) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Lookup ${scanMode.label}")
                                }
                                IconButton(
                                    onClick = { showLiveScanner = !showLiveScanner },
                                    modifier = Modifier.testTag("pos_camera_scan_btn")
                                ) {
                                    Icon(
                                        Icons.Default.PhotoCamera,
                                        contentDescription = if (showLiveScanner) "Close live barcode scanner" else "Open live barcode scanner",
                                        tint = if (showLiveScanner) RetailGoOrange else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            handlePosBarcodeOrGather(barcodeInput)
                        }),
                        modifier = Modifier.weight(1.05f).testTag("pos_barcode_input")
                    )
                }

                // Inline Continuous ML Kit Barcode Scanner Dock
                val suspendInlineScanner = showCameraScanner ||
                    showCheckoutDialog ||
                    showPosProductEditor ||
                    autoFilledLookup != null ||
                    weighingProduct != null ||
                    lastCompletedBill != null ||
                    previewInvoiceId != null ||
                    showMobileCartSheet

                AnimatedVisibility(
                    visible = showLiveScanner,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    PosLiveBarcodeScannerPanel(
                        currency = currency,
                        lastFeedback = lastScanFeedback,
                        cartQtyForProduct = { prodId ->
                            cart.firstOrNull { it.product.id == prodId }?.quantity ?: 0.0
                        },
                        suspendScanning = suspendInlineScanner,
                        onCodeScanned = { code, onOutcome ->
                            processLiveBarcodeScan(
                                rawCode = code,
                                openGatherOnMiss = false,
                                onOutcome = onOutcome
                            )
                        },
                        onQuickAdjustQty = { prod, delta ->
                            onUpdateQty(prod.id, delta)
                        },
                        onAddUnknownProduct = { code ->
                            triggerAutoGatherForCode(code)
                        },
                        onExpandFullScreen = {
                            showLiveScanner = false
                            showCameraScanner = true
                        },
                        onClose = { showLiveScanner = false }
                    )
                }

                if (voiceStatusMsg != null) {
                    Text(voiceStatusMsg!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(BarcodeType.entries) { bt ->
                        FilterChip(
                            selected = scanMode == bt,
                            onClick = { scanMode = bt },
                            label = { Text(bt.label) }
                        )
                    }
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                when (productsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Loading POS catalog...")
                    }
                    is UiState.Error -> ErrorBanner(productsState.message)
                    is UiState.Success -> {
                        if (filteredProducts.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Default.AddShoppingCart,
                                title = "No matching products",
                                subtitle = "Tap below to quickly add a new product or adjust your search filter.",
                                actionLabel = "+ Add New Product",
                                onAction = {
                                    editingPosProduct = null
                                    autoFilledLookup = null
                                    showPosProductEditor = true
                                }
                            )
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 156.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(pagedProducts, key = { it.id }) { prod ->
                                    val inCartEntry = cart.firstOrNull { it.product.id == prod.id }
                                    val catAccent = when (abs(prod.category.hashCode()) % 3) {
                                        0 -> RetailGoFreshGreen
                                        1 -> RetailGoOrange
                                        else -> RetailGoDeepGreen
                                    }
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                if (prod.weightBased || prod.unit.equals("kg", true)) {
                                                    weighingProduct = prod
                                                } else {
                                                    onAddToCart(prod, 1.0)
                                                }
                                            }
                                            .testTag("pos_product_${prod.sku}"),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (inCartEntry != null) Color(0xFFF0FDF4) else MaterialTheme.colorScheme.surface
                                        ),
                                        border = BorderStroke(
                                            width = if (inCartEntry != null) 1.5.dp else 1.dp,
                                            color = if (inCartEntry != null) RetailGoFreshGreen else MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                        ),
                                        shape = RoundedCornerShape(18.dp)
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .background(catAccent)
                                            )
                                            Column(
                                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = catAccent.copy(alpha = 0.14f),
                                                        shape = RoundedCornerShape(6.dp),
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    ) {
                                                        Text(
                                                            text = prod.category.ifBlank { prod.sku },
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (catAccent == RetailGoOrange) Color(0xFFC2410C) else RetailGoDeepGreen,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (prod.weightBased || prod.unit.equals("kg", true)) {
                                                            IconButton(onClick = { weighingProduct = prod }) {
                                                                Icon(Icons.Default.Scale, contentDescription = "Weighing scale", modifier = Modifier.size(18.dp))
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                editingPosProduct = prod
                                                                autoFilledLookup = null
                                                                showPosProductEditor = true
                                                            },
                                                            modifier = Modifier.testTag("pos_edit_product_${prod.sku}")
                                                        ) {
                                                            Icon(
                                                                Icons.Default.Edit,
                                                                contentDescription = "Edit ${prod.name}",
                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Text(
                                                    text = prod.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (inCartEntry != null) {
                                                        val qtyLbl = if (inCartEntry.quantity % 1.0 == 0.0) "${inCartEntry.quantity.toInt()} in cart" else "${String.format(Locale.US, "%.2f", inCartEntry.quantity)} in cart"
                                                        StatusPill(
                                                            label = qtyLbl,
                                                            containerColor = RetailGoOrange,
                                                            contentColor = Color.White
                                                        )
                                                    }
                                                    if (prod.recalled) {
                                                        StatusPill("RECALLED", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                                                    } else if (prod.rxRequired) {
                                                        StatusPill("Rx", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.Bottom
                                                ) {
                                                    Column {
                                                        Text(
                                                            text = formatMoney(prod.sellingPrice, currency),
                                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = RetailGoDeepGreen
                                                        )
                                                        Text(
                                                            text = "GST ${prod.gstPercent.toInt()}% • ${prod.sku}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = "${prod.availableQty.toInt()} ${prod.unit}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (prod.isLowStock) MaterialTheme.colorScheme.error else RetailGoFreshGreen
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (filteredProducts.size > pagedProducts.size) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        OutlinedButton(
                                            onClick = { visibleLimit += 40 },
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                        ) {
                                            Text("Load More (${filteredProducts.size - pagedProducts.size} remaining)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier.width(370.dp).fillMaxHeight()
                ) {
                    PosCartPanel(
                        currency = currency,
                        business = business,
                        cart = cart,
                        customers = customers,
                        selectedCustomer = selectedCustomer,
                        couponCode = couponCode,
                        manualDiscount = manualDiscount,
                        breakdown = breakdown,
                        isBusy = isBusy,
                        onUpdateQty = onUpdateQty,
                        onUpdateItemDiscount = onUpdateItemDiscount,
                        onSelectCustomer = onSelectCustomer,
                        onQuickCreateCustomer = onQuickCreateCustomer,
                        onApplyCoupon = onApplyCoupon,
                        onSetDiscount = onSetDiscount,
                        onClearCart = onClearCart,
                        onHoldBill = {
                            onCheckout(PaymentMethod.CASH, 0.0, 0.0, 0.0, 0.0, 0L, true, DocKind.INVOICE, 0.0, false, "Held at $activeCounter") {}
                        },
                        onSaveQuote = {
                            onCheckout(PaymentMethod.CASH, 0.0, 0.0, 0.0, 0.0, 0L, false, DocKind.QUOTATION, 0.0, false, "Quotation at $activeCounter") {
                                previewInvoiceId = it
                            }
                        },
                        onOpenCheckout = { showCheckoutDialog = true }
                    )
                }
            }
        }
    }

    if (showMobileCartSheet) {
        ModalBottomSheet(onDismissRequest = { showMobileCartSheet = false }) {
            Box(modifier = Modifier.fillMaxWidth().height(580.dp)) {
                PosCartPanel(
                    currency = currency,
                    business = business,
                    cart = cart,
                    customers = customers,
                    selectedCustomer = selectedCustomer,
                    couponCode = couponCode,
                    manualDiscount = manualDiscount,
                    breakdown = breakdown,
                    isBusy = isBusy,
                    onUpdateQty = onUpdateQty,
                    onUpdateItemDiscount = onUpdateItemDiscount,
                    onSelectCustomer = onSelectCustomer,
                    onQuickCreateCustomer = onQuickCreateCustomer,
                    onApplyCoupon = onApplyCoupon,
                    onSetDiscount = onSetDiscount,
                    onClearCart = onClearCart,
                    onHoldBill = {
                        onCheckout(PaymentMethod.CASH, 0.0, 0.0, 0.0, 0.0, 0L, true, DocKind.INVOICE, 0.0, false, "Held at $activeCounter") {
                            showMobileCartSheet = false
                        }
                    },
                    onSaveQuote = {
                        onCheckout(PaymentMethod.CASH, 0.0, 0.0, 0.0, 0.0, 0L, false, DocKind.QUOTATION, 0.0, false, "Quotation at $activeCounter") { invId ->
                            showMobileCartSheet = false
                            previewInvoiceId = invId
                        }
                    },
                    onOpenCheckout = {
                        showMobileCartSheet = false
                        showCheckoutDialog = true
                    }
                )
            }
        }
    }

    if (weighingProduct != null) {
        val wp = weighingProduct!!
        var weightInput by remember { mutableStateOf("1.0") }
        AlertDialog(
            onDismissRequest = { weighingProduct = null },
            title = { Text("Weighing Scale: ${wp.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Rate: ${formatMoney(wp.sellingPrice, currency)} / ${wp.unit} (Avail: ${wp.availableQty})")
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text("Measured Weight / Qty (${wp.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("0.25", "0.5", "1.0", "2.0", "5.0").forEach { preset ->
                            FilterChip(
                                selected = weightInput == preset,
                                onClick = { weightInput = preset },
                                label = { Text("$preset ${wp.unit}") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val qty = (weightInput.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.05)
                    onAddToCart(wp, qty)
                    weighingProduct = null
                }) { Text("Add to Bill") }
            },
            dismissButton = { TextButton(onClick = { weighingProduct = null }) { Text("Cancel") } }
        )
    }

    if (showHeldSheet) {
        ModalBottomSheet(onDismissRequest = { showHeldSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Held Bills, Quotations & Deposits (${heldAndQuotes.size})", style = MaterialTheme.typography.titleLarge)
                if (heldAndQuotes.isEmpty()) {
                    Text("No held bills, quotations, or deposit bookings right now.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(heldAndQuotes, key = { it.id }) { inv ->
                            Card(shape = RoundedCornerShape(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${inv.invoiceNumber} (${inv.status}) • ${inv.customerName}", style = MaterialTheme.typography.titleSmall)
                                        Text(inv.itemSummary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(formatMoney(inv.totalAmount, currency), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Row {
                                        TextButton(onClick = {
                                            onResumeHeldBill(inv)
                                            showHeldSheet = false
                                        }) { Text("Convert / Pay") }
                                        if (inv.statusEnum() == InvoiceStatus.HELD || inv.statusEnum() == InvoiceStatus.QUOTATION) {
                                            IconButton(onClick = { onDeleteHeldBill(inv.id) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Discard")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showOfflineSheet) {
        ModalBottomSheet(onDismissRequest = { showOfflineSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Offline Queue & Sync (${offlineQueue.size})", style = MaterialTheme.typography.titleLarge)
                    Button(onClick = onSyncOfflineQueue, enabled = offlineQueue.isNotEmpty() && !isBusy) {
                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sync All")
                    }
                }
                if (offlineQueue.isEmpty()) {
                    Text("All POS transactions are synchronized with Firestore.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(offlineQueue, key = { it.idempotencyKey }) { q ->
                            Card(shape = RoundedCornerShape(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${q.customerName} • ${formatMoney(q.totalAmount, currency)}", style = MaterialTheme.typography.titleSmall)
                                        Text("Key: ${q.idempotencyKey} • ${q.items.size} items", style = MaterialTheme.typography.bodySmall)
                                        if (q.conflictMessage.isNotBlank()) {
                                            Text(q.conflictMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    IconButton(onClick = { onDiscardOfflineBill(q.idempotencyKey) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Discard offline bill")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCheckoutDialog) {
        PosCheckoutPaymentDialog(
            currency = currency,
            business = business,
            cart = cart,
            manualDiscount = manualDiscount,
            approvalThreshold = business?.approvalThreshold ?: 2000.0,
            customer = selectedCustomer,
            isBusy = isBusy,
            onDismiss = { showCheckoutDialog = false },
            onConfirm = { method, cash, upi, card, wallet, redeemPts, docKind, depositPaid, queueOffline, notes ->
                onCheckout(method, cash, upi, card, wallet, redeemPts, false, docKind, depositPaid, queueOffline, notes) { invId ->
                    showCheckoutDialog = false
                    if (docKind != DocKind.INVOICE) {
                        previewInvoiceId = invId
                    }
                }
            }
        )
    }

    // Sale Success Screen (with Print, PDF, WhatsApp, SMS, Copy, Retry, Loyalty Summary)
    if (lastCompletedBill != null && previewInvoiceId == null) {
        val completedInv = invoices.firstOrNull { it.id == lastCompletedBill.invoiceId }
        SaleSuccessDialog(
            completed = lastCompletedBill,
            invoice = completedInv,
            business = business,
            messageLogs = messageLogs,
            isBusy = isBusy,
            onSendWhatsAppApi = { comp, body -> onSendWhatsAppApi(comp, body) },
            onSendSmsApi = { comp, body -> onSendSmsApi(comp, body) },
            onManualShareLogged = onManualShareLogged,
            onRetryMessage = onRetryMessage,
            onViewInvoice = { previewInvoiceId = lastCompletedBill.invoiceId },
            onNewBill = onClearCompletedBill
        )
    }

    if (previewInvoiceId != null) {
        val inv = invoices.firstOrNull { it.id == previewInvoiceId }
        if (inv != null) {
            InvoicePreviewAndPrintDialog(
                invoice = inv,
                business = business,
                isBusy = isBusy,
                canCancelOrReturn = activeRole.canAccessPos,
                onCancelInvoice = onCancelInvoice,
                onDismiss = {
                    previewInvoiceId = null
                    onClearCompletedBill()
                }
            )
        }
    }

    if (showCameraScanner) {
        val fb = lastScanFeedback
        val fbPositive = fb == null ||
            fb.outcome == PosScanOutcome.ADDED ||
            fb.outcome == PosScanOutcome.WEIGHT_NEEDED
        CameraBarcodeScannerDialog(
            title = "Rapid ML Kit Barcode Checkout",
            continuousMode = true,
            lastScanStatus = fb?.let {
                val p = it.product
                if (p != null && it.outcome == PosScanOutcome.ADDED) {
                    val qty = cart.firstOrNull { c -> c.product.id == p.id }?.quantity ?: 1.0
                    val qtyTxt = if (qty % 1.0 == 0.0) qty.toInt().toString() else String.format(Locale.US, "%.2f", qty)
                    "✓ ${p.name} • ${formatMoney(p.sellingPrice, currency)} (Qty: $qtyTxt)"
                } else {
                    "${it.message} (${it.code})"
                }
            },
            lastScanSuccess = fbPositive,
            cartCount = cart.size,
            onOpenCart = {
                showCameraScanner = false
                if (!isWideLayout) {
                    showMobileCartSheet = true
                }
            },
            onDismiss = { showCameraScanner = false },
            onBarcodeCaptured = { scannedCode ->
                processLiveBarcodeScan(rawCode = scannedCode, openGatherOnMiss = true)
            }
        )
    }

    if (showPosProductEditor || autoFilledLookup != null) {
        val prefill = autoFilledLookup
        val existingEdit = editingPosProduct
        ProductEditorDialog(
            existing = existingEdit,
            prefillLookup = prefill,
            branches = if (branches.isNotEmpty()) branches else listOfNotNull(activeBranch),
            defaultGst = business?.defaultTaxPercent ?: 5.0,
            isBusy = isBusy,
            showAddToCartOption = true,
            onLookupBarcode = onAutoGatherBarcode,
            onDismiss = {
                showPosProductEditor = false
                autoFilledLookup = null
                editingPosProduct = null
            },
            onSave = { brId, name, sku, barcode, skcCode, cat, unit, variant, cost, sell, gst, stock, reorder, batch, expMs, addToCart ->
                onSaveProduct(
                    existingEdit?.id,
                    brId, name, sku, barcode, skcCode, cat, unit, variant,
                    cost, sell, gst, stock, reorder, batch, expMs, addToCart
                )
                showPosProductEditor = false
                autoFilledLookup = null
                editingPosProduct = null
            }
        )
    }
}
