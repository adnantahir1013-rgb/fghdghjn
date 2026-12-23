package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Discount
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.BluetoothPrinterManager
import com.example.core.IndustryProfiles
import com.example.core.SoundFxManager
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.core.formatTimestampTime
import com.example.data.model.HeldBill
import com.example.data.model.Product
import com.example.data.model.SaleLineItem
import com.example.ui.components.AtPosHeader
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.BluetoothPrinterPickerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.computeExpiryAlerts
import com.example.ui.state.AppUiState
import com.example.ui.state.AppViewModel
import com.example.ui.state.CartItem
import com.example.ui.theme.AppElevation
import com.example.ui.theme.AppRadii
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PosScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onChromeVisibilityChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sfxEnabled by remember { mutableStateOf(SoundFxManager.isEnabled(context)) }
    var activeTab by remember { mutableIntStateOf(0) } // 0=Items, 1=Bill
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showPayment by remember { mutableStateOf(false) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showHoldDialog by remember { mutableStateOf(false) }
    var showHeldBillsDialog by remember { mutableStateOf(false) }
    var showScanner by remember { mutableStateOf(false) }
    var showKotPrinterDialog by remember { mutableStateOf(false) }
    var unknownBarcode by remember { mutableStateOf<String?>(null) }
    var quickCreateBarcode by remember { mutableStateOf<String?>(null) }
    var editingCartItem by remember { mutableStateOf<CartItem?>(null) }
    var expiredWarningProduct by remember { mutableStateOf<Product?>(null) }
    var imeiPromptProduct by remember { mutableStateOf<Product?>(null) }
    var pendingResumeBill by remember { mutableStateOf<HeldBill?>(null) }
    var showCalculator by remember { mutableStateOf(false) }
    var showClearCartConfirm by remember { mutableStateOf(false) }

    val biz = state.activeBusiness
    val profile = remember(biz?.businessType) { IndustryProfiles.forBusiness(biz) }
    val allowNeg = biz?.allowNegativeStock ?: false

    val orderPrefix = remember(profile.showTablesKot, state.cartOrderType, state.cartTableNumber) {
        if (!profile.showTablesKot) ""
        else if (state.cartOrderType.equals("Dine-In", true)) "Dine-In • Table ${state.cartTableNumber}"
        else state.cartOrderType
    }
    val occupiedTables = remember(state.heldBills) { computeOccupiedTables(state.heldBills) }
    val expiryMap = remember(state.products) {
        computeExpiryAlerts(state.products, horizonDays = 60).associateBy { it.product.id }
    }
    val expiryDaysMap = remember(expiryMap) { expiryMap.mapValues { it.value.daysLeft } }
    val subtotal = remember(state.cart) { state.cart.sumOf { it.lineTotal } }
    val taxable = (subtotal - state.cartDiscount).coerceAtLeast(0.0)
    val taxAmount = if (biz?.taxEnabled == true) taxable * (biz.taxRatePercent / 100.0) else 0.0
    val grandTotal = taxable + taxAmount
    val totalItemCount = remember(state.cart) { state.cart.sumOf { it.qty } }

    // Hide FloatingGlassDock / NavigationRail during active Payment Checkout and Receipt Success
    val completedSale = state.lastCompletedSale
    val isFullscreenStage = showPayment || (completedSale != null && biz != null)
    LaunchedEffect(isFullscreenStage) {
        onChromeVisibilityChange(!isFullscreenStage)
    }
    DisposableEffect(Unit) {
        onDispose { onChromeVisibilityChange(true) }
    }

    // Subtle spring pulse when items are added to the bill
    var cartBump by remember { mutableStateOf(false) }
    LaunchedEffect(totalItemCount) {
        if (totalItemCount > 0.0) {
            cartBump = true
            delay(160)
            cartBump = false
        }
    }
    val billBadgeScale by animateFloatAsState(
        targetValue = if (cartBump) 1.1f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bill_badge_scale"
    )
    val payButtonScale by animateFloatAsState(
        targetValue = if (cartBump) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pay_button_scale"
    )

    val printCurrentKot: () -> Unit = {
        val saved = BluetoothPrinterManager.getSavedPrinter(context)
        val width = BluetoothPrinterManager.getSavedWidth(context)
        if (saved == null || !BluetoothPrinterManager.hasPermissions(context)) {
            showKotPrinterDialog = true
        } else {
            val kotItems = state.cart.map {
                SaleLineItem(
                    productId = it.productId,
                    name = it.name,
                    unit = it.unit,
                    qty = it.qty,
                    variantInfo = it.variantInfo
                )
            }
            scope.launch {
                BluetoothPrinterManager.printKotTicket(
                    context = context,
                    businessName = biz?.name ?: "Kitchen",
                    orderType = state.cartOrderType.ifBlank { "Dine-In" },
                    tableNumber = if (state.cartOrderType.equals("Dine-In", true)) state.cartTableNumber else "",
                    kotNotes = state.cartKotNotes,
                    items = kotItems,
                    cashierName = state.profile?.displayName.orEmpty(),
                    printer = saved,
                    width = width
                )
                    .onSuccess { viewModel.showBanner("KOT printed on ${saved.name} ($width) — no prices.") }
                    .onFailure { viewModel.showBanner(it.message ?: "KOT print failed.", true) }
            }
        }
    }

    val handleAddProduct: (Product, Boolean, Double, String?) -> Unit = { product, fromScanner, initQty, variantOverride ->
        val exp = expiryMap[product.id]
        when {
            exp != null && exp.daysLeft < 0 -> {
                SoundFxManager.playError(context)
                expiredWarningProduct = product
            }
            profile.showImeiWarranty || product.imeiOrSerial.isNotBlank() -> {
                imeiPromptProduct = product
            }
            else -> {
                val added = viewModel.addToCart(
                    product = product,
                    variantOverride = variantOverride,
                    initialQty = initQty
                )
                if (!added) {
                    SoundFxManager.playError(context)
                } else if (!fromScanner) {
                    SoundFxManager.playAddTick(context)
                }
            }
        }
    }

    val handleUpdateQty: (String, Double) -> Unit = { cartKeyOrId, delta ->
        val item = state.cart.firstOrNull { it.cartKey == cartKeyOrId }
            ?: state.cart.firstOrNull { it.productId == cartKeyOrId }
        if (delta > 0 && item != null && item.qty + delta > item.availableStock && !allowNeg) {
            SoundFxManager.playError(context)
        } else if (delta > 0) {
            SoundFxManager.playAddTick(context)
        } else {
            SoundFxManager.playRemoveTick(context)
        }
        viewModel.updateCartQty(cartKeyOrId, delta)
    }

    // Receipt Success View (Dock hidden)
    if (completedSale != null && biz != null) {
        val saleCustPhone = state.customers.firstOrNull { it.id == completedSale.customerId }?.phone.orEmpty()
        PosReceiptSuccessView(
            business = biz,
            sale = completedSale,
            customerPhone = saleCustPhone,
            onNewSale = {
                showPayment = false
                activeTab = 0
                viewModel.dismissCompletedSale()
            }
        )
        return
    }

    // Payment Checkout View (Dock hidden)
    if (showPayment) {
        BackHandler { showPayment = false }
        PosPaymentView(
            grandTotal = grandTotal,
            customerSelected = state.cartCustomerId.isNotBlank(),
            customerName = state.cartCustomerName,
            busy = state.busy,
            showCustomerTaxId = profile.defaultWholesaleOn || state.cartWholesaleEnabled,
            customerTaxId = state.cartCustomerTaxId,
            onCustomerTaxIdChange = { viewModel.setCartCustomerTaxId(it) },
            orderLabel = orderPrefix,
            onBack = { showPayment = false },
            onSelectCustomerClick = { showCustomerDialog = true },
            onConfirmPayment = { method, received, notes ->
                val finalNotes = listOfNotNull(
                    orderPrefix.takeIf { it.isNotBlank() },
                    notes.trim().takeIf { it.isNotBlank() }
                ).joinToString(" | ")
                viewModel.completeSale(method, received, finalNotes, customerTaxIdOverride = state.cartCustomerTaxId)
            }
        )
        if (showCustomerDialog) {
            CustomerPickerDialog(
                state = state,
                onDismiss = { showCustomerDialog = false },
                onSelect = { id, name ->
                    viewModel.selectCartCustomer(id, name)
                    showCustomerDialog = false
                }
            )
        }
        return
    }

    val categories = remember(state.products) {
        val cats = state.products.filter { it.active && it.category.isNotBlank() }
            .map { it.category.trim() }
            .distinct()
            .sorted()
        listOf("ALL") + cats
    }

    val filteredProducts = remember(state.products, query, selectedCategory, profile.showImeiWarranty) {
        val q = query.trim().lowercase()
        val list = state.products.filter { p ->
            p.active &&
                (selectedCategory == "ALL" || p.category.equals(selectedCategory, ignoreCase = true)) &&
                (q.isEmpty() ||
                    p.name.lowercase().contains(q) ||
                    p.sku.lowercase().contains(q) ||
                    p.barcode.lowercase().contains(q) ||
                    p.variantInfo.lowercase().contains(q) ||
                    p.batchNumber.lowercase().contains(q) ||
                    p.imeiOrSerial.lowercase().contains(q) ||
                    p.category.lowercase().contains(q))
        }
        if (q.isNotEmpty() && profile.showImeiWarranty) {
            list.sortedByDescending { p ->
                when {
                    p.imeiOrSerial.equals(q, ignoreCase = true) -> 3
                    p.imeiOrSerial.lowercase().contains(q) -> 2
                    p.barcode.equals(q, ignoreCase = true) -> 1
                    else -> 0
                }
            }
        } else list
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(
            title = profile.posTitle,
            subtitle = if (orderPrefix.isNotBlank()) "${biz?.name.orEmpty()} • $orderPrefix" else biz?.name,
            badgeText = when {
                profile.showTablesKot -> state.cartOrderType
                state.cartWholesaleEnabled && profile.showWholesaleToggle -> "Wholesale"
                else -> profile.shortLabel
            },
            actions = {
                IconButton(
                    onClick = { showCalculator = true },
                    modifier = Modifier.size(48.dp).testTag("pos_calculator_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Calculate,
                        contentDescription = "Quick calculator",
                        tint = profile.accentColor
                    )
                }
                IconButton(
                    onClick = {
                        val next = !sfxEnabled
                        sfxEnabled = next
                        SoundFxManager.setEnabled(context, next)
                        if (next) SoundFxManager.playAddTick(context)
                    },
                    modifier = Modifier.size(48.dp).testTag("pos_sfx_toggle")
                ) {
                    Icon(
                        imageVector = if (sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = if (sfxEnabled) "Mute sound effects" else "Enable sound effects",
                        tint = if (sfxEnabled) profile.accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.heldBills.isNotEmpty()) {
                    TextButton(
                        onClick = { showHeldBillsDialog = true },
                        modifier = Modifier.height(48.dp).testTag("pos_held_bills_button")
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = profile.heldListLabel, tint = profile.accentColor, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${profile.heldListLabel} (${state.heldBills.size})", color = profile.accentColor)
                    }
                }
            }
        )

        val bottomDockPad = LocalBottomDockPadding.current
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val isTablet = maxWidth >= 600.dp
            if (isTablet) {
                PosTabletSplitLayout(
                    state = state,
                    business = biz,
                    profile = profile,
                    expiryDaysMap = expiryDaysMap,
                    occupiedTables = occupiedTables,
                    query = query,
                    onQueryChange = { query = it },
                    categories = categories,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    filteredProducts = filteredProducts,
                    subtotal = subtotal,
                    taxAmount = taxAmount,
                    grandTotal = grandTotal,
                    totalItemCount = totalItemCount,
                    onAddProduct = { handleAddProduct(it, false, 1.0, null) },
                    onQuickAddQty = { prod, qty -> handleAddProduct(prod, false, qty, null) },
                    onSelectVariant = { prod, variant -> handleAddProduct(prod, false, 1.0, variant) },
                    onUpdateQty = { key, delta -> handleUpdateQty(key, delta) },
                    onSetQty = { key, qty -> viewModel.setCartItemQty(key, qty) },
                    onToggleItemWholesale = { viewModel.toggleItemWholesale(it) },
                    onToggleCartWholesale = { viewModel.toggleCartWholesale(it) },
                    onSelectOrderType = { viewModel.setCartOrderType(it) },
                    onSelectTable = { viewModel.setCartTableNumber(it) },
                    onKotNotesChange = { viewModel.setCartKotNotes(it) },
                    onPrintKot = printCurrentKot,
                    onShowCustomerDialog = { showCustomerDialog = true },
                    onShowHoldDialog = { showHoldDialog = true },
                    onShowDiscountDialog = { showDiscountDialog = true },
                    onClearCart = {
                        if (state.cart.isNotEmpty()) showClearCartConfirm = true
                    },
                    onCashExact = {
                        val note = if (orderPrefix.isNotBlank()) "$orderPrefix | Cash Exact" else "Cash Exact"
                        viewModel.completeSale("CASH", grandTotal, note, customerTaxIdOverride = state.cartCustomerTaxId)
                    },
                    onPayClick = { showPayment = true },
                    onScanClick = { showScanner = true },
                    onEditCartItemQty = { editingCartItem = it }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Compact Search + Customer + Mode Controls
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(profile.posSearchHint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showScanner = true },
                                    modifier = Modifier.size(48.dp).testTag("pos_scan_button")
                                ) {
                                    Icon(
                                        Icons.Filled.QrCodeScanner,
                                        contentDescription = "Scan barcode or IMEI",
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
                                    .height(48.dp)
                                    .clickable { showCustomerDialog = true }
                                    .testTag("pos_customer_picker")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.Person, contentDescription = null, tint = profile.accentColor, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = state.cartCustomerName,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            if (profile.showWholesaleToggle) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(AppRadii.chip))
                                        .clickable { viewModel.toggleCartWholesale(!state.cartWholesaleEnabled) }
                                        .padding(end = 4.dp)
                                        .testTag("pos_wholesale_toggle")
                                ) {
                                    Checkbox(
                                        checked = state.cartWholesaleEnabled,
                                        onCheckedChange = { viewModel.toggleCartWholesale(it) },
                                        colors = CheckboxDefaults.colors(checkedColor = profile.accentColor)
                                    )
                                    Text("Wholesale", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (profile.showTablesKot) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf("Dine-In", "Takeaway", "Delivery")) { mode ->
                                        val selected = state.cartOrderType.equals(mode, true)
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.setCartOrderType(mode) },
                                            label = { Text(mode, maxLines = 1) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = profile.accentColor,
                                                selectedLabelColor = Color.White
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("pos_order_mode_${mode.lowercase().replace("-", "_")}")
                                        )
                                    }
                                }
                                if (state.cartOrderType.equals("Dine-In", true)) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items((1..12).map { "T$it" }) { tbl ->
                                            val selected = state.cartTableNumber.equals(tbl, true)
                                            val occupied = tbl.uppercase() in occupiedTables
                                            FilterChip(
                                                selected = selected,
                                                onClick = { viewModel.setCartTableNumber(tbl) },
                                                leadingIcon = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(if (occupied) WarningAmber else SuccessGreen)
                                                    )
                                                },
                                                label = { Text(if (occupied) "$tbl · Busy" else tbl, maxLines = 1) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = profile.softBg,
                                                    selectedLabelColor = profile.accentColor
                                                ),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("pos_table_$tbl")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (categories.size > 1) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(categories) { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(if (cat == "ALL") "All" else cat) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                }
                            }
                        }

                        // Segmented Tabs: Items | Bill (n)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(AppRadii.button))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("${profile.navItemsLabel} (${filteredProducts.size})", "${profile.billTabLabel} (${formatQty(totalItemCount)})").forEachIndexed { idx, label ->
                                val selected = activeTab == idx
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { activeTab = idx }
                                        .testTag(if (idx == 0) "pos_tab_items" else "pos_tab_bill")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) profile.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            modifier = if (idx == 1) {
                                                Modifier.graphicsLayer {
                                                    scaleX = billBadgeScale
                                                    scaleY = billBadgeScale
                                                }
                                            } else Modifier
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Body Content: 2-column compact product grid OR Bill line items
                    AnimatedContent(
                        targetState = activeTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                        label = "pos_tab_transition",
                        modifier = Modifier.weight(1f)
                    ) { tab ->
                        if (tab == 0) {
                            if (filteredProducts.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Filled.PointOfSale,
                                        title = "No products found",
                                        subtitle = if (query.isBlank()) "Add products in the Products tab to start billing." else "Try another search keyword, SKU, or IMEI."
                                    )
                                }
                            } else {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    contentPadding = PaddingValues(
                                        start = 12.dp,
                                        end = 12.dp,
                                        top = 12.dp,
                                        bottom = 16.dp + bottomDockPad + if (state.cart.isNotEmpty()) 76.dp else 0.dp
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(filteredProducts, key = { it.id }) { product ->
                                        val matching = state.cart.filter { it.productId == product.id }
                                        val inCartQty = matching.sumOf { it.qty }
                                        val firstKey = matching.firstOrNull()?.cartKey ?: product.id
                                        PosProductGridCard(
                                            product = product,
                                            profile = profile,
                                            wholesaleMode = state.cartWholesaleEnabled && profile.showWholesaleToggle,
                                            expiryDaysLeft = expiryDaysMap[product.id],
                                            inCartQty = inCartQty,
                                            onAdd = { handleAddProduct(product, false, 1.0, null) },
                                            onQuickAddQty = { qty -> handleAddProduct(product, false, qty, null) },
                                            onSelectVariant = { v -> handleAddProduct(product, false, 1.0, v) },
                                            onInc = { handleUpdateQty(firstKey, 1.0) },
                                            onDec = { handleUpdateQty(firstKey, -1.0) }
                                        )
                                    }
                                }
                            }
                        } else {
                            if (state.cart.isEmpty()) {
                                Box(Modifier.padding(16.dp)) {
                                    EmptyStateCard(
                                        icon = Icons.Filled.PointOfSale,
                                        title = "Your bill is empty",
                                        subtitle = "Tap any item or scan a barcode to start billing.",
                                        actionLabel = "Browse Items",
                                        onAction = { activeTab = 0 }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(
                                        start = 12.dp,
                                        end = 12.dp,
                                        top = 12.dp,
                                        bottom = 16.dp + bottomDockPad + if (state.cart.isNotEmpty()) 76.dp else 0.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(state.cart, key = { it.cartKey }) { item ->
                                        PosCartLineRow(
                                            item = item,
                                            profile = profile,
                                            onToggleWholesale = { viewModel.toggleItemWholesale(item.cartKey) },
                                            onInc = { handleUpdateQty(item.cartKey, 1.0) },
                                            onDec = { handleUpdateQty(item.cartKey, -1.0) },
                                            onSetQty = { q -> viewModel.setCartItemQty(item.cartKey, q) },
                                            onEditQty = { editingCartItem = item }
                                        )
                                    }

                                    if (profile.showTablesKot) {
                                        item {
                                            OutlinedTextField(
                                                value = state.cartKotNotes,
                                                onValueChange = { viewModel.setCartKotNotes(it) },
                                                label = { Text("KOT / Kitchen Notes") },
                                                placeholder = { Text("e.g. Less spicy, extra cheese...") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(AppRadii.button),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("pos_kot_notes_input")
                                            )
                                        }
                                    }

                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(AppRadii.card),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                SummaryLine("Subtotal", formatPkr(subtotal))
                                                if (state.cartDiscount > 0.0) {
                                                    SummaryLine("Discount", "-${formatPkr(state.cartDiscount)}", profile.accentColor)
                                                }
                                                if (biz?.taxEnabled == true) {
                                                    SummaryLine("Tax (${biz.taxRatePercent}%)", formatPkr(taxAmount))
                                                }
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                                SummaryLine("Grand Total", formatPkr(grandTotal), profile.accentColor, bold = true)
                                            }
                                        }
                                    }
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showHoldDialog = true },
                                                shape = RoundedCornerShape(AppRadii.chip),
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("pos_hold_button")
                                            ) {
                                                Icon(Icons.Filled.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(profile.holdActionLabel, maxLines = 1)
                                            }
                                            if (profile.showTablesKot) {
                                                OutlinedButton(
                                                    onClick = printCurrentKot,
                                                    shape = RoundedCornerShape(AppRadii.chip),
                                                    modifier = Modifier.weight(1f).height(48.dp).testTag("pos_print_kot_button")
                                                ) {
                                                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("KOT", maxLines = 1)
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { showDiscountDialog = true },
                                                shape = RoundedCornerShape(AppRadii.chip),
                                                modifier = Modifier.weight(1f).height(48.dp).testTag("pos_discount_button")
                                            ) {
                                                Icon(Icons.Filled.Discount, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(if (state.cartDiscount > 0) "Disc" else "Disc.", maxLines = 1)
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (state.cart.isNotEmpty()) showClearCartConfirm = true
                                                },
                                                modifier = Modifier.size(48.dp).testTag("pos_clear_cart_button")
                                            ) {
                                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear bill", tint = ErrorRed)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sticky Floating Mini Cart Pill above FloatingGlassDock
                    if (state.cart.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(AppRadii.dock),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.35f)),
                            shadowElevation = AppElevation.dock,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 12.dp,
                                    end = 12.dp,
                                    bottom = bottomDockPad + 6.dp
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeTab = if (activeTab == 0) 1 else 0 }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = profile.accentColor,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.ShoppingCart,
                                            contentDescription = "Active cart",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${formatQty(totalItemCount)} items • ${if (activeTab == 0) "View bill" else "Add more"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = formatPkr(grandTotal),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = profile.accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = { showPayment = true },
                                    enabled = !state.busy,
                                    shape = RoundedCornerShape(AppRadii.button),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = profile.accentColor,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .graphicsLayer {
                                            scaleX = payButtonScale
                                            scaleY = payButtonScale
                                        }
                                        .testTag("pos_pay_button")
                                ) {
                                    Text("Checkout", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCalculator) {
        com.example.ui.components.QuickCalculatorOverlayDialog(
            accentColor = profile.accentColor,
            onDismiss = { showCalculator = false }
        )
    }

    if (showClearCartConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCartConfirm = false },
            title = { Text("Clear Current Bill?") },
            text = { Text("This will remove all ${formatQty(totalItemCount)} items (${formatPkr(grandTotal)}) from the active bill.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                    onClick = {
                        SoundFxManager.playRemoveTick(context)
                        viewModel.clearCart()
                        showClearCartConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_clear_cart_button")
                ) { Text("Clear Bill") }
            },
            dismissButton = {
                TextButton(onClick = { showClearCartConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showCustomerDialog) {
        CustomerPickerDialog(
            state = state,
            onDismiss = { showCustomerDialog = false },
            onSelect = { id, name ->
                viewModel.selectCartCustomer(id, name)
                showCustomerDialog = false
            }
        )
    }
    if (showDiscountDialog) {
        var discText by remember { mutableStateOf(if (state.cartDiscount > 0) state.cartDiscount.toInt().toString() else "") }
        AlertDialog(
            onDismissRequest = { showDiscountDialog = false },
            title = { Text("Bill Discount (PKR)") },
            text = {
                OutlinedTextField(
                    value = discText,
                    onValueChange = { discText = it },
                    label = { Text("Discount amount") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.setCartDiscount(discText.toDoubleOrNull() ?: 0.0)
                    showDiscountDialog = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showDiscountDialog = false }) { Text("Cancel") } }
        )
    }
    if (showHoldDialog) {
        val defaultHoldLabel = when {
            orderPrefix.isNotBlank() -> orderPrefix
            state.cartCustomerName.isNotBlank() -> state.cartCustomerName
            else -> profile.holdActionLabel
        }
        var label by remember(defaultHoldLabel) { mutableStateOf(defaultHoldLabel) }
        AlertDialog(
            onDismissRequest = { showHoldDialog = false },
            title = { Text(profile.holdDialogTitle) },
            text = {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(if (profile.showTablesKot) "Table / Order label" else "Bill label / Customer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.holdCurrentBill(label.ifBlank { defaultHoldLabel })
                        showHoldDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = profile.accentColor, contentColor = Color.White)
                ) { Text(profile.holdActionLabel) }
            },
            dismissButton = { TextButton(onClick = { showHoldDialog = false }) { Text("Cancel") } }
        )
    }
    if (showHeldBillsDialog) {
        HeldBillsDialog(
            heldBills = state.heldBills,
            onDismiss = { showHeldBillsDialog = false },
            onDelete = { viewModel.deleteHeldBill(it) },
            onResume = { bill ->
                showHeldBillsDialog = false
                if (state.cart.isNotEmpty()) {
                    pendingResumeBill = bill
                } else {
                    viewModel.resumeHeldBill(bill)
                    activeTab = 1
                }
            }
        )
    }

    pendingResumeBill?.let { billToResume ->
        AlertDialog(
            onDismissRequest = { pendingResumeBill = null },
            title = { Text("Current Bill Has Items") },
            text = {
                Text(
                    "Do you want to hold your current bill (${state.cart.size} items) before resuming \"${billToResume.label}\", or replace it?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                    onClick = {
                        viewModel.holdCurrentAndResumeBill(state.cartCustomerName.ifBlank { "Parked Bill" }, billToResume)
                        pendingResumeBill = null
                        activeTab = 1
                    }
                ) { Text("Hold Current & Resume") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        viewModel.resumeHeldBill(billToResume)
                        pendingResumeBill = null
                        activeTab = 1
                    }) { Text("Replace", color = ErrorRed) }
                    TextButton(onClick = { pendingResumeBill = null }) { Text("Cancel") }
                }
            }
        )
    }

    // Pharmacy / Expired Batch Guard — strictly gated to OWNER / MANAGER for override
    expiredWarningProduct?.let { prod ->
        val canOverride = state.isOwnerOrManager
        AlertDialog(
            onDismissRequest = { expiredWarningProduct = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = ErrorRed)
                    Text(if (canOverride) "Expired Batch Warning" else "Expired Batch Blocked")
                }
            },
            text = {
                Text(
                    "${prod.name} expired on ${prod.expiryDate}" +
                        (if (prod.batchNumber.isNotBlank()) " (Batch ${prod.batchNumber})" else "") +
                        if (canOverride) ". As Owner/Manager, do you want to override and add it?"
                        else ". Cashiers cannot sell expired batches. Please ask an Owner or Manager to override.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                if (canOverride) {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                        onClick = {
                            viewModel.addToCart(prod)
                            expiredWarningProduct = null
                        },
                        modifier = Modifier.testTag("expired_batch_override_button")
                    ) { Text("Override & Add") }
                } else {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = DarkTeal, contentColor = Color.White),
                        onClick = { expiredWarningProduct = null }
                    ) { Text("Close") }
                }
            },
            dismissButton = {
                if (canOverride) {
                    TextButton(onClick = { expiredWarningProduct = null }) { Text("Cancel") }
                }
            }
        )
    }

    imeiPromptProduct?.let { prod ->
        ImeiWarrantyDialog(
            product = prod,
            existingWarranties = state.warrantyRecords,
            currentCart = state.cart,
            accentColor = profile.accentColor,
            onDismiss = { imeiPromptProduct = null },
            onConfirm = { imei, months ->
                val ok = viewModel.addToCart(
                    product = prod,
                    imeiOverride = imei,
                    warrantyMonthsOverride = months
                )
                if (ok) SoundFxManager.playAddTick(context) else SoundFxManager.playError(context)
                imeiPromptProduct = null
            }
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Scan to Bill",
            subtitle = "Point camera at barcode, QR, or device IMEI",
            allowBatchMode = true,
            onDismiss = { showScanner = false },
            onBarcodeScanned = { code, isBatch ->
                val matched = state.products.firstOrNull {
                    it.active && (
                        it.barcode.equals(code, ignoreCase = true) ||
                            it.sku.equals(code, ignoreCase = true) ||
                            it.imeiOrSerial.equals(code, ignoreCase = true)
                        )
                }
                if (matched != null) {
                    handleAddProduct(matched, true, 1.0, null)
                    if (!isBatch) {
                        showScanner = false
                    }
                } else {
                    SoundFxManager.playError(context)
                    showScanner = false
                    unknownBarcode = code
                }
            }
        )
    }

    if (showKotPrinterDialog) {
        BluetoothPrinterPickerDialog(
            businessName = biz?.name ?: "Kitchen",
            onDismiss = { showKotPrinterDialog = false },
            onPrinterSelected = { printer, width ->
                val kotItems = state.cart.map {
                    SaleLineItem(productId = it.productId, name = it.name, unit = it.unit, qty = it.qty, variantInfo = it.variantInfo)
                }
                scope.launch {
                    BluetoothPrinterManager.printKotTicket(
                        context = context,
                        businessName = biz?.name ?: "Kitchen",
                        orderType = state.cartOrderType.ifBlank { "Dine-In" },
                        tableNumber = if (state.cartOrderType.equals("Dine-In", true)) state.cartTableNumber else "",
                        kotNotes = state.cartKotNotes,
                        items = kotItems,
                        cashierName = state.profile?.displayName.orEmpty(),
                        printer = printer,
                        width = width
                    )
                        .onSuccess { viewModel.showBanner("KOT printed on ${printer.name} ($width) — no prices.") }
                        .onFailure { viewModel.showBanner(it.message ?: "KOT print failed.", true) }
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
                    Text("No active product matched this barcode:", style = MaterialTheme.typography.bodyMedium)
                    Surface(shape = RoundedCornerShape(10.dp), color = LightTeal, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = code,
                            style = MonoCodeStyle,
                            color = PrimaryTeal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Text(
                        "You can add it as a new product right now or search manually.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        unknownBarcode = null
                        quickCreateBarcode = code
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                    modifier = Modifier.testTag("pos_unknown_add_product_button")
                ) { Text("Add Product") }
            },
            dismissButton = {
                TextButton(onClick = {
                    query = code
                    unknownBarcode = null
                }) { Text("Search") }
            }
        )
    }

    if (quickCreateBarcode != null && biz != null) {
        val codeToCreate = quickCreateBarcode.orEmpty()
        ProductEditorDialog(
            business = biz,
            existing = null,
            busy = state.busy,
            initialBarcode = codeToCreate,
            onDismiss = { quickCreateBarcode = null },
            onSave = { name, sku, barcode, category, unit, cost, retail, ws, stock, minStock, variant, batch, expiry, imei ->
                viewModel.saveProduct(
                    existingId = null, name = name, sku = sku, barcode = barcode,
                    category = category, unit = unit, purchasePrice = cost, retailPrice = retail,
                    wholesalePrice = ws, openingStock = stock, minStock = minStock,
                    variantInfo = variant, batchNumber = batch, expiryDate = expiry, imeiOrSerial = imei,
                    onDone = {
                        SoundFxManager.playAddTick(context)
                        quickCreateBarcode = null
                    }
                )
            }
        )
    }

    editingCartItem?.let { item ->
        EditCartQtyDialog(
            item = item,
            allowNegativeStock = allowNeg,
            isWeightMode = profile.showWeightChips,
            isWholesaleMode = profile.defaultWholesaleOn || state.cartWholesaleEnabled,
            accentColor = profile.accentColor,
            onDismiss = { editingCartItem = null },
            onSave = { newQty ->
                if (newQty <= 0.0) SoundFxManager.playRemoveTick(context) else SoundFxManager.playAddTick(context)
                viewModel.setCartItemQty(item.cartKey, newQty)
                editingCartItem = null
            }
        )
    }
}

@Composable
private fun EditCartQtyDialog(
    item: CartItem,
    allowNegativeStock: Boolean,
    isWeightMode: Boolean = false,
    isWholesaleMode: Boolean = false,
    accentColor: Color = PrimaryTeal,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var qtyText by remember(item.cartKey) { mutableStateOf(formatQty(item.qty)) }
    val parsed = qtyText.toDoubleOrNull() ?: 0.0
    val weightUnit = isWeightBasedUnit(item.unit)
    val quickValues = when {
        isWeightMode && weightUnit -> listOf(0.25, 0.5, 1.0, 2.0, 5.0, 10.0)
        isWholesaleMode -> listOf(1.0, 5.0, 10.0, 20.0, 50.0, 100.0)
        else -> listOf(0.5, 1.0, 2.0, 5.0, 10.0, 20.0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    isWeightMode && weightUnit -> "Enter Weight (${item.unit})"
                    isWholesaleMode -> "Bulk Quantity (${item.unit})"
                    else -> "Edit Quantity"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${formatPkr(item.activePrice)} / ${item.unit}" +
                        if (!allowNegativeStock) " • Stock: ${formatQty(item.availableStock)}" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Quantity (${item.unit})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pos_edit_qty_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickValues) { v ->
                        val chipLabel = if (isWeightMode && weightUnit) formatWeightChipLabel(item.unit, v) else formatQty(v)
                        FilterChip(
                            selected = parsed == v,
                            onClick = { qtyText = formatQty(v) },
                            label = { Text(chipLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
                if (parsed > 0.0) {
                    Surface(shape = RoundedCornerShape(10.dp), color = LightTeal, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Line Total", style = MaterialTheme.typography.labelMedium, color = PrimaryTeal)
                            Text(
                                formatPkr(parsed * item.activePrice),
                                style = MaterialTheme.typography.labelLarge,
                                color = PrimaryTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsed.coerceAtLeast(0.0)) },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                modifier = Modifier.testTag("pos_edit_qty_save")
            ) { Text(if (parsed <= 0.0) "Remove" else "Update") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { onSave(0.0) },
                    colors = ButtonDefaults.textButtonColors(contentColor = ErrorRed)
                ) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
internal fun SummaryLine(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = if (bold) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            color = valueColor,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
private fun CustomerPickerDialog(
    state: AppUiState,
    onDismiss: () -> Unit,
    onSelect: (id: String, name: String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Customer") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = LightTeal,
                        modifier = Modifier.fillMaxWidth().clickable { onSelect("", "Walk-in Customer") }
                    ) {
                        Text(
                            text = "Walk-in Customer (Cash Sale)",
                            style = MaterialTheme.typography.titleMedium,
                            color = PrimaryTeal,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                items(state.customers, key = { it.id }) { c ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(c.id, c.name) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                if (c.phone.isNotBlank()) {
                                    Text(c.phone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                text = formatPkr(c.currentBalance),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (c.currentBalance > 0) MaterialTheme.colorScheme.error else SuccessGreen
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun HeldBillsDialog(
    heldBills: List<HeldBill>,
    onDismiss: () -> Unit,
    onDelete: (HeldBill) -> Unit,
    onResume: (HeldBill) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Parked / Held Bills (${heldBills.size})") },
        text = {
            if (heldBills.isEmpty()) {
                Text("No parked bills right now.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(heldBills, key = { it.id }) { bill ->
                        val total = bill.items.sumOf { it.lineTotal }
                        val preview = bill.items.take(2).joinToString(", ") { "${formatQty(it.qty)}x ${it.name}" }
                        val orderTag = listOfNotNull(
                            bill.orderType.takeIf { it.isNotBlank() },
                            bill.tableNumber.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onResume(bill) }
                                .testTag("held_bill_card_${bill.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(bill.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        listOfNotNull(
                                            orderTag.takeIf { it.isNotBlank() },
                                            "${bill.items.size} items",
                                            bill.customerName,
                                            formatTimestampTime(bill.createdAt?.toDate())
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (preview.isNotBlank()) {
                                        Text(preview, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(formatPkr(total), style = MaterialTheme.typography.titleMedium, color = PrimaryTeal, fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = { onDelete(bill) },
                                    modifier = Modifier.size(48.dp).testTag("delete_held_bill_${bill.id}")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Discard held bill", tint = ErrorRed)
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
