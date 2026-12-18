package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.MarketplaceCartItem
import com.example.model.MarketplaceListing
import com.example.model.OnlineOrder
import com.example.model.OnlineOrderPaymentStatus
import com.example.model.PaymentMethod
import com.example.model.PublicStorefront
import com.example.model.RetailDomainLogic
import com.example.ui.components.StatusPill
import com.example.ui.components.UpiPaymentQrCard
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange

@Composable
fun BuyAndSellGuideCard(
    onBrowseShop: () -> Unit,
    onSwitchToSellerMode: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, RetailGoFreshGreen.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.HelpOutline, contentDescription = null, tint = RetailGoDeepGreen)
                Column {
                    Text(
                        text = "How SANTRIX Buy & Sell Works",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "One app for both Buying Online and Selling from your Store",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = Color(0xFFECFDF5),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "1. To Buy Online (Customer Mode)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = RetailGoDeepGreen
                    )
                    Text("• Step 1: Browse or search products from all live stores in the Shop tab.", style = MaterialTheme.typography.bodySmall)
                    Text("• Step 2: Tap Add to Cart (or tap Buy Now for 1-tap instant checkout).", style = MaterialTheme.typography.bodySmall)
                    Text("• Step 3: Enter delivery address & pay via UPI QR or Cash on Delivery.", style = MaterialTheme.typography.bodySmall)
                    Text("• Step 4: Track live status (Ordered → Packed → Dispatched → Delivered).", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onBrowseShop,
                        colors = ButtonDefaults.buttonColors(containerColor = RetailGoFreshGreen),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start Buying Online")
                    }
                }
            }

            Surface(
                color = Color(0xFFFFF7ED),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "2. To Sell Products (Seller POS Mode)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9A3412)
                    )
                    Text("• Step 1: Tap 'Sell Mode' at the top to open Store Owner / POS.", style = MaterialTheme.typography.bodySmall)
                    Text("• Step 2: Add or scan products (+ Sell Online) — they go live immediately.", style = MaterialTheme.typography.bodySmall)
                    Text("• Step 3: Accept incoming customer orders to auto-deduct stock & post ledger.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = onSwitchToSellerMode,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Switch to Sell Mode")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketplaceProductDetailDialog(
    listing: MarketplaceListing,
    isWishlisted: Boolean,
    qtyInCart: Double,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onToggleWishlist: () -> Unit,
    onAddToCart: (Double) -> Unit,
    onBuyNow: (Double) -> Unit
) {
    val product = listing.product
    val store = listing.store
    val currency = store.currencySymbol.ifBlank { "₹" }
    val inStock = product.availableQty > 0.0
    val qtyStep = if (product.weightBased || product.availableQty < 1.0) 0.25 else 1.0
    var selectedQty by remember(listing.uniqueKey) {
        val initial = if (qtyInCart > 0.0) qtyInCart else minOf(1.0, product.availableQty.coerceAtLeast(qtyStep))
        mutableDoubleStateOf(initial.coerceAtMost(product.availableQty.coerceAtLeast(qtyStep)))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onToggleWishlist,
                    modifier = Modifier.testTag("detail_wishlist_button")
                ) {
                    Icon(
                        imageVector = if (isWishlisted) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isWishlisted) "Remove from Wishlist" else "Save to Wishlist",
                        tint = if (isWishlisted) Color(0xFFDC2626) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Seller Store Info Pill
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp), tint = RetailGoDeepGreen)
                            Text(
                                text = "Sold by ${store.storeName} (${store.storeCode})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = RetailGoDeepGreen
                            )
                        }
                        if (store.address.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(store.address, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (store.phone.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                                Text(store.phone, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                // Price + Stock Banner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${formatMoney(product.sellingPrice, currency)} / ${product.unit}",
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold,
                            color = RetailGoDeepGreen
                        )
                        Text(
                            text = if (product.gstPercent > 0.0) "+${product.gstPercent.toInt()}% GST applicable" else "Tax Inclusive / 0% GST",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = if (!inStock) "Out of Stock" else "${formatDialogQty(product.availableQty)} In Stock",
                        containerColor = if (!inStock) MaterialTheme.colorScheme.errorContainer else Color(0xFFDCFCE7),
                        contentColor = if (!inStock) MaterialTheme.colorScheme.onErrorContainer else RetailGoDeepGreen
                    )
                }

                // Attributes & Product Specs
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(product.category, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    if (product.variantLabel.isNotBlank()) {
                        StatusPill(product.variantLabel, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (product.sizeAttr.isNotBlank()) {
                        StatusPill("Size: ${product.sizeAttr}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (product.colorAttr.isNotBlank()) {
                        StatusPill("Color: ${product.colorAttr}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (product.warrantyMonths > 0L) {
                        StatusPill("${product.warrantyMonths}m Warranty", Color(0xFFDBEAFE), Color(0xFF1E3A8A))
                    }
                    if (product.rxRequired) {
                        StatusPill("Rx Required", Color(0xFFFEE2E2), Color(0xFF991B1B))
                    }
                }

                if (product.skcCode.isNotBlank() || product.sku.isNotBlank()) {
                    Text(
                        text = "SKC: ${product.skcCode.ifBlank { "-" }}  •  SKU: ${product.sku.ifBlank { "-" }}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (inStock) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Select Quantity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Surface(
                            color = Color(0xFFDCFCE7),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RetailGoFreshGreen)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { selectedQty = (selectedQty - qtyStep).coerceAtLeast(qtyStep) },
                                    enabled = selectedQty - 0.001 > qtyStep
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", tint = RetailGoDeepGreen)
                                }
                                Text(
                                    text = formatDialogQty(selectedQty),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = RetailGoDeepGreen
                                )
                                IconButton(
                                    onClick = { selectedQty = (selectedQty + qtyStep).coerceAtMost(product.availableQty) },
                                    enabled = selectedQty + 0.001 < product.availableQty
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = RetailGoDeepGreen)
                                }
                            }
                        }
                    }

                    val estTotal = (product.sellingPrice * selectedQty) * (1.0 + product.gstPercent / 100.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onAddToCart(selectedQty)
                                onDismiss()
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("detail_add_to_cart_button")
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add to Cart")
                        }
                        Button(
                            onClick = { onBuyNow(selectedQty) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RetailGoOrange),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("detail_buy_now_button")
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Buy ${formatMoney(estTotal, currency)}", maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarketplaceCheckoutDialog(
    title: String,
    storeGroups: List<Pair<PublicStorefront, List<MarketplaceCartItem>>>,
    defaultCustomerName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPlaceOrder: (
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        paymentMethod: PaymentMethod,
        upiTransactionRef: String,
        notes: String
    ) -> Unit
) {
    val firstStore = storeGroups.firstOrNull()?.first
    val currency = firstStore?.currencySymbol ?: "₹"

    val storeBreakdowns = remember(storeGroups) {
        storeGroups.map { (store, items) ->
            val totals = RetailDomainLogic.calculateOnlineOrderTotals(
                items.map { it.toCustomerCartItem() },
                store.deliveryFee
            )
            Triple(store, items, totals)
        }
    }
    val grandSubtotal = storeBreakdowns.sumOf { it.third.subtotal }
    val grandGst = storeBreakdowns.sumOf { it.third.gstAmount }
    val grandDelivery = storeBreakdowns.sumOf { it.third.deliveryFee }
    val grandTotal = storeBreakdowns.sumOf { it.third.totalAmount }

    var customerName by remember { mutableStateOf(defaultCustomerName) }
    var customerPhone by remember { mutableStateOf("") }
    var deliveryAddress by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var upiRef by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val canSubmit = customerName.isNotBlank() &&
        customerPhone.trim().length >= 4 &&
        deliveryAddress.trim().length >= 3 &&
        storeGroups.isNotEmpty() &&
        !isBusy

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                storeBreakdowns.forEach { (store, items, totals) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Seller: ${store.storeName}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = RetailGoDeepGreen
                            )
                            items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${formatDialogQty(item.qty)}× ${item.product.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatMoney(item.lineTotal, currency),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (storeBreakdowns.size > 1) {
                                Text(
                                    text = "Store Total: ${formatMoney(totals.totalAmount, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Items Subtotal", style = MaterialTheme.typography.bodySmall)
                    Text(formatMoney(grandSubtotal, currency), style = MaterialTheme.typography.bodySmall)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("GST", style = MaterialTheme.typography.bodySmall)
                    Text(formatMoney(grandGst, currency), style = MaterialTheme.typography.bodySmall)
                }
                if (grandDelivery > 0.0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Delivery", style = MaterialTheme.typography.bodySmall)
                        Text(formatMoney(grandDelivery, currency), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Order Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = formatMoney(grandTotal, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = RetailGoOrange
                    )
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Receiver Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_customer_name")
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("Mobile Number *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_customer_phone")
                )
                OutlinedTextField(
                    value = deliveryAddress,
                    onValueChange = { deliveryAddress = it },
                    label = { Text("Delivery Address *") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_delivery_address")
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Delivery Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Payment Method", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = paymentMethod == PaymentMethod.UPI,
                        onClick = { paymentMethod = PaymentMethod.UPI },
                        label = { Text("UPI QR (Instant)") }
                    )
                    FilterChip(
                        selected = paymentMethod == PaymentMethod.CASH,
                        onClick = { paymentMethod = PaymentMethod.CASH },
                        label = { Text("Cash on Delivery") }
                    )
                }

                if (paymentMethod == PaymentMethod.UPI && firstStore != null) {
                    if (storeBreakdowns.size > 1) {
                        Text(
                            text = "Note: Multi-store cart splits into ${storeBreakdowns.size} seller orders. Scan primary QR or pay per order in the Orders tab.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    UpiPaymentQrCard(
                        upiId = firstStore.effectiveUpiId(),
                        payeeName = firstStore.effectiveUpiPayeeName(),
                        amount = if (storeBreakdowns.size == 1) grandTotal else storeBreakdowns.first().third.totalAmount,
                        currency = currency,
                        note = "Online order ${firstStore.storeName}",
                        compact = true
                    )
                    OutlinedTextField(
                        value = upiRef,
                        onValueChange = { upiRef = it },
                        label = { Text("UPI Transaction Ref / UTR (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onPlaceOrder(customerName, customerPhone, deliveryAddress, paymentMethod, upiRef, notes)
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = RetailGoFreshGreen),
                modifier = Modifier.testTag("customer_place_order_button")
            ) {
                Text(if (isBusy) "Placing Order..." else "Confirm & Place Order • ${formatMoney(grandTotal, currency)}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun OnlineOrderReceiptDialog(
    order: OnlineOrder,
    currency: String,
    onDismiss: () -> Unit,
    onTrackOrders: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = RetailGoFreshGreen,
                modifier = Modifier.size(40.dp)
            )
        },
        title = { Text("Order Confirmed! ${order.orderNumber}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Sold by: ${order.storeName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Items: ${order.itemSummary}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "Total: ${formatMoney(order.totalAmount, currency)} • ${order.paymentStatusEnum().label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = RetailGoOrange,
                    fontWeight = FontWeight.Bold
                )
                Text("Delivering to: ${order.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
                if (order.paymentEnum() == PaymentMethod.UPI && order.paymentStatusEnum() != OnlineOrderPaymentStatus.PAID_UPI) {
                    UpiPaymentQrCard(
                        upiId = order.effectiveUpiId(),
                        payeeName = order.effectiveUpiPayeeName(),
                        amount = order.totalAmount,
                        currency = currency,
                        note = order.orderNumber,
                        compact = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onTrackOrders,
                colors = ButtonDefaults.buttonColors(containerColor = RetailGoFreshGreen)
            ) {
                Text("Track Order")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Continue Shopping") }
        }
    )
}

private fun formatDialogQty(qty: Double): String =
    if (qty % 1.0 == 0.0) qty.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')

