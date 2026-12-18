package com.example.ui.navigation

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.LocalAppStrings
import com.example.core.ThemeMode
import com.example.core.ThemePreferences
import com.example.core.stringsForLocale
import com.example.data.AiBusinessRepository
import com.example.data.OnlineStoreRepository
import com.example.data.RetailExpansionRepository
import com.example.data.RetailRepository
import com.example.model.AppUserMode
import com.example.model.FulfillmentStatus
import com.example.model.UiState
import com.example.ui.auth.signOutRetailFlow
import com.example.ui.components.BusinessOnboardingDialog
import com.example.ui.components.EditBusinessProfileDialog
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.CommunicationSettingsScreen
import com.example.ui.screens.CustomerStorefrontScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.IndustrySuiteScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.OperationsScreen
import com.example.ui.screens.PosBillingScreen
import com.example.ui.screens.ProductEditorDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailFlowTheme
import com.example.ui.viewmodel.OnlineStoreViewModel
import com.example.ui.viewmodel.RetailViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_POS = "pos"
const val ROUTE_INVENTORY = "inventory"
const val ROUTE_OPERATIONS = "operations"
const val ROUTE_SUITE = "industry_suite"
const val ROUTE_AI = "ai_insights"
const val ROUTE_MESSAGING = "communication_settings"

