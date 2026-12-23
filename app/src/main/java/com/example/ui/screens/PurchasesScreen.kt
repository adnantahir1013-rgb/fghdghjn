package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import com.example.core.SoundFxManager
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.core.formatTimestampDate
import com.example.data.model.Purchase
import com.example.data.model.PurchaseLineItem
import com.example.ui.components.AtPosHeader
import com.example.ui.components.BadgeTone
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.state.AppUiState
import com.example.ui.state.AppViewModel
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.PrimaryTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchasesScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    var showNewPurchase by remember { mutableStateOf(false) }
    var showSmartReorder by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") } // ALL | PAID | PARTIAL | UNPAID
    var viewingPurchase by remember { mutableStateOf<Purchase?>(null) }

    val lowStockCount = remember(state.products) { state.products.count { it.stockQty <= it.minStock } }
    LaunchedEffect(state.openSmartReorder) {
        if (state.openSmartReorder) {
            showSmartReorder = true
            viewModel.consumeSmartReorderFlag()
        }
    }

    val totalPurchasesAmount = remember(state.purchases) { state.purchases.sumOf { it.grandTotal } }
    val totalPayableDue = remember(state.purchases) { state.purchases.sumOf { it.dueAmount.coerceAtLeast(0.0) } }
    val pendingSuppliersCount = remember(state.purchases) {
        state.purchases.filter { it.dueAmount > 0.0 }.map { it.supplierId }.distinct().size
    }

    val filtered = remember(state.purchases, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        state.purchases.filter { p ->
            val matchesQ = q.isEmpty() || p.purchaseNumber.lowercase().contains(q) || p.supplierName.lowercase().contains(q)
            val matchesF = statusFilter == "ALL" || p.paymentStatus.equals(statusFilter, ignoreCase = true)
            matchesQ && matchesF
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(
            title = "Purchases",
            subtitle = state.activeBusiness?.name,
            onBack = onBack,
            actions = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (lowStockCount > 0) {
                        OutlinedButton(
                            onClick = { showSmartReorder = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.height(48.dp).testTag("purchases_reorder_button")
                        ) {
                            Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp), tint = PrimaryTeal)
                            Spacer(Modifier.width(4.dp))
                            Text("Reorder ($lowStockCount)", style = MaterialTheme.typography.labelLarge, color = PrimaryTeal, maxLines = 1)
                        }
                    }
                    Button(
                        onClick = { showNewPurchase = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.height(48.dp).testTag("add_purchase_button")
                    ) {
                        Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New PO", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 2-col Summary KPIs matching Stitch HTML
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Total Purchases", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(formatPkr(totalPurchasesAmount), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("${state.purchases.size} purchase bills", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Payable Due", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(shape = RoundedCornerShape(8.dp), color = ErrorContainer) {
                                Text(
                                    formatPkr(totalPayableDue),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = OnErrorContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text("$pendingSuppliersCount supplier(s) pending", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search PO number or supplier...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("purchase_search_input")
                )
            }

            // Filter Chips
            item {
                val paidCount = state.purchases.count { it.paymentStatus == "PAID" }
                val partialCount = state.purchases.count { it.paymentStatus == "PARTIAL" }
                val unpaidCount = state.purchases.count { it.paymentStatus == "UNPAID" }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        "ALL" to "All (${state.purchases.size})",
                        "PAID" to "Paid ($paidCount)",
                        "PARTIAL" to "Partial ($partialCount)",
                        "UNPAID" to "Unpaid ($unpaidCount)"
                    )
                    items(chips) { (id, label) ->
                        FilterChip(selected = statusFilter == id, onClick = { statusFilter = id }, label = { Text(label) })
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ShoppingBag,
                        title = if (searchQuery.isBlank()) "No purchases recorded" else "No matching purchases",
                        subtitle = "Record supplier stock purchases to update inventory and payables automatically.",
                        actionLabel = if (searchQuery.isBlank()) "New PO" else null,
                        onAction = if (searchQuery.isBlank()) ({ showNewPurchase = true }) else null
                    )
                }
            } else {
                items(filtered, key = { it.id }) { p ->
                    val units = p.items.sumOf { it.qty }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        "${p.purchaseNumber} · ${formatTimestampDate(p.createdAt?.toDate())}",
                                        style = MonoCodeStyle,
                                        color = PrimaryTeal
                                    )
                                    Text(p.supplierName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${p.items.size} items · ${formatQty(units)} units received",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (p.dueAmount > 0.0) {
                                    StatusPill("${formatPkr(p.dueAmount)} due", BadgeTone.WARNING, Icons.Filled.Schedule)
                                } else {
                                    StatusPill("Received & Paid", BadgeTone.SUCCESS, Icons.Filled.CheckCircle)
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("Bill Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatPkr(p.grandTotal), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { viewingPurchase = p },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("View Bill", color = PrimaryTeal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    viewingPurchase?.let { p ->
        AlertDialog(
            onDismissRequest = { viewingPurchase = null },
            title = { Text("${p.purchaseNumber} • ${p.supplierName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    p.items.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${formatQty(item.qty)}x ${item.name}", style = MaterialTheme.typography.bodyMedium)
                            Text(formatPkr(item.lineTotal), style = MaterialTheme.typography.labelLarge, color = PrimaryTeal)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SummaryLine("Grand Total", formatPkr(p.grandTotal), PrimaryTeal, bold = true)
                    SummaryLine("Paid", formatPkr(p.paidAmount))
                    if (p.dueAmount > 0.0) SummaryLine("Due", formatPkr(p.dueAmount), MaterialTheme.colorScheme.error)
                    if (p.notes.isNotBlank()) Text("Notes: ${p.notes}", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = { TextButton(onClick = { viewingPurchase = null }) { Text("Close") } }
        )
    }

    if (showNewPurchase) {
        if (state.suppliers.isEmpty() || state.products.isEmpty()) {
            AlertDialog(
                onDismissRequest = { showNewPurchase = false },
                title = { Text("Setup Required") },
                text = {
                    Text(
                        if (state.suppliers.isEmpty()) "Add at least one Supplier in Khata before recording a purchase."
                        else "Add at least one Product before recording a purchase."
                    )
                },
                confirmButton = { TextButton(onClick = { showNewPurchase = false }) { Text("OK") } }
            )
        } else {
            val context = LocalContext.current
            var supExpanded by remember { mutableStateOf(false) }
            var selectedSupplier by remember { mutableStateOf(state.suppliers.first()) }
            var prodExpanded by remember { mutableStateOf(false) }
            var selectedProduct by remember { mutableStateOf(state.products.first()) }
            var qtyText by remember { mutableStateOf("10") }
            var costText by remember { mutableStateOf(selectedProduct.purchasePrice.toInt().toString()) }
            var discountText by remember { mutableStateOf("0") }
            var paidText by remember { mutableStateOf("0") }
            var notes by remember { mutableStateOf("") }
            var showPoScanner by remember { mutableStateOf(false) }
            var scanNotice by remember { mutableStateOf<String?>(null) }
            val lines = remember { mutableStateListOf<PurchaseLineItem>() }

            val total = (lines.sumOf { it.lineTotal } - (discountText.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)

            AlertDialog(
                onDismissRequest = { showNewPurchase = false },
                title = { Text("New Purchase Bill") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExposedDropdownMenuBox(expanded = supExpanded, onExpandedChange = { supExpanded = !supExpanded }) {
                            OutlinedTextField(
                                value = selectedSupplier.name,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Supplier") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(supExpanded) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                                state.suppliers.forEach { s ->
                                    DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSupplier = s; supExpanded = false })
                                }
                            }
                        }

                        ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
                            OutlinedTextField(
                                value = selectedProduct.name,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Add Product Line") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(prodExpanded) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                                state.products.forEach { p ->
                                    DropdownMenuItem(text = { Text(p.name) }, onClick = {
                                        selectedProduct = p
                                        costText = p.purchasePrice.toInt().toString()
                                        prodExpanded = false
                                    })
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(qtyText, { qtyText = it }, label = { Text("Qty") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(costText, { costText = it }, label = { Text("Cost/Unit") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val q = qtyText.toDoubleOrNull() ?: 0.0
                                    val c = costText.toDoubleOrNull() ?: 0.0
                                    if (q > 0 && c >= 0) {
                                        lines.add(PurchaseLineItem(selectedProduct.id, selectedProduct.name, selectedProduct.unit, q, c, q * c))
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Add Line", maxLines = 1) }
                            Button(
                                onClick = { showPoScanner = true },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("purchase_scan_barcode_button")
                            ) {
                                Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Scan Stock", maxLines = 1)
                            }
                        }
                        scanNotice?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = PrimaryTeal)
                        }

                        lines.forEachIndexed { idx, l ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = LightTeal.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp).clickable { lines.removeAt(idx) },
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${formatQty(l.qty)}x ${l.name}", style = MaterialTheme.typography.labelLarge)
                                    Text(formatPkr(l.lineTotal), style = MaterialTheme.typography.labelLarge, color = PrimaryTeal)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(discountText, { discountText = it }, label = { Text("Discount") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(paidText, { paidText = it }, label = { Text("Paid Now") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(notes, { notes = it }, label = { Text("Notes / Bill #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text("Grand Total: ${formatPkr(total)}", style = MaterialTheme.typography.titleMedium, color = PrimaryTeal)
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !state.busy && lines.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                        onClick = {
                            viewModel.recordPurchase(
                                supplier = selectedSupplier,
                                items = lines.toList(),
                                discount = discountText.toDoubleOrNull() ?: 0.0,
                                paidAmount = paidText.toDoubleOrNull() ?: 0.0,
                                notes = notes.trim()
                            ) { showNewPurchase = false }
                        }
                    ) { Text("Save Purchase") }
                },
                dismissButton = { TextButton(onClick = { showNewPurchase = false }) { Text("Cancel") } }
            )

            if (showPoScanner) {
                BarcodeScannerDialog(
                    title = "Scan Stock-In Barcode",
                    subtitle = "Scan supplier cartons/items to add to Purchase Bill",
                    allowBatchMode = true,
                    onDismiss = { showPoScanner = false },
                    onBarcodeScanned = { code, isBatch ->
                        val matched = state.products.firstOrNull {
                            it.barcode.equals(code, ignoreCase = true) || it.sku.equals(code, ignoreCase = true)
                        }
                        if (matched != null) {
                            val idx = lines.indexOfFirst { it.productId == matched.id }
                            if (idx >= 0) {
                                val cur = lines[idx]
                                val nextQty = cur.qty + 1.0
                                lines[idx] = cur.copy(qty = nextQty, lineTotal = nextQty * cur.purchasePrice)
                            } else {
                                val unitCost = matched.purchasePrice.coerceAtLeast(0.0)
                                lines.add(PurchaseLineItem(matched.id, matched.name, matched.unit, 1.0, unitCost, unitCost))
                            }
                            selectedProduct = matched
                            costText = matched.purchasePrice.toInt().toString()
                            scanNotice = "Added via scan: ${matched.name}"
                            if (!isBatch) showPoScanner = false
                        } else {
                            SoundFxManager.playError(context)
                            scanNotice = "Barcode not found in catalog: $code"
                            if (!isBatch) showPoScanner = false
                        }
                    }
                )
            }
        }
    }

    if (showSmartReorder) {
        SmartReorderDialog(
            businessName = state.activeBusiness?.name ?: "AT POS TRADER",
            products = state.products,
            suppliers = state.suppliers,
            busy = state.busy,
            onDismiss = { showSmartReorder = false },
            onCreatePo = { supplier, lines ->
                viewModel.recordPurchase(
                    supplier = supplier,
                    items = lines,
                    discount = 0.0,
                    paidAmount = 0.0,
                    notes = "Auto Reorder PO"
                ) { showSmartReorder = false }
            }
        )
    }
}
