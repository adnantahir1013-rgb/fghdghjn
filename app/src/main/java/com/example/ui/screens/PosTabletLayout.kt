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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Discount
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.IndustryProfile
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.data.model.Business
import com.example.data.model.Product
import com.example.ui.components.BadgeTone
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.stockTone
import com.example.ui.state.AppUiState
import com.example.ui.state.CartItem
import com.example.ui.theme.AppRadii
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
internal fun PosTabletSplitLayout(
    state: AppUiState,
    business: Business?,
    profile: IndustryProfile,
    expiryDaysMap: Map<String, Int>,
    occupiedTables: Set<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    filteredProducts: List<Product>,
    subtotal: Double,
    taxAmount: Double,
    grandTotal: Double,
    totalItemCount: Double,
    onAddProduct: (Product) -> Unit,
    onQuickAddQty: (Product, Double) -> Unit,
    onSelectVariant: (Product, String) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onSetQty: (String, Double) -> Unit,
    onToggleItemWholesale: (String) -> Unit,
    onToggleCartWholesale: (Boolean) -> Unit,
    onSelectOrderType: (String) -> Unit,
    onSelectTable: (String) -> Unit,
    onKotNotesChange: (String) -> Unit,
    onPrintKot: () -> Unit,
    onShowCustomerDialog: () -> Unit,
    onShowHoldDialog: () -> Unit,
    onShowDiscountDialog: () -> Unit,
    onClearCart: () -> Unit,
    onCashExact: () -> Unit,
    onPayClick: () -> Unit,
    onScanClick: () -> Unit = {},
    onEditCartItemQty: (CartItem) -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Left 7/12 Catalog Pane
        Column(
            modifier = Modifier
                .weight(7f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(profile.posSearchHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        IconButton(
                            onClick = onScanClick,
                            modifier = Modifier.testTag("pos_scan_button")
                        ) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = "Scan barcode",
                                tint = profile.accentColor
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(AppRadii.button),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_search_input")
                )

                if (profile.showTablesKot) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Dine-In", "Takeaway", "Delivery")) { mode ->
                                val selected = state.cartOrderType.equals(mode, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectOrderType(mode) },
                                    label = { Text(mode, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = profile.accentColor,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("pos_tablet_order_mode_${mode.lowercase().replace("-", "_")}")
                                )
                            }
                        }
                        if (state.cartOrderType.equals("Dine-In", ignoreCase = true)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items((1..12).map { "T$it" }) { tbl ->
                                    val selected = state.cartTableNumber.equals(tbl, ignoreCase = true)
                                    val occupied = tbl.uppercase() in occupiedTables
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectTable(tbl) },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(if (occupied) WarningAmber else SuccessGreen)
                                            )
                                        },
                                        label = {
                                            Text(
                                                if (occupied) "$tbl · Busy" else tbl,
                                                maxLines = 1
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = profile.accentColor.copy(alpha = 0.14f),
                                            selectedLabelColor = profile.accentColor
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("pos_tablet_table_$tbl")
                                    )
                                }
                            }
                        }
                    }
                }

                if (categories.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { onSelectCategory(cat) },
                                label = { Text(if (cat == "ALL") "All Items" else cat) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pos_cat_${cat.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (filteredProducts.isEmpty()) {
                Box(Modifier.padding(20.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.PointOfSale,
                        title = "No products found",
                        subtitle = if (query.isBlank()) "Add products in the Products tab to start billing." else "Try another search keyword, SKU, or category."
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 180.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        val matchingCart = state.cart.filter { it.productId == product.id }
                        val inCartQty = matchingCart.sumOf { it.qty }
                        val firstCartKey = matchingCart.firstOrNull()?.cartKey ?: product.id
                        PosProductGridCard(
                            product = product,
                            profile = profile,
                            wholesaleMode = state.cartWholesaleEnabled && profile.showWholesaleToggle,
                            expiryDaysLeft = expiryDaysMap[product.id],
                            inCartQty = inCartQty,
                            onAdd = { onAddProduct(product) },
                            onQuickAddQty = { qty -> onQuickAddQty(product, qty) },
                            onSelectVariant = { v -> onSelectVariant(product, v) },
                            onInc = { onUpdateQty(firstCartKey, 1.0) },
                            onDec = { onUpdateQty(firstCartKey, -1.0) }
                        )
                    }
                }
            }
        }

        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Right 5/12 Active Bill Pane
        Column(
            modifier = Modifier
                .weight(5f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
        ) {
            // Bill Header (calm hairline surface + mode accent)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            if (profile.showTablesKot && state.cartOrderType.equals("Dine-In", true))
                                "Table ${state.cartTableNumber}"
                            else if (profile.showTablesKot) state.cartOrderType
                            else "Current Bill",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(AppRadii.pill),
                            color = profile.accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                "${formatQty(totalItemCount)} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = profile.accentColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (state.cart.isNotEmpty()) {
                        IconButton(
                            onClick = onClearCart,
                            modifier = Modifier.testTag("pos_clear_cart_button")
                        ) {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                contentDescription = "Clear bill",
                                tint = ErrorRed
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(AppRadii.chip),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onShowCustomerDialog)
                            .testTag("pos_customer_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Person, contentDescription = null, tint = profile.accentColor, modifier = Modifier.size(18.dp))
                            Text(
                                text = state.cartCustomerName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (profile.showWholesaleToggle) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(AppRadii.chip))
                                .clickable { onToggleCartWholesale(!state.cartWholesaleEnabled) }
                                .padding(end = 6.dp)
                                .testTag("pos_wholesale_toggle")
                        ) {
                            Checkbox(
                                checked = state.cartWholesaleEnabled,
                                onCheckedChange = onToggleCartWholesale,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = profile.accentColor,
                                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    checkmarkColor = Color.White
                                )
                            )
                            Text(
                                "Wholesale",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Bill Line Items
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                if (state.cart.isEmpty()) {
                    Box(Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Filled.PointOfSale,
                            title = "Bill is empty",
                            subtitle = "Tap any item in the catalog to add it to this bill."
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.cart, key = { it.cartKey }) { item ->
                            PosCartLineRow(
                                item = item,
                                profile = profile,
                                onToggleWholesale = { onToggleItemWholesale(item.cartKey) },
                                onInc = { onUpdateQty(item.cartKey, 1.0) },
                                onDec = { onUpdateQty(item.cartKey, -1.0) },
                                onSetQty = { q -> onSetQty(item.cartKey, q) },
                                onEditQty = { onEditCartItemQty(item) }
                            )
                        }
                        if (profile.showTablesKot) {
                            item {
                                OutlinedTextField(
                                    value = state.cartKotNotes,
                                    onValueChange = onKotNotesChange,
                                    label = { Text("KOT / Kitchen Notes") },
                                    placeholder = { Text("e.g. No spice, extra sauce...") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(AppRadii.button),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pos_tablet_kot_notes")
                                )
                            }
                        }
                    }
                }
            }

            // Bill Totals & Checkout Dock
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryLine("Subtotal", formatPkr(subtotal))
                if (state.cartDiscount > 0.0) {
                    SummaryLine("Discount", "-${formatPkr(state.cartDiscount)}", profile.accentColor)
                }
                if (business?.taxEnabled == true) {
                    SummaryLine("Tax (${business.taxRatePercent}%)", formatPkr(taxAmount))
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SummaryLine("Grand Total", formatPkr(grandTotal), profile.accentColor, bold = true)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onShowHoldDialog,
                        enabled = state.cart.isNotEmpty(),
                        shape = RoundedCornerShape(AppRadii.chip),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pos_hold_button")
                    ) {
                        Icon(Icons.Filled.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(profile.holdActionLabel, maxLines = 1)
                    }
                    if (profile.showTablesKot) {
                        OutlinedButton(
                            onClick = onPrintKot,
                            enabled = state.cart.isNotEmpty(),
                            shape = RoundedCornerShape(AppRadii.chip),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pos_tablet_print_kot_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("KOT", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onShowDiscountDialog,
                        enabled = state.cart.isNotEmpty(),
                        shape = RoundedCornerShape(AppRadii.chip),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pos_discount_button")
                    ) {
                        Icon(Icons.Filled.Discount, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.cartDiscount > 0) "Disc" else "Disc.", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCashExact,
                        enabled = state.cart.isNotEmpty() && !state.busy,
                        shape = RoundedCornerShape(AppRadii.button),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pos_cash_exact_button")
                    ) {
                        Text("Cash Exact", maxLines = 1)
                    }
                    Button(
                        onClick = onPayClick,
                        enabled = state.cart.isNotEmpty() && !state.busy,
                        shape = RoundedCornerShape(AppRadii.button),
                        colors = ButtonDefaults.buttonColors(containerColor = profile.accentColor, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(50.dp)
                            .testTag("pos_pay_button")
                    ) {
                        Text("Charge ${formatPkr(grandTotal)}", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PosProductGridCard(
    product: Product,
    profile: IndustryProfile,
    wholesaleMode: Boolean,
    expiryDaysLeft: Int? = null,
    inCartQty: Double,
    onAdd: () -> Unit,
    onQuickAddQty: (Double) -> Unit = {},
    onSelectVariant: (String) -> Unit = {},
    onInc: () -> Unit,
    onDec: () -> Unit
) {
    val usingWs = wholesaleMode && product.wholesalePrice > 0
    val activePrice = if (usingWs) product.wholesalePrice else product.retailPrice
    val (statusText, tone, _) = stockTone(product.stockQty, product.minStock)
    val showWeightRow = profile.showWeightChips && isWeightBasedUnit(product.unit)
    val variantTokens = if (profile.showVariantFocus) parseVariantTokens(product.variantInfo) else emptyList()

    Surface(
        shape = RoundedCornerShape(AppRadii.card),
        color = if (inCartQty > 0) profile.accentColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (inCartQty > 0) 1.5.dp else 1.dp,
            color = if (inCartQty > 0) profile.accentColor else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAdd)
            .testTag("pos_grid_product_${product.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        profile.showImeiWarranty && product.imeiOrSerial.isNotBlank() -> product.imeiOrSerial
                        profile.showExpiryFocus && product.batchNumber.isNotBlank() -> "B:${product.batchNumber}"
                        else -> product.sku.ifBlank { product.category.ifBlank { "ITEM" } }
                    },
                    style = MonoCodeStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                StatusPill(
                    text = "${formatQty(product.stockQty)} ${product.unit}",
                    tone = tone
                )
            }
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                minLines = 2
            )
            if (expiryDaysLeft != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        text = if (expiryDaysLeft < 0) "EXPIRED" else "Exp ${expiryDaysLeft}d",
                        tone = if (expiryDaysLeft < 0) BadgeTone.ERROR else BadgeTone.WARNING
                    )
                    if (product.expiryDate.isNotBlank()) {
                        Text(product.expiryDate, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = formatPkr(activePrice),
                        style = MaterialTheme.typography.titleMedium,
                        color = profile.accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    if (usingWs) {
                        Text("WS rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (profile.showExpiryFocus && expiryDaysLeft == null && product.expiryDate.isNotBlank()) {
                        Text("Exp: ${product.expiryDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (product.stockQty <= 0.0 || product.stockQty <= product.minStock) {
                        Text(statusText, style = MaterialTheme.typography.labelSmall, color = if (product.stockQty <= 0.0) ErrorRed else WarningAmber)
                    }
                }
                if (inCartQty > 0) {
                    Surface(
                        shape = RoundedCornerShape(AppRadii.pill),
                        color = profile.accentColor
                    ) {
                        Text(
                            text = formatQty(inCartQty),
                            style = MonoCodeStyle,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (variantTokens.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(variantTokens) { token ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelectVariant(token) }
                        ) {
                            Text(
                                text = token,
                                style = MaterialTheme.typography.labelSmall,
                                color = profile.accentColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (showWeightRow) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(QUICK_WEIGHT_STEPS) { step ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onQuickAddQty(step) }
                        ) {
                            Text(
                                text = formatWeightChipLabel(product.unit, step),
                                style = MaterialTheme.typography.labelSmall,
                                color = profile.accentColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (inCartQty > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AppRadii.chip))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDec, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity", tint = profile.accentColor)
                    }
                    Text(formatQty(inCartQty), style = MonoCodeStyle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    IconButton(onClick = onInc, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity", tint = profile.accentColor)
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(AppRadii.chip),
                    color = profile.accentColor.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable(onClick = onAdd)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Add to bill", tint = profile.accentColor, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelLarge,
                            color = profile.accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PosCartLineRow(
    item: CartItem,
    profile: IndustryProfile? = null,
    onToggleWholesale: () -> Unit,
    onInc: () -> Unit,
    onDec: () -> Unit,
    onSetQty: ((Double) -> Unit)? = null,
    onEditQty: (() -> Unit)? = null
) {
    val accent = profile?.accentColor ?: PrimaryTeal
    val showWeightChips = (profile?.showWeightChips == true) && isWeightBasedUnit(item.unit) && onSetQty != null
    val metaLine = listOfNotNull(
        item.variantInfo.takeIf { it.isNotBlank() }?.let { "Var: $it" },
        item.batchNumber.takeIf { it.isNotBlank() }?.let { "B:$it" },
        item.expiryDate.takeIf { it.isNotBlank() }?.let { "Exp:$it" },
        item.imeiOrSerial.takeIf { it.isNotBlank() }?.let { "IMEI:$it" },
        item.warrantyMonths.takeIf { it > 0L }?.let { "War:${it}m" }
    ).joinToString(" · ")

    Surface(
        shape = RoundedCornerShape(AppRadii.card),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatPkr(item.activePrice)} / ${item.unit}" +
                            if (item.useWholesale) " (WS)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (item.wholesalePrice > 0.0 && (profile?.showWholesaleToggle != false)) {
                        Text(
                            text = if (item.useWholesale) "Switch to retail" else "Use wholesale (${formatPkr(item.wholesalePrice)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier
                                .clickable(onClick = onToggleWholesale)
                                .padding(top = 2.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDec, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity", tint = accent)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (onEditQty != null) accent.copy(alpha = 0.12f) else Color.Transparent,
                        border = if (onEditQty != null) BorderStroke(1.dp, accent.copy(alpha = 0.35f)) else null,
                        modifier = Modifier
                            .then(
                                if (onEditQty != null) {
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable(onClick = onEditQty)
                                        .testTag("pos_cart_qty_${item.productId}")
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = formatQty(item.qty),
                                style = MonoCodeStyle,
                                fontWeight = FontWeight.Bold,
                                color = if (onEditQty != null) accent else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(onClick = onInc, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity", tint = accent)
                    }
                }
                Text(
                    text = formatPkr(item.lineTotal),
                    style = MaterialTheme.typography.titleMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            if (showWeightChips && onSetQty != null) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QUICK_WEIGHT_STEPS) { step ->
                        val selected = kotlin.math.abs(item.qty - step) < 0.001
                        FilterChip(
                            selected = selected,
                            onClick = { onSetQty(step) },
                            label = { Text("${formatWeightChipLabel(item.unit, step)} · ${formatPkr(step * item.activePrice)}", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }
        }
    }
}
