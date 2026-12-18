package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLocale
import com.example.core.CustomerMessagingService
import com.example.core.ThemeMode
import com.example.core.ThemePreferences
import com.example.data.AiBusinessRepository
import com.example.data.BarcodeLookupService
import com.example.data.OnlineStoreRepository
import com.example.data.RetailExpansionRepository
import com.example.data.RetailRepository
import com.example.model.AccountType
import com.example.model.AiIntelligenceReport
import com.example.model.AutomationAction
import com.example.model.AutomationRule
import com.example.model.AutomationTrigger
import com.example.model.BarcodeLookupResult
import com.example.model.BarcodeType
import com.example.model.BillCompletionResult
import com.example.model.Branch
import com.example.model.BranchType
import com.example.model.Business
import com.example.model.BusinessType
import com.example.model.CartEntry
import com.example.model.ChatMessage
import com.example.model.Customer
import com.example.model.CustomerMessageLog
import com.example.model.CustomerSegment
import com.example.model.DocKind
import com.example.model.Employee
import com.example.model.EntryType
import com.example.model.FulfillmentStatus
import com.example.model.ImportedProductRow
import com.example.model.IndustryModuleType
import com.example.model.IndustryRecord
import com.example.model.IntegrationCategory
import com.example.model.IntegrationConnector
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.InvoiceTemplate
import com.example.model.MembershipPlan
import com.example.model.MessageChannel
import com.example.model.MessageDeliveryStatus
import com.example.model.MessageTemplateKind
import com.example.model.MovementType
import com.example.model.OfflineQueuedBill
import com.example.model.PaymentMethod
import com.example.model.PoOrderKind
import com.example.model.Product
import com.example.model.PurchaseOrder
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.SubscriptionTier
import com.example.model.Supplier
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WorkforceLog
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "RetailViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

