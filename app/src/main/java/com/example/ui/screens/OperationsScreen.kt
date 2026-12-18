package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLocale
import com.example.core.LocalAppStrings
import com.example.core.ReportExportService
import com.example.model.AccountType
import com.example.model.AuditLog
import com.example.model.AutomationAction
import com.example.model.AutomationRule
import com.example.model.AutomationTrigger
import com.example.model.Branch
import com.example.model.BranchType
import com.example.model.Business
import com.example.model.Customer
import com.example.model.CustomerSegment
import com.example.model.DocKind
import com.example.model.Employee
import com.example.model.EntryType
import com.example.model.IndustryModuleType
import com.example.model.IndustryRecord
import com.example.model.IntegrationCategory
import com.example.model.IntegrationConnector
import com.example.model.Invoice
import com.example.model.InvoiceStatus
import com.example.model.InvoiceTemplate
import com.example.model.LedgerEntry
import com.example.model.LoyaltyTransaction
import com.example.model.MembershipPlan
import com.example.model.Product
import com.example.model.RetailDomainLogic
import com.example.model.ScheduledReport
import com.example.model.StaffRole
import com.example.model.SubscriptionTier
import com.example.model.UiState
import com.example.model.WorkforceLog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.ThermalReceiptDialog
import com.example.ui.components.formatMoney

private enum class InvoiceDocFilter(val label: String) {
    ALL("All Docs"),
    INVOICES("GST Invoices"),
    QUOTES("Quotations"),
    DEPOSITS("Deposits"),
    ONLINE("Online Orders")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OperationsScreen(
    business: Business?,
    activeRole: StaffRole,
    branchesState: UiState<List<Branch>>,
    productsState: UiState<List<Product>>,
    invoicesState: UiState<List<Invoice>>,
    customersState: UiState<List<Customer>>,
    loyaltyTransactionsState: UiState<List<LoyaltyTransaction>>,
    ledgerState: UiState<List<LedgerEntry>>,
    employeesState: UiState<List<Employee>>,
    workforceLogsState: UiState<List<WorkforceLog>>,
    industryRecordsState: UiState<List<IndustryRecord>>,
    automationsState: UiState<List<AutomationRule>>,
    integrationsState: UiState<List<IntegrationConnector>>,
    scheduledReportsState: UiState<List<ScheduledReport>>,
    auditLogsState: UiState<List<AuditLog>>,
    isBusy: Boolean,
    onProcessReturn: (Invoice, String) -> Unit,
    onCancelInvoice: (Invoice, String) -> Unit,
    onCreateCustomer: (String, String, String) -> Unit,
    onUpdateCustomerConsent: (Customer, Boolean, Boolean) -> Unit,
    onUpdateCustomerCrm: (Customer, Double, Double, MembershipPlan, CustomerSegment, String) -> Unit,
    onAddLedgerEntry: (AccountType, EntryType, String, Double, String, String) -> Unit,
    onPostDoubleEntryVoucher: (AccountType, AccountType, String, Double, String, String) -> Unit,
    onCreateEmployee: (String, StaffRole, String, Double) -> Unit,
    onClockInOut: (Employee, Boolean, String) -> Unit,
    onRequestOrDecideLeave: (Employee, WorkforceLog?, Double, String, String) -> Unit,
    onRunPayroll: (Employee, String) -> Unit,
    onCreateBranch: (String, BranchType, String, Long) -> Unit,
    onUpdatePlan: (SubscriptionTier) -> Unit,
    onUpdateGovernance: (AppLocale, InvoiceTemplate, Double, List<String>, String, String) -> Unit,
    onSaveIndustryRecord: (IndustryModuleType, String, String, String, String, String, Double, Double, String) -> Unit,
    onSaveAutomationRule: (String, AutomationTrigger, Double, AutomationAction, String) -> Unit,
    onRunOrToggleAutomation: (AutomationRule, Boolean?, Boolean) -> Unit,
    onSaveIntegration: (String, IntegrationCategory, String, String) -> Unit,
    onToggleIntegration: (IntegrationConnector) -> Unit,
    onSaveScheduledReport: (String, String, String, String, String) -> Unit,
    onExportBackup: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Invoices & Quotes", strings.accountingTitle, strings.crmTitle, strings.workforceTitle, "Enterprise Admin")

    val currency = business?.currencySymbol ?: "₹"
    val branches = (branchesState as? UiState.Success)?.data ?: emptyList()
    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val invoices = (invoicesState as? UiState.Success)?.data ?: emptyList()
    val customers = (customersState as? UiState.Success)?.data ?: emptyList()
    val loyaltyTxs = (loyaltyTransactionsState as? UiState.Success)?.data ?: emptyList()
    val ledger = (ledgerState as? UiState.Success)?.data ?: emptyList()
    val employees = (employeesState as? UiState.Success)?.data ?: emptyList()
    val wfLogs = (workforceLogsState as? UiState.Success)?.data ?: emptyList()
    val industryRecords = (industryRecordsState as? UiState.Success)?.data ?: emptyList()
    val automations = (automationsState as? UiState.Success)?.data ?: emptyList()
    val integrations = (integrationsState as? UiState.Success)?.data ?: emptyList()
    val scheduledReports = (scheduledReportsState as? UiState.Success)?.data ?: emptyList()
    val audits = (auditLogsState as? UiState.Success)?.data ?: emptyList()

    var docFilter by remember { mutableStateOf(InvoiceDocFilter.ALL) }
    var receiptInvoice by remember { mutableStateOf<Invoice?>(null) }
    var returnInvoice by remember { mutableStateOf<Invoice?>(null) }
    var manageCustomer by remember { mutableStateOf<Customer?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showLedgerDialog by remember { mutableStateOf(false) }
    var showJournalDialog by remember { mutableStateOf(false) }
    var showEmployeeDialog by remember { mutableStateOf(false) }
    var showBranchDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showCampaignDialog by remember { mutableStateOf(false) }
    var showAutomationDialog by remember { mutableStateOf(false) }
    var showIntegrationDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, title ->
                Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
            }
        }