private data class NavDest(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun RetailFlowApp(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: RetailViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RetailViewModel(
                    repo = RetailRepository(db),
                    expRepo = RetailExpansionRepository(db),
                    onlineStoreRepo = OnlineStoreRepository(db),
                    aiRepo = AiBusinessRepository(),
                    prefs = ThemePreferences(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val onlineViewModel: OnlineStoreViewModel = viewModel(
        key = "online_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                OnlineStoreViewModel(
                    onlineRepo = OnlineStoreRepository(db),
                    prefs = ThemePreferences(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val appUserMode by onlineViewModel.appUserMode.collectAsStateWithLifecycle()

    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val appLocale by viewModel.appLocale.collectAsStateWithLifecycle()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val localizedStrings = remember(appLocale) { stringsForLocale(appLocale) }
    val destinations = remember(localizedStrings) {
        listOf(
            NavDest(ROUTE_DASHBOARD, localizedStrings.navHome, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
            NavDest(ROUTE_POS, localizedStrings.navPos, Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
            NavDest(ROUTE_INVENTORY, localizedStrings.navInventory, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
            NavDest(ROUTE_OPERATIONS, localizedStrings.navErp, Icons.Filled.BusinessCenter, Icons.Outlined.BusinessCenter),
            NavDest(ROUTE_SUITE, localizedStrings.navModules, Icons.Filled.Apps, Icons.Outlined.Apps),
            NavDest(ROUTE_AI, localizedStrings.navAi, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
        )
    }

    CompositionLocalProvider(LocalAppStrings provides localizedStrings) {
        RetailFlowTheme(darkTheme = useDark) {
            val navController = rememberNavController()
            val snackbarHostState = remember { SnackbarHostState() }
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD

            val businessesState by viewModel.businessesState.collectAsStateWithLifecycle()
            val activeBusiness by viewModel.activeBusiness.collectAsStateWithLifecycle()
            val branchesState by viewModel.branchesState.collectAsStateWithLifecycle()
            val activeBranch by viewModel.activeBranch.collectAsStateWithLifecycle()
            val productsState by viewModel.productsState.collectAsStateWithLifecycle()
            val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
            val movementsState by viewModel.stockMovementsState.collectAsStateWithLifecycle()
            val suppliersState by viewModel.suppliersState.collectAsStateWithLifecycle()
            val posState by viewModel.purchaseOrdersState.collectAsStateWithLifecycle()
            val customersState by viewModel.customersState.collectAsStateWithLifecycle()
            val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
            val employeesState by viewModel.employeesState.collectAsStateWithLifecycle()
            val auditState by viewModel.auditLogsState.collectAsStateWithLifecycle()

            val industryRecordsState by viewModel.industryRecordsState.collectAsStateWithLifecycle()
            val automationsState by viewModel.automationsState.collectAsStateWithLifecycle()
            val integrationsState by viewModel.integrationsState.collectAsStateWithLifecycle()
            val scheduledReportsState by viewModel.scheduledReportsState.collectAsStateWithLifecycle()
            val workforceLogsState by viewModel.workforceLogsState.collectAsStateWithLifecycle()
            val loyaltyTransactionsState by viewModel.loyaltyTransactionsState.collectAsStateWithLifecycle()
            val messageHistoryState by viewModel.messageHistoryState.collectAsStateWithLifecycle()

            val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
            val activeCounter by viewModel.activeCounter.collectAsStateWithLifecycle()
            val offlineQueue by viewModel.offlineQueue.collectAsStateWithLifecycle()
            val cart by viewModel.cart.collectAsStateWithLifecycle()
            val selectedCustomer by viewModel.selectedCustomer.collectAsStateWithLifecycle()
            val couponCode by viewModel.couponCode.collectAsStateWithLifecycle()
            val manualDiscount by viewModel.manualDiscount.collectAsStateWithLifecycle()
            val lastCompletedBill by viewModel.lastCompletedBill.collectAsStateWithLifecycle()
            val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
            val backupPreview by viewModel.backupPreview.collectAsStateWithLifecycle()
            val aiReportState by viewModel.aiReportState.collectAsStateWithLifecycle()
            val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()

            val storefrontsState by onlineViewModel.publicStorefrontsState.collectAsStateWithLifecycle()
            val selectedStoreFilterId by onlineViewModel.selectedStoreFilterId.collectAsStateWithLifecycle()
            val marketplaceListingsState by onlineViewModel.marketplaceListingsState.collectAsStateWithLifecycle()
            val wishlistKeys by onlineViewModel.wishlistKeys.collectAsStateWithLifecycle()
            val customerOrdersState by onlineViewModel.customerOrdersState.collectAsStateWithLifecycle()
            val sellerOrdersState by onlineViewModel.sellerOrdersState.collectAsStateWithLifecycle()
            val customerCart by onlineViewModel.customerCart.collectAsStateWithLifecycle()
            val lastPlacedOrder by onlineViewModel.lastPlacedOrder.collectAsStateWithLifecycle()
            val onlineBusy by onlineViewModel.isBusy.collectAsStateWithLifecycle()
            val sellerOnlineOrders = (sellerOrdersState as? UiState.Success)?.data ?: emptyList()
            val pendingOnlineOrderCount = sellerOnlineOrders.count { it.fulfillmentEnum() == FulfillmentStatus.PENDING }

            var showNewBusinessDialog by remember { mutableStateOf(false) }
            var showEditBusinessDialog by remember { mutableStateOf(false) }
            var showQuickSellDialog by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                viewModel.events.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }
            LaunchedEffect(Unit) {
                onlineViewModel.events.collect { msg ->
                    snackbarHostState.showSnackbar(msg)
                }
            }

            if (appUserMode == AppUserMode.CUSTOMER_SHOP) {
                CustomerStorefrontScreen(
                    storefrontsState = storefrontsState,
                    selectedStoreFilterId = selectedStoreFilterId,
                    marketplaceListingsState = marketplaceListingsState,
                    customerOrdersState = customerOrdersState,
                    cart = customerCart,
                    wishlistKeys = wishlistKeys,
                    lastPlacedOrder = lastPlacedOrder,
                    isBusy = onlineBusy,
                    defaultCustomerName = Firebase.auth.currentUser?.displayName.orEmpty(),
                    snackbarHostState = snackbarHostState,
                    onSelectStoreFilter = onlineViewModel::selectStoreFilter,
                    onToggleWishlist = onlineViewModel::toggleWishlist,
                    onAddToCart = onlineViewModel::addToCustomerCart,
                    onUpdateCartQty = onlineViewModel::updateCustomerCartQty,
                    onClearStoreFromCart = onlineViewModel::clearStoreFromCart,
                    onClearCart = onlineViewModel::clearCustomerCart,
                    onPlaceOrderForStore = onlineViewModel::placeOrderForStore,
                    onPlaceAllCartOrders = onlineViewModel::placeAllCartOrders,
                    onCancelOrder = onlineViewModel::customerCancelOrder,
                    onDismissOrderReceipt = onlineViewModel::dismissPlacedOrderReceipt,
                    onSwitchToSellerMode = { onlineViewModel.setAppUserMode(AppUserMode.SELLER_ERP) },
                    onSignOut = { signOutRetailFlow(credentialManager, scope) }
                )
            } else {
                val navigateTo: (String) -> Unit = { route ->
                    navController.navigate(route) {
                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 720.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.statusBars,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                destinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag("nav_${dest.route}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                destinations.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label, maxLines = 1) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            NavHost(
                                navController = navController,
                                startDestination = ROUTE_DASHBOARD
                            ) {
                                composable(ROUTE_DASHBOARD) {
                                    DashboardScreen(
                                        businessesState = businessesState,
                                        activeBusiness = activeBusiness,
                                        branchesState = branchesState,
                                        activeBranch = activeBranch,
                                        productsState = productsState,
                                        invoicesState = invoicesState,
                                        customersState = customersState,
                                        purchaseOrdersState = posState,
                                        ledgerState = ledgerState,
                                        industryRecordsState = industryRecordsState,
                                        offlineQueue = offlineQueue,
                                        activeRole = activeRole,
                                        themeMode = themeMode,
                                        appLocale = appLocale,
                                        isBusy = isBusy,
                                        onSelectBusiness = viewModel::selectBusiness,
                                        onSelectBranch = viewModel::selectBranch,
                                        onSelectRole = viewModel::setActiveRole,
                                        onSelectLocale = viewModel::setAppLocale,
                                        onCycleTheme = {
                                            val next = when (themeMode) {
                                                ThemeMode.SYSTEM -> ThemeMode.LIGHT
                                                ThemeMode.LIGHT -> ThemeMode.DARK
                                                ThemeMode.DARK -> ThemeMode.SYSTEM
                                            }
                                            viewModel.setThemeMode(next)
                                        },
                                        onOpenNewBusiness = { showNewBusinessDialog = true },
                                        onOpenEditBusiness = { showEditBusinessDialog = true },
                                        onNavigatePos = { navigateTo(ROUTE_POS) },
                                        onNavigateInventory = { navigateTo(ROUTE_INVENTORY) },
                                        onNavigateModules = { navigateTo(ROUTE_SUITE) },
                                        onNavigateAi = { navigateTo(ROUTE_AI) },
                                        onNavigateMessagingSettings = { navController.navigate(ROUTE_MESSAGING) },
                                        onCancelInvoice = viewModel::cancelInvoice,
                                        onSyncOfflineQueue = viewModel::syncOfflineQueue,
                                        onExportBackup = viewModel::exportBackupSnapshot,
                                        onSignOut = { signOutRetailFlow(credentialManager, scope) },
                                        pendingOnlineOrderCount = pendingOnlineOrderCount,
                                        onSwitchToCustomerShop = {
                                            activeBusiness?.let { _ ->
                                                viewModel.syncActiveStoreToOnline(true)
                                            }
                                            onlineViewModel.selectStoreFilter(null)
                                            onlineViewModel.setAppUserMode(AppUserMode.CUSTOMER_SHOP)
                                        },
                                        onPublishOnlineStore = { viewModel.syncActiveStoreToOnline(true) },
                                        onQuickSellProduct = { showQuickSellDialog = true }
                                    )
                                }
                                composable(ROUTE_MESSAGING) {
                                    CommunicationSettingsScreen(
                                        business = activeBusiness,
                                        activeRole = activeRole,
                                        messageHistoryState = messageHistoryState,
                                        isBusy = isBusy,
                                        onSaveSettings = viewModel::updateRetailGoSettings,
                                        onTestSmsGateway = viewModel::sendTestSmsMessage,
                                        onRetryMessage = viewModel::retryMessageLog,
                                        onNavigateBack = { navController.popBackStack() }
                                    )
                                }
                                composable(ROUTE_POS) {
                                    PosBillingScreen(
                                        business = activeBusiness,
                                        activeBranch = activeBranch,
                                        branches = (branchesState as? UiState.Success)?.data ?: emptyList(),
                                        activeRole = activeRole,
                                        activeCounter = activeCounter,
                                        productsState = productsState,
                                        invoicesState = invoicesState,
                                        customersState = customersState,
                                        messageHistoryState = messageHistoryState,
                                        offlineQueue = offlineQueue,
                                        cart = cart,
                                        selectedCustomer = selectedCustomer,
                                        couponCode = couponCode,
                                        manualDiscount = manualDiscount,
                                        lastCompletedBill = lastCompletedBill,
                                        isBusy = isBusy,
                                        onSelectCounter = viewModel::setActiveCounter,
                                        onAddToCart = viewModel::addToCart,
                                        onUpdateQty = viewModel::updateCartQty,
                                        onUpdateItemDiscount = viewModel::updateCartItemDiscount,
                                        onBarcodeLookup = viewModel::addProductByBarcode,
                                        onAutoGatherBarcode = viewModel::lookupBarcodeDetails,
                                        onSaveProduct = { existingId, brId, name, sku, barcode, skcCode, cat, unit, variant, cost, sell, gst, stock, reorder, batch, expMs, addToCart ->
                                            viewModel.saveProduct(
                                                existingId = existingId,
                                                branchId = brId,
                                                name = name,
                                                sku = sku,
                                                barcode = barcode,
                                                skcCode = skcCode,
                                                category = cat,
                                                unit = unit,
                                                variantLabel = variant,
                                                costPrice = cost,
                                                sellingPrice = sell,
                                                gstPercent = gst,
                                                stockQty = stock,
                                                reorderLevel = reorder,
                                                batchNumber = batch,
                                                expiryEpochMs = expMs,
                                                addToPosCartAfterCreate = addToCart
                                            )
                                        },
                                        onSelectCustomer = viewModel::selectCustomerForPos,
                                        onQuickCreateCustomer = { n, p, e ->
                                            viewModel.createCustomer(n, p, e, selectForPos = true)
                                        },
                                        onApplyCoupon = viewModel::applyCoupon,
                                        onSetDiscount = viewModel::setManualDiscount,
                                        onResumeHeldBill = viewModel::resumeHeldBill,
                                        onDeleteHeldBill = viewModel::deleteHeldBill,
                                        onClearCart = viewModel::clearCart,
                                        onSyncOfflineQueue = viewModel::syncOfflineQueue,
                                        onDiscardOfflineBill = viewModel::discardOfflineBill,
                                        onSendWhatsAppApi = { comp, body ->
                                            viewModel.sendBillMessageViaApi(comp, com.example.model.MessageChannel.WHATSAPP, body)
                                        },
                                        onSendSmsApi = { comp, body ->
                                            viewModel.sendBillMessageViaApi(comp, com.example.model.MessageChannel.SMS, body)
                                        },
                                        onManualShareLogged = viewModel::logManualShareEvent,
                                        onRetryMessage = viewModel::retryMessageLog,
                                        onClearCompletedBill = viewModel::clearCompletedBill,
                                        onCancelInvoice = viewModel::cancelInvoice,
                                        onCheckout = viewModel::submitPosCheckout
                                    )
                                }
                                composable(ROUTE_INVENTORY) {
                                    InventoryScreen(
                                        business = activeBusiness,
                                        activeRole = activeRole,
                                        branchesState = branchesState,
                                        productsState = productsState,
                                        invoicesState = invoicesState,
                                        movementsState = movementsState,
                                        suppliersState = suppliersState,
                                        purchaseOrdersState = posState,
                                        isBusy = isBusy,
                                        onSaveProduct = { existingId, brId, name, sku, barcode, skcCode, cat, unit, variant, cost, sell, gst, stock, reorder, batch, expMs ->
                                            viewModel.saveProduct(
                                                existingId = existingId,
                                                branchId = brId,
                                                name = name,
                                                sku = sku,
                                                barcode = barcode,
                                                skcCode = skcCode,
                                                category = cat,
                                                unit = unit,
                                                variantLabel = variant,
                                                costPrice = cost,
                                                sellingPrice = sell,
                                                gstPercent = gst,
                                                stockQty = stock,
                                                reorderLevel = reorder,
                                                batchNumber = batch,
                                                expiryEpochMs = expMs
                                            )
                                        },
                                        onLookupBarcode = viewModel::lookupBarcodeDetails,
                                        onImportSpreadsheetRows = viewModel::importProductsFromSpreadsheet,
                                        onSyncAllSkcCodes = viewModel::syncAllSkcCodes,
                                        onLogExcelExport = viewModel::logExcelAction,
                                        onUpdateProductExtensions = viewModel::updateProductExtensions,
                                        onAdjustOrTransfer = viewModel::adjustOrTransferStock,
                                        onReserveOrReconcileStock = viewModel::reserveOrReconcileStock,
                                        onCreateSupplier = viewModel::createSupplier,
                                        onCreatePoAdvanced = viewModel::createPurchaseOrderAdvanced,
                                        onConvertRfqToPo = viewModel::convertRfqToPo,
                                        onPerformThreeWayMatch = viewModel::performThreeWayMatch,
                                        onReceiveGrn = viewModel::receiveGrn,
                                        onToggleProductOnlinePublish = viewModel::toggleProductOnlinePublish,
                                        onSyncOnlineStore = { viewModel.syncActiveStoreToOnline(true) },
                                        onDeleteProduct = viewModel::deleteProduct,
                                        onResetProductList = viewModel::resetProductList
                                    )
                                }
                                composable(ROUTE_OPERATIONS) {
                                    OperationsScreen(
                                        business = activeBusiness,
                                        activeRole = activeRole,
                                        branchesState = branchesState,
                                        productsState = productsState,
                                        invoicesState = invoicesState,
                                        customersState = customersState,
                                        loyaltyTransactionsState = loyaltyTransactionsState,
                                        ledgerState = ledgerState,
                                        employeesState = employeesState,
                                        workforceLogsState = workforceLogsState,
                                        industryRecordsState = industryRecordsState,
                                        automationsState = automationsState,
                                        integrationsState = integrationsState,
                                        scheduledReportsState = scheduledReportsState,
                                        auditLogsState = auditState,
                                        isBusy = isBusy,
                                        onProcessReturn = viewModel::processReturn,
                                        onCancelInvoice = viewModel::cancelInvoice,
                                        onCreateCustomer = { n, p, e -> viewModel.createCustomer(n, p, e) },
                                        onUpdateCustomerConsent = viewModel::updateCustomerConsent,
                                        onUpdateCustomerCrm = viewModel::updateCustomerCrm,
                                        onAddLedgerEntry = viewModel::addLedgerEntry,
                                        onPostDoubleEntryVoucher = viewModel::postDoubleEntryVoucher,
                                        onCreateEmployee = viewModel::createEmployee,
                                        onClockInOut = viewModel::clockInOutEmployee,
                                        onRequestOrDecideLeave = viewModel::requestOrDecideLeave,
                                        onRunPayroll = viewModel::runPayroll,
                                        onCreateBranch = viewModel::createBranch,
                                        onUpdatePlan = viewModel::updatePlan,
                                        onUpdateGovernance = viewModel::updateGovernance,
                                        onSaveIndustryRecord = { m, t, c, s, pRef, sRef, amt, qty, notes ->
                                            viewModel.saveIndustryRecord(m, t, c, s, pRef, sRef, amt, qty, notes)
                                        },
                                        onSaveAutomationRule = viewModel::saveAutomationRule,
                                        onRunOrToggleAutomation = viewModel::runOrToggleAutomation,
                                        onSaveIntegration = viewModel::saveIntegration,
                                        onToggleIntegration = viewModel::toggleIntegration,
                                        onSaveScheduledReport = viewModel::saveScheduledReport,
                                        onExportBackup = viewModel::exportBackupSnapshot
                                    )
                                }
                                composable(ROUTE_SUITE) {
                                    IndustrySuiteScreen(
                                        business = activeBusiness,
                                        productsState = productsState,
                                        invoicesState = invoicesState,
                                        suppliersState = suppliersState,
                                        purchaseOrdersState = posState,
                                        industryRecordsState = industryRecordsState,
                                        isBusy = isBusy,
                                        onSaveIndustryRecord = { m, t, c, s, pRef, sRef, amt, qty, notes ->
                                            viewModel.saveIndustryRecord(m, t, c, s, pRef, sRef, amt, qty, notes)
                                        },
                                        onUpdateIndustryStatus = { rec, next ->
                                            viewModel.updateIndustryStatus(rec, next)
                                        },
                                        onPlaceOnlineOrder = viewModel::placeOnlineOrder,
                                        onAdvanceOnlineOrder = viewModel::advanceOnlineOrder,
                                        onProcessReturn = viewModel::processReturn,
                                        onToggleProductRecall = { prod ->
                                            viewModel.updateProductExtensions(
                                                product = prod,
                                                binLocation = prod.binLocation,
                                                barcodeType = prod.barcodeTypeEnum(),
                                                weightBased = prod.weightBased,
                                                publishedOnline = prod.publishedOnline,
                                                recalled = !prod.recalled,
                                                rxRequired = prod.rxRequired,
                                                warrantyMonths = prod.warrantyMonths,
                                                serialNumbers = prod.serialNumbers,
                                                sizeAttr = prod.sizeAttr,
                                                colorAttr = prod.colorAttr,
                                                customAttributes = prod.customAttributes
                                            )
                                        },
                                        onCreateCentralPo = viewModel::createPurchaseOrderAdvanced,
                                        customerOnlineOrders = sellerOnlineOrders,
                                        onSyncOnlineStore = { viewModel.syncActiveStoreToOnline(true) },
                                        onPreviewOnlineStore = {
                                            activeBusiness?.let { biz ->
                                                viewModel.syncActiveStoreToOnline(true)
                                                onlineViewModel.selectStoreFilter(biz.id)
                                            }
                                            onlineViewModel.setAppUserMode(AppUserMode.CUSTOMER_SHOP)
                                        },
                                        onResetProductList = viewModel::resetProductList,
                                        onAdvanceCustomerOnlineOrder = { order, next, markPaid ->
                                            onlineViewModel.sellerAdvanceOrder(
                                                order = order,
                                                nextStatus = next,
                                                markPaymentVerified = markPaid,
                                                defaultBranchId = activeBranch?.id.orEmpty(),
                                                role = activeRole,
                                                onSuccess = { viewModel.sendOnlineOrderAutoSms(order, next) }
                                            )
                                        }
                                    )
                                }
                                composable(ROUTE_AI) {
                                    AiAssistantScreen(
                                        business = activeBusiness,
                                        aiReportState = aiReportState,
                                        chatMessages = chatMessages,
                                        onRunIntelligenceScan = viewModel::runBusinessIntelligenceScan,
                                        onAskQuestion = viewModel::askAiAssistant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            if (showQuickSellDialog) {
                ProductEditorDialog(
                    existing = null,
                    branches = (branchesState as? UiState.Success)?.data ?: emptyList(),
                    defaultGst = activeBusiness?.typeEnum()?.defaultGst ?: 5.0,
                    isBusy = isBusy,
                    showAddToCartOption = false,
                    onLookupBarcode = viewModel::lookupBarcodeDetails,
                    onDismiss = { showQuickSellDialog = false },
                    onSave = { brId, name, sku, barcode, skcCode, cat, unit, variant, cost, sell, gst, stock, reorder, batch, expMs, _ ->
                        viewModel.saveProduct(
                            existingId = null,
                            branchId = brId,
                            name = name,
                            sku = sku,
                            barcode = barcode,
                            skcCode = skcCode,
                            category = cat,
                            unit = unit,
                            variantLabel = variant,
                            costPrice = cost,
                            sellingPrice = sell,
                            gstPercent = gst,
                            stockQty = stock,
                            reorderLevel = reorder,
                            batchNumber = batch,
                            expiryEpochMs = expMs,
                            addToPosCartAfterCreate = false
                        )
                        showQuickSellDialog = false
                    }
                )
            }

            if (showNewBusinessDialog) {
                BusinessOnboardingDialog(
                    isDismissible = true,
                    isBusy = isBusy,
                    onDismiss = { showNewBusinessDialog = false },
                    onSubmit = { name, type, gstin, curr, addr, phone, brName, city, starter ->
                        viewModel.createBusiness(name, type, gstin, curr, addr, phone, brName, city, starter) {
                            showNewBusinessDialog = false
                        }
                    }
                )
            }

            if (showEditBusinessDialog && activeBusiness != null) {
                EditBusinessProfileDialog(
                    business = activeBusiness!!,
                    isBusy = isBusy,
                    onDismiss = { showEditBusinessDialog = false },
                    onSave = { name, type, gstin, curr, addr, phone, upiId, upiPayee ->
                        viewModel.updateBusinessProfile(name, type, gstin, curr, addr, phone, upiId, upiPayee) {
                            showEditBusinessDialog = false
                        }
                    }
                )
            }

            if (backupPreview != null) {
                AlertDialog(
                    onDismissRequest = viewModel::clearBackupPreview,
                    title = { Text("Backup & Recovery Snapshot") },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = backupPreview.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily)
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = viewModel::clearBackupPreview) { Text("Close") }
                    }
                )
            }
        }
    }
}