@OptIn(ExperimentalCoroutinesApi::class)
class RetailViewModel(
    private val repo: RetailRepository,
    private val expRepo: RetailExpansionRepository,
    private val onlineStoreRepo: OnlineStoreRepository,
    private val aiRepo: AiBusinessRepository,
    private val prefs: ThemePreferences,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ThemeMode.SYSTEM)

    val appLocale: StateFlow<AppLocale> = prefs.appLocale
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppLocale.ENGLISH)

    val activeRole: StateFlow<StaffRole> = prefs.activeRole
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StaffRole.OWNER)

    val activeCounter: StateFlow<String> = prefs.activeCounter
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "Counter 1")

    val offlineQueue: StateFlow<List<OfflineQueuedBill>> = prefs.offlineQueueJson
        .map { parseOfflineQueue(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Stream error ($label)", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repo.observeUserProfile(currentUserId).toUiState("profile")

    val businessesState: StateFlow<UiState<List<Business>>> =
        repo.observeBusinesses(currentUserId).toUiState("businesses")

    val activeBusiness: StateFlow<Business?> = combine(
        businessesState,
        userProfile,
        prefs.activeBusinessId
    ) { bizState, profileState, prefBizId ->
        val list = (bizState as? UiState.Success)?.data ?: emptyList()
        val profileBizId = (profileState as? UiState.Success)?.data?.activeBusinessId
        list.firstOrNull { it.id == prefBizId }
            ?: list.firstOrNull { it.id == profileBizId }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private inline fun <T> observeForActiveBusiness(
        label: String,
        crossinline fetcher: (String) -> Flow<List<T>>
    ): StateFlow<UiState<List<T>>> =
        activeBusiness.flatMapLatest { biz ->
            if (biz == null) flowOf(emptyList()) else fetcher(biz.id)
        }.toUiState(label)

    val branchesState = observeForActiveBusiness("branches") { repo.observeBranches(currentUserId, it) }
    val productsState = observeForActiveBusiness("products") { repo.observeProducts(currentUserId, it) }
    val invoicesState = observeForActiveBusiness("invoices") { repo.observeInvoices(currentUserId, it) }
    val stockMovementsState = observeForActiveBusiness("movements") { repo.observeStockMovements(currentUserId, it) }
    val suppliersState = observeForActiveBusiness("suppliers") { repo.observeSuppliers(currentUserId, it) }
    val purchaseOrdersState = observeForActiveBusiness("purchaseOrders") { repo.observePurchaseOrders(currentUserId, it) }
    val customersState = observeForActiveBusiness("customers") { repo.observeCustomers(currentUserId, it) }
    val ledgerState = observeForActiveBusiness("ledger") { repo.observeLedgerEntries(currentUserId, it) }
    val employeesState = observeForActiveBusiness("employees") { repo.observeEmployees(currentUserId, it) }
    val auditLogsState = observeForActiveBusiness("auditLogs") { repo.observeAuditLogs(currentUserId, it) }

    val industryRecordsState = observeForActiveBusiness("industryRecords") { expRepo.observeIndustryRecords(currentUserId, it) }
    val automationsState = observeForActiveBusiness("automations") { expRepo.observeAutomations(currentUserId, it) }
    val integrationsState = observeForActiveBusiness("integrations") { expRepo.observeIntegrations(currentUserId, it) }
    val scheduledReportsState = observeForActiveBusiness("scheduledReports") { expRepo.observeScheduledReports(currentUserId, it) }
    val workforceLogsState = observeForActiveBusiness("workforceLogs") { expRepo.observeWorkforceLogs(currentUserId, it) }
    val loyaltyTransactionsState = observeForActiveBusiness("loyaltyTransactions") { repo.observeLoyaltyTransactions(currentUserId, it) }
    val messageHistoryState = observeForActiveBusiness("messageHistory") { repo.observeMessageHistory(currentUserId, it) }

    val activeBranch: StateFlow<Branch?> = combine(
        branchesState,
        prefs.activeBranchId
    ) { branchUi, prefBranchId ->
        val list = (branchUi as? UiState.Success)?.data ?: emptyList()
        list.firstOrNull { it.id == prefBranchId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    // POS Cart & Billing State
    private val _cart = MutableStateFlow<List<CartEntry>>(emptyList())
    val cart = _cart.asStateFlow()

    private val _heldInvoiceId = MutableStateFlow<String?>(null)
    val heldInvoiceId = _heldInvoiceId.asStateFlow()

    private val _selectedCustomer = MutableStateFlow<Customer?>(null)
    val selectedCustomer = _selectedCustomer.asStateFlow()

    private val _couponCode = MutableStateFlow("")
    val couponCode = _couponCode.asStateFlow()

    private val _manualDiscount = MutableStateFlow(0.0)
    val manualDiscount = _manualDiscount.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    private val _lastCompletedBill = MutableStateFlow<BillCompletionResult?>(null)
    val lastCompletedBill = _lastCompletedBill.asStateFlow()

    private val _backupPreview = MutableStateFlow<String?>(null)
    val backupPreview = _backupPreview.asStateFlow()

    private val _aiReportState = MutableStateFlow<UiState<AiIntelligenceReport?>>(UiState.Success(null))
    val aiReportState = _aiReportState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages = _chatMessages.asStateFlow()

    private val chatHistory = mutableListOf<Content>()
    private val migratedBusinesses = mutableSetOf<String>()
    private var checkedStorefrontRecovery = false

    init {
        viewModelScope.launch {
            repo.ensureUserProfile()
        }
        viewModelScope.launch {
            businessesState.collect { state ->
                if (state is UiState.Success && state.data.isEmpty() && !checkedStorefrontRecovery) {
                    checkedStorefrontRecovery = true
                    val ownedStores = onlineStoreRepo.findOwnedStorefronts(currentUserId)
                    if (ownedStores.isNotEmpty()) {
                        var firstRestoredId: String? = null
                        ownedStores.forEach { st ->
                            repo.restoreBusinessFromStorefront(st, activeRole.value)
                                .onSuccess { id ->
                                    if (firstRestoredId == null) firstRestoredId = id
                                }
                        }
                        firstRestoredId?.let { id ->
                            prefs.setActiveBusinessId(id)
                            repo.setActiveBusinessId(id)
                            emitEvent("Restored your store profile (${ownedStores.first().storeName}).")
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            activeBusiness.collect { biz ->
                if (biz != null) {
                    prefs.setActiveBusinessId(biz.id)
                    if (migratedBusinesses.add(biz.id)) {
                        repo.migrateBusinessSchemaIfNeeded(biz, activeRole.value)
                        val prefLoc = AppLocale.entries.firstOrNull { it.code == biz.localeCode }
                        if (prefLoc != null && biz.localeCode != "en") {
                            prefs.setAppLocale(prefLoc)
                        }
                    }
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAppLocale(locale: AppLocale) {
        viewModelScope.launch {
            prefs.setAppLocale(locale)
            activeBusiness.value?.let { biz ->
                repo.updateBusinessGovernance(
                    bizId = biz.id,
                    localeCode = locale.code,
                    invoiceTemplate = biz.templateEnum(),
                    approvalThreshold = biz.approvalThreshold,
                    enabledModules = biz.enabledModules,
                    customFieldLabels = biz.customFieldLabels,
                    franchiseParentId = biz.franchiseParentId,
                    role = activeRole.value
                )
            }
        }
    }

    fun setActiveRole(role: StaffRole) {
        viewModelScope.launch { prefs.setActiveRole(role) }
    }

    fun setActiveCounter(counter: String) {
        viewModelScope.launch { prefs.setActiveCounter(counter) }
    }

    fun selectBusiness(bizId: String) {
        viewModelScope.launch {
            prefs.setActiveBusinessId(bizId)
            repo.setActiveBusinessId(bizId)
            clearCart()
        }
    }

    fun selectBranch(branchId: String) {
        viewModelScope.launch { prefs.setActiveBranchId(branchId) }
    }

    fun clearBackupPreview() {
        _backupPreview.value = null
    }

    // --- POS Cart Operations ---
    fun addToCart(product: Product, qtyToAdd: Double = 1.0) {
        if (product.recalled) {
            emitEvent("BLOCKED: ${product.name} batch ${product.batchNumber} is under Pharmacy Recall!")
            return
        }
        if (product.availableQty <= 0.0) {
            emitEvent("${product.name} has 0 unreserved stock available.")
            return
        }
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val existing = current[idx]
            if (existing.quantity + qtyToAdd > product.availableQty + 0.001) {
                emitEvent("Only ${product.availableQty} ${product.unit} available (unreserved).")
                return
            }
            current[idx] = existing.copy(quantity = existing.quantity + qtyToAdd)
        } else {
            val safeQty = qtyToAdd.coerceAtMost(product.availableQty).coerceAtLeast(0.05)
            current.add(CartEntry(product = product, quantity = safeQty))
        }
        _cart.value = current
        reapplyActiveCouponIfAny()
    }

    fun updateCartQty(productId: String, delta: Double) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        val entry = current[idx]
        val next = entry.quantity + delta
        if (next <= 0.001) {
            current.removeAt(idx)
        } else if (next > entry.product.availableQty + 0.001) {
            emitEvent("Max available stock is ${entry.product.availableQty}")
            return
        } else {
            current[idx] = entry.copy(quantity = next)
        }
        if (current.isEmpty()) {
            _cart.value = emptyList()
            _heldInvoiceId.value = null
            _couponCode.value = ""
            _manualDiscount.value = 0.0
        } else {
            _cart.value = current
            reapplyActiveCouponIfAny()
        }
    }

    fun updateCartItemDiscount(productId: String, discount: Double) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        val entry = current[idx]
        current[idx] = entry.copy(itemDiscount = discount.coerceIn(0.0, entry.lineSubtotal))
        _cart.value = current
        reapplyActiveCouponIfAny()
    }

    private fun reapplyActiveCouponIfAny() {
        val code = _couponCode.value.trim().uppercase()
        if (code.isEmpty()) return
        val subtotal = _cart.value.sumOf { it.lineTotal }
        when (code) {
            "SAVE10" -> _manualDiscount.value = subtotal * 0.10
            "VIP15" -> _manualDiscount.value = subtotal * 0.15
            "FLAT50" -> _manualDiscount.value = minOf(50.0, subtotal)
        }
    }

    fun addProductByBarcode(code: String): Boolean {
        val trimmed = code.trim()
        if (trimmed.isEmpty()) return false
        val products = (productsState.value as? UiState.Success)?.data ?: return false
        val match = com.example.model.RetailDomainLogic.matchProductByScannedCode(products, trimmed)
        return if (match != null) {
            addToCart(match)
            val tag = match.skcCode.ifBlank { match.barcodeTypeEnum().label }
            emitEvent("Scanned ($tag): ${match.name}")
            true
        } else {
            false
        }
    }

    fun lookupBarcodeDetails(
        barcode: String,
        onResult: (BarcodeLookupResult) -> Unit
    ) {
        val clean = barcode.trim()
        if (clean.isEmpty()) return
        val catalog = (productsState.value as? UiState.Success)?.data ?: emptyList()
        val biz = activeBusiness.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = BarcodeLookupService.lookupProductDetails(clean, catalog, biz, aiRepo)
                emitEvent("Auto-gathered via ${res.sourceLabel}: ${res.name.ifBlank { res.barcode }}")
                onResult(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emitEvent(e.localizedMessage ?: "Auto-lookup failed; enter details manually.")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun selectCustomerForPos(customer: Customer?) {
        _selectedCustomer.value = customer
    }

    fun applyCoupon(code: String) {
        val clean = code.trim().uppercase()
        _couponCode.value = clean
        val subtotal = _cart.value.sumOf { it.lineTotal }
        _manualDiscount.value = when (clean) {
            "SAVE10" -> (subtotal * 0.10)
            "FLAT50" -> minOf(50.0, subtotal)
            "VIP15" -> (subtotal * 0.15)
            "" -> 0.0
            else -> {
                emitEvent("Coupon tag $clean applied.")
                _manualDiscount.value
            }
        }
    }

    fun setManualDiscount(amount: Double) {
        _manualDiscount.value = amount.coerceAtLeast(0.0)
    }

    fun resumeHeldBill(invoice: Invoice) {
        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        val customers = (customersState.value as? UiState.Success)?.data ?: emptyList()
        val restored = invoice.parsedItems().mapNotNull { item ->
            val p = products.firstOrNull { it.id == item.productId } ?: return@mapNotNull null
            CartEntry(
                product = p,
                quantity = item.qty.coerceAtMost(p.stockQty).coerceAtLeast(0.05),
                itemDiscount = item.discountAmount
            )
        }
        val restoredItemDisc = restored.sumOf { it.clampedItemDiscount }
        val overallOnly = when {
            invoice.overallDiscountAmount > 0.0 -> invoice.overallDiscountAmount
            invoice.itemDiscountTotal > 0.0 -> kotlin.math.max(0.0, invoice.discountAmount - invoice.itemDiscountTotal)
            else -> kotlin.math.max(0.0, invoice.discountAmount - restoredItemDisc)
        }
        _cart.value = restored
        _heldInvoiceId.value = invoice.id
        _selectedCustomer.value = customers.firstOrNull { it.id == invoice.customerId }
        _couponCode.value = invoice.couponCode
        _manualDiscount.value = overallOnly
        emitEvent("Loaded ${invoice.docKindEnum().label} ${invoice.invoiceNumber}")
    }

    fun clearCart() {
        _cart.value = emptyList()
        _heldInvoiceId.value = null
        _selectedCustomer.value = null
        _couponCode.value = ""
        _manualDiscount.value = 0.0
    }

    fun clearCompletedBill() {
        _lastCompletedBill.value = null
    }

    // --- POS Checkout + Idempotency + Offline Queue ---
    fun submitPosCheckout(
        paymentMethod: PaymentMethod,
        cashAmount: Double,
        upiAmount: Double,
        cardAmount: Double,
        walletAmount: Double = 0.0,
        redeemPoints: Long,
        holdBill: Boolean,
        docKind: DocKind = DocKind.INVOICE,
        depositPaid: Double = 0.0,
        queueOffline: Boolean = false,
        notes: String,
        onComplete: (String) -> Unit
    ) {
        if (_isBusy.value) return
        val biz = activeBusiness.value ?: return
        val branch = activeBranch.value ?: return
        val cartSnapshot = _cart.value
        if (cartSnapshot.isEmpty()) return
        val idemKey = "idem_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        val cashier = (userProfile.value as? UiState.Success)?.data?.displayName.orEmpty()

        if (queueOffline) {
            viewModelScope.launch {
                val breakdown = RetailDomainLogic.calculateBillBreakdown(
                    cart = cartSnapshot,
                    overallDiscount = _manualDiscount.value,
                    redeemPoints = redeemPoints,
                    loyaltyPointValue = biz.loyaltyPointValue,
                    roundOffEnabled = biz.invoiceRoundOffEnabled
                )
                val queued = OfflineQueuedBill(
                    idempotencyKey = idemKey,
                    businessId = biz.id,
                    branchId = branch.id,
                    counterName = activeCounter.value,
                    customerId = _selectedCustomer.value?.id.orEmpty(),
                    customerName = _selectedCustomer.value?.name ?: "Walk-in Customer",
                    paymentMethod = paymentMethod.name,
                    cashAmount = cashAmount,
                    upiAmount = upiAmount,
                    cardAmount = cardAmount,
                    walletAmount = walletAmount,
                    discountAmount = _manualDiscount.value,
                    couponCode = _couponCode.value,
                    redeemPoints = redeemPoints,
                    notes = notes,
                    totalAmount = breakdown.grandTotal,
                    createdEpochMs = System.currentTimeMillis(),
                    items = cartSnapshot.map {
                        InvoiceLineItem(
                            productId = it.product.id,
                            name = it.product.name,
                            sku = it.product.sku,
                            category = it.product.category,
                            qty = it.quantity,
                            unitPrice = it.product.sellingPrice,
                            discountAmount = it.clampedItemDiscount,
                            gstPercent = it.product.gstPercent,
                            lineTotal = it.lineTotal
                        )
                    }
                )
                val updated = offlineQueue.value + queued
                prefs.setOfflineQueueJson(encodeOfflineQueue(updated))
                clearCart()
                emitEvent("Saved offline bill ($idemKey). Ready for sync & conflict check.")
            }
            return
        }

        val overallDiscountSnapshot = _manualDiscount.value
        val itemDiscountSnapshot = cartSnapshot.sumOf { it.clampedItemDiscount }
        val totalDiscountSnapshot = overallDiscountSnapshot + itemDiscountSnapshot
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.submitPosBill(
                    bizId = biz.id,
                    branchId = branch.id,
                    counterName = activeCounter.value,
                    cashierName = cashier,
                    heldInvoiceId = _heldInvoiceId.value,
                    cart = cartSnapshot,
                    customer = _selectedCustomer.value,
                    paymentMethod = paymentMethod,
                    cashAmount = cashAmount,
                    upiAmount = upiAmount,
                    cardAmount = cardAmount,
                    walletAmount = walletAmount,
                    discountAmount = overallDiscountSnapshot,
                    couponCode = _couponCode.value,
                    redeemPoints = redeemPoints,
                    loyaltyRupeesPerPoint = biz.loyaltyRupeesPerPoint,
                    loyaltyPointValue = biz.loyaltyPointValue,
                    roundOffEnabled = biz.invoiceRoundOffEnabled,
                    templateStyle = biz.templateEnum(),
                    holdBill = holdBill,
                    docKind = docKind,
                    depositPaid = depositPaid,
                    idempotencyKey = idemKey,
                    approvalThreshold = biz.approvalThreshold,
                    notes = notes,
                    role = activeRole.value
                )
                res.onSuccess { completed ->
                    clearCart()
                    evaluateAutoRulesForBill(biz.id, completed.totalAmount, totalDiscountSnapshot, biz.approvalThreshold)
                    if (!holdBill && docKind != DocKind.QUOTATION) {
                        cartSnapshot.forEach { entry ->
                            val updatedProd = if (docKind == DocKind.DEPOSIT) {
                                entry.product.copy(reservedQty = entry.product.reservedQty + entry.quantity)
                            } else {
                                entry.product.copy(stockQty = kotlin.math.max(0.0, entry.product.stockQty - entry.quantity))
                            }
                            runCatching { onlineStoreRepo.syncSingleProductOnline(biz, updatedProd) }
                        }
                    }
                    if (!holdBill && docKind == DocKind.INVOICE) {
                        _lastCompletedBill.value = completed
                        if (completed.customerPhone.isNotBlank()) {
                            if (biz.autoSendBillMessage) {
                                viewModelScope.launch {
                                    dispatchAutomatedBillMessage(biz, completed, MessageChannel.WHATSAPP)
                                }
                            }
                            if (biz.autoSendSmsMessage) {
                                viewModelScope.launch {
                                    dispatchAutomatedBillMessage(biz, completed, MessageChannel.SMS)
                                }
                            }
                        }
                    }
                    val label = when {
                        holdBill -> "Bill placed on hold"
                        docKind == DocKind.QUOTATION -> "Quotation saved"
                        docKind == DocKind.DEPOSIT -> "Advance deposit & stock reservation saved"
                        else -> "Invoice ${completed.invoiceNumber} completed"
                    }
                    emitEvent(label)
                    onComplete(completed.invoiceId)
                }.onFailure { err ->
                    emitEvent(err.localizedMessage ?: "Checkout failed")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun dispatchAutomatedBillMessage(
        biz: com.example.model.Business,
        completed: BillCompletionResult,
        channel: MessageChannel
    ) {
        val body = if (channel == MessageChannel.WHATSAPP) {
            CustomerMessagingService.buildWhatsAppBillMessage(
                business = biz,
                customerName = completed.customerName,
                billNumber = completed.invoiceNumber,
                billDateEpochMs = System.currentTimeMillis(),
                totalAmount = completed.totalAmount,
                paymentMethod = completed.paymentMethod.label,
                pointsEarned = completed.pointsEarned,
                previousPoints = completed.previousPoints,
                totalPoints = completed.newTotalPoints
            )
        } else {
            CustomerMessagingService.buildSmsBillMessage(
                business = biz,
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
        val consent = if (channel == MessageChannel.WHATSAPP) completed.whatsappOptIn else completed.smsOptIn
        val relay = if (channel == MessageChannel.WHATSAPP) biz.whatsappApiRelayUrl else biz.smsGatewayRelayUrl
        val result = CustomerMessagingService.dispatchViaRelayApi(
            relayUrl = relay,
            channel = channel,
            customerPhone = completed.customerPhone,
            customerName = completed.customerName,
            invoiceNumber = completed.invoiceNumber,
            messageBody = body,
            consentVerified = consent,
            templateKind = MessageTemplateKind.INVOICE.name,
            shopName = biz.name,
            senderId = if (channel == MessageChannel.SMS) biz.smsSenderId else ""
        )
        repo.createCustomerMessageLog(
            bizId = biz.id,
            customerId = completed.customerId,
            customerName = completed.customerName,
            customerPhone = completed.customerPhone,
            invoiceId = completed.invoiceId,
            invoiceNumber = completed.invoiceNumber,
            channel = channel,
            templateKind = MessageTemplateKind.INVOICE,
            status = result.status,
            messageBody = body,
            providerMessageId = result.providerMessageId,
            errorMessage = result.errorMessage,
            consentVerified = consent
        )
        if (channel == MessageChannel.SMS) {
            if (result.status == MessageDeliveryStatus.SENT) {
                emitEvent("Auto-SMS delivered (${result.providerMessageId})")
            } else {
                emitEvent("Auto-SMS failed: ${result.errorMessage}")
            }
        }
    }

    fun sendBillMessageViaApi(
        completed: BillCompletionResult,
        channel: MessageChannel,
        customBody: String? = null
    ) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val body = customBody?.takeIf { it.isNotBlank() } ?: if (channel == MessageChannel.WHATSAPP) {
                    CustomerMessagingService.buildWhatsAppBillMessage(
                        biz, completed.customerName, completed.invoiceNumber, System.currentTimeMillis(),
                        completed.totalAmount, completed.paymentMethod.label,
                        completed.pointsEarned, completed.previousPoints, completed.newTotalPoints
                    )
                } else {
                    CustomerMessagingService.buildSmsBillMessage(
                        biz, completed.customerName, completed.invoiceNumber, System.currentTimeMillis(),
                        completed.totalAmount, completed.paymentMethod.label,
                        completed.pointsEarned, completed.previousPoints, completed.newTotalPoints
                    )
                }
                val consent = if (channel == MessageChannel.WHATSAPP) completed.whatsappOptIn else completed.smsOptIn
                val relay = if (channel == MessageChannel.WHATSAPP) biz.whatsappApiRelayUrl else biz.smsGatewayRelayUrl
                val result = CustomerMessagingService.dispatchViaRelayApi(
                    relayUrl = relay,
                    channel = channel,
                    customerPhone = completed.customerPhone,
                    customerName = completed.customerName,
                    invoiceNumber = completed.invoiceNumber,
                    messageBody = body,
                    consentVerified = consent,
                    templateKind = MessageTemplateKind.INVOICE.name,
                    shopName = biz.name,
                    senderId = if (channel == MessageChannel.SMS) biz.smsSenderId else ""
                )
                repo.createCustomerMessageLog(
                    bizId = biz.id,
                    customerId = completed.customerId,
                    customerName = completed.customerName,
                    customerPhone = completed.customerPhone,
                    invoiceId = completed.invoiceId,
                    invoiceNumber = completed.invoiceNumber,
                    channel = channel,
                    templateKind = MessageTemplateKind.INVOICE,
                    status = result.status,
                    messageBody = body,
                    providerMessageId = result.providerMessageId,
                    errorMessage = result.errorMessage,
                    consentVerified = consent
                )
                if (result.status == MessageDeliveryStatus.SENT) {
                    emitEvent("${channel.label} sent (ID: ${result.providerMessageId})")
                } else {
                    emitEvent("${channel.label} failed: ${result.errorMessage}")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun logManualShareEvent(
        completed: BillCompletionResult,
        channel: MessageChannel,
        messageBody: String
    ) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            repo.createCustomerMessageLog(
                bizId = biz.id,
                customerId = completed.customerId,
                customerName = completed.customerName,
                customerPhone = completed.customerPhone,
                invoiceId = completed.invoiceId,
                invoiceNumber = completed.invoiceNumber,
                channel = channel,
                templateKind = MessageTemplateKind.INVOICE,
                status = MessageDeliveryStatus.MANUAL_SHARED,
                messageBody = messageBody,
                providerMessageId = "INTENT_HANDOFF",
                errorMessage = "",
                consentVerified = true
            )
        }
    }

    fun retryMessageLog(log: CustomerMessageLog) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val channel = log.channelEnum()
                val relay = if (channel == MessageChannel.WHATSAPP) biz.whatsappApiRelayUrl else biz.smsGatewayRelayUrl
                val result = CustomerMessagingService.dispatchViaRelayApi(
                    relayUrl = relay,
                    channel = channel,
                    customerPhone = log.customerPhone,
                    customerName = log.customerName,
                    invoiceNumber = log.invoiceNumber,
                    messageBody = log.messageBody,
                    consentVerified = log.consentVerified,
                    templateKind = log.kindEnum().name,
                    shopName = biz.name,
                    senderId = if (channel == MessageChannel.SMS) biz.smsSenderId else ""
                )
                repo.updateMessageLogRetryResult(
                    bizId = biz.id,
                    logId = log.id,
                    status = result.status,
                    providerMessageId = result.providerMessageId,
                    errorMessage = result.errorMessage,
                    retryCount = log.retryCount + 1L
                )
                if (result.status == MessageDeliveryStatus.SENT) {
                    emitEvent("Retry succeeded: ${log.channelEnum().label} delivered")
                } else {
                    emitEvent("Retry failed: ${result.errorMessage}")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun syncOfflineQueue() {
        val biz = activeBusiness.value ?: return
        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        val customers = (customersState.value as? UiState.Success)?.data ?: emptyList()
        val queue = offlineQueue.value
        if (queue.isEmpty()) {
            emitEvent("Offline queue is empty.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val remaining = mutableListOf<OfflineQueuedBill>()
            var synced = 0
            try {
                for (q in queue) {
                    if (q.businessId != biz.id) {
                        remaining.add(q)
                        continue
                    }
                    val entries = q.items.mapNotNull { item ->
                        val p = products.firstOrNull { it.id == item.productId } ?: return@mapNotNull null
                        CartEntry(p, item.qty, itemDiscount = item.discountAmount)
                    }
                    if (entries.size != q.items.size) {
                        remaining.add(q.copy(conflictMessage = "SKU missing from catalog"))
                        continue
                    }
                    val stockConflict = entries.firstOrNull { it.quantity > it.product.availableQty }
                    if (stockConflict != null) {
                        remaining.add(q.copy(conflictMessage = "Conflict: ${stockConflict.product.name} stock=${stockConflict.product.availableQty}"))
                        continue
                    }
                    val pm = com.example.model.safeEnum(q.paymentMethod, PaymentMethod.CASH)
                    val cust = customers.firstOrNull { it.id == q.customerId }
                    val cashier = (userProfile.value as? UiState.Success)?.data?.displayName.orEmpty()
                    val res = repo.submitPosBill(
                        bizId = q.businessId,
                        branchId = q.branchId,
                        counterName = q.counterName,
                        cashierName = cashier,
                        heldInvoiceId = null,
                        cart = entries,
                        customer = cust,
                        paymentMethod = pm,
                        cashAmount = q.cashAmount,
                        upiAmount = q.upiAmount,
                        cardAmount = q.cardAmount,
                        walletAmount = q.walletAmount,
                        discountAmount = q.discountAmount,
                        couponCode = q.couponCode,
                        redeemPoints = q.redeemPoints,
                        loyaltyRupeesPerPoint = biz.loyaltyRupeesPerPoint,
                        loyaltyPointValue = biz.loyaltyPointValue,
                        roundOffEnabled = biz.invoiceRoundOffEnabled,
                        templateStyle = biz.templateEnum(),
                        holdBill = false,
                        docKind = DocKind.INVOICE,
                        idempotencyKey = q.idempotencyKey,
                        approvalThreshold = biz.approvalThreshold,
                        notes = "${q.notes} [Synced Offline]".trim(),
                        role = activeRole.value
                    )
                    if (res.isSuccess) {
                        synced++
                        entries.forEach { entry ->
                            runCatching {
                                onlineStoreRepo.syncSingleProductOnline(
                                    biz,
                                    entry.product.copy(stockQty = kotlin.math.max(0.0, entry.product.stockQty - entry.quantity))
                                )
                            }
                        }
                        res.getOrNull()?.let { completed ->
                            if (completed.customerPhone.isNotBlank()) {
                                if (biz.autoSendBillMessage) {
                                    dispatchAutomatedBillMessage(biz, completed, MessageChannel.WHATSAPP)
                                }
                                if (biz.autoSendSmsMessage) {
                                    dispatchAutomatedBillMessage(biz, completed, MessageChannel.SMS)
                                }
                            }
                        }
                    } else {
                        remaining.add(q.copy(conflictMessage = res.exceptionOrNull()?.localizedMessage ?: "Sync error"))
                    }
                }
                prefs.setOfflineQueueJson(encodeOfflineQueue(remaining))
                emitEvent("Synced $synced offline bill(s). Conflicts remaining: ${remaining.size}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun discardOfflineBill(idempotencyKey: String) {
        viewModelScope.launch {
            val filtered = offlineQueue.value.filterNot { it.idempotencyKey == idempotencyKey }
            prefs.setOfflineQueueJson(encodeOfflineQueue(filtered))
            emitEvent("Discarded conflicted offline bill")
        }
    }

    private suspend fun evaluateAutoRulesForBill(bizId: String, total: Double, discount: Double, threshold: Double) {
        val rules = (automationsState.value as? UiState.Success)?.data ?: return
        rules.filter { it.active }.forEach { rule ->
            val shouldRun = when (rule.triggerEnum()) {
                AutomationTrigger.HIGH_BILL -> total >= rule.thresholdValue
                AutomationTrigger.HIGH_DISCOUNT -> discount >= maxOf(rule.thresholdValue, threshold)
                else -> false
            }
            if (shouldRun) {
                expRepo.runOrToggleAutomationRule(bizId, rule, toggleActive = null, triggerNow = true, role = activeRole.value)
            }
        }
    }

    // --- Core + Expansion Mutations ---
    fun createBusiness(
        name: String,
        type: BusinessType,
        gstin: String,
        currency: String,
        address: String,
        phone: String,
        branchName: String,
        city: String,
        loadStarterCatalog: Boolean,
        onCreated: () -> Unit = {}
    ) = launchMutation("Store profile created") {
        val res = repo.createBusiness(
            name, type, gstin, currency, address, phone, branchName, city,
            loadStarterCatalog, activeRole.value
        )
        res.onSuccess { newBizId ->
            prefs.setActiveBusinessId(newBizId)
            onCreated()
        }
        res.map { }
    }

    fun updateBusinessProfile(
        name: String,
        type: BusinessType,
        gstin: String,
        currency: String,
        address: String,
        phone: String,
        upiId: String,
        upiPayeeName: String,
        onUpdated: () -> Unit = {}
    ) {
        val biz = activeBusiness.value ?: return
        launchMutation("Store profile updated") {
            val res = repo.updateBusinessProfile(
                bizId = biz.id,
                name = name,
                businessType = type,
                gstin = gstin,
                currencySymbol = currency,
                address = address,
                phone = phone,
                upiId = upiId,
                upiPayeeName = upiPayeeName,
                role = activeRole.value
            )
            res.onSuccess {
                onlineStoreRepo.updateStorefrontMetadataIfExists(
                    biz.copy(
                        name = name.trim(),
                        businessType = type.name,
                        gstin = gstin.trim(),
                        currencySymbol = currency.trim().ifBlank { "₹" },
                        address = address.trim(),
                        phone = phone.trim(),
                        upiId = upiId.trim(),
                        upiPayeeName = upiPayeeName.trim()
                    )
                )
                onUpdated()
            }
            res
        }
    }

    fun updatePlan(tier: SubscriptionTier) {
        val biz = activeBusiness.value ?: return
        launchMutation("Subscription updated to ${tier.label}") {
            repo.updateSubscriptionPlan(biz.id, tier, activeRole.value)
        }
    }

    fun updateGovernance(
        locale: AppLocale,
        template: InvoiceTemplate,
        approvalThreshold: Double,
        enabledModules: List<String>,
        customFieldLabels: String,
        franchiseParentId: String
    ) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch { prefs.setAppLocale(locale) }
        launchMutation("Governance & localization updated") {
            repo.updateBusinessGovernance(
                biz.id, locale.code, template, approvalThreshold,
                enabledModules, customFieldLabels, franchiseParentId, activeRole.value
            )
        }
    }

    fun createBranch(name: String, type: BranchType, city: String, counterCount: Long) {
        val biz = activeBusiness.value ?: return
        launchMutation("Branch added") {
            repo.createBranch(biz.id, name, type, city, counterCount, activeRole.value)
        }
    }

    fun saveProduct(
        existingId: String?,
        branchId: String,
        name: String,
        sku: String,
        barcode: String,
        skcCode: String = "",
        category: String,
        unit: String,
        variantLabel: String,
        costPrice: Double,
        sellingPrice: Double,
        gstPercent: Double,
        stockQty: Double,
        reorderLevel: Double,
        batchNumber: String,
        expiryEpochMs: Long,
        addToPosCartAfterCreate: Boolean = false
    ) {
        val biz = activeBusiness.value ?: return
        val resolvedBranch = branchId.ifBlank { activeBranch.value?.id ?: "" }
        if (resolvedBranch.isBlank()) {
            emitEvent("Create a branch first before adding products.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repo.saveProduct(
                    bizId = biz.id,
                    existingId = existingId,
                    branchId = resolvedBranch,
                    name = name,
                    sku = sku,
                    barcode = barcode,
                    skcCode = skcCode,
                    category = category,
                    unit = unit,
                    variantLabel = variantLabel,
                    costPrice = costPrice,
                    sellingPrice = sellingPrice,
                    gstPercent = gstPercent,
                    stockQty = stockQty,
                    reorderLevel = reorderLevel,
                    batchNumber = batchNumber,
                    expiryEpochMs = expiryEpochMs,
                    role = activeRole.value
                )
                res.onSuccess { docId ->
                    emitEvent(if (existingId.isNullOrBlank()) "Product & SKC added" else "Product & SKC updated")
                    val cleanSku = sku.trim().ifBlank { "SKU-${System.currentTimeMillis() % 100000}" }.take(40)
                    val cleanBarcode = barcode.trim().ifBlank { "890${System.currentTimeMillis() % 1000000000L}" }.take(40)
                    val cleanCategory = category.trim().ifBlank { "General" }.take(50)
                    val cleanSkc = skcCode.trim().ifBlank {
                        RetailDomainLogic.generateSkcCode(cleanCategory, cleanBarcode, cleanSku)
                    }.take(60)
                    if (!existingId.isNullOrBlank() && _cart.value.any { it.product.id == docId }) {
                        _cart.value = _cart.value.map { entry ->
                            if (entry.product.id == docId) {
                                entry.copy(
                                    product = entry.product.copy(
                                        branchId = resolvedBranch,
                                        name = name.trim(),
                                        sku = cleanSku,
                                        barcode = cleanBarcode,
                                        skcCode = cleanSkc,
                                        category = cleanCategory,
                                        unit = unit.trim().ifBlank { "pcs" },
                                        variantLabel = variantLabel.trim(),
                                        costPrice = costPrice,
                                        sellingPrice = sellingPrice,
                                        gstPercent = gstPercent,
                                        stockQty = stockQty,
                                        reorderLevel = reorderLevel,
                                        batchNumber = batchNumber.trim(),
                                        expiryEpochMs = expiryEpochMs
                                    )
                                )
                            } else entry
                        }
                    }
                    val syncedProd = Product(
                        id = docId,
                        userId = currentUserId,
                        businessId = biz.id,
                        branchId = resolvedBranch,
                        name = name.trim(),
                        sku = cleanSku,
                        barcode = cleanBarcode,
                        skcCode = cleanSkc,
                        category = cleanCategory,
                        unit = unit.trim().ifBlank { "pcs" },
                        variantLabel = variantLabel.trim(),
                        costPrice = costPrice,
                        sellingPrice = sellingPrice,
                        gstPercent = gstPercent,
                        stockQty = stockQty,
                        reorderLevel = reorderLevel,
                        batchNumber = batchNumber.trim(),
                        expiryEpochMs = expiryEpochMs,
                        publishedOnline = true,
                        active = true
                    )
                    val catalogList = (productsState.value as? UiState.Success)?.data ?: emptyList()
                    val existingMatch = catalogList.firstOrNull { it.id == docId }
                    val effectiveProd = existingMatch?.copy(
                        branchId = resolvedBranch,
                        name = name.trim(),
                        sku = cleanSku,
                        barcode = cleanBarcode,
                        skcCode = cleanSkc,
                        category = cleanCategory,
                        unit = unit.trim().ifBlank { "pcs" },
                        variantLabel = variantLabel.trim(),
                        costPrice = costPrice,
                        sellingPrice = sellingPrice,
                        gstPercent = gstPercent,
                        stockQty = stockQty,
                        reorderLevel = reorderLevel,
                        batchNumber = batchNumber.trim(),
                        expiryEpochMs = expiryEpochMs
                    ) ?: syncedProd
                    val totalPubCount = (catalogList.count { it.publishedOnline && it.active && !it.recalled && it.id != docId } +
                        if (effectiveProd.publishedOnline && effectiveProd.active && !effectiveProd.recalled) 1 else 0).toLong()
                    onlineStoreRepo.syncSingleProductOnline(biz, effectiveProd, totalPubCount)
                    if (addToPosCartAfterCreate && stockQty > 0.0) {
                        addToCart(effectiveProd, 1.0)
                    }
                }.onFailure { err ->
                    emitEvent(err.localizedMessage ?: "Failed to save product")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteProduct(product: Product) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.deleteSingleProduct(biz.id, product.id, product.name, activeRole.value)
                    .onSuccess {
                        _cart.value = _cart.value.filterNot { it.product.id == product.id }
                        val remaining = ((productsState.value as? UiState.Success)?.data ?: emptyList())
                            .count { it.id != product.id && it.publishedOnline && it.active && !it.recalled }
                            .toLong()
                        onlineStoreRepo.syncSingleProductOnline(
                            business = biz,
                            product = product.copy(active = false, publishedOnline = false),
                            totalPublishedCount = remaining
                        )
                        emitEvent("${product.name} removed from product list")
                    }
                    .onFailure { err -> emitEvent(err.localizedMessage ?: "Failed to delete product") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun resetProductList() {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.resetProductList(biz.id, activeRole.value)
                    .onSuccess { removedCount ->
                        clearCart()
                        onlineStoreRepo.syncStorefrontAndCatalog(biz, emptyList(), onlineStoreEnabled = true)
                        emitEvent("Cleared $removedCount product(s) (0 items). Store profile '${biz.name}' kept intact.")
                    }
                    .onFailure { err -> emitEvent(err.localizedMessage ?: "Failed to reset product list") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importProductsFromSpreadsheet(rows: List<ImportedProductRow>) {
        val biz = activeBusiness.value ?: return
        val branchId = activeBranch.value?.id.orEmpty()
        if (branchId.isBlank()) {
            emitEvent("Create a branch first before importing Excel rows.")
            return
        }
        val existing = (productsState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.importProductsFromSpreadsheet(biz.id, branchId, rows, existing, activeRole.value)
                    .onSuccess { count -> emitEvent("Stored $count SKC products from Excel into SANTRIX.") }
                    .onFailure { err -> emitEvent(err.localizedMessage ?: "Excel import failed") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun syncAllSkcCodes() {
        val biz = activeBusiness.value ?: return
        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.syncMissingSkcCodes(biz.id, products, activeRole.value)
                    .onSuccess { count ->
                        if (count == 0) emitEvent("All ${products.size} products already have active SKC codes.")
                        else emitEvent("Assigned SKC codes to $count product(s).")
                    }
                    .onFailure { err -> emitEvent(err.localizedMessage ?: "SKC sync failed") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun logExcelAction(action: String, details: String) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            repo.logAuditEvent(biz.id, activeRole.value, action, "EXCEL_STORAGE", details)
        }
    }

    fun updateProductExtensions(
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
    ) {
        val biz = activeBusiness.value ?: return
        launchMutation("Product attributes updated") {
            val res = expRepo.updateProductExtendedAttrs(
                biz.id, product, binLocation, barcodeType, weightBased,
                publishedOnline, recalled, rxRequired, warrantyMonths,
                serialNumbers, sizeAttr, colorAttr, customAttributes, activeRole.value
            )
            if (res.isSuccess) {
                val updated = product.copy(
                    binLocation = binLocation,
                    barcodeType = barcodeType.name,
                    weightBased = weightBased,
                    publishedOnline = publishedOnline,
                    recalled = recalled,
                    rxRequired = rxRequired,
                    warrantyMonths = warrantyMonths,
                    serialNumbers = serialNumbers,
                    sizeAttr = sizeAttr,
                    colorAttr = colorAttr,
                    customAttributes = customAttributes
                )
                onlineStoreRepo.syncSingleProductOnline(biz, updated)
            }
            res
        }
    }

    fun toggleProductOnlinePublish(product: Product) {
        val biz = activeBusiness.value ?: return
        val nextOnline = !product.publishedOnline
        launchMutation(if (nextOnline) "${product.name} published to Online Store" else "${product.name} hidden from Online Store") {
            val res = expRepo.updateProductExtendedAttrs(
                bizId = biz.id,
                product = product,
                binLocation = product.binLocation,
                barcodeType = product.barcodeTypeEnum(),
                weightBased = product.weightBased,
                publishedOnline = nextOnline,
                recalled = product.recalled,
                rxRequired = product.rxRequired,
                warrantyMonths = product.warrantyMonths,
                serialNumbers = product.serialNumbers,
                sizeAttr = product.sizeAttr,
                colorAttr = product.colorAttr,
                customAttributes = product.customAttributes,
                role = activeRole.value
            )
            if (res.isSuccess) {
                val catalogList = (productsState.value as? UiState.Success)?.data ?: emptyList()
                val updated = product.copy(publishedOnline = nextOnline)
                val pubCount = (catalogList.count { it.id != product.id && it.publishedOnline && it.active && !it.recalled } +
                    if (nextOnline && !product.recalled) 1 else 0).toLong()
                onlineStoreRepo.syncSingleProductOnline(biz, updated, pubCount)
            }
            res
        }
    }

    fun syncActiveStoreToOnline(onlineStoreEnabled: Boolean = true) {
        val biz = activeBusiness.value ?: return
        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            try {
                onlineStoreRepo.syncStorefrontAndCatalog(biz, products, onlineStoreEnabled)
                    .onSuccess { count ->
                        emitEvent("Online storefront live with $count product(s)!")
                    }
                    .onFailure { err ->
                        emitEvent(err.localizedMessage ?: "Failed to sync online storefront")
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun adjustOrTransferStock(
        product: Product,
        movementType: MovementType,
        deltaQty: Double,
        targetBranchId: String,
        note: String
    ) {
        val biz = activeBusiness.value ?: return
        launchMutation("Stock movement recorded") {
            val res = repo.adjustOrTransferStock(biz.id, product, movementType, deltaQty, targetBranchId, note, activeRole.value)
            if (res.isSuccess && movementType != MovementType.TRANSFER) {
                val nextStock = when (movementType) {
                    MovementType.DAMAGED, MovementType.EXPIRED -> kotlin.math.max(0.0, product.stockQty - kotlin.math.abs(deltaQty))
                    MovementType.AUDIT_ADJUST -> kotlin.math.max(0.0, product.stockQty + deltaQty)
                    MovementType.TRANSFER -> product.stockQty
                    else -> kotlin.math.max(0.0, product.stockQty + deltaQty)
                }
                runCatching { onlineStoreRepo.syncSingleProductOnline(biz, product.copy(stockQty = nextStock)) }
            }
            res
        }
    }

    fun reserveOrReconcileStock(
        product: Product,
        newReservedQty: Double?,
        physicalCountQty: Double?,
        binLocation: String?,
        note: String
    ) {
        val biz = activeBusiness.value ?: return
        launchMutation("Warehouse bin / reconciliation saved") {
            val res = repo.reserveOrReconcileStock(biz.id, product, newReservedQty, physicalCountQty, binLocation, note, activeRole.value)
            if (res.isSuccess) {
                val updated = product.copy(
                    reservedQty = newReservedQty?.coerceAtLeast(0.0) ?: product.reservedQty,
                    stockQty = physicalCountQty?.coerceAtLeast(0.0) ?: product.stockQty,
                    binLocation = binLocation ?: product.binLocation
                )
                runCatching { onlineStoreRepo.syncSingleProductOnline(biz, updated) }
            }
            res
        }
    }

    fun processReturn(invoice: Invoice, reason: String) {
        val biz = activeBusiness.value ?: return
        val catalog = (productsState.value as? UiState.Success)?.data ?: emptyList()
        launchMutation("Sales return, stock & loyalty reversal complete") {
            val res = repo.processSalesReturn(biz.id, invoice, reason, activeRole.value, markAsCancelled = false)
            if (res.isSuccess) {
                invoice.parsedItems().forEach { item ->
                    val prod = catalog.firstOrNull { it.id == item.productId }
                    if (prod != null) {
                        runCatching { onlineStoreRepo.syncSingleProductOnline(biz, prod.copy(stockQty = prod.stockQty + item.qty)) }
                    }
                }
            }
            res
        }
    }

    fun cancelInvoice(invoice: Invoice, reason: String) {
        val biz = activeBusiness.value ?: return
        val catalog = (productsState.value as? UiState.Success)?.data ?: emptyList()
        launchMutation("Invoice cancelled & loyalty points reversed") {
            val res = repo.processSalesReturn(biz.id, invoice, reason, activeRole.value, markAsCancelled = true)
            if (res.isSuccess) {
                invoice.parsedItems().forEach { item ->
                    val prod = catalog.firstOrNull { it.id == item.productId }
                    if (prod != null) {
                        runCatching { onlineStoreRepo.syncSingleProductOnline(biz, prod.copy(stockQty = prod.stockQty + item.qty)) }
                    }
                }
            }
            res
        }
    }

    fun deleteHeldBill(invoiceId: String) {
        val biz = activeBusiness.value ?: return
        launchMutation("Held bill discarded") {
            repo.deleteHeldInvoice(biz.id, invoiceId)
        }
    }

    fun createSupplier(name: String, phone: String, email: String, gstin: String, category: String) {
        val biz = activeBusiness.value ?: return
        launchMutation("Supplier saved") {
            repo.createSupplier(biz.id, name, phone, email, gstin, category, activeRole.value)
        }
    }

    fun createPurchaseOrder(supplier: Supplier, product: Product, qty: Double, unitCost: Double, notes: String) {
        val biz = activeBusiness.value ?: return
        val branch = activeBranch.value ?: return
        launchMutation("Purchase Order issued") {
            repo.createPurchaseOrder(biz.id, branch.id, supplier, product, qty, unitCost, notes, activeRole.value)
        }
    }

    fun createPurchaseOrderAdvanced(
        supplier: Supplier,
        product: Product,
        qty: Double,
        unitCost: Double,
        orderKind: PoOrderKind,
        vendorQuoteAmount: Double,
        centralProcurement: Boolean,
        notes: String
    ) {
        val biz = activeBusiness.value ?: return
        val branch = activeBranch.value ?: return
        launchMutation("${orderKind.label} issued") {
            repo.createPurchaseOrderAdvanced(
                biz.id, branch.id, supplier, product, qty, unitCost,
                orderKind, vendorQuoteAmount, centralProcurement, notes, activeRole.value
            )
        }
    }

    fun convertRfqToPo(po: PurchaseOrder) {
        val biz = activeBusiness.value ?: return
        launchMutation("RFQ converted to Purchase Order") {
            repo.convertRfqToPo(biz.id, po, activeRole.value)
        }
    }

    fun performThreeWayMatch(po: PurchaseOrder, vendorBillAmount: Double, rating: Long) {
        val biz = activeBusiness.value ?: return
        launchMutation("3-Way match & supplier rating saved") {
            repo.performThreeWayMatch(biz.id, po, vendorBillAmount, rating, activeRole.value)
        }
    }

    fun receiveGrn(po: PurchaseOrder) {
        val biz = activeBusiness.value ?: return
        launchMutation("GRN received & stock updated") {
            repo.receiveGrn(biz.id, po, activeRole.value)
        }
    }

    fun createCustomer(name: String, phone: String, email: String, selectForPos: Boolean = false) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.createCustomer(biz.id, name, phone, email, activeRole.value)
                    .onSuccess { created ->
                        if (selectForPos) {
                            _selectedCustomer.value = created
                        }
                        emitEvent("Customer ${created.name} added (+50 welcome pts)")
                    }
                    .onFailure { err ->
                        emitEvent(err.localizedMessage ?: "Failed to add customer")
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateCustomerConsent(customer: Customer, whatsappOptIn: Boolean, smsOptIn: Boolean) {
        val biz = activeBusiness.value ?: return
        launchMutation("Updated messaging preferences for ${customer.name}") {
            repo.updateCustomerConsent(biz.id, customer.id, whatsappOptIn, smsOptIn)
        }
    }

    fun updateRetailGoSettings(
        invoiceTemplate: InvoiceTemplate,
        loyaltyRupeesPerPoint: Double,
        loyaltyPointValue: Double,
        invoiceRoundOffEnabled: Boolean,
        autoSendBillMessage: Boolean,
        autoSendSmsMessage: Boolean,
        whatsappApiRelayUrl: String,
        smsGatewayRelayUrl: String,
        smsSenderId: String,
        whatsappTemplateText: String,
        smsTemplateText: String,
        upiId: String,
        upiPayeeName: String
    ) {
        val biz = activeBusiness.value ?: return
        launchMutation("SANTRIX invoice, UPI QR, loyalty & messaging settings saved") {
            val res = repo.updateBusinessMessagingAndLoyalty(
                bizId = biz.id,
                invoiceTemplate = invoiceTemplate,
                loyaltyRupeesPerPoint = loyaltyRupeesPerPoint,
                loyaltyPointValue = loyaltyPointValue,
                invoiceRoundOffEnabled = invoiceRoundOffEnabled,
                autoSendBillMessage = autoSendBillMessage,
                autoSendSmsMessage = autoSendSmsMessage,
                whatsappApiRelayUrl = whatsappApiRelayUrl,
                smsGatewayRelayUrl = smsGatewayRelayUrl,
                smsSenderId = smsSenderId,
                whatsappTemplateText = whatsappTemplateText,
                smsTemplateText = smsTemplateText,
                upiId = upiId,
                upiPayeeName = upiPayeeName,
                role = activeRole.value
            )
            if (res.isSuccess) {
                val catalog = (productsState.value as? UiState.Success)?.data ?: emptyList()
                val updatedBiz = biz.copy(
                    upiId = upiId.trim().ifBlank { com.example.model.DEFAULT_UPI_ID },
                    upiPayeeName = upiPayeeName.trim().ifBlank { com.example.model.DEFAULT_UPI_PAYEE }
                )
                onlineStoreRepo.syncStorefrontAndCatalog(updatedBiz, catalog, onlineStoreEnabled = true)
            }
            res
        }
    }

    fun sendTestSmsMessage(
        testPhone: String,
        relayUrlOverride: String,
        senderIdOverride: String,
        templateOverride: String
    ) {
        val biz = activeBusiness.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val effectiveBiz = biz.copy(
                    smsGatewayRelayUrl = relayUrlOverride.trim().ifBlank { biz.smsGatewayRelayUrl },
                    smsSenderId = senderIdOverride.trim().uppercase().ifBlank { biz.smsSenderId },
                    smsTemplateText = templateOverride.ifBlank { biz.smsTemplateText }
                )
                val body = CustomerMessagingService.buildSmsBillMessage(
                    business = effectiveBiz,
                    customerName = "Test Customer",
                    billNumber = "INV-TEST-001",
                    billDateEpochMs = System.currentTimeMillis(),
                    totalAmount = 499.0,
                    paymentMethod = "UPI",
                    pointsEarned = 4L,
                    previousPoints = 20L,
                    totalPoints = 24L
                )
                val result = CustomerMessagingService.dispatchViaRelayApi(
                    relayUrl = effectiveBiz.smsGatewayRelayUrl,
                    channel = MessageChannel.SMS,
                    customerPhone = testPhone,
                    customerName = "Test Customer",
                    invoiceNumber = "INV-TEST-001",
                    messageBody = body,
                    consentVerified = true,
                    templateKind = MessageTemplateKind.INVOICE.name,
                    shopName = effectiveBiz.name,
                    senderId = effectiveBiz.smsSenderId
                )
                repo.createCustomerMessageLog(
                    bizId = biz.id,
                    customerId = "",
                    customerName = "Test Customer",
                    customerPhone = testPhone.trim(),
                    invoiceId = "",
                    invoiceNumber = "INV-TEST-001",
                    channel = MessageChannel.SMS,
                    templateKind = MessageTemplateKind.INVOICE,
                    status = result.status,
                    messageBody = body,
                    providerMessageId = result.providerMessageId,
                    errorMessage = result.errorMessage,
                    consentVerified = true
                )
                if (result.status == MessageDeliveryStatus.SENT) {
                    emitEvent("Test SMS delivered (Ref: ${result.providerMessageId})")
                } else {
                    emitEvent("Test SMS failed: ${result.errorMessage}")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun sendOnlineOrderAutoSms(order: com.example.model.OnlineOrder, nextStatus: FulfillmentStatus) {
        val biz = activeBusiness.value ?: return
        if (!biz.autoSendSmsMessage || order.customerPhone.isBlank()) return
        viewModelScope.launch {
            val matchedCust = (customersState.value as? UiState.Success)?.data?.firstOrNull {
                it.phone.filter(Char::isDigit).takeLast(10) == order.customerPhone.filter(Char::isDigit).takeLast(10) &&
                    order.customerPhone.filter(Char::isDigit).length >= 8
            }
            val consent = matchedCust?.smsOptIn ?: true
            val body = CustomerMessagingService.buildOnlineOrderSmsMessage(
                business = biz,
                customerName = order.customerName,
                orderNumber = order.orderNumber,
                statusLabel = nextStatus.label,
                totalAmount = order.totalAmount,
                paymentMethodLabel = order.paymentEnum().label
            )
            val result = CustomerMessagingService.dispatchViaRelayApi(
                relayUrl = biz.smsGatewayRelayUrl,
                channel = MessageChannel.SMS,
                customerPhone = order.customerPhone,
                customerName = order.customerName,
                invoiceNumber = order.orderNumber,
                messageBody = body,
                consentVerified = consent,
                templateKind = MessageTemplateKind.PAYMENT.name,
                shopName = biz.name,
                senderId = biz.smsSenderId
            )
            repo.createCustomerMessageLog(
                bizId = biz.id,
                customerId = matchedCust?.id.orEmpty(),
                customerName = order.customerName,
                customerPhone = order.customerPhone,
                invoiceId = order.id,
                invoiceNumber = order.orderNumber,
                channel = MessageChannel.SMS,
                templateKind = MessageTemplateKind.PAYMENT,
                status = result.status,
                messageBody = body,
                providerMessageId = result.providerMessageId,
                errorMessage = result.errorMessage,
                consentVerified = consent
            )
            if (result.status == MessageDeliveryStatus.SENT) {
                emitEvent("Order SMS sent (${result.providerMessageId})")
            } else {
                emitEvent("Order SMS failed: ${result.errorMessage}")
            }
        }
    }

    fun updateCustomerCrm(
        customer: Customer,
        walletDelta: Double,
        giftCardDelta: Double,
        membershipPlan: MembershipPlan,
        segment: CustomerSegment,
        referredBy: String
    ) {
        val biz = activeBusiness.value ?: return
        launchMutation("Customer wallet & CRM updated") {
            repo.updateCustomerCrmExtensions(biz.id, customer, walletDelta, giftCardDelta, membershipPlan, segment, referredBy, activeRole.value)
        }
    }

    fun addLedgerEntry(accountType: AccountType, entryType: EntryType, category: String, amount: Double, reference: String, description: String) {
        val biz = activeBusiness.value ?: return
        val branch = activeBranch.value ?: return
        launchMutation("Ledger entry posted") {
            repo.addLedgerEntry(biz.id, branch.id, accountType, entryType, category, amount, reference, description, activeRole.value)
        }
    }

    fun postDoubleEntryVoucher(
        debitAccount: AccountType,
        creditAccount: AccountType,
        category: String,
        amount: Double,
        reference: String,
        description: String
    ) {
        val biz = activeBusiness.value ?: return
        val branch = activeBranch.value ?: return
        launchMutation("Double-entry voucher posted") {
            repo.postDoubleEntryVoucher(biz.id, branch.id, debitAccount, creditAccount, category, amount, reference, description, activeRole.value)
        }
    }

    fun createEmployee(name: String, staffRole: StaffRole, phone: String, salary: Double) {
        val biz = activeBusiness.value ?: return
        val branch = activeBranch.value ?: return
        launchMutation("Employee onboarded") {
            repo.createEmployee(biz.id, branch.id, name, staffRole, phone, salary, activeRole.value)
        }
    }

    fun runPayroll(employee: Employee, monthLabel: String) {
        val biz = activeBusiness.value ?: return
        launchMutation("Payroll processed for ${employee.name}") {
            repo.runPayrollForEmployee(biz.id, employee, monthLabel, activeRole.value)
        }
    }

    fun clockInOutEmployee(employee: Employee, clockIn: Boolean, shiftName: String) {
        val biz = activeBusiness.value ?: return
        launchMutation(if (clockIn) "${employee.name} clocked in" else "${employee.name} clocked out") {
            expRepo.clockInOutEmployee(biz.id, employee, clockIn, shiftName, activeRole.value)
        }
    }

    fun requestOrDecideLeave(employee: Employee, existingLog: WorkforceLog?, days: Double, decision: String, note: String) {
        val biz = activeBusiness.value ?: return
        launchMutation("Leave workflow updated ($decision)") {
            expRepo.requestOrDecideLeave(biz.id, employee, existingLog, days, decision, note, activeRole.value)
        }
    }

    // --- Vertical Industry & E-Commerce & Automation & Integrations ---
    fun saveIndustryRecord(
        moduleType: IndustryModuleType,
        title: String,
        code: String,
        status: String,
        primaryRef: String,
        secondaryRef: String,
        amount: Double,
        quantity: Double,
        notes: String,
        customData: String = ""
    ) {
        val biz = activeBusiness.value ?: return
        val branchId = activeBranch.value?.id.orEmpty()
        launchMutation("${moduleType.label} saved") {
            expRepo.saveIndustryRecord(
                biz.id, branchId, moduleType, title, code, status,
                primaryRef, secondaryRef, amount, quantity, notes, customData, activeRole.value
            )
        }
    }

    fun updateIndustryStatus(record: IndustryRecord, newStatus: String, notes: String? = null) {
        val biz = activeBusiness.value ?: return
        launchMutation("${record.title} -> $newStatus") {
            expRepo.updateIndustryRecordStatus(biz.id, record, newStatus, notes, activeRole.value)
        }
    }

    fun placeOnlineOrder(product: Product, qty: Double, customerName: String, address: String, paymentMethod: PaymentMethod) {
        val biz = activeBusiness.value ?: return
        val branchId = activeBranch.value?.id ?: product.branchId
        launchMutation("Online order placed & stock synced") {
            expRepo.placeOnlineOrder(biz.id, branchId, product, qty, customerName, address, paymentMethod, activeRole.value)
        }
    }

    fun advanceOnlineOrder(invoice: Invoice, nextStatus: FulfillmentStatus) {
        val biz = activeBusiness.value ?: return
        launchMutation("Order ${invoice.invoiceNumber} -> ${nextStatus.label}") {
            expRepo.advanceOnlineOrderStatus(biz.id, invoice, nextStatus, activeRole.value)
        }
    }

    fun saveAutomationRule(name: String, trigger: AutomationTrigger, threshold: Double, action: AutomationAction, target: String) {
        val biz = activeBusiness.value ?: return
        launchMutation("Automation rule created") {
            expRepo.saveAutomationRule(biz.id, name, trigger, threshold, action, target, activeRole.value)
        }
    }

    fun runOrToggleAutomation(rule: AutomationRule, toggleActive: Boolean?, triggerNow: Boolean) {
        val biz = activeBusiness.value ?: return
        launchMutation(if (triggerNow) "Automation '${rule.name}' executed" else "Automation updated") {
            expRepo.runOrToggleAutomationRule(biz.id, rule, toggleActive, triggerNow, activeRole.value)
        }
    }

    fun saveIntegration(providerName: String, category: IntegrationCategory, endpointUrl: String, accountHint: String) {
        val biz = activeBusiness.value ?: return
        launchMutation("$providerName connected") {
            expRepo.saveIntegrationConnector(biz.id, providerName, category, endpointUrl, accountHint, activeRole.value)
        }
    }

    fun toggleIntegration(connector: IntegrationConnector) {
        val biz = activeBusiness.value ?: return
        launchMutation("${connector.providerName} updated") {
            expRepo.toggleIntegrationConnector(biz.id, connector, activeRole.value)
        }
    }

    fun saveScheduledReport(name: String, reportType: String, exportFormat: String, frequency: String, recipientEmail: String) {
        val biz = activeBusiness.value ?: return
        launchMutation("Scheduled report saved") {
            expRepo.saveScheduledReport(biz.id, name, reportType, exportFormat, frequency, recipientEmail, activeRole.value)
        }
    }

    fun exportBackupSnapshot() {
        val biz = activeBusiness.value ?: return
        val branches = (branchesState.value as? UiState.Success)?.data ?: emptyList()
        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        val invoices = (invoicesState.value as? UiState.Success)?.data ?: emptyList()
        val customers = (customersState.value as? UiState.Success)?.data ?: emptyList()
        val suppliers = (suppliersState.value as? UiState.Success)?.data ?: emptyList()
        val ledger = (ledgerState.value as? UiState.Success)?.data ?: emptyList()

        viewModelScope.launch {
            _isBusy.value = true
            try {
                repo.generateBackupSnapshot(biz, branches, products, invoices, customers, suppliers, ledger, activeRole.value)
                    .onSuccess { json ->
                        _backupPreview.value = json
                        emitEvent("Backup snapshot created & logged")
                    }
                    .onFailure { err ->
                        emitEvent(err.localizedMessage ?: "Backup failed")
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    // --- AI Business Intelligence ---
    fun runBusinessIntelligenceScan() {
        val snapshot = buildCurrentSnapshot()
        viewModelScope.launch {
            _aiReportState.value = UiState.Loading
            try {
                val report = aiRepo.generateIntelligenceReport(snapshot)
                _aiReportState.value = UiState.Success(report)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI BI scan timed out", e)
                _aiReportState.value = UiState.Error("AI analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI BI scan failed", e)
                _aiReportState.value = UiState.Error(e.localizedMessage ?: "Failed to generate AI business intelligence.")
            }
        }
    }

    fun askAiAssistant(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val snapshot = buildCurrentSnapshot()
        val userMsgId = "u_${System.currentTimeMillis()}"
        val modelMsgId = "m_${System.currentTimeMillis() + 1}"

        _chatMessages.value = _chatMessages.value +
            ChatMessage(userMsgId, isUser = true, text = trimmed) +
            ChatMessage(modelMsgId, isUser = false, text = "", isStreaming = true)

        viewModelScope.launch {
            try {
                var finalAnswer = ""
                aiRepo.streamAssistantReply(trimmed, snapshot, chatHistory.toList()).collect { partial ->
                    finalAnswer = partial
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == modelMsgId) msg.copy(text = partial, isStreaming = true) else msg
                    }
                }
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == modelMsgId) msg.copy(text = finalAnswer, isStreaming = false) else msg
                }
                if (finalAnswer.isNotBlank()) {
                    chatHistory.add(content("user") { text(trimmed) })
                    chatHistory.add(content("model") { text(finalAnswer) })
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                replaceStreamingError(modelMsgId, "Request timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                replaceStreamingError(modelMsgId, e.localizedMessage ?: "Unable to reach Gemini AI Logic.")
            }
        }
    }

    private fun replaceStreamingError(msgId: String, errText: String) {
        _chatMessages.value = _chatMessages.value.map { msg ->
            if (msg.id == msgId) msg.copy(text = "Error: $errText", isStreaming = false) else msg
        }
    }

    private fun buildCurrentSnapshot(): String {
        val biz = activeBusiness.value
        val branches = (branchesState.value as? UiState.Success)?.data ?: emptyList()
        val products = (productsState.value as? UiState.Success)?.data ?: emptyList()
        val invoices = (invoicesState.value as? UiState.Success)?.data ?: emptyList()
        val customers = (customersState.value as? UiState.Success)?.data ?: emptyList()
        val ledger = (ledgerState.value as? UiState.Success)?.data ?: emptyList()
        return aiRepo.buildBusinessSnapshotContext(biz, branches, products, invoices, customers, ledger)
    }

    private fun launchMutation(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                block()
                    .onSuccess { emitEvent(successMessage) }
                    .onFailure { err -> emitEvent(err.localizedMessage ?: "Operation failed") }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun emitEvent(msg: String) {
        _events.tryEmit(msg)
    }

    private fun parseOfflineQueue(json: String): List<OfflineQueuedBill> = runCatching {
        val arr = JSONArray(json)
        (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val items = (0 until itemsArr.length()).map { j ->
                val it = itemsArr.getJSONObject(j)
                InvoiceLineItem(
                    productId = it.optString("productId"),
                    name = it.optString("name"),
                    sku = it.optString("sku"),
                    qty = it.optDouble("qty", 1.0),
                    unitPrice = it.optDouble("unitPrice", 0.0),
                    gstPercent = it.optDouble("gstPercent", 0.0),
                    lineTotal = it.optDouble("lineTotal", 0.0)
                )
            }
            OfflineQueuedBill(
                idempotencyKey = o.optString("idempotencyKey"),
                businessId = o.optString("businessId"),
                branchId = o.optString("branchId"),
                counterName = o.optString("counterName", "Counter 1"),
                customerId = o.optString("customerId"),
                customerName = o.optString("customerName", "Walk-in Customer"),
                paymentMethod = o.optString("paymentMethod", PaymentMethod.CASH.name),
                cashAmount = o.optDouble("cashAmount", 0.0),
                upiAmount = o.optDouble("upiAmount", 0.0),
                cardAmount = o.optDouble("cardAmount", 0.0),
                walletAmount = o.optDouble("walletAmount", 0.0),
                discountAmount = o.optDouble("discountAmount", 0.0),
                couponCode = o.optString("couponCode"),
                redeemPoints = o.optLong("redeemPoints", 0L),
                notes = o.optString("notes"),
                totalAmount = o.optDouble("totalAmount", 0.0),
                createdEpochMs = o.optLong("createdEpochMs", 0L),
                items = items,
                conflictMessage = o.optString("conflictMessage")
            )
        }
    }.getOrDefault(emptyList())

    private fun encodeOfflineQueue(list: List<OfflineQueuedBill>): String = JSONArray(
        list.map { q ->
            JSONObject().apply {
                put("idempotencyKey", q.idempotencyKey)
                put("businessId", q.businessId)
                put("branchId", q.branchId)
                put("counterName", q.counterName)
                put("customerId", q.customerId)
                put("customerName", q.customerName)
                put("paymentMethod", q.paymentMethod)
                put("cashAmount", q.cashAmount)
                put("upiAmount", q.upiAmount)
                put("cardAmount", q.cardAmount)
                put("walletAmount", q.walletAmount)
                put("discountAmount", q.discountAmount)
                put("couponCode", q.couponCode)
                put("redeemPoints", q.redeemPoints)
                put("notes", q.notes)
                put("totalAmount", q.totalAmount)
                put("createdEpochMs", q.createdEpochMs)
                put("conflictMessage", q.conflictMessage)
                put("items", JSONArray(q.items.map { item ->
                    JSONObject().apply {
                        put("productId", item.productId)
                        put("name", item.name)
                        put("sku", item.sku)
                        put("qty", item.qty)
                        put("unitPrice", item.unitPrice)
                        put("gstPercent", item.gstPercent)
                        put("lineTotal", item.lineTotal)
                    }
                }))
            }
        }
    ).toString()
}
