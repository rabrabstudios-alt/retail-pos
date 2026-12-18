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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AppLocale
import com.example.core.ReportExportService
import com.example.model.AuditLog
import com.example.model.AutomationRule
import com.example.model.Branch
import com.example.model.Business
import com.example.model.Employee
import com.example.model.IntegrationConnector
import com.example.model.Invoice
import com.example.model.InvoiceTemplate
import com.example.model.LedgerEntry
import com.example.model.Product
import com.example.model.RetailDomainLogic
import com.example.model.ScheduledReport
import com.example.model.StaffRole
import com.example.model.SubscriptionTier
import com.example.model.WorkforceLog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkforceTabContent(
    employees: List<Employee>,
    workforceLogs: List<WorkforceLog>,
    activeRole: StaffRole,
    currency: String,
    isBusy: Boolean,
    onOpenNewEmployee: () -> Unit,
    onClockInOut: (Employee, Boolean, String) -> Unit,
    onRequestOrDecideLeave: (Employee, WorkforceLog?, Double, String, String) -> Unit,
    onRunPayroll: (Employee, String) -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Workforce, Shifts & Payroll (${employees.size})", style = MaterialTheme.typography.titleMedium)
                if (activeRole.canManageSettings) {
                    Button(onClick = onOpenNewEmployee) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Staff")
                    }
                }
            }
        }
        if (employees.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Badge,
                    title = "No Staff Added",
                    subtitle = "Onboard staff to manage shift attendance, commissions, leave approvals, and payroll."
                )
            }
        } else {
            items(employees, key = { it.id }) { emp ->
                val isOnDuty = emp.attendanceStatus == "ON_DUTY"
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(emp.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${emp.roleEnum().label} • Shift: ${emp.shiftName} • ${formatMoney(emp.monthlySalary, currency)}/mo",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "Score ${emp.performanceScore}/100 • Comm ${emp.commissionPercent}% • Leave Pend: ${emp.pendingLeaveDays}d" +
                                        if (emp.lastPaidMonth.isNotBlank()) " • Paid ${emp.lastPaidMonth}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusPill(
                                label = emp.attendanceStatus,
                                containerColor = if (isOnDuty) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isOnDuty) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = { onClockInOut(emp, !isOnDuty, emp.shiftName) },
                                enabled = !isBusy
                            ) {
                                Text(if (isOnDuty) "Clock Out" else "Clock In")
                            }
                            OutlinedButton(
                                onClick = { onRequestOrDecideLeave(emp, null, 1.0, "PENDING", "Casual leave request") },
                                enabled = !isBusy
                            ) {
                                Text("Req 1d Leave")
                            }
                            if (activeRole.canViewAccounting) {
                                Button(
                                    onClick = { onRunPayroll(emp, "Dec 2026") },
                                    enabled = !isBusy
                                ) {
                                    Text("Pay Dec '26")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (workforceLogs.isNotEmpty()) {
            item {
                Text("Attendance & Leave Queue (${workforceLogs.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(workforceLogs.take(20), key = { it.id }) { log ->
                Card(shape = RoundedCornerShape(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.employeeName} • ${log.logType}", style = MaterialTheme.typography.labelLarge)
                            Text("${log.status} • ${log.hoursOrDays}d/h • ${log.note}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (log.logType == "LEAVE_REQUEST" && log.status == "PENDING" && activeRole.canManageSettings) {
                            val emp = employees.firstOrNull { it.id == log.employeeId }
                            if (emp != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { onRequestOrDecideLeave(emp, log, log.hoursOrDays, "APPROVED", "Approved") }) {
                                        Text("Approve")
                                    }
                                    TextButton(onClick = { onRequestOrDecideLeave(emp, log, log.hoursOrDays, "REJECTED", "Declined") }) {
                                        Text("Reject")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GovernanceAdminTabContent(
    business: Business,
    activeRole: StaffRole,
    branches: List<Branch>,
    products: List<Product>,
    invoices: List<Invoice>,
    ledger: List<LedgerEntry>,
    automations: List<AutomationRule>,
    integrations: List<IntegrationConnector>,
    scheduledReports: List<ScheduledReport>,
    audits: List<AuditLog>,
    isBusy: Boolean,
    onOpenNewBranch: () -> Unit,
    onUpdatePlan: (SubscriptionTier) -> Unit,
    onUpdateGovernance: (AppLocale, InvoiceTemplate, Double, List<String>, String, String) -> Unit,
    onOpenNewAutomation: () -> Unit,
    onRunOrToggleAutomation: (AutomationRule, Boolean?, Boolean) -> Unit,
    onOpenNewIntegration: () -> Unit,
    onToggleIntegration: (IntegrationConnector) -> Unit,
    onOpenNewScheduledReport: () -> Unit,
    onExportBackup: () -> Unit
) {
    val context = LocalContext.current
    var selectedLocale by remember(business.id, business.localeCode) {
        mutableStateOf(AppLocale.entries.firstOrNull { it.code == business.localeCode } ?: AppLocale.ENGLISH)
    }
    var selectedTemplate by remember(business.id, business.invoiceTemplate) {
        mutableStateOf(business.templateEnum())
    }
    var thresholdStr by remember(business.id, business.approvalThreshold) {
        mutableStateOf(business.approvalThreshold.toInt().toString())
    }
    var customFields by remember(business.id, business.customFieldLabels) {
        mutableStateOf(business.customFieldLabels)
    }
    var franchiseParent by remember(business.id, business.franchiseParentId) {
        mutableStateOf(business.franchiseParentId)
    }
    var enabledModules by remember(business.id, business.enabledModules) {
        mutableStateOf(business.enabledModules.ifEmpty { listOf("CORE", "ECOMMERCE") })
    }
    val allModules = listOf("CORE", "ECOMMERCE", "RESTAURANT", "HOTEL", "PHARMACY", "TEXTILE", "ELECTRONICS", "MANUFACTURING", "VERTICALS", "FRANCHISE")

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Multi-branch section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Branches & Warehouses (${branches.size})", style = MaterialTheme.typography.titleMedium)
                if (activeRole.canManageSettings) {
                    Button(onClick = onOpenNewBranch) {
                        Icon(Icons.Default.Store, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Branch")
                    }
                }
            }
        }
        items(branches, key = { it.id }) { br ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(br.name, style = MaterialTheme.typography.titleSmall)
                        Text("${br.typeEnum().label} • ${br.city}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${br.counterCount} Counters", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Governance, Localization, Templates, Custom Fields & SaaS Modules
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.SettingsSuggest, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Localization, Templates & Approval Rules", style = MaterialTheme.typography.titleMedium)
                    }
                    Text("Language / மொழி / भाषा", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLocale.entries.forEach { loc ->
                            FilterChip(selected = selectedLocale == loc, onClick = { selectedLocale = loc }, label = { Text(loc.nativeLabel) })
                        }
                    }
                    Text("Invoice Template", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InvoiceTemplate.entries.forEach { tpl ->
                            FilterChip(selected = selectedTemplate == tpl, onClick = { selectedTemplate = tpl }, label = { Text(tpl.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = thresholdStr,
                            onValueChange = { thresholdStr = it },
                            label = { Text("Approval Threshold (${business.currencySymbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = franchiseParent,
                            onValueChange = { franchiseParent = it },
                            label = { Text("Franchise Parent ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = customFields,
                        onValueChange = { customFields = it },
                        label = { Text("Custom Fields (comma-separated, e.g. PO Ref, Vehicle#)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Enabled Industry Modules (SaaS Entitlements)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allModules.forEach { mod ->
                            val checked = enabledModules.contains(mod)
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    enabledModules = if (checked && enabledModules.size > 1) enabledModules - mod else enabledModules + mod
                                },
                                label = { Text(mod) }
                            )
                        }
                    }
                    if (activeRole.canManageSettings) {
                        Button(
                            onClick = {
                                onUpdateGovernance(
                                    selectedLocale,
                                    selectedTemplate,
                                    thresholdStr.toDoubleOrNull() ?: 2000.0,
                                    enabledModules,
                                    customFields,
                                    franchiseParent
                                )
                            },
                            enabled = !isBusy
                        ) {
                            Text("Save Governance & Entitlements")
                        }
                    }
                }
            }
        }

        // Subscription & Backup
        item {
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CardMembership, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("SaaS Super Admin Subscription & Recovery", style = MaterialTheme.typography.titleMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubscriptionTier.entries.forEach { tier ->
                            FilterChip(
                                selected = business.planEnum() == tier,
                                onClick = { if (activeRole.canManageSettings) onUpdatePlan(tier) },
                                label = { Text("${tier.label} (${tier.priceLabel})") }
                            )
                        }
                    }
                    OutlinedButton(onClick = onExportBackup, enabled = !isBusy) {
                        Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export Full Tenant Backup JSON")
                    }
                }
            }
        }

        // Automation Workflow Builder
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Automation Workflows (${automations.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (activeRole.canManageSettings) {
                    TextButton(onClick = onOpenNewAutomation) { Text("+ Add Rule") }
                }
            }
        }
        items(automations, key = { it.id }) { rule ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${rule.triggerEnum().label} (>= ${rule.thresholdValue.toInt()}) → ${rule.actionEnum().label}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text("Runs: ${rule.runCount} • Target: ${rule.targetLabel}", style = MaterialTheme.typography.labelSmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { onRunOrToggleAutomation(rule, null, true) }, enabled = !isBusy) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Run rule", modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Switch(checked = rule.active, onCheckedChange = { onRunOrToggleAutomation(rule, it, false) })
                    }
                }
            }
        }

        // Integrations Marketplace (Payments, Messaging, Shipping, Accounting, SKC & Excel Storage)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Integrations Marketplace (${integrations.size})", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Connect SKC Stock Sync, Excel (.xlsx) Storage, UPI, GST & Logistics",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activeRole.canManageSettings) {
                    TextButton(onClick = onOpenNewIntegration) { Text("+ Connect") }
                }
            }
        }
        items(integrations, key = { it.id }) { conn ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${conn.providerName} (${conn.categoryEnum().label})", style = MaterialTheme.typography.titleSmall)
                        Text("${conn.endpointUrl} • ${conn.accountHint}", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = conn.enabled, onCheckedChange = { onToggleIntegration(conn) })
                }
            }
        }

        // Scheduled Reports & Analytics Exports
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ScheduleSend, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Scheduled Analytics Reports (${scheduledReports.size})", style = MaterialTheme.typography.titleMedium)
                }
                TextButton(onClick = onOpenNewScheduledReport) { Text("+ Schedule") }
            }
        }
        items(scheduledReports, key = { it.id }) { rep ->
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rep.name, style = MaterialTheme.typography.titleSmall)
                        Text("${rep.reportType} • ${rep.frequency} • ${rep.exportFormat} • ${rep.recipientEmail}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = {
                        val summary = RetailDomainLogic.computeAccountingSummary(ledger, invoices)
                        val curr = business.currencySymbol
                        if (rep.exportFormat == "CSV") {
                            val csv = when (rep.reportType) {
                                "INVENTORY_AGEING" -> ReportExportService.buildProductsAgeingCsv(business, products)
                                "GST_SALES" -> ReportExportService.buildInvoicesCsv(invoices)
                                else -> ReportExportService.buildFinancialLedgerCsv(ledger)
                            }
                            ReportExportService.writeAndShareTextFile(context, "${rep.reportType.lowercase()}.csv", "text/csv", csv, "Share Report CSV")
                        } else {
                            val lines = listOf(
                                "Report: ${rep.name} (${rep.frequency})",
                                "Revenue: ${formatMoney(summary.totalRevenue, curr)}",
                                "Expenses: ${formatMoney(summary.totalExpenses, curr)}",
                                "Net Profit: ${formatMoney(summary.netProfit, curr)}",
                                "Active SKUs: ${products.size} | Invoices: ${invoices.size}"
                            )
                            ReportExportService.generateAndSharePdf(context, "${rep.reportType.lowercase()}.pdf", business.name, rep.name, lines, "Share Report PDF")
                        }
                    }) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run")
                    }
                }
            }
        }

        // Immutable Audit Trail
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Immutable Audit Trail (${audits.size})", style = MaterialTheme.typography.titleMedium)
            }
        }
        items(audits.take(25), key = { it.id }) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${log.module} • ${log.action}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(log.actorRole, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
