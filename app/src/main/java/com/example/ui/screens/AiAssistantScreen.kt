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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.model.AiIntelligenceReport
import com.example.model.Business
import com.example.model.ChatMessage
import com.example.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    business: Business?,
    aiReportState: UiState<AiIntelligenceReport?>,
    chatMessages: List<ChatMessage>,
    onRunIntelligenceScan: () -> Unit,
    onAskQuestion: (String) -> Unit
) {
    var question by remember { mutableStateOf("") }

    if (business == null) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Default.AutoAwesome,
                title = "No Business Selected",
                subtitle = "Create or select a business to run Gemini BI forecasting and anomaly detection."
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("SANTRIX AI Business Intelligence", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Grounded in live Firestore transactions, stock levels, batch expiry, and financial ledger.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Button(
                            onClick = onRunIntelligenceScan,
                            enabled = aiReportState !is UiState.Loading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("run_ai_scan_button")
                        ) {
                            if (aiReportState is UiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Analyzing Live Data...")
                            } else {
                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Run Forecast & Anomaly Scan")
                            }
                        }
                    }
                }
            }

            when (aiReportState) {
                is UiState.Error -> item { ErrorBanner(aiReportState.message) }
                is UiState.Success -> {
                    val report = aiReportState.data
                    if (report != null) {
                        item {
                            InsightSectionCard(
                                icon = Icons.Default.AutoAwesome,
                                title = "Executive Summary",
                                body = report.executiveSummary
                            )
                        }
                        item {
                            InsightSectionCard(
                                icon = Icons.AutoMirrored.Filled.TrendingUp,
                                title = "Sales Forecast",
                                body = report.salesForecast
                            )
                        }
                        item {
                            InsightSectionCard(
                                icon = Icons.Default.Inventory,
                                title = "Inventory & Reorder Forecast",
                                body = report.inventoryForecast
                            )
                        }
                        if (report.expiryRisks.isNotEmpty()) {
                            item {
                                InsightListCard(
                                    icon = Icons.Default.WarningAmber,
                                    title = "Expiry Risk Detection",
                                    items = report.expiryRisks
                                )
                            }
                        }
                        if (report.unusualAlerts.isNotEmpty()) {
                            item {
                                InsightListCard(
                                    icon = Icons.Default.NotificationsActive,
                                    title = "Unusual Transaction Alerts",
                                    items = report.unusualAlerts
                                )
                            }
                        }
                        if (report.recommendedActions.isNotEmpty()) {
                            item {
                                InsightListCard(
                                    icon = Icons.Default.AutoAwesome,
                                    title = "Recommended Actions",
                                    items = report.recommendedActions
                                )
                            }
                        }
                    }
                }
                is UiState.Loading -> {}
            }

            // Quick Prompt Suggestions
            item {
                Text("Ask SANTRIX BI", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        "Which SKUs need urgent reorder?",
                        "Summarize GST & payment mix",
                        "Flag expiry or margin risks"
                    ).forEach { chipPrompt ->
                        AssistChip(
                            onClick = { onAskQuestion(chipPrompt) },
                            label = { Text(chipPrompt) }
                        )
                    }
                }
            }

            items(chatMessages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (msg.isUser) "You" else "SANTRIX BI",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = msg.text.ifBlank { if (msg.isStreaming) "Thinking..." else "" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Bottom Prompt Bar
        Surface(tonalElevation = 3.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    placeholder = { Text("Ask about sales, stock, margins, GST...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ai_chat_input")
                )
                IconButton(
                    onClick = {
                        if (question.isNotBlank()) {
                            onAskQuestion(question)
                            question = ""
                        }
                    },
                    modifier = Modifier.testTag("ai_chat_send")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt to AI")
                }
            }
        }
    }
}

@Composable
private fun InsightSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun InsightListCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    items: List<String>
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            items.forEach { bullet ->
                Text("• $bullet", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Normal)
            }
        }
    }
}
