package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.BarcodeLookupResult
import com.example.model.BarcodeType
import com.example.model.Branch
import com.example.model.MovementType
import com.example.model.PoOrderKind
import com.example.model.Product
import com.example.model.PurchaseOrder
import com.example.model.RetailDomainLogic
import com.example.model.Supplier
import com.example.ui.components.BarcodeCanvas
import com.example.ui.components.CameraBarcodeScannerDialog
import com.example.ui.components.QrMatrixCanvas
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney

import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductEditorDialog(
    existing: Product?,
    prefillLookup: BarcodeLookupResult? = null,
    branches: List<Branch>,
    defaultGst: Double,
    isBusy: Boolean,
    showAddToCartOption: Boolean = false,
    onLookupBarcode: ((String, (BarcodeLookupResult) -> Unit) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String, Double, Double, Double, Double, Double, String, Long, Boolean) -> Unit
) {
    var branchId by remember { mutableStateOf(existing?.branchId ?: branches.firstOrNull()?.id.orEmpty()) }
    var branchExpanded by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(existing?.name ?: prefillLookup?.name.orEmpty()) }
    var sku by remember { mutableStateOf(existing?.sku ?: prefillLookup?.sku.orEmpty()) }
    var barcode by remember { mutableStateOf(existing?.barcode ?: prefillLookup?.barcode.orEmpty()) }
    var skcCode by remember {
        mutableStateOf(
            existing?.skcCode?.takeIf { it.isNotBlank() }
                ?: prefillLookup?.skcCode.orEmpty()
        )
    }
    var category by remember {
        mutableStateOf(existing?.category ?: prefillLookup?.category?.ifBlank { "Grocery" } ?: "Grocery")
    }
    var unit by remember {
        mutableStateOf(existing?.unit ?: prefillLookup?.unit?.ifBlank { "pcs" } ?: "pcs")
    }
    var variant by remember { mutableStateOf(existing?.variantLabel ?: prefillLookup?.variantLabel.orEmpty()) }
    var cost by remember {
        mutableStateOf(
            existing?.costPrice?.takeIf { it > 0.0 }?.toString()
                ?: prefillLookup?.suggestedCost?.takeIf { it > 0.0 }?.toString()
                ?: ""
        )
    }
    var sell by remember {
        mutableStateOf(
            existing?.sellingPrice?.takeIf { it > 0.0 }?.toString()
                ?: prefillLookup?.suggestedPrice?.takeIf { it > 0.0 }?.toString()
                ?: ""
        )
    }
    var gst by remember {
        mutableStateOf(
            (existing?.gstPercent ?: prefillLookup?.gstPercent ?: defaultGst).let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            }
        )
    }
    var stock by remember {
        mutableStateOf(
            (existing?.stockQty ?: 20.0).let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            }
        )
    }
    var reorder by remember {
        mutableStateOf(
            (existing?.reorderLevel ?: 10.0).let {
                if (it % 1.0 == 0.0) it.toInt().toString() else it.toString()
            }
        )
    }
    var batch by remember { mutableStateOf(existing?.batchNumber.orEmpty()) }
    var daysToExpiry by remember { mutableStateOf("") }
    var showCameraScanner by remember { mutableStateOf(false) }
    var gatherSource by remember { mutableStateOf(prefillLookup?.sourceLabel) }
    var showAdvanced by remember { mutableStateOf(existing != null || prefillLookup != null) }
    var addToCart by remember { mutableStateOf(showAddToCartOption && existing == null) }

    val quickCategories = remember {
        listOf("Grocery", "Vegetables", "Fruits", "Dairy", "Bakery", "Electronics", "Pharmacy", "General")
    }
    val quickUnits = remember { listOf("pcs", "kg", "g", "ltr", "pack", "box") }
    val quickGsts = remember { listOf("0", "5", "12", "18", "28") }

    fun applyLookupResult(res: BarcodeLookupResult) {
        if (res.barcode.isNotBlank()) barcode = res.barcode
        if (res.name.isNotBlank()) name = res.name
        if (res.sku.isNotBlank()) sku = res.sku
        if (res.skcCode.isNotBlank()) skcCode = res.skcCode
        if (res.category.isNotBlank()) category = res.category
        if (res.unit.isNotBlank()) unit = res.unit
        if (res.variantLabel.isNotBlank()) variant = res.variantLabel
        if (res.suggestedCost > 0.0) cost = res.suggestedCost.toString()
        if (res.suggestedPrice > 0.0) sell = res.suggestedPrice.toString()
        gst = if (res.gstPercent % 1.0 == 0.0) res.gstPercent.toInt().toString() else res.gstPercent.toString()
        gatherSource = res.sourceLabel
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (existing == null) "Quick Add Product" else "Modify Product")
                Text(
                    if (existing == null) "Enter name & price, or scan barcode to auto-fill"
                    else "Edit price, stock, GST, category or barcode details",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (gatherSource != null) {
                    StatusPill(
                        label = "Auto-filled via $gatherSource",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                // Barcode Scan & Auto-Fill Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barcode / EAN / QR (Optional)") },
                        trailingIcon = {
                            IconButton(
                                onClick = { showCameraScanner = true },
                                modifier = Modifier.testTag("dialog_camera_scan_btn")
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = "Scan barcode with camera")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_barcode_input")
                    )
                    if (onLookupBarcode != null) {
                        OutlinedButton(
                            onClick = { onLookupBarcode(barcode) { applyLookupResult(it) } },
                            enabled = barcode.isNotBlank() && !isBusy,
                            modifier = Modifier.height(48.dp).testTag("dialog_auto_gather_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Auto gather product details", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isBusy) "..." else "Fill")
                        }
                    }
                }

                // Essential Fast Entry: Name, Sell Price, Stock Qty
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sell,
                        onValueChange = { sell = it },
                        label = { Text("Sell Price *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_sell_price_input")
                    )
                    OutlinedTextField(
                        value = stock,
                        onValueChange = { stock = it },
                        label = { Text("Stock Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_stock_input")
                    )
                }

                // 1-Tap Category Chips + Custom Category
                Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    quickCategories.forEach { cat ->
                        FilterChip(
                            selected = category.equals(cat, ignoreCase = true),
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // 1-Tap Unit & GST % Presets
                Text("Unit & GST %", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    quickUnits.forEach { u ->
                        FilterChip(
                            selected = unit.equals(u, ignoreCase = true),
                            onClick = { unit = u },
                            label = { Text(u) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FlowRow(
                        modifier = Modifier.weight(1.4f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickGsts.forEach { g ->
                            FilterChip(
                                selected = gst.trim() == g,
                                onClick = { gst = g },
                                label = { Text("${g}%") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = gst,
                        onValueChange = { gst = it },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }

                if (showAddToCartOption) {
                    Surface(
                        color = Color(0xFFF0FDF4),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RetailGoFreshGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = addToCart, onCheckedChange = { addToCart = it })
                            Text(
                                text = if (existing == null) "Add to active POS bill right after saving" else "Also add 1 ${unit.ifBlank { "pcs" }} to active bill",
                                style = MaterialTheme.typography.bodySmall,
                                color = RetailGoDeepGreen
                            )
                        }
                    }
                }

                // Collapsible Advanced Details
                OutlinedButton(
                    onClick = { showAdvanced = !showAdvanced },
                    modifier = Modifier.fillMaxWidth().testTag("toggle_advanced_product_fields")
                ) {
                    Icon(
                        if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (showAdvanced) "Hide Advanced Details (SKU / SKC / Cost / Batch)"
                        else "More Details (SKU, SKC, Cost, Variant, Batch)"
                    )
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (branches.isNotEmpty()) {
                            ExposedDropdownMenuBox(expanded = branchExpanded, onExpandedChange = { branchExpanded = it }) {
                                OutlinedTextField(
                                    value = branches.firstOrNull { it.id == branchId }?.name ?: "Select Branch",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Branch / Warehouse") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = branchExpanded) },
                                    modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(expanded = branchExpanded, onDismissRequest = { branchExpanded = false }) {
                                    branches.forEach { br ->
                                        DropdownMenuItem(
                                            text = { Text(br.name) },
                                            onClick = { branchId = br.id; branchExpanded = false }
                                        )
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(
                                value = skcCode,
                                onValueChange = { skcCode = it },
                                label = { Text("SKC Code") },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            skcCode = RetailDomainLogic.generateSkcCode(category, barcode, sku)
                                        },
                                        modifier = Modifier.testTag("generate_skc_btn")
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = "Generate SKC code")
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Custom Unit") }, singleLine = true, modifier = Modifier.weight(0.8f))
                            OutlinedTextField(value = variant, onValueChange = { variant = it }, label = { Text("Variant / Brand / Pack") }, singleLine = true, modifier = Modifier.weight(1.2f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Cost Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = reorder, onValueChange = { reorder = it }, label = { Text("Reorder Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch #") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = daysToExpiry, onValueChange = { daysToExpiry = it }, label = { Text("Expires in Days") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val expMs = daysToExpiry.toLongOrNull()?.let { d ->
                        if (d > 0L) System.currentTimeMillis() + d * 86_400_000L else 0L
                    } ?: (existing?.expiryEpochMs ?: 0L)
                    val resolvedSkc = skcCode.trim().ifBlank {
                        RetailDomainLogic.generateSkcCode(category, barcode, sku)
                    }
                    onSave(
                        branchId, name, sku, barcode, resolvedSkc, category, unit, variant,
                        cost.toDoubleOrNull() ?: 0.0,
                        sell.toDoubleOrNull() ?: 0.0,
                        gst.toDoubleOrNull() ?: defaultGst,
                        stock.toDoubleOrNull() ?: 0.0,
                        reorder.toDoubleOrNull() ?: 10.0,
                        batch, expMs, addToCart
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = RetailGoDeepGreen),
                enabled = name.isNotBlank() && sell.isNotBlank() && (sell.toDoubleOrNull() ?: -1.0) >= 0.0 && !isBusy,
                modifier = Modifier.testTag("save_product_sku_btn")
            ) { Text(if (existing == null) "Save Product" else "Update Product") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showCameraScanner) {
        CameraBarcodeScannerDialog(
            title = "Scan Product Barcode",
            onDismiss = { showCameraScanner = false },
            onBarcodeCaptured = { scanned ->
                showCameraScanner = false
                barcode = scanned
                if (onLookupBarcode != null) {
                    onLookupBarcode(scanned) { applyLookupResult(it) }
                } else if (skcCode.isBlank()) {
                    skcCode = RetailDomainLogic.generateSkcCode(category, scanned, sku)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductExtensionsDialog(
    product: Product,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        binLocation: String,
        barcodeType: BarcodeType,
        weightBased: Boolean,
        publishedOnline: Boolean,
        recalled: Boolean,
        rxRequired: Boolean,
        warrantyMonths: Long,
        serialNumbers: String,
        sizeAttr: String,
        colorAttr: String,
        customAttributes: String
    ) -> Unit
) {
    var binLocation by remember { mutableStateOf(product.binLocation) }
    var barcodeType by remember { mutableStateOf(product.barcodeTypeEnum()) }
    var weightBased by remember { mutableStateOf(product.weightBased) }
    var publishedOnline by remember { mutableStateOf(product.publishedOnline) }
    var recalled by remember { mutableStateOf(product.recalled) }
    var rxRequired by remember { mutableStateOf(product.rxRequired) }
    var warrantyMonths by remember { mutableStateOf(product.warrantyMonths.toString()) }
    var serialNumbers by remember { mutableStateOf(product.serialNumbers) }
    var sizeAttr by remember { mutableStateOf(product.sizeAttr) }
    var colorAttr by remember { mutableStateOf(product.colorAttr) }
    var customAttrs by remember { mutableStateOf(product.customAttributes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Industry & Warehouse Attributes") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(product.name, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = binLocation,
                    onValueChange = { binLocation = it },
                    label = { Text("Warehouse Bin Location (e.g. A1-R2-S3)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Tag Standard", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BarcodeType.entries.forEach { bt ->
                        FilterChip(selected = barcodeType == bt, onClick = { barcodeType = bt }, label = { Text(bt.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = weightBased, onCheckedChange = { weightBased = it })
                    Text("Weighing Scale Item (decimal kg/g)", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = publishedOnline, onCheckedChange = { publishedOnline = it })
                    Text("Published on E-Commerce Storefront", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rxRequired, onCheckedChange = { rxRequired = it })
                    Text("Pharmacy Prescription (Rx) Required", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = recalled, onCheckedChange = { recalled = it })
                    Text("Batch Recalled (Blocks POS Billing)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sizeAttr,
                        onValueChange = { sizeAttr = it },
                        label = { Text("Textile Size") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = colorAttr,
                        onValueChange = { colorAttr = it },
                        label = { Text("Textile Color") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = warrantyMonths,
                        onValueChange = { warrantyMonths = it },
                        label = { Text("Warranty (Months)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = serialNumbers,
                        onValueChange = { serialNumbers = it },
                        label = { Text("Serial / IMEI List") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                OutlinedTextField(
                    value = customAttrs,
                    onValueChange = { customAttrs = it },
                    label = { Text("Custom Fields (HSN, Rack, Fabric)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        binLocation, barcodeType, weightBased, publishedOnline,
                        recalled, rxRequired, warrantyMonths.toLongOrNull() ?: 0L,
                        serialNumbers, sizeAttr, colorAttr, customAttrs
                    )
                },
                enabled = !isBusy
            ) { Text("Save Specs") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BinAndStocktakeDialog(
    product: Product,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (reservedQty: Double?, physicalCount: Double?, binLocation: String?, note: String) -> Unit
) {
    var bin by remember { mutableStateOf(product.binLocation) }
    var reserved by remember { mutableStateOf(product.reservedQty.toString()) }
    var physicalCount by remember { mutableStateOf(product.stockQty.toString()) }
    var note by remember { mutableStateOf("Cycle stocktake reconciliation") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Warehouse Bin & Stocktake") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${product.name} (System Stock: ${product.stockQty}, Reserved: ${product.reservedQty})", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = bin, onValueChange = { bin = it }, label = { Text("Bin Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = reserved,
                    onValueChange = { reserved = it },
                    label = { Text("Reserved Qty (Orders/Quotes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = physicalCount,
                    onValueChange = { physicalCount = it },
                    label = { Text("Physical Counted Qty (Reconcile)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Reconciliation Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        reserved.toDoubleOrNull(),
                        physicalCount.toDoubleOrNull(),
                        bin.ifBlank { null },
                        note
                    )
                },
                enabled = !isBusy
            ) { Text("Reconcile") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun StockAdjustDialog(
    product: Product,
    branches: List<Branch>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (MovementType, Double, String, String) -> Unit
) {
    var mode by remember { mutableStateOf(MovementType.AUDIT_ADJUST) }
    var qtyStr by remember { mutableStateOf("1") }
    var targetBranchId by remember { mutableStateOf(branches.firstOrNull { it.id != product.branchId }?.id ?: product.branchId) }
    var note by remember { mutableStateOf("") }
    var brExpanded by remember { mutableStateOf(false) }

    val modes = listOf(MovementType.AUDIT_ADJUST, MovementType.DAMAGED, MovementType.EXPIRED, MovementType.TRANSFER)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stock Action: ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    modes.forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) })
                    }
                }
                if (mode == MovementType.TRANSFER) {
                    ExposedDropdownMenuBox(expanded = brExpanded, onExpandedChange = { brExpanded = it }) {
                        OutlinedTextField(
                            value = branches.firstOrNull { it.id == targetBranchId }?.name ?: "Target Branch",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Transfer To") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = brExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = brExpanded, onDismissRequest = { brExpanded = false }) {
                            branches.forEach { br ->
                                DropdownMenuItem(text = { Text(br.name) }, onClick = { targetBranchId = br.id; brExpanded = false })
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text(if (mode == MovementType.AUDIT_ADJUST) "Delta Qty (+/-)" else "Quantity Lost") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Audit / Transfer Reason") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(mode, qtyStr.toDoubleOrNull() ?: 0.0, targetBranchId, note) },
                enabled = !isBusy
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SupplierDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name *") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                OutlinedTextField(value = gstin, onValueChange = { gstin = it }, label = { Text("GSTIN") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Supply Category") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, phone, email, gstin, category) }, enabled = name.trim().length >= 2 && !isBusy) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateAdvancedPoDialog(
    suppliers: List<Supplier>,
    products: List<Product>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Supplier, Product, Double, Double, PoOrderKind, Double, Boolean, String) -> Unit
) {
    var selectedSup by remember { mutableStateOf(suppliers.first()) }
    var selectedProd by remember { mutableStateOf(products.first()) }
    var supExpanded by remember { mutableStateOf(false) }
    var prodExpanded by remember { mutableStateOf(false) }
    var orderKind by remember { mutableStateOf(PoOrderKind.PO) }
    var qty by remember { mutableStateOf("25") }
    var cost by remember { mutableStateOf(products.first().costPrice.toString()) }
    var quoteAmt by remember { mutableStateOf("") }
    var central by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Issue PO / RFQ / Central Order") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PoOrderKind.entries.forEach { k ->
                        FilterChip(
                            selected = orderKind == k,
                            onClick = {
                                orderKind = k
                                if (k == PoOrderKind.CENTRAL_PO) central = true
                            },
                            label = { Text(k.label) }
                        )
                    }
                }
                ExposedDropdownMenuBox(expanded = supExpanded, onExpandedChange = { supExpanded = it }) {
                    OutlinedTextField(
                        value = "${selectedSup.name} (${selectedSup.rating}★)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Supplier") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = supExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                        suppliers.forEach { s ->
                            DropdownMenuItem(text = { Text("${s.name} • ${s.rating}★") }, onClick = { selectedSup = s; supExpanded = false })
                        }
                    }
                }
                ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = it }) {
                    OutlinedTextField(
                        value = selectedProd.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Product") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = prodExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                        products.forEach { p ->
                            DropdownMenuItem(
                                text = { Text("${p.name} (Stock ${p.stockQty.toInt()})") },
                                onClick = {
                                    selectedProd = p
                                    cost = p.costPrice.toString()
                                    prodExpanded = false
                                }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Unit Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = quoteAmt,
                    onValueChange = { quoteAmt = it },
                    label = { Text("Vendor Quote Total (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = central, onCheckedChange = { central = it })
                    Text("Central Warehouse / Franchise Procurement", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("RFQ / PO Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val q = qty.toDoubleOrNull() ?: 0.0
                    val c = cost.toDoubleOrNull() ?: 0.0
                    onSave(selectedSup, selectedProd, q, c, orderKind, quoteAmt.toDoubleOrNull() ?: (q * c), central, notes)
                },
                enabled = (qty.toDoubleOrNull() ?: 0.0) > 0.0 && !isBusy
            ) { Text("Submit ${orderKind.label}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThreeWayMatchDialog(
    po: PurchaseOrder,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (vendorBillAmount: Double, rating: Long) -> Unit
) {
    var billAmount by remember {
        mutableStateOf(
            if (po.vendorBillAmount > 0.0) po.vendorBillAmount.toString() else po.totalAmount.toString()
        )
    }
    var rating by remember { mutableLongStateOf(po.supplierRating.coerceIn(1L, 5L)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("3-Way Purchase Match & Rating") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1. PO Amount: ${formatMoney(po.totalAmount, currency)}", style = MaterialTheme.typography.bodySmall)
                Text("2. GRN Status: ${po.statusEnum().label}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = billAmount,
                    onValueChange = { billAmount = it },
                    label = { Text("3. Vendor Invoice Amount *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Supplier Performance Rating", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1L..5L).forEach { stars ->
                        FilterChip(selected = rating == stars, onClick = { rating = stars }, label = { Text("${stars}★") })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(billAmount.toDoubleOrNull() ?: 0.0, rating) },
                enabled = (billAmount.toDoubleOrNull() ?: 0.0) > 0.0 && !isBusy
            ) { Text("Verify Match") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BarcodeAndQrLabelDialog(
    product: Product,
    currency: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${product.barcodeTypeEnum().label} & QR Label") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(product.name, style = MaterialTheme.typography.titleMedium)
                Text("SKU: ${product.sku} • MRP: ${formatMoney(product.sellingPrice, currency)}", style = MaterialTheme.typography.bodySmall)
                if (product.binLocation.isNotBlank()) {
                    Text("Bin: ${product.binLocation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                QrMatrixCanvas(payload = "${product.sku}|${product.barcode}|${product.batchNumber}|${product.sellingPrice}")
                BarcodeCanvas(code = product.barcode, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
