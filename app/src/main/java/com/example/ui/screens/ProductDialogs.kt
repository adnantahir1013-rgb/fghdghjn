package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapVert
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.core.formatTimestampDate
import com.example.core.shareText
import com.example.data.model.Business
import com.example.data.model.Product
import com.example.data.model.StockMovement
import com.example.ui.components.BadgeTone
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.ReceiptBarcodeCanvas
import com.example.ui.components.StatusPill
import com.example.ui.components.stockTone
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.OnSuccessContainer
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import kotlin.math.roundToInt

@Composable
internal fun ProductDetailsDialog(
    product: Product,
    businessName: String,
    onDismiss: () -> Unit,
    onAdjust: () -> Unit,
    onEdit: () -> Unit,
    onCloneVariant: () -> Unit,
    onViewLedger: () -> Unit
) {
    val context = LocalContext.current
    val (statusLabel, tone, _) = stockTone(product.stockQty, product.minStock)
    val marginAmt = product.retailPrice - product.purchasePrice
    val marginPct = if (product.retailPrice > 0.0) ((marginAmt / product.retailPrice) * 100.0).roundToInt() else 0
    val stockValueCost = (product.stockQty * product.purchasePrice).coerceAtLeast(0.0)
    val barcodeCode = product.barcode.ifBlank { product.sku.ifBlank { product.id.take(10).uppercase() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        listOfNotNull(
                            product.sku.takeIf { it.isNotBlank() }?.let { "SKU: $it" },
                            product.category.ifBlank { "General" }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusPill(statusLabel, tone)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Dark Teal Margin & Stock Hero
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DarkTeal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Estimated Retail Margin",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${formatPkr(marginAmt)} ($marginPct%)",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (marginAmt >= 0) Color(0xFF9DF8CC) else Color(0xFFFFB4AB),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${formatQty(product.stockQty)} ${product.unit}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        Text(
                            "Low alert: ${formatQty(product.minStock)} ${product.unit} • Cost value: ${formatPkr(stockValueCost)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }
                }

                // Pricing Breakdown
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PriceTile("Cost", formatPkr(product.purchasePrice), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    PriceTile("Retail", formatPkr(product.retailPrice), PrimaryTeal, Modifier.weight(1f))
                    PriceTile(
                        "Wholesale",
                        if (product.wholesalePrice > 0) formatPkr(product.wholesalePrice) else "—",
                        MaterialTheme.colorScheme.onSurface,
                        Modifier.weight(1f)
                    )
                }

                // Optional Attributes
                if (product.variantInfo.isNotBlank() || product.batchNumber.isNotBlank() ||
                    product.expiryDate.isNotBlank() || product.imeiOrSerial.isNotBlank()
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LightTeal.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (product.variantInfo.isNotBlank()) Text("Variant: ${product.variantInfo}", style = MaterialTheme.typography.labelMedium)
                            if (product.batchNumber.isNotBlank()) Text("Batch #: ${product.batchNumber}", style = MaterialTheme.typography.labelMedium)
                            if (product.expiryDate.isNotBlank()) Text("Expiry: ${product.expiryDate}", style = MaterialTheme.typography.labelMedium)
                            if (product.imeiOrSerial.isNotBlank()) Text("IMEI / Serial: ${product.imeiOrSerial}", style = MonoCodeStyle)
                        }
                    }
                }

                // Barcode Label Preview
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            businessName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            "${product.name} • ${formatPkr(product.retailPrice)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF182B32),
                            textAlign = TextAlign.Center
                        )
                        ReceiptBarcodeCanvas(code = barcodeCode)
                        Text(barcodeCode, style = MonoCodeStyle, color = Color(0xFF182B32))
                        TextButton(
                            onClick = {
                                val label = buildString {
                                    appendLine(businessName.uppercase())
                                    appendLine("Product: ${product.name}")
                                    appendLine("Price: ${formatPkr(product.retailPrice)} / ${product.unit}")
                                    if (product.sku.isNotBlank()) appendLine("SKU: ${product.sku}")
                                    appendLine("Barcode: $barcodeCode")
                                }
                                shareText(context, "Barcode Label: ${product.name}", label)
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Label")
                        }
                    }
                }

                // Quick Actions
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onAdjust,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("product_detail_adjust")
                    ) {
                        Icon(Icons.Filled.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Adjust", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("product_detail_edit")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", maxLines = 1)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCloneVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("product_detail_clone_variant")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Variant", maxLines = 1)
                    }
                    Button(
                        onClick = onViewLedger,
                        colors = ButtonDefaults.buttonColors(containerColor = LightTeal, contentColor = PrimaryTeal),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("product_detail_ledger")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stock Ledger", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun PriceTile(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
internal fun StockMovementHistoryDialog(
    movements: List<StockMovement>,
    initialProductId: String? = null,
    initialProductName: String? = null,
    onDismiss: () -> Unit
) {
    var typeFilter by remember { mutableStateOf("ALL") }
    var filterByProduct by remember(initialProductId) { mutableStateOf(initialProductId != null) }

    val filtered = remember(movements, typeFilter, filterByProduct, initialProductId) {
        movements.filter { m ->
            val matchProduct = !filterByProduct || initialProductId == null || m.productId == initialProductId
            val matchType = when (typeFilter) {
                "ALL" -> true
                "OUT" -> m.movementType == "OUT" || m.movementType == "SALE"
                else -> m.movementType.equals(typeFilter, ignoreCase = true)
            }
            matchProduct && matchType
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (filterByProduct && !initialProductName.isNullOrBlank()) "Ledger: $initialProductName"
                else "Stock Movement Log"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initialProductId != null) {
                    FilterChip(
                        selected = filterByProduct,
                        onClick = { filterByProduct = !filterByProduct },
                        label = { Text(if (filterByProduct) "Showing product only" else "Show all products") }
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL" to "All", "IN" to "IN", "OUT" to "OUT", "ADJUST" to "ADJUST", "DAMAGED" to "DAMAGED", "RETURN" to "RETURN").forEach { (id, label) ->
                        item {
                            FilterChip(
                                selected = typeFilter == id,
                                onClick = { typeFilter = id },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (filtered.isEmpty()) {
                    Text(
                        "No stock movements match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered.take(60), key = { it.id }) { m ->
                            val isOutgoing = m.movementType == "OUT" || m.movementType == "SALE" || m.movementType == "DAMAGED"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(m.productName, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                                        StatusPill(
                                            m.movementType,
                                            when (m.movementType) {
                                                "IN", "RETURN" -> BadgeTone.SUCCESS
                                                "DAMAGED", "OUT", "SALE" -> BadgeTone.ERROR
                                                else -> BadgeTone.NEUTRAL
                                            }
                                        )
                                    }
                                    Text(
                                        "${formatQty(m.previousQty)} → ${formatQty(m.newQty)} (${if (isOutgoing) "-" else if (m.movementType == "ADJUST") "=" else "+"}${formatQty(m.quantity)})",
                                        style = MonoCodeStyle,
                                        color = if (isOutgoing) ErrorRed else PrimaryTeal
                                    )
                                    Text(
                                        "${m.reason.ifBlank { "Manual" }} • ${formatTimestampDate(m.createdAt?.toDate())}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
internal fun ProductEditorDialog(
    business: Business,
    existing: Product?,
    busy: Boolean,
    initialBarcode: String = "",
    cloneFrom: Product? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Double, Double, Double, Double, Double, String, String, String, String) -> Unit
) {
    val modules = business.enabledModules
    val profile = remember(business.businessType) { com.example.core.IndustryProfiles.forBusiness(business) }
    val showWholesaleField = profile.showWholesaleToggle && !profile.showTablesKot
    val showBatchExpiryFields = !profile.showTablesKot && !profile.showImeiWarranty
    val showImeiField = profile.showImeiWarranty || modules.contains("IMEI_WARRANTY") || existing?.imeiOrSerial?.isNotBlank() == true
    val showVariantField = profile.showVariantFocus || !profile.showTablesKot || existing?.variantInfo?.isNotBlank() == true
    val seed = existing ?: cloneFrom
    val key = "${existing?.id.orEmpty()}_${cloneFrom?.id.orEmpty()}_$initialBarcode"
    var name by remember(key) { mutableStateOf(seed?.name.orEmpty()) }
    var sku by remember(key) { mutableStateOf(if (existing != null) existing.sku else "") }
    var barcode by remember(key) { mutableStateOf(existing?.barcode.orEmpty().ifBlank { initialBarcode }) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var category by remember(key) { mutableStateOf(seed?.category.orEmpty().ifBlank { business.defaultCategories.firstOrNull().orEmpty() }) }
    var unit by remember(key) { mutableStateOf(seed?.unit.orEmpty().ifBlank { business.defaultUnits.firstOrNull() ?: "pc" }) }
    var cost by remember(key) { mutableStateOf(seed?.purchasePrice?.takeIf { it > 0 }?.let { formatQty(it) }.orEmpty()) }
    var retail by remember(key) { mutableStateOf(seed?.retailPrice?.takeIf { it > 0 }?.let { formatQty(it) }.orEmpty()) }
    var wholesale by remember(key) { mutableStateOf(seed?.wholesalePrice?.takeIf { it > 0 }?.let { formatQty(it) }.orEmpty()) }
    var stock by remember(key) { mutableStateOf(existing?.stockQty?.let { formatQty(it) } ?: "0") }
    var minStock by remember(key) { mutableStateOf(seed?.minStock?.let { formatQty(it) } ?: "5") }
    var variant by remember(key) { mutableStateOf(existing?.variantInfo.orEmpty()) }
    var batch by remember(key) { mutableStateOf(existing?.batchNumber.orEmpty()) }
    var expiry by remember(key) { mutableStateOf(existing?.expiryDate.orEmpty()) }
    var imei by remember(key) { mutableStateOf(existing?.imeiOrSerial.orEmpty()) }

    val parseNum: (String) -> Double? = { raw ->
        raw.trim().replace(",", "").toDoubleOrNull()
    }
    val costVal = parseNum(cost) ?: 0.0
    val retailVal = parseNum(retail) ?: 0.0
    val marginAmt = retailVal - costVal
    val marginPct = if (retailVal > 0.0) ((marginAmt / retailVal) * 100.0).roundToInt() else 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> "Edit ${profile.itemsUnitWord.replaceFirstChar { it.uppercase() }}"
                    cloneFrom != null -> "Add Variant"
                    else -> "Add ${profile.itemsUnitWord.replaceFirstChar { it.uppercase() }}"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("${profile.itemsUnitWord.replaceFirstChar { it.uppercase() }} Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (profile.showImeiWarranty) {
                    OutlinedTextField(
                        imei,
                        { imei = it },
                        label = { Text("IMEI / Serial Number (Required for serialized)") },
                        placeholder = { Text("e.g. 358912345678901") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_imei_input")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(sku, { sku = it }, label = { Text("SKU") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barcode") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { showBarcodeScanner = true },
                                modifier = Modifier.testTag("product_barcode_scan_button")
                            ) {
                                Icon(
                                    Icons.Filled.QrCodeScanner,
                                    contentDescription = "Scan barcode",
                                    tint = PrimaryTeal
                                )
                            }
                        },
                        modifier = Modifier.weight(1.15f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(unit, { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (profile.showWeightChips) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("kg", "gm", "ltr", "ml", "pc", "pack")) { u ->
                            FilterChip(
                                selected = unit.equals(u, ignoreCase = true),
                                onClick = { unit = u },
                                label = { Text(u) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(cost, { cost = it }, label = { Text("Cost (PKR)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(retail, { retail = it }, label = { Text("Retail (PKR) *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                if (retailVal > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (marginAmt >= 0) SuccessContainer else ErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Estimated Margin",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (marginAmt >= 0) OnSuccessContainer else OnErrorContainer
                            )
                            Text(
                                "${formatPkr(marginAmt)} ($marginPct%)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (marginAmt >= 0) OnSuccessContainer else OnErrorContainer
                            )
                        }
                    }
                }
                if (showWholesaleField) {
                    OutlinedTextField(
                        wholesale,
                        { wholesale = it },
                        label = { Text(if (profile.defaultWholesaleOn) "Wholesale Rate (PKR) *" else "Wholesale Price (Optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(stock, { stock = it }, label = { Text(if (existing == null) "Opening Stock" else "Current Stock") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(minStock, { minStock = it }, label = { Text("Low Alert") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                }
                if (showVariantField) {
                    OutlinedTextField(
                        variant,
                        { variant = it },
                        label = { Text(if (profile.showVariantFocus) "Size / Color Variants (comma-separated)" else "Size / Color / Variant (Optional)") },
                        placeholder = { Text(if (profile.showVariantFocus) "e.g. S, M, L, XL or Black, Blue" else "e.g. Large / Blue / 500ml") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("product_variant_input")
                    )
                }
                if (showBatchExpiryFields) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            batch,
                            { batch = it },
                            label = { Text(if (profile.showExpiryFocus && !profile.showWeightChips) "Batch # *" else "Batch # (Opt)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("product_batch_input")
                        )
                        OutlinedTextField(
                            expiry,
                            { expiry = it },
                            label = { Text(if (profile.showExpiryFocus) "Expiry (YYYY-MM) *" else "Expiry (YYYY-MM)") },
                            placeholder = { Text("2026-12") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("product_expiry_input")
                        )
                    }
                }
                if (showImeiField && !profile.showImeiWarranty) {
                    OutlinedTextField(imei, { imei = it }, label = { Text("IMEI / Serial Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && name.isNotBlank() && (parseNum(retail) ?: 0.0) >= 0.0,
                onClick = {
                    val parsedStock = if (stock.isBlank()) {
                        existing?.stockQty ?: 0.0
                    } else {
                        parseNum(stock) ?: existing?.stockQty ?: 0.0
                    }
                    onSave(
                        name.trim(), sku.trim(), barcode.trim(), category.trim(), unit.trim().ifBlank { "pc" },
                        parseNum(cost) ?: 0.0,
                        parseNum(retail) ?: 0.0,
                        parseNum(wholesale) ?: 0.0,
                        parsedStock.coerceAtLeast(0.0),
                        parseNum(minStock) ?: 5.0,
                        variant.trim(), batch.trim(), expiry.trim(), imei.trim()
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Scan Product Barcode",
            subtitle = "Point camera at the item's barcode or QR code",
            allowBatchMode = false,
            onDismiss = { showBarcodeScanner = false },
            onBarcodeScanned = { code, _ ->
                barcode = code
                showBarcodeScanner = false
            }
        )
    }
}

@Composable
internal fun StockAdjustDialog(
    product: Product,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (type: String, qty: Double, reason: String) -> Unit
) {
    var mode by remember { mutableStateOf("IN") } // IN | OUT | DAMAGED
    var qtyText by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }

    val qtyVal = qtyText.toDoubleOrNull() ?: 0.0
    val previewStock = when (mode) {
        "IN" -> product.stockQty + qtyVal
        else -> product.stockQty - qtyVal
    }
    val damagedLoss = if (mode == "DAMAGED") qtyVal * product.purchasePrice else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Stock: ${product.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Current stock: ${formatQty(product.stockQty)} ${product.unit}", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("IN" to "Add (+)", "OUT" to "Reduce (-)", "DAMAGED" to "Damaged").forEach { (id, label) ->
                        FilterChip(selected = mode == id, onClick = { mode = id }, label = { Text(label) })
                    }
                }
                OutlinedTextField(
                    qtyText, { qtyText = it },
                    label = { Text("Quantity (${product.unit})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                if (qtyVal > 0.0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (previewStock < 0.0 || mode == "DAMAGED") ErrorContainer else LightTeal,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "New Stock Preview: ${formatQty(product.stockQty)} → ${formatQty(previewStock)} ${product.unit}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (previewStock < 0.0 || mode == "DAMAGED") OnErrorContainer else PrimaryTeal,
                                fontWeight = FontWeight.Bold
                            )
                            if (mode == "DAMAGED" && damagedLoss > 0.0) {
                                Text(
                                    "Estimated loss at cost: ${formatPkr(damagedLoss)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnErrorContainer
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    reason, { reason = it },
                    label = { Text(if (mode == "DAMAGED") "Damage reason (expired, broken...)" else "Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && qtyVal > 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (mode == "DAMAGED") ErrorRed else PrimaryTeal
                ),
                onClick = { onConfirm(mode, qtyVal, reason.ifBlank { mode }) }
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
