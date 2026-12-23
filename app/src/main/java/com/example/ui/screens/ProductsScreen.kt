package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.IndustryProfiles
import com.example.core.SoundFxManager
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.core.formatTimestampDate
import com.example.data.model.Business
import com.example.data.model.Product
import com.example.ui.components.AtPosHeader
import com.example.ui.components.BadgeTone
import com.example.ui.components.BarcodeLabelSheetDialog
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.computeExpiryAlerts
import com.example.ui.components.stockTone
import com.example.ui.state.AppUiState
import com.example.ui.state.AppViewModel
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.LightTeal
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal

@Composable
fun ProductsScreen(
    state: AppUiState,
    viewModel: AppViewModel
) {
    val context = LocalContext.current
    val biz = state.activeBusiness
    val profile = remember(biz?.businessType) { IndustryProfiles.forBusiness(biz) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") } // ALL, IN, LOW, OUT, EXPIRING, EXPIRED
    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var cloneSourceProduct by remember { mutableStateOf<Product?>(null) }
    var newProductInitialBarcode by remember { mutableStateOf("") }
    var adjustingProduct by remember { mutableStateOf<Product?>(null) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var historyProduct by remember { mutableStateOf<Product?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showLabelSheet by remember { mutableStateOf(false) }
    var unknownBarcode by remember { mutableStateOf<String?>(null) }

    val expiryMap = remember(state.products) {
        computeExpiryAlerts(state.products, horizonDays = 60).associate { it.product.id to it.daysLeft }
    }
    val expiredCount = remember(expiryMap) { expiryMap.values.count { it < 0 } }
    val expSoonCount = remember(expiryMap) { expiryMap.values.count { it in 0..60 } }

    val filtered = remember(state.products, query, filter, expiryMap) {
        val q = query.trim().lowercase()
        state.products.filter { p ->
            val matchesQuery = q.isEmpty() || p.name.lowercase().contains(q) ||
                p.sku.lowercase().contains(q) || p.barcode.lowercase().contains(q) ||
                p.category.lowercase().contains(q) ||
                p.variantInfo.lowercase().contains(q) ||
                p.batchNumber.lowercase().contains(q) ||
                p.imeiOrSerial.lowercase().contains(q)
            val daysLeft = expiryMap[p.id]
            val matchesFilter = when (filter) {
                "IN" -> p.stockQty > p.minStock
                "LOW" -> p.stockQty > 0 && p.stockQty <= p.minStock
                "OUT" -> p.stockQty <= 0
                "EXPIRING" -> daysLeft != null && daysLeft in 0..60
                "EXPIRED" -> daysLeft != null && daysLeft < 0
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val bottomDockPad = LocalBottomDockPadding.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingProduct = null; cloneSourceProduct = null; newProductInitialBarcode = ""; showProductDialog = true },
                containerColor = profile.accentColor,
                contentColor = Color.White,
                modifier = Modifier
                    .padding(bottom = bottomDockPad)
                    .testTag("add_product_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add item")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            AtPosHeader(
                title = profile.itemsTitle,
                subtitle = "${state.products.size} total ${profile.itemsUnitWord}",
                badgeText = profile.shortLabel,
                actions = {
                    IconButton(
                        onClick = { showLabelSheet = true },
                        modifier = Modifier.testTag("products_label_sheet_button")
                    ) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "Print barcode sticker sheet", tint = profile.accentColor)
                    }
                    IconButton(
                        onClick = { historyProduct = null; showHistory = true },
                        modifier = Modifier.testTag("stock_history_button")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = "Stock history", tint = profile.accentColor)
                    }
                }
            )

            val totalStockValue = remember(state.products) { state.products.sumOf { (it.stockQty * it.purchasePrice).coerceAtLeast(0.0) } }
            val totalUnits = remember(state.products) { state.products.sumOf { it.stockQty.coerceAtLeast(0.0) } }
            val lowCount = remember(state.products) { state.products.count { it.stockQty > 0 && it.stockQty <= it.minStock } }
            val outCount = remember(state.products) { state.products.count { it.stockQty <= 0 } }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Total Stock Value", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatPkr(totalStockValue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${state.products.size} products · ${formatQty(totalUnits)} units", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Attention Needed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${lowCount + outCount}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        StatusPill(
                            text = "$lowCount low · $outCount out",
                            tone = if (outCount > 0) BadgeTone.ERROR else if (lowCount > 0) BadgeTone.WARNING else BadgeTone.SUCCESS
                        )
                        if (lowCount + outCount > 0) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = { viewModel.navigateToSmartReorder() },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("products_reorder_button")
                            ) {
                                Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reorder (${lowCount + outCount})", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(profile.itemsSearchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = { showScanner = true },
                            modifier = Modifier.testTag("products_scan_button")
                        ) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = "Scan product barcode",
                                tint = profile.accentColor
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = if (profile.showExpiryFocus) {
                        listOf(
                            "ALL" to "All (${state.products.size})",
                            "EXPIRING" to "Expiring ($expSoonCount)",
                            "EXPIRED" to "Expired ($expiredCount)",
                            "LOW" to "Low Stock ($lowCount)",
                            "OUT" to "Out ($outCount)",
                            "IN" to "In Stock"
                        )
                    } else {
                        listOf(
                            "ALL" to "All (${state.products.size})",
                            "IN" to "In Stock",
                            "LOW" to "Low Stock ($lowCount)",
                            "OUT" to "Out ($outCount)",
                            "EXPIRING" to "Expiring ($expSoonCount)",
                            "EXPIRED" to "Expired ($expiredCount)"
                        )
                    }
                    items(chips) { (id, label) ->
                        FilterChip(
                            selected = filter == id,
                            onClick = { filter = id },
                            label = { Text(label) }
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (filtered.isEmpty()) {
                Box(Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.Inventory2,
                        title = "No products yet",
                        subtitle = "Add your inventory items with retail & wholesale pricing.",
                        actionLabel = "Add Product",
                        onAction = { editingProduct = null; showProductDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = AppSpacing.lg,
                        end = AppSpacing.lg,
                        top = AppSpacing.lg,
                        bottom = 92.dp + bottomDockPad
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { p ->
                        val (statusLabel, tone, _) = stockTone(p.stockQty, p.minStock)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedProduct = p }
                                .testTag("product_card_${p.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOfNotNull(
                                            p.sku.takeIf { it.isNotBlank() },
                                            p.category.takeIf { it.isNotBlank() },
                                            "${formatQty(p.stockQty)} ${p.unit}"
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (p.batchNumber.isNotBlank() || p.expiryDate.isNotBlank() || p.imeiOrSerial.isNotBlank() || p.variantInfo.isNotBlank()) {
                                        Text(
                                            listOfNotNull(
                                                p.variantInfo.takeIf { it.isNotBlank() },
                                                p.batchNumber.takeIf { it.isNotBlank() }?.let { "Batch: $it" },
                                                p.expiryDate.takeIf { it.isNotBlank() }?.let { "Exp: $it" },
                                                p.imeiOrSerial.takeIf { it.isNotBlank() }?.let { "IMEI: $it" }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryTeal
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(formatPkr(p.retailPrice), style = MaterialTheme.typography.titleMedium, color = PrimaryTeal)
                                        if (p.wholesalePrice > 0) {
                                            Text("WS: ${formatPkr(p.wholesalePrice)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusPill(statusLabel, tone)
                                        val daysLeft = expiryMap[p.id]
                                        if (daysLeft != null) {
                                            StatusPill(
                                                text = if (daysLeft < 0) "Expired" else "${daysLeft}d exp",
                                                tone = if (daysLeft < 0) BadgeTone.ERROR else BadgeTone.WARNING
                                            )
                                        }
                                    }
                                }
                                Column {
                                    IconButton(onClick = { adjustingProduct = p }) {
                                        Icon(Icons.Filled.SwapVert, contentDescription = "Adjust stock", tint = PrimaryTeal)
                                    }
                                    IconButton(onClick = { editingProduct = p; showProductDialog = true }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit product", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductDialog && biz != null) {
        ProductEditorDialog(
            business = biz,
            existing = editingProduct,
            busy = state.busy,
            initialBarcode = newProductInitialBarcode,
            cloneFrom = cloneSourceProduct,
            onDismiss = { showProductDialog = false; cloneSourceProduct = null; newProductInitialBarcode = "" },
            onSave = { name, sku, barcode, category, unit, cost, retail, ws, stock, minStock, variant, batch, expiry, imei ->
                viewModel.saveProduct(
                    existingId = editingProduct?.id,
                    name = name,
                    sku = sku,
                    barcode = barcode,
                    category = category,
                    unit = unit,
                    purchasePrice = cost,
                    retailPrice = retail,
                    wholesalePrice = ws,
                    openingStock = stock,
                    minStock = minStock,
                    variantInfo = variant,
                    batchNumber = batch,
                    expiryDate = expiry,
                    imeiOrSerial = imei,
                    onDone = {
                        showProductDialog = false
                        cloneSourceProduct = null
                        newProductInitialBarcode = ""
                    }
                )
            }
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Find Product by Barcode",
            subtitle = "Scan to open product details or add a new item",
            allowBatchMode = false,
            onDismiss = { showScanner = false },
            onBarcodeScanned = { code, _ ->
                showScanner = false
                val matched = state.products.firstOrNull {
                    it.barcode.equals(code, ignoreCase = true) || it.sku.equals(code, ignoreCase = true)
                }
                if (matched != null) {
                    selectedProduct = matched
                } else {
                    SoundFxManager.playError(context)
                    unknownBarcode = code
                }
            }
        )
    }

    unknownBarcode?.let { code ->
        AlertDialog(
            onDismissRequest = { unknownBarcode = null },
            title = { Text("Barcode Not Found") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "No product in your catalog matches this barcode:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LightTeal,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = code,
                            style = MonoCodeStyle,
                            color = PrimaryTeal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        unknownBarcode = null
                        editingProduct = null
                        newProductInitialBarcode = code
                        showProductDialog = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                    modifier = Modifier.testTag("products_unknown_add_button")
                ) {
                    Text("Add Product")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        query = code
                        unknownBarcode = null
                    }
                ) {
                    Text("Search")
                }
            }
        )
    }

    adjustingProduct?.let { prod ->
        StockAdjustDialog(
            product = prod,
            busy = state.busy,
            onDismiss = { adjustingProduct = null },
            onConfirm = { type, qty, reason ->
                viewModel.adjustStock(prod, type, qty, reason) { adjustingProduct = null }
            }
        )
    }

    selectedProduct?.let { prod ->
        val freshProd = state.products.firstOrNull { it.id == prod.id } ?: prod
        ProductDetailsDialog(
            product = freshProd,
            businessName = biz?.name ?: "AT POS TRADER",
            onDismiss = { selectedProduct = null },
            onAdjust = { selectedProduct = null; adjustingProduct = freshProd },
            onEdit = { selectedProduct = null; editingProduct = freshProd; cloneSourceProduct = null; showProductDialog = true },
            onCloneVariant = {
                selectedProduct = null
                editingProduct = null
                cloneSourceProduct = freshProd
                newProductInitialBarcode = ""
                showProductDialog = true
            },
            onViewLedger = { selectedProduct = null; historyProduct = freshProd; showHistory = true }
        )
    }

    if (showHistory) {
        StockMovementHistoryDialog(
            movements = state.stockMovements,
            initialProductId = historyProduct?.id,
            initialProductName = historyProduct?.name,
            onDismiss = { showHistory = false; historyProduct = null }
        )
    }

    if (showLabelSheet) {
        BarcodeLabelSheetDialog(
            businessName = biz?.name ?: "AT POS TRADER",
            products = state.products,
            onDismiss = { showLabelSheet = false }
        )
    }
}
