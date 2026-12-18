package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AccountType
import com.example.model.AutomationAction
import com.example.model.AutomationTrigger
import com.example.model.BranchType
import com.example.model.Customer
import com.example.model.CustomerSegment
import com.example.model.Employee
import com.example.model.EntryType
import com.example.model.IntegrationCategory
import com.example.model.MembershipPlan
import com.example.model.StaffRole

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LedgerEntryDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (AccountType, EntryType, String, Double, String, String) -> Unit
) {
    var account by remember { mutableStateOf(AccountType.EXPENSE) }
    var entry by remember { mutableStateOf(EntryType.DEBIT) }
    var category by remember { mutableStateOf("Utilities & Rent") }
    var amount by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var accExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Ledger Entry") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = accExpanded, onExpandedChange = { accExpanded = it }) {
                    OutlinedTextField(
                        value = account.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Account") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = accExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = accExpanded, onDismissRequest = { accExpanded = false }) {
                        AccountType.entries.forEach { a ->
                            DropdownMenuItem(text = { Text(a.label) }, onClick = { account = a; accExpanded = false })
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EntryType.entries.forEach { e ->
                        FilterChip(selected = entry == e, onClick = { entry = e }, label = { Text(e.label) })
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text("Voucher / Ref") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(account, entry, category, amount.toDoubleOrNull() ?: 0.0, reference, desc) },
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0.0 && !isBusy
            ) { Text("Post") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoubleEntryVoucherDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (debit: AccountType, credit: AccountType, category: String, amount: Double, reference: String, desc: String) -> Unit
) {
    var debitAcc by remember { mutableStateOf(AccountType.EXPENSE) }
    var creditAcc by remember { mutableStateOf(AccountType.BANK) }
    var dExp by remember { mutableStateOf(false) }
    var cExp by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Supplier Settlement") }
    var amount by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("JV-") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Double-Entry Journal Voucher") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = dExp, onExpandedChange = { dExp = it }) {
                    OutlinedTextField(
                        value = debitAcc.label, onValueChange = {}, readOnly = true,
                        label = { Text("Debit Account (Dr)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dExp) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = dExp, onDismissRequest = { dExp = false }) {
                        AccountType.entries.forEach { a ->
                            DropdownMenuItem(text = { Text("${a.label} (${a.group})") }, onClick = { debitAcc = a; dExp = false })
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = cExp, onExpandedChange = { cExp = it }) {
                    OutlinedTextField(
                        value = creditAcc.label, onValueChange = {}, readOnly = true,
                        label = { Text("Credit Account (Cr)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = cExp) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = cExp, onDismissRequest = { cExp = false }) {
                        AccountType.entries.forEach { a ->
                            DropdownMenuItem(text = { Text("${a.label} (${a.group})") }, onClick = { creditAcc = a; cExp = false })
                        }
                    }
                }
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Journal Category") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Balanced Amount *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text("Voucher Ref") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Narration") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(debitAcc, creditAcc, category, amount.toDoubleOrNull() ?: 0.0, reference, desc) },
                enabled = debitAcc != creditAcc && (amount.toDoubleOrNull() ?: 0.0) > 0.0 && !isBusy
            ) { Text("Post Balanced JV") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomerCrmManageDialog(
    customer: Customer,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (walletDelta: Double, giftDelta: Double, plan: MembershipPlan, segment: CustomerSegment, referredBy: String) -> Unit
) {
    var walletAdd by remember { mutableStateOf("0") }
    var giftAdd by remember { mutableStateOf("0") }
    var plan by remember { mutableStateOf(customer.membershipEnum()) }
    var segment by remember { mutableStateOf(customer.segmentEnum()) }
    var referredBy by remember { mutableStateOf(customer.referredBy) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("CRM, Wallet & Gift Cards: ${customer.name}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Referral Code: ${customer.referralCode.ifBlank { "AUTO" }}", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = walletAdd, onValueChange = { walletAdd = it },
                        label = { Text("Wallet Top-Up (+)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = giftAdd, onValueChange = { giftAdd = it },
                        label = { Text("Gift Card Issue (+)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                Text("Customer Segment", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomerSegment.entries.forEach { s ->
                        FilterChip(selected = segment == s, onClick = { segment = s }, label = { Text(s.label) })
                    }
                }
                Text("Membership Plan", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MembershipPlan.entries.forEach { m ->
                        FilterChip(selected = plan == m, onClick = { plan = m }, label = { Text("${m.label} (${m.discountPct.toInt()}%)") })
                    }
                }
                OutlinedTextField(
                    value = referredBy,
                    onValueChange = { referredBy = it },
                    label = { Text("Referred By Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        walletAdd.toDoubleOrNull() ?: 0.0,
                        giftAdd.toDoubleOrNull() ?: 0.0,
                        plan, segment, referredBy
                    )
                },
                enabled = !isBusy
            ) { Text("Update CRM") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, StaffRole, String, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(StaffRole.CASHIER) }
    var roleExpanded by remember { mutableStateOf(false) }
    var phone by remember { mutableStateOf("") }
    var salary by remember { mutableStateOf("22000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Onboard Employee") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true)
                ExposedDropdownMenuBox(expanded = roleExpanded, onExpandedChange = { roleExpanded = it }) {
                    OutlinedTextField(
                        value = role.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Role & Permission Tier") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = roleExpanded, onDismissRequest = { roleExpanded = false }) {
                        StaffRole.entries.forEach { r ->
                            DropdownMenuItem(text = { Text(r.label) }, onClick = { role = r; roleExpanded = false })
                        }
                    }
                }
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                OutlinedTextField(value = salary, onValueChange = { salary = it }, label = { Text("Monthly Salary") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, role, phone, salary.toDoubleOrNull() ?: 0.0) }, enabled = name.trim().length >= 2 && !isBusy) {
                Text("Save Staff")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, BranchType, String, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(BranchType.RETAIL_STORE) }
    var typeExpanded by remember { mutableStateOf(false) }
    var city by remember { mutableStateOf("") }
    var counters by remember { mutableStateOf("2") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Branch or Warehouse") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name *") }, singleLine = true)
                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                    OutlinedTextField(
                        value = type.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Facility Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        BranchType.entries.forEach { t ->
                            DropdownMenuItem(text = { Text(t.label) }, onClick = { type = t; typeExpanded = false })
                        }
                    }
                }
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true)
                OutlinedTextField(value = counters, onValueChange = { counters = it }, label = { Text("Billing Counters") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, type, city, (counters.toLongOrNull() ?: 1L).coerceIn(1L, 100L)) },
                enabled = name.trim().length >= 2 && !isBusy
            ) { Text("Create Branch") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationRuleDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, AutomationTrigger, Double, AutomationAction, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf(AutomationTrigger.HIGH_BILL) }
    var threshold by remember { mutableStateOf("2000") }
    var action by remember { mutableStateOf(AutomationAction.AUDIT_ALERT) }
    var target by remember { mutableStateOf("Owner Approval Queue") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Automation Workflow") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule Name *") }, placeholder = { Text("e.g. High Discount Guard") }, singleLine = true)
                Text("Trigger Event", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutomationTrigger.entries.forEach { t ->
                        FilterChip(selected = trigger == t, onClick = { trigger = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(value = threshold, onValueChange = { threshold = it }, label = { Text("Condition Threshold") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Text("Automated Action", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutomationAction.entries.forEach { a ->
                        FilterChip(selected = action == a, onClick = { action = a }, label = { Text(a.label) })
                    }
                }
                OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Action Target / Queue") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, trigger, threshold.toDoubleOrNull() ?: 0.0, action, target) },
                enabled = name.isNotBlank() && !isBusy
            ) { Text("Save Workflow") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntegrationDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, IntegrationCategory, String, String) -> Unit
) {
    var provider by remember { mutableStateOf("Razorpay UPI") }
    var category by remember { mutableStateOf(IntegrationCategory.PAYMENT) }
    var endpoint by remember { mutableStateOf("https://api.razorpay.com/v1") }
    var hint by remember { mutableStateOf("Merchant ID / Webhook Alias (No Secrets)") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Connect Integration Provider") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Presets", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = category == IntegrationCategory.SKC_SYNC,
                        onClick = {
                            category = IntegrationCategory.SKC_SYNC
                            provider = "SKC Stock Control"
                            endpoint = "skc://catalog-sync"
                            hint = "Auto-SKC Barcodes"
                        },
                        label = { Text("SKC Sync") }
                    )
                    FilterChip(
                        selected = category == IntegrationCategory.EXCEL_STORAGE,
                        onClick = {
                            category = IntegrationCategory.EXCEL_STORAGE
                            provider = "Excel XLSX Storage"
                            endpoint = "saf://document-storage"
                            hint = "Multi-sheet .xlsx Backup"
                        },
                        label = { Text("Excel (.xlsx)") }
                    )
                    FilterChip(
                        selected = category == IntegrationCategory.PAYMENT,
                        onClick = {
                            category = IntegrationCategory.PAYMENT
                            provider = "Razorpay UPI"
                            endpoint = "https://api.razorpay.com/v1"
                            hint = "Merchant ID / Webhook Alias"
                        },
                        label = { Text("Razorpay") }
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IntegrationCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("Provider Name *") }, singleLine = true)
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("API Endpoint / Storage URI") }, singleLine = true)
                OutlinedTextField(value = hint, onValueChange = { hint = it }, label = { Text("Public Account / Routing Label") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(provider, category, endpoint, hint) },
                enabled = provider.isNotBlank() && !isBusy
            ) { Text("Connect") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduledReportDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("Weekly P&L + GST Digest") }
    var reportType by remember { mutableStateOf("FINANCIAL_PL") }
    var format by remember { mutableStateOf("PDF") }
    var freq by remember { mutableStateOf("WEEKLY") }
    var email by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Analytics Report") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Report Title *") }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("FINANCIAL_PL", "INVENTORY_AGEING", "GST_SALES").forEach { rt ->
                        FilterChip(selected = reportType == rt, onClick = { reportType = rt }, label = { Text(rt) })
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("PDF", "CSV").forEach { f ->
                        FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) })
                    }
                    listOf("DAILY", "WEEKLY", "MONTHLY").forEach { fr ->
                        FilterChip(selected = freq == fr, onClick = { freq = fr }, label = { Text(fr) })
                    }
                }
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Recipient Email") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, reportType, format, freq, email) },
                enabled = name.isNotBlank() && !isBusy
            ) { Text("Save Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
