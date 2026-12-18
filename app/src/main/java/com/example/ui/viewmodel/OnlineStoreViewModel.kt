package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ThemePreferences
import com.example.data.OnlineStoreRepository
import com.example.model.AppUserMode
import com.example.model.FulfillmentStatus
import com.example.model.MarketplaceCartItem
import com.example.model.MarketplaceListing
import com.example.model.OnlineOrder
import com.example.model.PaymentMethod
import com.example.model.PublicStorefront
import com.example.model.RetailDomainLogic
import com.example.model.StaffRole
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val ONLINE_VM_TAG = "OnlineStoreViewModel"
private const val ONLINE_STOP_MS = 5_000L

class OnlineStoreViewModel(
    private val onlineRepo: OnlineStoreRepository,
    private val prefs: ThemePreferences,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    val appUserMode: StateFlow<AppUserMode> = prefs.appUserMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ONLINE_STOP_MS), AppUserMode.SELLER_ERP)

    val wishlistKeys: StateFlow<Set<String>> = prefs.wishlistIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ONLINE_STOP_MS), emptySet())

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(ONLINE_VM_TAG, "Online stream error ($label)", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ONLINE_STOP_MS), UiState.Loading)

    val publicStorefrontsState: StateFlow<UiState<List<PublicStorefront>>> =
        onlineRepo.observePublicStorefronts().toUiState("storefronts")

    val marketplaceListingsState: StateFlow<UiState<List<MarketplaceListing>>> =
        onlineRepo.observeAllMarketplaceListings().toUiState("marketplaceListings")

    // null means "All Stores" (Amazon-style unified marketplace)
    private val _selectedStoreFilterId = MutableStateFlow<String?>(null)
    val selectedStoreFilterId = _selectedStoreFilterId.asStateFlow()

    val selectedStorefront: StateFlow<PublicStorefront?> = combine(
        publicStorefrontsState,
        _selectedStoreFilterId
    ) { storesState, selectedId ->
        val list = (storesState as? UiState.Success)?.data ?: emptyList()
        if (selectedId.isNullOrBlank()) null else list.firstOrNull { it.id == selectedId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(ONLINE_STOP_MS), null)

    val customerOrdersState: StateFlow<UiState<List<OnlineOrder>>> =
        onlineRepo.observeCustomerOnlineOrders(currentUserId).toUiState("customerOrders")

    val sellerOrdersState: StateFlow<UiState<List<OnlineOrder>>> =
        onlineRepo.observeSellerOnlineOrders(currentUserId).toUiState("sellerOrders")

    private val _customerCart = MutableStateFlow<List<MarketplaceCartItem>>(emptyList())
    val customerCart = _customerCart.asStateFlow()

    private val _lastPlacedOrder = MutableStateFlow<OnlineOrder?>(null)
    val lastPlacedOrder = _lastPlacedOrder.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            marketplaceListingsState.collect { state ->
                if (state is UiState.Success) {
                    val liveByKey = state.data.associateBy { it.uniqueKey }
                    val current = _customerCart.value
                    val synced = current.mapNotNull { item ->
                        val live = liveByKey[item.uniqueKey] ?: return@mapNotNull null
                        if (live.product.availableQty <= 0.0) return@mapNotNull null
                        item.copy(
                            store = live.store,
                            product = live.product,
                            qty = item.qty.coerceAtMost(live.product.availableQty)
                        )
                    }
                    if (synced != current) {
                        _customerCart.value = synced
                    }
                }
            }
        }
    }

    fun setAppUserMode(mode: AppUserMode) {
        viewModelScope.launch { prefs.setAppUserMode(mode) }
    }

    fun selectStoreFilter(storeId: String?) {
        _selectedStoreFilterId.value = storeId?.takeIf { it.isNotBlank() }
    }

    fun toggleWishlist(listing: MarketplaceListing) {
        viewModelScope.launch {
            val added = prefs.toggleWishlistId(listing.uniqueKey)
            _events.tryEmit(
                if (added) "Saved ${listing.product.name} to Wishlist"
                else "Removed ${listing.product.name} from Wishlist"
            )
        }
    }

    fun addToCustomerCart(listing: MarketplaceListing, qtyDelta: Double = 1.0) {
        val product = listing.product
        if (product.availableQty <= 0.0) {
            _events.tryEmit("${product.name} is currently out of stock.")
            return
        }
        val list = _customerCart.value.toMutableList()
        val idx = list.indexOfFirst { it.uniqueKey == listing.uniqueKey }
        if (idx >= 0) {
            val next = list[idx].qty + qtyDelta
            if (next <= 0.001) {
                list.removeAt(idx)
            } else if (next > product.availableQty + 0.001) {
                val availTxt = if (product.availableQty % 1.0 == 0.0) product.availableQty.toInt().toString() else String.format(java.util.Locale.US, "%.2f", product.availableQty)
                _events.tryEmit("Only $availTxt ${product.unit} available.")
                list[idx] = list[idx].copy(qty = product.availableQty)
            } else {
                list[idx] = list[idx].copy(qty = next)
            }
        } else if (qtyDelta > 0.0) {
            list.add(
                MarketplaceCartItem(
                    store = listing.store,
                    product = product,
                    qty = qtyDelta.coerceAtMost(product.availableQty)
                )
            )
            _events.tryEmit("Added ${product.name} to Cart")
        }
        _customerCart.value = list
    }

    fun updateCustomerCartQty(uniqueKey: String, newQty: Double) {
        val list = _customerCart.value.toMutableList()
        val idx = list.indexOfFirst { it.uniqueKey == uniqueKey }
        if (idx >= 0) {
            val maxStock = list[idx].product.availableQty
            if (newQty <= 0.001 || maxStock <= 0.0) {
                list.removeAt(idx)
            } else {
                list[idx] = list[idx].copy(qty = newQty.coerceAtMost(maxStock))
            }
            _customerCart.value = list
        }
    }

    fun clearStoreFromCart(storeId: String) {
        _customerCart.value = _customerCart.value.filterNot { it.store.id == storeId }
    }

    fun clearCustomerCart() {
        _customerCart.value = emptyList()
    }

    fun dismissPlacedOrderReceipt() {
        _lastPlacedOrder.value = null
    }

    fun placeOrderForStore(
        store: PublicStorefront,
        items: List<MarketplaceCartItem>,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        upiTransactionRef: String,
        notes: String,
        removeFromCart: Boolean = true
    ) {
        if (items.isEmpty()) {
            _events.tryEmit("Add products to your cart first.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                onlineRepo.placeCustomerOnlineOrder(
                    store = store,
                    cartItems = items.map { it.toCustomerCartItem() },
                    customerName = customerName,
                    customerPhone = customerPhone,
                    deliveryAddress = deliveryAddress,
                    paymentMethod = paymentMethod,
                    upiTransactionRef = upiTransactionRef,
                    notes = notes
                ).onSuccess { order ->
                    if (removeFromCart) {
                        val keys = items.map { it.uniqueKey }.toSet()
                        _customerCart.value = _customerCart.value.filterNot { it.uniqueKey in keys }
                    }
                    _lastPlacedOrder.value = order
                    _events.tryEmit("Order ${order.orderNumber} placed with ${store.storeName}!")
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to place order")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun placeAllCartOrders(
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        upiTransactionRef: String,
        notes: String
    ) {
        val groups = RetailDomainLogic.groupCartByStore(_customerCart.value)
        if (groups.isEmpty()) {
            _events.tryEmit("Your cart is empty.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                var placedCount = 0
                var lastOrder: OnlineOrder? = null
                val placedKeys = mutableSetOf<String>()
                for ((store, items) in groups) {
                    val res = onlineRepo.placeCustomerOnlineOrder(
                        store = store,
                        cartItems = items.map { it.toCustomerCartItem() },
                        customerName = customerName,
                        customerPhone = customerPhone,
                        deliveryAddress = deliveryAddress,
                        paymentMethod = paymentMethod,
                        upiTransactionRef = upiTransactionRef,
                        notes = notes
                    )
                    res.onSuccess { order ->
                        placedCount++
                        lastOrder = order
                        items.forEach { placedKeys.add(it.uniqueKey) }
                    }.onFailure { err ->
                        _events.tryEmit("${store.storeName}: ${err.localizedMessage ?: "Order failed"}")
                    }
                }
                if (placedKeys.isNotEmpty()) {
                    _customerCart.value = _customerCart.value.filterNot { it.uniqueKey in placedKeys }
                }
                if (lastOrder != null) {
                    _lastPlacedOrder.value = lastOrder
                    _events.tryEmit(
                        if (placedCount > 1) "$placedCount online orders placed across stores!"
                        else "Order ${lastOrder.orderNumber} placed with ${lastOrder.storeName}!"
                    )
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun sellerAdvanceOrder(
        order: OnlineOrder,
        nextStatus: FulfillmentStatus,
        markPaymentVerified: Boolean = false,
        defaultBranchId: String,
        role: StaffRole,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                onlineRepo.sellerUpdateOrderStatus(
                    order = order,
                    nextStatus = nextStatus,
                    markPaymentVerified = markPaymentVerified,
                    defaultBranchId = defaultBranchId,
                    role = role
                ).onSuccess {
                    _events.tryEmit("Order ${order.orderNumber} → ${nextStatus.label}")
                    onSuccess()
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Failed to update order status")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun customerCancelOrder(order: OnlineOrder, reason: String = "Cancelled by customer") {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                onlineRepo.customerCancelPendingOrder(order, reason)
                    .onSuccess { _events.tryEmit("Order ${order.orderNumber} cancelled") }
                    .onFailure { err -> _events.tryEmit(err.localizedMessage ?: "Cancel failed") }
            } finally {
                _isBusy.value = false
            }
        }
    }
}
