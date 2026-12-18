package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FulfillmentStatus
import com.example.model.MarketplaceCartItem
import com.example.model.MarketplaceListing
import com.example.model.MarketplaceSort
import com.example.model.OnlineOrder
import com.example.model.PaymentMethod
import com.example.model.PublicStorefront
import com.example.model.RetailDomainLogic
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.UpiPaymentQrCard
import com.example.ui.components.formatDate
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange

private sealed interface CheckoutSheetRequest {
    data class StoreCart(val store: PublicStorefront, val items: List<MarketplaceCartItem>) : CheckoutSheetRequest
    data class AllStoresCart(val groups: List<Pair<PublicStorefront, List<MarketplaceCartItem>>>) : CheckoutSheetRequest
    data class BuyNowSingle(val item: MarketplaceCartItem) : CheckoutSheetRequest
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerStorefrontScreen(
    storefrontsState: UiState<List<PublicStorefront>>,
    selectedStoreFilterId: String?,
    marketplaceListingsState: UiState<List<MarketplaceListing>>,
    customerOrdersState: UiState<List<OnlineOrder>>,
    cart: List<MarketplaceCartItem>,
    wishlistKeys: Set<String>,
    lastPlacedOrder: OnlineOrder?,
    isBusy: Boolean,
    defaultCustomerName: String,
    snackbarHostState: SnackbarHostState,
    onSelectStoreFilter: (String?) -> Unit,
    onToggleWishlist: (MarketplaceListing) -> Unit,
    onAddToCart: (MarketplaceListing, Double) -> Unit,
    onUpdateCartQty: (String, Double) -> Unit,
    onClearStoreFromCart: (String) -> Unit,
    onClearCart: () -> Unit,
    onPlaceOrderForStore: (
        store: PublicStorefront,
        items: List<MarketplaceCartItem>,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        upiTransactionRef: String,
        notes: String,
        removeFromCart: Boolean
    ) -> Unit,
    onPlaceAllCartOrders: (
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        upiTransactionRef: String,
        notes: String
    ) -> Unit,
    onCancelOrder: (OnlineOrder) -> Unit,
    onDismissOrderReceipt: () -> Unit,
    onSwitchToSellerMode: () -> Unit,
    onSignOut: () -> Unit
) {
    val stores = (storefrontsState as? UiState.Success)?.data ?: emptyList()
    val allListings = (marketplaceListingsState as? UiState.Success)?.data ?: emptyList()
    val orders = (customerOrdersState as? UiState.Success)?.data ?: emptyList()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Shop, 1 = Cart, 2 = Orders & Guide
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var onlyWishlist by remember { mutableStateOf(false) }
    var selectedSort by remember { mutableStateOf(MarketplaceSort.FEATURED) }
    var showInlineGuide by remember { mutableStateOf(false) }

    var detailListing by remember { mutableStateOf<MarketplaceListing?>(null) }
    var checkoutRequest by remember { mutableStateOf<CheckoutSheetRequest?>(null) }
    var qrPreviewOrder by remember { mutableStateOf<OnlineOrder?>(null) }

    BackHandler(enabled = showInlineGuide || selectedTab != 0) {
        if (showInlineGuide) {
            showInlineGuide = false
        } else if (selectedTab != 0) {
            selectedTab = 0
        }
    }

    val cartQtyMap = remember(cart) { cart.associate { it.uniqueKey to it.qty } }
    val cartGroups = remember(cart) { RetailDomainLogic.groupCartByStore(cart) }
    val totalCartItems = remember(cart) { cart.sumOf { it.qty } }
    val totalCartAmount = remember(cartGroups) {
        cartGroups.sumOf { (store, items) ->
            RetailDomainLogic.calculateOnlineOrderTotals(items.map { it.toCustomerCartItem() }, store.deliveryFee).totalAmount
        }
    }

    val categories = remember(allListings) {
        listOf("All") + allListings.map { it.product.category.ifBlank { "General" } }.distinct().sorted()
    }
    val visibleListings = remember(allListings, selectedStoreFilterId, selectedCategory, searchQuery, onlyWishlist, wishlistKeys, selectedSort) {
        val filtered = RetailDomainLogic.filterMarketplaceListings(
            listings = allListings,
            selectedStoreId = selectedStoreFilterId,
            selectedCategory = selectedCategory,
            searchQuery = searchQuery,
            onlyWishlist = onlyWishlist,
            wishlistKeys = wishlistKeys
        )
        RetailDomainLogic.sortMarketplaceListings(filtered, selectedSort)
    }
    val wishlistedListings = remember(allListings, wishlistKeys) {
        allListings.filter { it.uniqueKey in wishlistKeys || it.product.id in wishlistKeys }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Storefront, contentDescription = "Shop") },
                    label = { Text("Shop") },
                    modifier = Modifier.testTag("customer_nav_shop")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (totalCartItems > 0.0) {
                                    Badge { Text(formatQtyLabel(totalCartItems)) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = "Cart")
                        }
                    },
                    label = { Text("Cart") },
                    modifier = Modifier.testTag("customer_nav_cart")
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = {
                        BadgedBox(
                            badge = {
                                val activeCount = orders.count {
                                    it.fulfillmentEnum() != FulfillmentStatus.DELIVERED &&
                                        it.fulfillmentEnum() != FulfillmentStatus.CANCELLED &&
                                        it.fulfillmentEnum() != FulfillmentStatus.RETURNED
                                }
                                if (activeCount > 0) {
                                    Badge { Text("$activeCount") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = "Orders & Guide")
                        }
                    },
                    label = { Text("Orders") },
                    modifier = Modifier.testTag("customer_nav_orders")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Unified Amazon-Style Buy & Sell Top Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RetailGoFreshGreen.copy(alpha = 0.3f))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_santrix_lockup),
                                contentDescription = "SANTRIX Market",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .height(36.dp)
                                    .aspectRatio(720f / 333f)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SANTRIX Market",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Buy Online • ${stores.size} Live Store(s) • ${allListings.size} Products",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSwitchToSellerMode,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("switch_to_seller_mode_button")
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sell Mode", style = MaterialTheme.typography.labelMedium)
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("customer_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                        }
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    // TAB 0: AMAZON-STYLE UNIFIED MARKETPLACE SHOP
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, RetailGoFreshGreen.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_santrix_banner),
                                        contentDescription = "SANTRIX — Smart Retail. Limitless Growth.",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1080f / 702f)
                                            .heightIn(max = 220.dp)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            label = "Buy & Sell Marketplace",
                                            containerColor = Color(0xFFDCFCE7),
                                            contentColor = RetailGoDeepGreen
                                        )
                                        TextButton(
                                            onClick = { showInlineGuide = !showInlineGuide },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("toggle_buy_sell_guide_button")
                                        ) {
                                            Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (showInlineGuide) "Hide Guide" else "How to Order?")
                                        }
                                    }
                                }
                            }
                        }

                        if (showInlineGuide) {
                            item {
                                BuyAndSellGuideCard(
                                    onBrowseShop = { showInlineGuide = false },
                                    onSwitchToSellerMode = onSwitchToSellerMode
                                )
                            }
                        }

                        // Search bar across ALL stores & products
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = { Text("Search all products, SKC, stores...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotBlank()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("customer_product_search")
                            )
                        }

                        // Store Filter Pills ("All Stores" + individual stores)
                        if (stores.isNotEmpty()) {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = selectedStoreFilterId.isNullOrBlank(),
                                            onClick = { onSelectStoreFilter(null) },
                                            label = { Text("All Stores (${stores.size})") }
                                        )
                                    }
                                    items(stores, key = { it.id }) { st ->
                                        FilterChip(
                                            selected = selectedStoreFilterId == st.id,
                                            onClick = {
                                                onSelectStoreFilter(if (selectedStoreFilterId == st.id) null else st.id)
                                            },
                                            label = { Text("${st.storeName} (${st.productCount})") }
                                        )
                                    }
                                }
                            }
                        }

                        // Category + Wishlist filter chips
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = onlyWishlist,
                                        onClick = { onlyWishlist = !onlyWishlist },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (onlyWishlist) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = Color(0xFFDC2626)
                                            )
                                        },
                                        label = { Text("Saved (${wishlistKeys.size})") }
                                    )
                                }
                                items(categories) { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat && !onlyWishlist,
                                        onClick = {
                                            onlyWishlist = false
                                            selectedCategory = cat
                                        },
                                        label = { Text(cat) }
                                    )
                                }
                            }
                        }

                        // Sort chips
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(MarketplaceSort.entries) { sort ->
                                    FilterChip(
                                        selected = selectedSort == sort,
                                        onClick = { selectedSort = sort },
                                        label = { Text(sort.label) }
                                    )
                                }
                            }
                        }

                        when {
                            storefrontsState is UiState.Error -> item { ErrorBanner(storefrontsState.message) }
                            marketplaceListingsState is UiState.Error -> item { ErrorBanner(marketplaceListingsState.message) }
                            storefrontsState is UiState.Loading || marketplaceListingsState is UiState.Loading -> item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    contentAlignment = Alignment.Center
                                ) { CircularProgressIndicator() }
                            }
                            stores.isEmpty() -> item {
                                EmptyStateCard(
                                    icon = Icons.Default.Storefront,
                                    title = "No Live Products Listed Yet",
                                    subtitle = "Tap 'Sell Mode' above and add products (+ Sell Online) to publish them here instantly.",
                                    actionLabel = "Open Sell Mode",
                                    onAction = onSwitchToSellerMode
                                )
                            }
                            visibleListings.isEmpty() -> item {
                                val selectedStore = stores.firstOrNull { it.id == selectedStoreFilterId }
                                val titleText = if (allListings.isEmpty()) {
                                    "Store Active • 0 Items Listed"
                                } else {
                                    "No Matching Products"
                                }
                                val subText = when {
                                    selectedStore != null && selectedStore.productCount == 0L ->
                                        "${selectedStore.storeName} profile is active with 0 items listed right now. Switch to Sell Mode to add new items."
                                    allListings.isEmpty() ->
                                        "${stores.joinToString { it.storeName }} profile is active with 0 products right now. Switch to Sell Mode -> Inventory to add products."
                                    else ->
                                        "Try clearing search or switching store/category filters above."
                                }
                                EmptyStateCard(
                                    icon = Icons.Default.ShoppingBag,
                                    title = titleText,
                                    subtitle = subText,
                                    actionLabel = if (allListings.isEmpty()) "Open Sell Mode" else null,
                                    onAction = if (allListings.isEmpty()) onSwitchToSellerMode else null
                                )
                            }
                            else -> {
                                items(visibleListings, key = { it.uniqueKey }) { listing ->
                                    val qtyInCart = cartQtyMap[listing.uniqueKey] ?: 0.0
                                    val wishlisted = listing.uniqueKey in wishlistKeys || listing.product.id in wishlistKeys
                                    MarketplaceProductCard(
                                        listing = listing,
                                        qtyInCart = qtyInCart,
                                        isWishlisted = wishlisted,
                                        isBusy = isBusy,
                                        onOpenDetails = { detailListing = listing },
                                        onToggleWishlist = { onToggleWishlist(listing) },
                                        onAddToCart = { onAddToCart(listing, 1.0) },
                                        onUpdateQty = { next -> onUpdateCartQty(listing.uniqueKey, next) },
                                        onBuyNow = {
                                            checkoutRequest = CheckoutSheetRequest.BuyNowSingle(
                                                MarketplaceCartItem(listing.store, listing.product, 1.0)
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // TAB 1: DEDICATED AMAZON-STYLE MULTI-SELLER SHOPPING CART
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Shopping Cart (${formatQtyLabel(totalCartItems)} items)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (cart.isNotEmpty()) {
                                    TextButton(onClick = onClearCart) {
                                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        if (cartGroups.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.ShoppingCart,
                                    title = "Your Cart is Empty",
                                    subtitle = "Browse products in Shop or move items from your Saved Wishlist below.",
                                    actionLabel = "Browse Products",
                                    onAction = { selectedTab = 0 }
                                )
                            }
                        } else {
                            if (cartGroups.size > 1) {
                                item {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = RetailGoDeepGreen),
                                        shape = RoundedCornerShape(16.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Combined Total (${cartGroups.size} Stores)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = Color(0xFFDCFCE7)
                                                )
                                                Text(
                                                    text = formatMoney(totalCartAmount),
                                                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                            }
                                            Button(
                                                onClick = { checkoutRequest = CheckoutSheetRequest.AllStoresCart(cartGroups) },
                                                colors = ButtonDefaults.buttonColors(containerColor = RetailGoOrange),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("checkout_all_stores_button")
                                            ) {
                                                Text("Buy All", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }

                            items(cartGroups, key = { it.first.id }) { (store, items) ->
                                StoreCartGroupCard(
                                    store = store,
                                    items = items,
                                    isBusy = isBusy,
                                    onUpdateQty = onUpdateCartQty,
                                    onClearStore = { onClearStoreFromCart(store.id) },
                                    onCheckoutStore = { checkoutRequest = CheckoutSheetRequest.StoreCart(store, items) }
                                )
                            }
                        }

                        if (wishlistedListings.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Saved for Later (${wishlistedListings.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            items(wishlistedListings, key = { "wish_${it.uniqueKey}" }) { listing ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(listing.product.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${listing.store.storeName} • ${formatMoney(listing.product.sellingPrice, listing.store.currencySymbol)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(onClick = { onToggleWishlist(listing) }) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove from Wishlist")
                                            }
                                            Button(
                                                onClick = { onAddToCart(listing, 1.0) },
                                                enabled = listing.product.availableQty >= 1.0 && !isBusy,
                                                colors = ButtonDefaults.buttonColors(containerColor = RetailGoFreshGreen),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text("Move to Cart")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    // TAB 2: ORDERS & BUY/SELL HOW-TO GUIDE
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            BuyAndSellGuideCard(
                                onBrowseShop = { selectedTab = 0 },
                                onSwitchToSellerMode = onSwitchToSellerMode
                            )
                        }
                        item {
                            Text(
                                text = "My Online Orders (${orders.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        when (customerOrdersState) {
                            is UiState.Loading -> item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) { CircularProgressIndicator() }
                            }
                            is UiState.Error -> item { ErrorBanner(customerOrdersState.message) }
                            is UiState.Success -> {
                                if (orders.isEmpty()) {
                                    item {
                                        EmptyStateCard(
                                            icon = Icons.Default.ReceiptLong,
                                            title = "No Orders Placed Yet",
                                            subtitle = "Add products to your Cart or tap 'Buy Now' in the Shop tab.",
                                            actionLabel = "Go to Shop",
                                            onAction = { selectedTab = 0 }
                                        )
                                    }
                                } else {
                                    items(orders, key = { it.id }) { order ->
                                        CustomerOrderTrackingCard(
                                            order = order,
                                            currency = "₹",
                                            isBusy = isBusy,
                                            onShowUpiQr = { qrPreviewOrder = order },
                                            onCancelOrder = { onCancelOrder(order) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Amazon-Style Product Detail Modal
    if (detailListing != null) {
        val current = detailListing!!
        MarketplaceProductDetailDialog(
            listing = current,
            isWishlisted = current.uniqueKey in wishlistKeys || current.product.id in wishlistKeys,
            qtyInCart = cartQtyMap[current.uniqueKey] ?: 0.0,
            isBusy = isBusy,
            onDismiss = { detailListing = null },
            onToggleWishlist = { onToggleWishlist(current) },
            onAddToCart = { qty -> onAddToCart(current, qty) },
            onBuyNow = { qty ->
                detailListing = null
                checkoutRequest = CheckoutSheetRequest.BuyNowSingle(
                    MarketplaceCartItem(current.store, current.product, qty)
                )
            }
        )
    }

    // Unified Checkout Dialog (Single Store, Multi-Store Cart, or 1-Tap Buy Now)
    if (checkoutRequest != null) {
        when (val req = checkoutRequest!!) {
            is CheckoutSheetRequest.StoreCart -> MarketplaceCheckoutDialog(
                title = "Checkout • ${req.store.storeName}",
                storeGroups = listOf(req.store to req.items),
                defaultCustomerName = defaultCustomerName,
                isBusy = isBusy,
                onDismiss = { checkoutRequest = null },
                onPlaceOrder = { n, p, a, m, r, nt ->
                    onPlaceOrderForStore(req.store, req.items, n, p, a, m, r, nt, true)
                    checkoutRequest = null
                }
            )
            is CheckoutSheetRequest.BuyNowSingle -> MarketplaceCheckoutDialog(
                title = "Buy Now • ${req.item.store.storeName}",
                storeGroups = listOf(req.item.store to listOf(req.item)),
                defaultCustomerName = defaultCustomerName,
                isBusy = isBusy,
                onDismiss = { checkoutRequest = null },
                onPlaceOrder = { n, p, a, m, r, nt ->
                    onPlaceOrderForStore(req.item.store, listOf(req.item), n, p, a, m, r, nt, false)
                    checkoutRequest = null
                }
            )
            is CheckoutSheetRequest.AllStoresCart -> MarketplaceCheckoutDialog(
                title = "Checkout All (${req.groups.size} Store Orders)",
                storeGroups = req.groups,
                defaultCustomerName = defaultCustomerName,
                isBusy = isBusy,
                onDismiss = { checkoutRequest = null },
                onPlaceOrder = { n, p, a, m, r, nt ->
                    onPlaceAllCartOrders(n, p, a, m, r, nt)
                    checkoutRequest = null
                }
            )
        }
    }

    if (lastPlacedOrder != null) {
        OnlineOrderReceiptDialog(
            order = lastPlacedOrder,
            currency = "₹",
            onDismiss = onDismissOrderReceipt,
            onTrackOrders = {
                onDismissOrderReceipt()
                selectedTab = 2
            }
        )
    }

    if (qrPreviewOrder != null) {
        val ord = qrPreviewOrder!!
        AlertDialog(
            onDismissRequest = { qrPreviewOrder = null },
            title = { Text("Pay ${ord.storeName} • ${ord.orderNumber}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    UpiPaymentQrCard(
                        upiId = ord.effectiveUpiId(),
                        payeeName = ord.effectiveUpiPayeeName(),
                        amount = ord.totalAmount,
                        currency = "₹",
                        note = ord.orderNumber
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { qrPreviewOrder = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarketplaceProductCard(
    listing: MarketplaceListing,
    qtyInCart: Double,
    isWishlisted: Boolean,
    isBusy: Boolean,
    onOpenDetails: () -> Unit,
    onToggleWishlist: () -> Unit,
    onAddToCart: () -> Unit,
    onUpdateQty: (Double) -> Unit,
    onBuyNow: () -> Unit
) {
    val product = listing.product
    val store = listing.store
    val currency = store.currencySymbol.ifBlank { "₹" }
    val inStock = product.availableQty > 0.0
    val qtyStep = if (product.weightBased || product.availableQty < 1.0) 0.25 else 1.0

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (qtyInCart > 0.0) RetailGoFreshGreen else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetails)
            .testTag("marketplace_card_${product.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Sold by ${store.storeName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RetailGoDeepGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onToggleWishlist,
                    modifier = Modifier.testTag("wishlist_toggle_${product.id}")
                ) {
                    Icon(
                        imageVector = if (isWishlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isWishlisted) "Remove from Wishlist" else "Save to Wishlist",
                        tint = if (isWishlisted) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusPill(
                    label = product.category,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (product.variantLabel.isNotBlank()) {
                    StatusPill(
                        label = product.variantLabel,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!inStock) {
                    StatusPill(
                        label = "Out of Stock",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                } else if (product.availableQty <= 5.0) {
                    StatusPill(
                        label = "Only ${formatQtyLabel(product.availableQty)} ${product.unit} left",
                        containerColor = Color(0xFFFFEDD5),
                        contentColor = Color(0xFF9A3412)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${formatMoney(product.sellingPrice, currency)} / ${product.unit}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = RetailGoDeepGreen
                    )
                    if (product.gstPercent > 0.0) {
                        Text(
                            text = "+${product.gstPercent.toInt()}% GST",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "Tap for specs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (qtyInCart <= 0.0) {
                    OutlinedButton(
                        onClick = onAddToCart,
                        enabled = inStock && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("customer_add_${product.id}")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add to Cart")
                    }
                } else {
                    Surface(
                        color = Color(0xFFDCFCE7),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RetailGoFreshGreen),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onUpdateQty((qtyInCart - qtyStep).coerceAtLeast(0.0)) }) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", tint = RetailGoDeepGreen)
                            }
                            Text(
                                text = "${formatQtyLabel(qtyInCart)} in Cart",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold,
                                color = RetailGoDeepGreen
                            )
                            IconButton(
                                onClick = { onUpdateQty((qtyInCart + qtyStep).coerceAtMost(product.availableQty)) },
                                enabled = qtyInCart + 0.001 < product.availableQty
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = RetailGoDeepGreen)
                            }
                        }
                    }
                }

                Button(
                    onClick = onBuyNow,
                    enabled = inStock && !isBusy,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RetailGoOrange),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("customer_buy_now_${product.id}")
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Buy Now", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StoreCartGroupCard(
    store: PublicStorefront,
    items: List<MarketplaceCartItem>,
    isBusy: Boolean,
    onUpdateQty: (String, Double) -> Unit,
    onClearStore: () -> Unit,
    onCheckoutStore: () -> Unit
) {
    val currency = store.currencySymbol.ifBlank { "₹" }
    val totals = remember(items, store) {
        RetailDomainLogic.calculateOnlineOrderTotals(items.map { it.toCustomerCartItem() }, store.deliveryFee)
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Storefront, contentDescription = null, tint = RetailGoDeepGreen, modifier = Modifier.size(18.dp))
                    Column {
                        Text(store.storeName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(store.storeCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconButton(onClick = onClearStore) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove store items")
                }
            }

            HorizontalDivider()

            items.forEach { item ->
                val itemStep = if (item.product.weightBased || item.product.availableQty < 1.0) 0.25 else 1.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(item.product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${formatMoney(item.product.sellingPrice, currency)} × ${formatQtyLabel(item.qty)} (+${item.product.gstPercent.toInt()}% GST)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onUpdateQty(item.uniqueKey, (item.qty - itemStep).coerceAtLeast(0.0)) }) {
                            Icon(Icons.Default.Remove, contentDescription = "Remove 1")
                        }
                        Text(
                            text = formatMoney(item.lineTotal, currency),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { onUpdateQty(item.uniqueKey, (item.qty + itemStep).coerceAtMost(item.product.availableQty)) },
                            enabled = item.qty + 0.001 < item.product.availableQty
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add 1")
                        }
                    }
                }
            }

            HorizontalDivider()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subtotal + GST", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${formatMoney(totals.subtotal, currency)} + ${formatMoney(totals.gstAmount, currency)}", style = MaterialTheme.typography.bodySmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Store Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = formatMoney(totals.totalAmount, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = RetailGoDeepGreen
                    )
                }
                Button(
                    onClick = onCheckoutStore,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = RetailGoFreshGreen),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("checkout_store_${store.id}")
                ) {
                    Text("Checkout ${store.storeName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerOrderTrackingCard(
    order: OnlineOrder,
    currency: String,
    isBusy: Boolean,
    onShowUpiQr: () -> Unit,
    onCancelOrder: () -> Unit
) {
    val status = order.fulfillmentEnum()
    val statusColor = when (status) {
        FulfillmentStatus.DELIVERED -> Color(0xFFDCFCE7) to RetailGoDeepGreen
        FulfillmentStatus.CANCELLED, FulfillmentStatus.RETURNED ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        else -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${order.orderNumber} • ${order.storeName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatDate(order.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status.label, statusColor.first, statusColor.second)
            }

            if (status != FulfillmentStatus.CANCELLED && status != FulfillmentStatus.RETURNED) {
                val steps = listOf(
                    FulfillmentStatus.PENDING,
                    FulfillmentStatus.PACKED,
                    FulfillmentStatus.SHIPPED,
                    FulfillmentStatus.DELIVERED
                )
                val currentIdx = steps.indexOf(status).coerceAtLeast(0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    steps.forEachIndexed { idx, step ->
                        val reached = idx <= currentIdx
                        Surface(
                            color = if (reached) RetailGoFreshGreen else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = step.label.split(" ").first(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reached) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Text(order.itemSummary, style = MaterialTheme.typography.bodyMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text(order.deliveryAddress, style = MaterialTheme.typography.labelSmall)
                    }
                    if (order.storePhone.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Store: ${order.storePhone}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatMoney(order.totalAmount, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = RetailGoDeepGreen
                    )
                    Text(
                        text = order.paymentStatusEnum().label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (status != FulfillmentStatus.CANCELLED && order.paymentEnum() == PaymentMethod.UPI) {
                    OutlinedButton(onClick = onShowUpiQr) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pay / View UPI QR")
                    }
                }
                if (status == FulfillmentStatus.PENDING) {
                    OutlinedButton(
                        onClick = onCancelOrder,
                        enabled = !isBusy
                    ) {
                        Text("Cancel Order", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

private fun formatQtyLabel(qty: Double): String =
    if (qty % 1.0 == 0.0) qty.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')