        if (business == null) {
            Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.Default.BusinessCenter,
                    title = "No Active Business",
                    subtitle = "Create or select a business on the Home tab to access ERP ledgers, CRM, payroll, and admin controls."
                )
            }
            return
        }

        when (selectedTab) {
            // 0: GST Invoices, Quotations, Deposits & Online Orders
            0 -> {
                val filtered = remember(invoices, docFilter) {
                    when (docFilter) {
                        InvoiceDocFilter.ALL -> invoices
                        InvoiceDocFilter.INVOICES -> invoices.filter { it.docKindEnum() == DocKind.INVOICE }
                        InvoiceDocFilter.QUOTES -> invoices.filter { it.docKindEnum() == DocKind.QUOTATION }
                        InvoiceDocFilter.DEPOSITS -> invoices.filter { it.docKindEnum() == DocKind.DEPOSIT }
                        InvoiceDocFilter.ONLINE -> invoices.filter { it.docKindEnum() == DocKind.ONLINE_ORDER }
                    }
                }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            FlowRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                InvoiceDocFilter.entries.forEach { f ->
                                    FilterChip(selected = docFilter == f, onClick = { docFilter = f }, label = { Text(f.label) })
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val csv = ReportExportService.buildInvoicesCsv(filtered)
                                    ReportExportService.writeAndShareTextFile(context, "invoices_export.csv", "text/csv", csv, strings.exportCsv)
                                },
                                enabled = filtered.isNotEmpty()
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV")
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                title = "No Documents Yet",
                                subtitle = "POS GST bills, quotations, deposits, and online storefront orders appear here."
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { inv ->
                            val status = inv.statusEnum()
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${inv.invoiceNumber} • ${inv.customerName.ifBlank { "Walk-in" }}", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${inv.docKindEnum().label} • ${inv.counterName} • ${inv.paymentMethod} • ${inv.approvalStatus}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            label = status.label,
                                            containerColor = when (status) {
                                                InvoiceStatus.PAID -> MaterialTheme.colorScheme.primaryContainer
                                                InvoiceStatus.RETURNED, InvoiceStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer
                                                else -> MaterialTheme.colorScheme.tertiaryContainer
                                            },
                                            contentColor = when (status) {
                                                InvoiceStatus.PAID -> MaterialTheme.colorScheme.onPrimaryContainer
                                                InvoiceStatus.RETURNED, InvoiceStatus.CANCELLED -> MaterialTheme.colorScheme.onErrorContainer
                                                else -> MaterialTheme.colorScheme.onTertiaryContainer
                                            }
                                        )
                                    }
                                    if (inv.itemSummary.isNotBlank()) {
                                        Text(inv.itemSummary, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (inv.depositPaid > 0.0 && inv.depositPaid < inv.totalAmount) {
                                        Text(
                                            "Deposit Paid: ${formatMoney(inv.depositPaid, currency)} • Balance Due: ${formatMoney(inv.totalAmount - inv.depositPaid, currency)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(formatMoney(inv.totalAmount, currency), style = MaterialTheme.typography.titleMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(onClick = { receiptInvoice = inv }) {
                                                Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Receipt / PDF")
                                            }
                                            if (status == InvoiceStatus.PAID && activeRole.canAccessPos) {
                                                OutlinedButton(onClick = { returnInvoice = inv }) {
                                                    Icon(Icons.AutoMirrored.Filled.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("Return")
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

            // 1: Full Double-Entry Accounting, Financial Statements, Trial Balance, Budgets & Exports
            1 -> {
                if (!activeRole.canViewAccounting) {
                    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                        EmptyStateCard(
                            icon = Icons.Default.AccountBalance,
                            title = "Accounting Restricted",
                            subtitle = "Role '${activeRole.label}' cannot view financial ledgers."
                        )
                    }
                } else {
                    val summary = remember(ledger, invoices) { RetailDomainLogic.computeAccountingSummary(ledger, invoices) }
                    val budgets = remember(industryRecords) { industryRecords.filter { it.moduleEnum() == IndustryModuleType.BUDGET } }

                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { showJournalDialog = true }) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Double-Entry JV")
                                }
                                OutlinedButton(onClick = { showLedgerDialog = true }) { Text("+ Quick Entry") }
                                OutlinedButton(onClick = { showBudgetDialog = true }) { Text("+ Budget") }
                                OutlinedButton(
                                    onClick = {
                                        val csv = ReportExportService.buildFinancialLedgerCsv(ledger)
                                        ReportExportService.writeAndShareTextFile(context, "general_ledger.csv", "text/csv", csv, strings.exportCsv)
                                    },
                                    enabled = ledger.isNotEmpty()
                                ) { Text("CSV") }
                                OutlinedButton(onClick = {
                                    val lines = listOf(
                                        "PROFIT & LOSS + BALANCE SHEET SNAPSHOT",
                                        "Gross Revenue (Excl GST): ${formatMoney(summary.totalRevenue, currency)}",
                                        "Total Expenses & Payroll: ${formatMoney(summary.totalExpenses, currency)}",
                                        "Net Operating Profit    : ${formatMoney(summary.netProfit, currency)}",
                                        "Cash Drawer             : ${formatMoney(summary.cashBalance, currency)}",
                                        "Bank & UPI Clearing     : ${formatMoney(summary.bankAndUpiBalance, currency)}",
                                        "Payables                : ${formatMoney(summary.payables, currency)}",
                                        "GST Liability           : ${formatMoney(summary.gstLiability, currency)}",
                                        "Trial Balance Credits   : ${formatMoney(summary.totalCredits, currency)}",
                                        "Trial Balance Debits    : ${formatMoney(summary.totalDebits, currency)}"
                                    )
                                    ReportExportService.generateAndSharePdf(context, "financial_statements.pdf", business.name, "Financial Statements & Trial Balance", lines, strings.exportPdf)
                                }) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("P&L PDF")
                                }
                            }
                        }

                        item {
                            Card(shape = RoundedCornerShape(16.dp)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Financial Statements & Trial Balance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("Revenue", style = MaterialTheme.typography.labelSmall)
                                            Text(formatMoney(summary.totalRevenue, currency), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Column {
                                            Text("Expenses", style = MaterialTheme.typography.labelSmall)
                                            Text(formatMoney(summary.totalExpenses, currency), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Net Profit", style = MaterialTheme.typography.labelSmall)
                                            Text(formatMoney(summary.netProfit, currency), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("Cash Drawer", style = MaterialTheme.typography.bodySmall)
                                            Text(formatMoney(summary.cashBalance, currency), style = MaterialTheme.typography.labelLarge)
                                        }
                                        Column {
                                            Text("Bank + UPI", style = MaterialTheme.typography.bodySmall)
                                            Text(formatMoney(summary.bankAndUpiBalance, currency), style = MaterialTheme.typography.labelLarge)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("GST Liability", style = MaterialTheme.typography.bodySmall)
                                            Text(formatMoney(summary.gstLiability, currency), style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                    Text(
                                        "Trial Balance: Credits ${formatMoney(summary.totalCredits, currency)} | Debits ${formatMoney(summary.totalDebits, currency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (budgets.isNotEmpty()) {
                            item { Text("Department Budgets vs Actuals (${budgets.size})", style = MaterialTheme.typography.titleSmall) }
                            items(budgets, key = { it.id }) { b ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text(b.title, style = MaterialTheme.typography.titleSmall)
                                            Text("${b.primaryRef} • ${b.notes}", style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text("Cap: ${formatMoney(b.amount, currency)}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        if (ledger.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Default.AccountBalance,
                                    title = "No General Ledger Entries",
                                    subtitle = "POS checkouts, GRNs, payroll, and double-entry vouchers appear here."
                                )
                            }
                        } else {
                            items(ledger, key = { it.id }) { entry ->
                                val isCredit = entry.entryEnum() == EntryType.CREDIT
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${entry.accountEnum().label} • ${entry.category}", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                (entry.description.ifBlank { entry.reference }) +
                                                    if (entry.contraAccount.isNotBlank()) " • Contra ${entry.contraAccount}" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = (if (isCredit) "+" else "-") + formatMoney(entry.amount, currency),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isCredit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                            )
                                            Text(
                                                if (entry.reconciled) "Reconciled" else "Pending Rec",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2: RETAIL GO Customer Directory, Loyalty Ledger & Consent Preferences
            2 -> {
                val campaigns = remember(industryRecords) { industryRecords.filter { it.moduleEnum() == IndustryModuleType.CAMPAIGN } }
                CustomerLoyaltyTabContent(
                    customers = customers,
                    invoices = invoices,
                    loyaltyTransactions = loyaltyTxs,
                    campaigns = campaigns,
                    currency = currency,
                    isBusy = isBusy,
                    onOpenNewCustomer = { showCustomerDialog = true },
                    onOpenNewCampaign = { showCampaignDialog = true },
                    onManageCustomer = { manageCustomer = it },
                    onUpdateConsent = onUpdateCustomerConsent,
                    onInspectInvoice = { receiptInvoice = it }
                )
            }

            // 3: Workforce Management
            3 -> WorkforceTabContent(
                employees = employees,
                workforceLogs = wfLogs,
                activeRole = activeRole,
                currency = currency,
                isBusy = isBusy,
                onOpenNewEmployee = { showEmployeeDialog = true },
                onClockInOut = onClockInOut,
                onRequestOrDecideLeave = onRequestOrDecideLeave,
                onRunPayroll = onRunPayroll
            )

            // 4: Enterprise Admin, Localization, Automations, Integrations, Scheduled Reports & Audits
            else -> GovernanceAdminTabContent(
                business = business,
                activeRole = activeRole,
                branches = branches,
                products = products,
                invoices = invoices,
                ledger = ledger,
                automations = automations,
                integrations = integrations,
                scheduledReports = scheduledReports,
                audits = audits,
                isBusy = isBusy,
                onOpenNewBranch = { showBranchDialog = true },
                onUpdatePlan = onUpdatePlan,
                onUpdateGovernance = onUpdateGovernance,
                onOpenNewAutomation = { showAutomationDialog = true },
                onRunOrToggleAutomation = onRunOrToggleAutomation,
                onOpenNewIntegration = { showIntegrationDialog = true },
                onToggleIntegration = onToggleIntegration,
                onOpenNewScheduledReport = { showScheduleDialog = true },
                onExportBackup = onExportBackup
            )
        }
    }

    if (receiptInvoice != null) {
        ThermalReceiptDialog(
            invoice = receiptInvoice!!,
            business = business,
            isBusy = isBusy,
            canCancelOrReturn = activeRole.canAccessPos,
            onCancelInvoice = onCancelInvoice,
            onDismiss = { receiptInvoice = null }
        )
    }

    if (returnInvoice != null) {
        var reason by remember { mutableStateOf("Customer returned items") }
        AlertDialog(
            onDismissRequest = { returnInvoice = null },
            title = { Text("Return ${returnInvoice!!.invoiceNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Restores all item quantities to branch inventory and posts a refund debit in Cash ledger.")
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Return Reason") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onProcessReturn(returnInvoice!!, reason); returnInvoice = null }, enabled = !isBusy) {
                    Text("Confirm Refund")
                }
            },
            dismissButton = { TextButton(onClick = { returnInvoice = null }) { Text("Cancel") } }
        )
    }

    if (manageCustomer != null) {
        val target = manageCustomer!!
        CustomerCrmManageDialog(
            customer = target,
            isBusy = isBusy,
            onDismiss = { manageCustomer = null },
            onSave = { w, g, plan, seg, ref ->
                onUpdateCustomerCrm(target, w, g, plan, seg, ref)
                manageCustomer = null
            }
        )
    }

    if (showCustomerDialog) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomerDialog = false },
            title = { Text("Add CRM Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { onCreateCustomer(name, phone, email); showCustomerDialog = false }, enabled = name.isNotBlank() && !isBusy) {
                    Text("Save")
                }
            },
            dismissButton = { TextButton(onClick = { showCustomerDialog = false }) { Text("Cancel") } }
        )
    }

    if (showLedgerDialog) {
        LedgerEntryDialog(isBusy = isBusy, onDismiss = { showLedgerDialog = false }) { acc, ent, cat, amt, ref, desc ->
            onAddLedgerEntry(acc, ent, cat, amt, ref, desc)
            showLedgerDialog = false
        }
    }

    if (showJournalDialog) {
        DoubleEntryVoucherDialog(isBusy = isBusy, onDismiss = { showJournalDialog = false }) { dr, cr, cat, amt, ref, desc ->
            onPostDoubleEntryVoucher(dr, cr, cat, amt, ref, desc)
            showJournalDialog = false
        }
    }

    if (showEmployeeDialog) {
        EmployeeDialog(isBusy = isBusy, onDismiss = { showEmployeeDialog = false }) { n, r, ph, sal ->
            onCreateEmployee(n, r, ph, sal)
            showEmployeeDialog = false
        }
    }

    if (showBranchDialog) {
        BranchDialog(isBusy = isBusy, onDismiss = { showBranchDialog = false }) { n, t, c, cnt ->
            onCreateBranch(n, t, c, cnt)
            showBranchDialog = false
        }
    }

    if (showBudgetDialog) {
        var title by remember { mutableStateOf("Monthly Store Ops") }
        var cap by remember { mutableStateOf("50000") }
        var dept by remember { mutableStateOf("Operations") }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("Add Financial Budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Budget Name *") }, singleLine = true)
                    OutlinedTextField(value = dept, onValueChange = { dept = it }, label = { Text("Department") }, singleLine = true)
                    OutlinedTextField(value = cap, onValueChange = { cap = it }, label = { Text("Monthly Cap") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveIndustryRecord(IndustryModuleType.BUDGET, title, "BDG", "ACTIVE", dept, "Monthly", cap.toDoubleOrNull() ?: 0.0, 1.0, "Budget limit")
                        showBudgetDialog = false
                    },
                    enabled = title.isNotBlank() && !isBusy
                ) { Text("Save Budget") }
            },
            dismissButton = { TextButton(onClick = { showBudgetDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCampaignDialog) {
        var title by remember { mutableStateOf("Weekend VIP Loyalty Offer") }
        var segment by remember { mutableStateOf("VIP") }
        var channel by remember { mutableStateOf("WhatsApp & SMS") }
        AlertDialog(
            onDismissRequest = { showCampaignDialog = false },
            title = { Text("Launch Marketing Automation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Campaign Title *") }, singleLine = true)
                    OutlinedTextField(value = segment, onValueChange = { segment = it }, label = { Text("Target Segment") }, singleLine = true)
                    OutlinedTextField(value = channel, onValueChange = { channel = it }, label = { Text("Channel") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveIndustryRecord(IndustryModuleType.CAMPAIGN, title, "CMP", "ACTIVE", segment, channel, 0.0, 1.0, "Automated CRM outreach")
                        showCampaignDialog = false
                    },
                    enabled = title.isNotBlank() && !isBusy
                ) { Text("Launch") }
            },
            dismissButton = { TextButton(onClick = { showCampaignDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAutomationDialog) {
        AutomationRuleDialog(isBusy = isBusy, onDismiss = { showAutomationDialog = false }) { n, t, th, a, tgt ->
            onSaveAutomationRule(n, t, th, a, tgt)
            showAutomationDialog = false
        }
    }

    if (showIntegrationDialog) {
        IntegrationDialog(isBusy = isBusy, onDismiss = { showIntegrationDialog = false }) { p, c, e, h ->
            onSaveIntegration(p, c, e, h)
            showIntegrationDialog = false
        }
    }

    if (showScheduleDialog) {
        ScheduledReportDialog(isBusy = isBusy, onDismiss = { showScheduleDialog = false }) { n, rt, f, fr, em ->
            onSaveScheduledReport(n, rt, f, fr, em)
            showScheduleDialog = false
        }
    }
}
