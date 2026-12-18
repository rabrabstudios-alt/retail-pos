package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Business
import com.example.model.CustomerMessageLog
import com.example.model.DEFAULT_SMS_TEMPLATE
import com.example.model.DEFAULT_UPI_ID
import com.example.model.DEFAULT_UPI_PAYEE
import com.example.model.DEFAULT_WHATSAPP_TEMPLATE
import com.example.model.InvoiceTemplate
import com.example.model.MessageDeliveryStatus
import com.example.model.StaffRole
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.UpiPaymentQrCard
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CommunicationSettingsScreen(
    business: Business?,
    activeRole: StaffRole,
    messageHistoryState: UiState<List<CustomerMessageLog>>,
    isBusy: Boolean,
    onSaveSettings: (
        template: InvoiceTemplate,
        rupeesPerPoint: Double,
        pointValue: Double,
        roundOffEnabled: Boolean,
        autoSendBillMessage: Boolean,
        autoSendSmsMessage: Boolean,
        whatsappApiRelayUrl: String,
        smsGatewayRelayUrl: String,
        smsSenderId: String,
        whatsappTemplateText: String,
        smsTemplateText: String,
        upiId: String,
        upiPayeeName: String
    ) -> Unit,
    onTestSmsGateway: (
        testPhone: String,
        smsGatewayRelayUrl: String,
        smsSenderId: String,
        smsTemplateText: String
    ) -> Unit,
    onRetryMessage: (CustomerMessageLog) -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val logs = (messageHistoryState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SANTRIX Templates, Loyalty & Messaging") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("settings_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Dashboard")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (business == null) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(
                    icon = Icons.AutoMirrored.Filled.Chat,
                    title = "No Active Store",
                    subtitle = "Create or select a business first to configure templates, loyalty rules, and messaging APIs."
                )
            }
            return@Scaffold
        }

        var selectedTemplate by remember(business.id, business.invoiceTemplate) {
            mutableStateOf(business.templateEnum())
        }
        var rupeesPerPointStr by remember(business.id, business.loyaltyRupeesPerPoint) {
            mutableStateOf(business.loyaltyRupeesPerPoint.toInt().coerceAtLeast(1).toString())
        }
        var pointValueStr by remember(business.id, business.loyaltyPointValue) {
            mutableStateOf(business.loyaltyPointValue.toString())
        }
        var roundOffEnabled by remember(business.id, business.invoiceRoundOffEnabled) {
            mutableStateOf(business.invoiceRoundOffEnabled)
        }
        var autoSend by remember(business.id, business.autoSendBillMessage) {
            mutableStateOf(business.autoSendBillMessage)
        }
        var autoSendSms by remember(business.id, business.autoSendSmsMessage) {
            mutableStateOf(business.autoSendSmsMessage)
        }
        var waRelayUrl by remember(business.id, business.whatsappApiRelayUrl) {
            mutableStateOf(business.whatsappApiRelayUrl)
        }
        var smsRelayUrl by remember(business.id, business.smsGatewayRelayUrl) {
            mutableStateOf(business.smsGatewayRelayUrl)
        }
        var smsSenderId by remember(business.id, business.smsSenderId) {
            mutableStateOf(business.smsSenderId)
        }
        var testSmsPhone by remember(business.id, business.phone) {
            mutableStateOf(business.phone)
        }
        var showSmsContract by remember { mutableStateOf(false) }
        var waTemplate by remember(business.id, business.whatsappTemplateText) {
            mutableStateOf(business.whatsappTemplateText.ifBlank { DEFAULT_WHATSAPP_TEMPLATE })
        }
        var smsTemplate by remember(business.id, business.smsTemplateText) {
            mutableStateOf(business.smsTemplateText.ifBlank { DEFAULT_SMS_TEMPLATE })
        }
        var upiId by remember(business.id, business.upiId) {
            mutableStateOf(business.effectiveUpiId())
        }
        var upiPayeeName by remember(business.id, business.upiPayeeName) {
            mutableStateOf(business.effectiveUpiPayeeName())
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Bill Template Designer Selection
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Default Invoice Template", style = MaterialTheme.typography.titleMedium)
                        }
                        InvoiceTemplate.entries.forEach { tpl ->
                            val selected = selectedTemplate == tpl
                            val swatchColors = when (tpl) {
                                InvoiceTemplate.PREMIUM_GREEN_ORANGE -> listOf(RetailGoDeepGreen, RetailGoFreshGreen, RetailGoOrange)
                                InvoiceTemplate.MODERN_MINIMAL -> listOf(Color(0xFF111827), Color(0xFFF3F4F6), RetailGoFreshGreen)
                                InvoiceTemplate.THERMAL_COMPACT -> listOf(Color.Black, Color(0xFFE5E7EB), Color.DarkGray)
                            }
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().clickable { selectedTemplate = tpl }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tpl.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        swatchColors.forEach { c ->
                                            Box(modifier = Modifier.size(16.dp).background(c, RoundedCornerShape(4.dp)))
                                        }
                                        if (selected) {
                                            Spacer(Modifier.width(6.dp))
                                            Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Loyalty Points Rules & Round-off
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Stars, contentDescription = null, tint = RetailGoOrange)
                            Text("Loyalty Points & Billing Rules", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Configure how customers earn and redeem points (e.g. ₹100 spent = 1 point, 1 point = ₹1 discount).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rupeesPerPointStr,
                                onValueChange = { rupeesPerPointStr = it },
                                label = { Text("${business.currencySymbol} Spent per 1 Pt") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("loyalty_rate_input")
                            )
                            OutlinedTextField(
                                value = pointValueStr,
                                onValueChange = { pointValueStr = it },
                                label = { Text("1 Pt Value (${business.currencySymbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Invoice Round-Off", style = MaterialTheme.typography.titleSmall)
                                Text("Rounds grand total to nearest whole currency unit automatically.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = roundOffEnabled, onCheckedChange = { roundOffEnabled = it })
                        }
                    }
                }
            }

            // 2b. UPI Payment QR Configuration
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, tint = RetailGoDeepGreen)
                                Text("UPI Payment QR & Counter ID", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(onClick = {
                                upiId = DEFAULT_UPI_ID
                                upiPayeeName = DEFAULT_UPI_PAYEE
                            }) { Text("Use Official QR") }
                        }
                        OutlinedTextField(
                            value = upiPayeeName,
                            onValueChange = { upiPayeeName = it },
                            label = { Text("UPI Payee / Merchant Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_upi_payee_input")
                        )
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { upiId = it },
                            label = { Text("Merchant UPI ID (VPA)") },
                            placeholder = { Text(DEFAULT_UPI_ID) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settings_upi_id_input")
                        )
                        UpiPaymentQrCard(
                            upiId = upiId,
                            payeeName = upiPayeeName,
                            compact = true
                        )
                    }
                }
            }

            // 3. WhatsApp Business API & Automatic SMS Gateway Configuration
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("WhatsApp Business API & Automatic SMS Gateway", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Enter your authorized HTTPS server relay endpoints (Twilio, MSG91, Fast2SMS, Cloud Functions). Keep provider API secrets strictly on your backend relay server — never store tokens in the app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = waRelayUrl,
                            onValueChange = { waRelayUrl = it },
                            label = { Text("WhatsApp Business Cloud API Relay URL (HTTPS)") },
                            placeholder = { Text("https://api.yourstore.com/whatsapp/send-bill") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("whatsapp_relay_url_input")
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-Send WhatsApp on Bill Complete", style = MaterialTheme.typography.titleSmall)
                                Text("Respects customer WhatsApp opt-in and logs API delivery status.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = autoSend, onCheckedChange = { autoSend = it })
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Sms, contentDescription = null, tint = RetailGoDeepGreen, modifier = Modifier.size(18.dp))
                                        Text("Automatic SMS Gateway", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    val smsReady = com.example.core.CustomerMessagingService.isValidRelayEndpoint(smsRelayUrl)
                                    StatusPill(
                                        label = if (smsReady) "Relay Configured" else "Setup Needed",
                                        containerColor = if (smsReady) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = if (smsReady) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                OutlinedTextField(
                                    value = smsRelayUrl,
                                    onValueChange = { smsRelayUrl = it },
                                    label = { Text("SMS Gateway Relay URL (HTTPS)") },
                                    placeholder = { Text("https://api.yourstore.com/sms/send-bill") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("sms_relay_url_input")
                                )
                                OutlinedTextField(
                                    value = smsSenderId,
                                    onValueChange = { smsSenderId = it.uppercase().take(11) },
                                    label = { Text("SMS Sender ID / DLT Header (Optional)") },
                                    placeholder = { Text("RETLGO") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("sms_sender_id_input")
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Auto-Send SMS on Bill & Order Updates", style = MaterialTheme.typography.titleSmall)
                                        Text("Sends transactional SMS automatically on POS checkout, offline sync & online order status updates when customer SMS opt-in is active.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = autoSendSms,
                                        onCheckedChange = { autoSendSms = it },
                                        modifier = Modifier.testTag("auto_send_sms_switch")
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = testSmsPhone,
                                        onValueChange = { testSmsPhone = it },
                                        label = { Text("Test Mobile") },
                                        placeholder = { Text("9876543210") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("test_sms_phone_input")
                                    )
                                    OutlinedButton(
                                        onClick = { onTestSmsGateway(testSmsPhone, smsRelayUrl, smsSenderId, smsTemplate) },
                                        enabled = !isBusy,
                                        modifier = Modifier.height(48.dp).testTag("test_sms_gateway_btn")
                                    ) {
                                        Text("Send Test SMS")
                                    }
                                }
                                TextButton(onClick = { showSmsContract = !showSmsContract }) {
                                    Text(if (showSmsContract) "Hide SMS Relay Payload Format" else "View SMS Relay JSON Webhook Contract")
                                }
                                if (showSmsContract) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "POST JSON -> {\"channel\":\"SMS\",\"to\":\"919876543210\",\"senderId\":\"${smsSenderId.ifBlank { "RETLGO" }}\",\"invoiceNumber\":\"INV-1001\",\"templateKind\":\"INVOICE\",\"shopName\":\"${business.name}\",\"message\":\"...\"}\n" +
                                                "Expected 200 JSON -> {\"messageId\":\"sms_tx_123\"} (HTTP non-2xx or return:false marks FAILED for retry).",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Editable Message Templates
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Personalized Bill Message Templates", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(onClick = {
                                waTemplate = DEFAULT_WHATSAPP_TEMPLATE
                                smsTemplate = DEFAULT_SMS_TEMPLATE
                            }) { Text("Reset Defaults") }
                        }
                        Text("Tap a tag to append to SMS template:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("{{customer_name}}", "{{bill_number}}", "{{total_amount}}", "{{points_earned}}", "{{total_points}}").forEach { tag ->
                                AssistChip(onClick = { smsTemplate += " $tag" }, label = { Text(tag) })
                            }
                        }
                        OutlinedTextField(
                            value = waTemplate,
                            onValueChange = { waTemplate = it },
                            label = { Text("WhatsApp Bill Message Template") },
                            minLines = 5,
                            maxLines = 10,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = smsTemplate,
                            onValueChange = { smsTemplate = it },
                            label = { Text("SMS Bill Message Template") },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (activeRole.canManageSettings || activeRole == StaffRole.MANAGER) {
                            Button(
                                onClick = {
                                    onSaveSettings(
                                        selectedTemplate,
                                        (rupeesPerPointStr.toDoubleOrNull() ?: 100.0).coerceAtLeast(1.0),
                                        (pointValueStr.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1),
                                        roundOffEnabled,
                                        autoSend,
                                        autoSendSms,
                                        waRelayUrl,
                                        smsRelayUrl,
                                        smsSenderId,
                                        waTemplate,
                                        smsTemplate,
                                        upiId,
                                        upiPayeeName
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_retail_go_settings_btn")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save All Templates, Loyalty & Messaging Settings")
                            }
                        }
                    }
                }
            }

            // 5. Message Delivery Logs & Retry History
            item {
                Text("Message Delivery History (${logs.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (logs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.Chat,
                        title = "No Messages Sent Yet",
                        subtitle = "WhatsApp Business API, SMS Gateway, and manual bill share deliveries are tracked here with live retry support."
                    )
                }
            } else {
                items(logs.take(50), key = { it.id }) { log ->
                    val status = log.statusEnum()
                    val timeLabel = log.createdAt?.toDate()?.let {
                        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(it)
                    } ?: "Just now"

                    Card(shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${log.channelEnum().label} • ${log.customerName} (${log.customerPhone.ifBlank { "No Ph" }})", style = MaterialTheme.typography.titleSmall)
                                    Text("Bill ${log.invoiceNumber} • $timeLabel • Retries: ${log.retryCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    label = status.label,
                                    containerColor = when (status) {
                                        MessageDeliveryStatus.SENT -> MaterialTheme.colorScheme.primaryContainer
                                        MessageDeliveryStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    contentColor = when (status) {
                                        MessageDeliveryStatus.SENT -> MaterialTheme.colorScheme.onPrimaryContainer
                                        MessageDeliveryStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                                    }
                                )
                            }
                            if (log.errorMessage.isNotBlank()) {
                                Text(log.errorMessage, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            } else if (log.providerMessageId.isNotBlank()) {
                                Text("Delivery Ref: ${log.providerMessageId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (status == MessageDeliveryStatus.FAILED) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(onClick = { onRetryMessage(log) }, enabled = !isBusy) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Retry Delivery")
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
