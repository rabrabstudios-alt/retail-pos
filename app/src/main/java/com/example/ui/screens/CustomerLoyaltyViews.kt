package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Customer
import com.example.model.IndustryRecord
import com.example.model.Invoice
import com.example.model.LoyaltyTransaction
import com.example.model.LoyaltyTxType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerLoyaltyTabContent(
    customers: List<Customer>,
    invoices: List<Invoice>,
    loyaltyTransactions: List<LoyaltyTransaction>,
    campaigns: List<IndustryRecord>,
    currency: String,
    isBusy: Boolean,
    onOpenNewCustomer: () -> Unit,
    onOpenNewCampaign: () -> Unit,
    onManageCustomer: (Customer) -> Unit,
    onUpdateConsent: (Customer, Boolean, Boolean) -> Unit,
    onInspectInvoice: (Invoice) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var expandedCustomerId by remember { mutableStateOf<String?>(null) }

    val filteredCustomers = remember(customers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) customers
        else customers.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.phone.contains(q, ignoreCase = true) ||
                it.id.contains(q, ignoreCase = true)
        }
    }

    val totalCustomerPoints = remember(customers) { customers.sumOf { it.loyaltyPoints } }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Customers & Loyalty (${customers.size})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Active Points Pool: $totalCustomerPoints pts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = onOpenNewCampaign) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Campaign")
                        }
                        Button(onClick = onOpenNewCustomer, modifier = Modifier.testTag("crm_add_customer_button")) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Customer")
                        }
                    }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search customer by mobile number or name...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("crm_customer_search")
                )
            }
        }

        if (campaigns.isNotEmpty()) {
            items(campaigns, key = { it.id }) { cmp ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Campaign: ${cmp.title} (${cmp.primaryRef})", style = MaterialTheme.typography.titleSmall)
                            Text("${cmp.secondaryRef} • ${cmp.notes}", style = MaterialTheme.typography.bodySmall)
                        }
                        StatusPill(cmp.status, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }

        if (filteredCustomers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Groups,
                    title = if (customers.isEmpty()) "No CRM Customers" else "No Matching Customers",
                    subtitle = if (customers.isEmpty()) {
                        "Add customers to manage loyalty points, purchase history, and WhatsApp/SMS preferences."
                    } else {
                        "Try searching by a different name or mobile number."
                    }
                )
            }
        } else {
            items(filteredCustomers, key = { it.id }) { c ->
                val isExpanded = expandedCustomerId == c.id
                val custInvoices = remember(invoices, c.id) { invoices.filter { it.customerId == c.id } }
                val custLoyalty = remember(loyaltyTransactions, c.id) { loyaltyTransactions.filter { it.customerId == c.id } }
                val lastDateText = if (c.lastPurchaseEpochMs > 0L) {
                    SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(c.lastPurchaseEpochMs))
                } else {
                    "No bills yet"
                }

                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "ID: ${c.id.take(8)} • ${c.phone.ifBlank { "No phone" }} • ${c.email.ifBlank { "No email" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(c.tierEnum().label, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                IconButton(onClick = { expandedCustomerId = if (isExpanded) null else c.id }) {
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (isExpanded) "Collapse history" else "Expand history"
                                    )
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Stars, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary)
                                    Text("${c.loyaltyPoints} pts", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                "Spent: ${formatMoney(c.totalSpent, currency)} • Bills: ${maxOf(c.purchaseCount, custInvoices.size.toLong())} • Last: $lastDateText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Wallet ${formatMoney(c.walletBalance, currency)} • Gift ${formatMoney(c.giftCardBalance, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(onClick = { onManageCustomer(c) }) {
                                Text("Wallet / Plan")
                            }
                        }

                        // WhatsApp & SMS Consent Toggles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("WhatsApp Opt-in", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = c.whatsappOptIn,
                                    onCheckedChange = { onUpdateConsent(c, it, c.smsOptIn) },
                                    enabled = !isBusy
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("SMS Opt-in", style = MaterialTheme.typography.labelSmall)
                                Spacer(Modifier.width(6.dp))
                                Switch(
                                    checked = c.smsOptIn,
                                    onCheckedChange = { onUpdateConsent(c, c.whatsappOptIn, it) },
                                    enabled = !isBusy
                                )
                            }
                        }

                        if (isExpanded) {
                            HorizontalDivider()
                            Text("Purchase History (${custInvoices.size})", style = MaterialTheme.typography.labelLarge)
                            if (custInvoices.isEmpty()) {
                                Text("No billed invoices recorded for this customer yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                custInvoices.take(8).forEach { inv ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${inv.invoiceNumber} • ${formatMoney(inv.totalAmount, currency)}", style = MaterialTheme.typography.labelMedium)
                                            Text("${inv.paymentMethod} • ${inv.status} • +${inv.loyaltyPointsEarned} pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        TextButton(onClick = { onInspectInvoice(inv) }) {
                                            Text("View")
                                        }
                                    }
                                }
                            }

                            Text("Loyalty Point Ledger (${custLoyalty.size})", style = MaterialTheme.typography.labelLarge)
                            if (custLoyalty.isEmpty()) {
                                Text("No loyalty point transactions recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                custLoyalty.take(10).forEach { tx ->
                                    val tEnum = tx.typeEnum()
                                    val sign = if (tx.pointsDelta >= 0L) "+" else ""
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${tEnum.label} • ${tx.invoiceNumber.ifBlank { "CRM" }}", style = MaterialTheme.typography.labelMedium)
                                            if (tx.note.isNotBlank()) {
                                                Text(tx.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text(
                                            "$sign${tx.pointsDelta} pts (Bal ${tx.balanceAfter})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (tx.pointsDelta >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.SemiBold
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
}
