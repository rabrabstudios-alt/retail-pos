package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Discount
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.model.BillBreakdown
import com.example.model.Business
import com.example.model.CartEntry
import com.example.model.Customer
import com.example.model.DEFAULT_UPI_ID
import com.example.model.DEFAULT_UPI_PAYEE
import com.example.model.DocKind
import com.example.model.PaymentMethod
import com.example.model.RetailDomainLogic
import com.example.ui.components.UpiPaymentQrCard
import com.example.ui.components.formatMoney
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Composable
fun PosCartPanel(
    currency: String,
    business: Business?,
    cart: List<CartEntry>,
    customers: List<Customer>,
    selectedCustomer: Customer?,
    couponCode: String,
    manualDiscount: Double,
    breakdown: BillBreakdown,
    isBusy: Boolean,
    onUpdateQty: (String, Double) -> Unit,
    onUpdateItemDiscount: (String, Double) -> Unit,
    onSelectCustomer: (Customer?) -> Unit,
    onQuickCreateCustomer: (name: String, phone: String, email: String) -> Unit,
    onApplyCoupon: (String) -> Unit,
    onSetDiscount: (Double) -> Unit,
    onClearCart: () -> Unit,
    onHoldBill: () -> Unit,
    onSaveQuote: () -> Unit,
    onOpenCheckout: () -> Unit
) {
    val strings = LocalAppStrings.current
    var couponDraft by remember(couponCode) { mutableStateOf(couponCode) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showQuickAddCustomer by remember { mutableStateOf(false) }
    var editingDiscountEntry by remember { mutableStateOf<CartEntry?>(null) }

    val earnedPreview = remember(breakdown.grandTotal, business?.loyaltyRupeesPerPoint, selectedCustomer) {
        RetailDomainLogic.calculateEarnedLoyaltyPoints(
            netTotal = breakdown.grandTotal,
            rupeesPerPoint = business?.loyaltyRupeesPerPoint ?: 100.0,
            hasCustomer = selectedCustomer != null
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = RetailGoDeepGreen,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = Color(0xFF86EFAC), modifier = Modifier.size(18.dp))
                    Text(
                        text = "SANTRIX Bill (${cart.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                if (cart.isNotEmpty()) {
                    TextButton(
                        onClick = onClearCart,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFDE047))
                    ) { Text("Clear") }
                }
            }
        }

        // Returning Customer Recognition Bar + Quick Add
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = if (selectedCustomer != null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .weight(1f)
                    .clickable { showCustomerDialog = true }
                    .testTag("pos_select_customer_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Person, contentDescription = "Select Customer", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedCustomer?.let { "${it.name} (${it.phone.ifBlank { "No Ph" }})" } ?: "Walk-in Customer",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedCustomer?.let { "${it.loyaltyPoints} pts • ${it.membershipEnum().label} • ${it.purchaseCount} visits" }
                                ?: "Tap to search phone/name & earn points",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectedCustomer != null) {
                        IconButton(onClick = { onSelectCustomer(null) }) {
                            Icon(Icons.Default.Close, contentDescription = "Reset to walk-in", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = { showQuickAddCustomer = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.height(48.dp).testTag("pos_quick_add_customer_btn")
            ) {
                Icon(Icons.Default.PersonAdd, contentDescription = "Quick add customer", modifier = Modifier.size(18.dp))
            }
        }

        if (cart.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "Tap any product, use Voice Search, or scan Barcode/QR/SKC.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(cart, key = { it.product.id }) { entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(12.dp),
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${formatMoney(entry.product.sellingPrice, currency)} + ${entry.product.gstPercent.toInt()}% GST",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val step = if (entry.product.weightBased) 0.25 else 1.0
                                    IconButton(onClick = { onUpdateQty(entry.product.id, -step) }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(18.dp))
                                    }
                                    val qtyText = if (entry.quantity % 1.0 == 0.0) "${entry.quantity.toInt()}" else String.format(Locale.US, "%.2f", entry.quantity)
                                    Text(text = qtyText, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 4.dp))
                                    IconButton(onClick = { onUpdateQty(entry.product.id, step) }) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = formatMoney(entry.lineTotal, currency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { editingDiscountEntry = entry }) {
                                    Icon(Icons.Default.Discount, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (entry.clampedItemDiscount > 0.0) "Item Disc: -${formatMoney(entry.clampedItemDiscount, currency)}"
                                        else "Add Item Disc",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (entry.clampedItemDiscount > 0.0) {
                                    Text("Taxable ${formatMoney(entry.lineTaxable, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Coupon / Manual Overall Discount Row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = couponDraft,
                onValueChange = { couponDraft = it },
                placeholder = { Text("Coupon (SAVE10 / VIP15)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { onApplyCoupon(couponDraft) }, enabled = cart.isNotEmpty()) {
                Text("Apply")
            }
        }

        HorizontalDivider()
        CartBreakdownLine("Subtotal", formatMoney(breakdown.subtotal, currency))
        if (breakdown.itemDiscountTotal > 0.0) {
            CartBreakdownLine("Item Discounts", "-${formatMoney(breakdown.itemDiscountTotal, currency)}", MaterialTheme.colorScheme.tertiary)
        }
        if (manualDiscount > 0.0) {
            CartBreakdownLine("Overall Discount", "-${formatMoney(manualDiscount, currency)}", MaterialTheme.colorScheme.tertiary)
        }
        CartBreakdownLine("GST (CGST+SGST)", formatMoney(breakdown.gstTotal, currency))
        if (abs(breakdown.roundOffAmount) >= 0.005) {
            val s = if (breakdown.roundOffAmount >= 0) "+" else "-"
            CartBreakdownLine("Round-Off", "$s${formatMoney(abs(breakdown.roundOffAmount), currency)}")
        }

        Surface(
            color = Color(0xFFF0FDF4),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, RetailGoFreshGreen.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Payable Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = RetailGoDeepGreen)
                    if (selectedCustomer != null && cart.isNotEmpty()) {
                        Text(
                            "Will earn +$earnedPreview Loyalty pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = RetailGoFreshGreen
                        )
                    }
                }
                Text(
                    formatMoney(breakdown.grandTotal, currency),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                    fontWeight = FontWeight.ExtraBold,
                    color = RetailGoDeepGreen
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = onHoldBill,
                enabled = cart.isNotEmpty() && !isBusy,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(0.75f).height(48.dp)
            ) {
                Icon(Icons.Default.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text(strings.holdBill, maxLines = 1)
            }
            OutlinedButton(
                onClick = onSaveQuote,
                enabled = cart.isNotEmpty() && !isBusy,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(0.75f).height(48.dp)
            ) {
                Text(strings.saveQuote, maxLines = 1)
            }
            Button(
                onClick = onOpenCheckout,
                enabled = cart.isNotEmpty() && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = RetailGoOrange, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.weight(1.2f).height(48.dp).testTag("pos_checkout_button")
            ) {
                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.payAndBill, maxLines = 1, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Searchable Returning Customer Dialog
    if (showCustomerDialog) {
        var cQuery by remember { mutableStateOf("") }
        val matched = remember(customers, cQuery) {
            val q = cQuery.trim()
            if (q.isEmpty()) customers
            else customers.filter { it.name.contains(q, true) || it.phone.contains(q, true) || it.id.contains(q, true) }
        }
        AlertDialog(
            onDismissRequest = { showCustomerDialog = false },
            title = { Text("Identify Customer (Mobile / Name)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cQuery,
                        onValueChange = { cQuery = it },
                        placeholder = { Text("Type mobile number or name...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pos_customer_search_input")
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onSelectCustomer(null)
                                    showCustomerDialog = false
                                }
                            ) {
                                Text("Walk-in Customer (No Loyalty Points)", modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        items(matched.take(40), key = { it.id }) { cust ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (cust.id == selectedCustomer?.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onSelectCustomer(cust)
                                    showCustomerDialog = false
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cust.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${cust.phone.ifBlank { "No phone" }} • ${cust.membershipEnum().label} • ${cust.purchaseCount} bills",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("${cust.loyaltyPoints} pts", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        Text("Spent ${formatMoney(cust.totalSpent, currency)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomerDialog = false; showQuickAddCustomer = true }) {
                    Text("+ New Customer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomerDialog = false }) { Text("Close") }
            }
        )
    }

    if (showQuickAddCustomer) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickAddCustomer = false },
            title = { Text("Quick Register Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adds CRM record with +50 welcome loyalty points and selects for this bill.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onQuickCreateCustomer(name, phone, email)
                        showQuickAddCustomer = false
                    },
                    enabled = name.isNotBlank() && phone.trim().length >= 8 && !isBusy
                ) { Text("Save & Select") }
            },
            dismissButton = { TextButton(onClick = { showQuickAddCustomer = false }) { Text("Cancel") } }
        )
    }

    if (editingDiscountEntry != null) {
        val target = editingDiscountEntry!!
        var discStr by remember(target.product.id) {
            mutableStateOf(if (target.itemDiscount > 0.0) target.itemDiscount.toString() else "")
        }
        AlertDialog(
            onDismissRequest = { editingDiscountEntry = null },
            title = { Text("Item Discount: ${target.product.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Line Subtotal: ${formatMoney(target.lineSubtotal, currency)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = discStr,
                        onValueChange = { discStr = it },
                        label = { Text("Discount Amount ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateItemDiscount(target.product.id, discStr.toDoubleOrNull() ?: 0.0)
                    editingDiscountEntry = null
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onUpdateItemDiscount(target.product.id, 0.0)
                    editingDiscountEntry = null
                }) { Text("Clear") }
            }
        )
    }
}

@Composable
private fun CartBreakdownLine(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = color)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PosCheckoutPaymentDialog(
    currency: String,
    business: Business?,
    cart: List<CartEntry>,
    manualDiscount: Double,
    approvalThreshold: Double,
    customer: Customer?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (PaymentMethod, Double, Double, Double, Double, Long, DocKind, Double, Boolean, String) -> Unit
) {
    var docKind by remember { mutableStateOf(DocKind.INVOICE) }
    var method by remember { mutableStateOf(PaymentMethod.UPI) }
    var cashStr by remember { mutableStateOf("") }
    var upiStr by remember { mutableStateOf("") }
    var cardStr by remember { mutableStateOf("") }
    var walletStr by remember { mutableStateOf("") }
    var redeemPtsStr by remember { mutableStateOf("") }
    var queueOffline by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    val pointValue = business?.loyaltyPointValue ?: 1.0
    val rupeesPerPoint = business?.loyaltyRupeesPerPoint ?: 100.0
    val roundOffEnabled = business?.invoiceRoundOffEnabled ?: true

    val redeemPts = (redeemPtsStr.toLongOrNull() ?: 0L).coerceIn(0L, customer?.loyaltyPoints ?: 0L)
    val breakdown = remember(cart, manualDiscount, redeemPts, pointValue, roundOffEnabled) {
        RetailDomainLogic.calculateBillBreakdown(
            cart = cart,
            overallDiscount = manualDiscount,
            redeemPoints = redeemPts,
            loyaltyPointValue = pointValue,
            roundOffEnabled = roundOffEnabled
        )
    }
    var depositStr by remember(breakdown.grandTotal) { mutableStateOf((breakdown.grandTotal * 0.25).toInt().toString()) }
    val depAmt = (depositStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, breakdown.grandTotal)
    val earnedPoints = RetailDomainLogic.calculateEarnedLoyaltyPoints(breakdown.grandTotal, rupeesPerPoint, customer != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SANTRIX Checkout") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(RetailGoDeepGreen, RetailGoFreshGreen)))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("FINAL PAYABLE AMOUNT", style = MaterialTheme.typography.labelSmall, color = Color(0xFFDCFCE7))
                        Text(
                            text = formatMoney(breakdown.grandTotal, currency),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFDE047)
                        )
                        if (customer != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.Stars, contentDescription = null, modifier = Modifier.size(14.dp), tint = RetailGoOrange)
                                Text(
                                    "Earn +$earnedPoints pts • New bal ${(customer.loyaltyPoints - redeemPts + earnedPoints).coerceAtLeast(0L)} pts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
                if (manualDiscount > approvalThreshold) {
                    Text(
                        "Approval Rule: Discount exceeds ${formatMoney(approvalThreshold, currency)} — flagged PENDING_APPROVAL.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(DocKind.INVOICE, DocKind.DEPOSIT).forEach { dk ->
                        FilterChip(selected = docKind == dk, onClick = { docKind = dk }, label = { Text(dk.label) })
                    }
                    FilterChip(selected = queueOffline, onClick = { queueOffline = !queueOffline }, label = { Text("Queue Offline") })
                }
                if (docKind == DocKind.DEPOSIT) {
                    OutlinedTextField(
                        value = depositStr,
                        onValueChange = { depositStr = it },
                        label = { Text("Advance Deposit Amount") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm.label) })
                    }
                }
                if (method == PaymentMethod.SPLIT) {
                    OutlinedTextField(value = cashStr, onValueChange = { cashStr = it }, label = { Text("Cash") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = upiStr, onValueChange = { upiStr = it }, label = { Text("UPI") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cardStr, onValueChange = { cardStr = it }, label = { Text("Card") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = walletStr, onValueChange = { walletStr = it }, label = { Text("Wallet / Gift Card") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                if (method == PaymentMethod.UPI || method == PaymentMethod.SPLIT) {
                    val qrPayAmount = when {
                        method == PaymentMethod.SPLIT && (upiStr.toDoubleOrNull() ?: 0.0) > 0.0 -> upiStr.toDoubleOrNull() ?: 0.0
                        docKind == DocKind.DEPOSIT -> depAmt
                        else -> breakdown.grandTotal
                    }
                    UpiPaymentQrCard(
                        upiId = business?.effectiveUpiId() ?: DEFAULT_UPI_ID,
                        payeeName = business?.effectiveUpiPayeeName() ?: DEFAULT_UPI_PAYEE,
                        amount = qrPayAmount,
                        currency = currency,
                        note = "${business?.name?.ifBlank { "SANTRIX" } ?: "SANTRIX"} POS",
                        compact = true
                    )
                }
                if (customer != null && customer.loyaltyPoints > 0L) {
                    OutlinedTextField(
                        value = redeemPtsStr,
                        onValueChange = { redeemPtsStr = it },
                        label = { Text("Redeem Points (avail: ${customer.loyaltyPoints}, 1pt=${formatMoney(pointValue, currency)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pos_redeem_points_input")
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Invoice Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        method,
                        cashStr.toDoubleOrNull() ?: 0.0,
                        upiStr.toDoubleOrNull() ?: 0.0,
                        cardStr.toDoubleOrNull() ?: 0.0,
                        walletStr.toDoubleOrNull() ?: 0.0,
                        redeemPts,
                        docKind,
                        depAmt,
                        queueOffline,
                        notes
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = RetailGoDeepGreen),
                enabled = !isBusy,
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text(if (isBusy) "Processing..." else if (queueOffline) "Queue Offline" else "Confirm & Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
