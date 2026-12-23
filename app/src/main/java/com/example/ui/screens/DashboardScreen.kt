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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.platform.LocalContext
import com.example.core.BluetoothPrinterManager
import com.example.core.IndustryProfiles
import com.example.core.rememberIsOnline
import com.example.ui.components.BluetoothPrinterPickerDialog
import com.example.ui.components.SyncStatusPill
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.currentMonthKey
import com.example.core.formatPkr
import com.example.core.formatTimestampTime
import com.example.core.greetingByTime
import com.example.core.last7DayKeys
import com.example.core.todayDayKey
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.example.ui.components.AlertsCenterDialog
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.components.computeExpiryAlerts
import com.example.ui.state.AppScreen
import com.example.ui.state.AppUiState
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: AppUiState,
    onNavigate: (AppScreen) -> Unit,
    onSmartReorder: (() -> Unit)? = null,
    onDismissAnnouncement: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val biz = state.activeBusiness
    val profile = remember(biz?.businessType) { IndustryProfiles.forBusiness(biz) }
    val isOnline by rememberIsOnline()
    val today = remember { todayDayKey() }
    val month = remember { currentMonthKey() }
    var chartMode by remember { mutableStateOf("7D") } // 7D | MONTH
    var selectedChartIdx by remember { mutableStateOf<Int?>(null) }
    var showAlertsDialog by remember { mutableStateOf(false) }
    var showPrinterDialog by remember { mutableStateOf(false) }
    var printerRefreshKey by remember { mutableStateOf(0) }
    val savedPrinter = remember(printerRefreshKey, showPrinterDialog) { BluetoothPrinterManager.getSavedPrinter(context) }

    val todaySales = remember(state.sales, today) {
        state.sales.filter { it.dayKey == today && it.paymentStatus != "CANCELLED" }
    }
    val todayNetSales = remember(todaySales) {
        todaySales.sumOf { (it.grandTotal - it.returnedAmount).coerceAtLeast(0.0) }
    }
    val todayGrossProfit = remember(todaySales) { todaySales.sumOf { it.grossProfit } }
    val todayExpenses = remember(state.expenses, today) {
        state.expenses.filter { it.dayKey == today }.sumOf { it.amount }
    }

    val receivables = remember(state.customers) {
        state.customers.sumOf { it.currentBalance.coerceAtLeast(0.0) }
    }
    val payables = remember(state.suppliers) {
        state.suppliers.sumOf { it.currentBalance.coerceAtLeast(0.0) }
    }
    val cashAndBank = remember(state.accounts, state.sales, state.expenses) {
        if (state.accounts.isNotEmpty()) state.accounts.sumOf { it.balance }
        else {
            val paidIn = state.sales.sumOf { it.paidAmount }
            val expOut = state.expenses.sumOf { it.amount }
            (paidIn - expOut).coerceAtLeast(0.0)
        }
    }

    val lowStock = remember(state.products) {
        state.products.filter { it.stockQty > 0 && it.stockQty <= it.minStock }
    }
    val outOfStock = remember(state.products) {
        state.products.filter { it.stockQty <= 0 }
    }
    val expiryAlerts = remember(state.products) {
        computeExpiryAlerts(state.products, horizonDays = 60)
    }
    val dueCustomers = remember(state.customers) {
        state.customers.filter { it.currentBalance > 0.0 }
    }
    val dueRecurringBills = remember(state.recurringBills, month) {
        val weekFmt = SimpleDateFormat("yyyy-'W'ww", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Karachi") }
        val weekKey = weekFmt.format(Date())
        state.recurringBills.filter { bill ->
            if (!bill.active) return@filter false
            val period = if (bill.frequency == "WEEKLY") weekKey else month
            bill.lastPaidPeriod != period
        }
    }
    val expiryDaysLeft = remember(biz?.subscriptionEndsAt, biz?.trialEndsAt, biz?.subscriptionStatus) {
        biz?.let { adminExpiryDaysLeft(it) }
    }

    val chartPoints = remember(state.sales, chartMode, month) {
        if (chartMode == "7D") {
            last7DayKeys().map { (key, label) ->
                val sum = state.sales.filter { it.dayKey == key }
                    .sumOf { (it.grandTotal - it.returnedAmount).coerceAtLeast(0.0) }
                label to sum
            }
        } else {
            val monthSales = state.sales.filter { it.monthKey == month }
            listOf("W1" to 1..7, "W2" to 8..14, "W3" to 15..21, "W4" to 22..31).map { (label, range) ->
                val sum = monthSales.filter {
                    val day = it.dayKey.takeLast(2).toIntOrNull() ?: 0
                    day in range
                }.sumOf { (it.grandTotal - it.returnedAmount).coerceAtLeast(0.0) }
                label to sum
            }
        }
    }
    val maxChartVal = remember(chartPoints) { (chartPoints.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0) }
    val chartTotal = remember(chartPoints) { chartPoints.sumOf { it.second } }

    val ownerInitials = remember(state.profile?.displayName, biz?.name) {
        val base = state.profile?.displayName?.ifBlank { biz?.name.orEmpty() } ?: "AT"
        base.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "AT" }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Header Bar
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = greetingByTime(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = biz?.name ?: "AT POS TRADER",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(AppRadii.pill),
                                color = profile.accentColor.copy(alpha = 0.12f),
                                modifier = if (state.isOwnerOrManager) {
                                    Modifier.clickable { onNavigate(AppScreen.StaffSettings) }
                                } else Modifier
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(SuccessGreen)
                                    )
                                    Icon(
                                        imageVector = profile.icon,
                                        contentDescription = profile.modeBadge,
                                        tint = profile.accentColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = profile.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = profile.accentColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = { showPrinterDialog = true },
                            modifier = Modifier.size(48.dp).testTag("dashboard_printer_status_button")
                        ) {
                            Icon(
                                imageVector = if (savedPrinter != null) Icons.Filled.Bluetooth else Icons.Filled.BluetoothDisabled,
                                contentDescription = if (savedPrinter != null) "Printer connected: ${savedPrinter.name}" else "Connect thermal printer",
                                tint = if (savedPrinter != null) SuccessGreen else WarningAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        val shiftState by com.example.core.ShiftLockManager.state.collectAsStateWithLifecycle()
                        if (shiftState.pinEnabled) {
                            IconButton(
                                onClick = { com.example.core.ShiftLockManager.lockCounter() },
                                modifier = Modifier.size(48.dp).testTag("dashboard_lock_counter_button")
                            ) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = "Lock counter shift",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = profile.heroStart,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { onNavigate(AppScreen.BusinessPicker) }
                                .testTag("dashboard_profile_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = ownerInitials,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SyncStatusPill(isOnline = isOnline, queuedCount = 0)
                    if (savedPrinter == null) {
                        Text(
                            text = "Tap to pair printer",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber,
                            modifier = Modifier
                                .clip(RoundedCornerShape(AppRadii.pill))
                                .clickable { showPrinterDialog = true }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    } else {
                        Text(
                            text = savedPrinter.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val bottomDockPad = LocalBottomDockPadding.current
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(
                    start = AppSpacing.lg,
                    end = AppSpacing.lg,
                    top = AppSpacing.lg,
                    bottom = AppSpacing.lg + bottomDockPad
                ),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
            ) {
                // Live Super Admin Broadcast Banner
                val cfg = state.platformConfig
                val annKey = "${cfg.announcementTitle}|${cfg.announcementMessage}|${cfg.updatedAt?.seconds ?: 0L}"
                if (cfg.announcementEnabled && cfg.announcementMessage.isNotBlank() && state.dismissedAnnouncementKey != annKey) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AnnouncementPreviewCard(
                                title = cfg.announcementTitle.ifBlank { "AT POS TRADER Notice" },
                                message = cfg.announcementMessage,
                                type = cfg.announcementType
                            )
                            if (onDismissAnnouncement != null) {
                                IconButton(
                                    onClick = { onDismissAnnouncement(annKey) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .testTag("dashboard_dismiss_announcement")
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Dismiss announcement",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // #3 App Update Alert Banner
                if (cfg.minVersionCode > BuildConfig.VERSION_CODE.toLong()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarningContainer,
                            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("dashboard_update_banner")
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(22.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("App Update Available", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = WarningAmber)
                                    Text(
                                        cfg.updateMessage.ifBlank { "A newer version of AT POS TRADER is available. Please update for the latest features." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // #2 Auto Renewal Warning Banner
                val isExpired = biz?.subscriptionStatus == "EXPIRED" || (expiryDaysLeft != null && expiryDaysLeft < 0)
                val isExpiringSoon = expiryDaysLeft != null && expiryDaysLeft in 0..3
                if (biz != null && (isExpired || isExpiringSoon)) {
                    item {
                        val accent = if (isExpired) ErrorRed else WarningAmber
                        val bg = if (isExpired) ErrorContainer else WarningContainer
                        val headline = when {
                            isExpired -> "Plan Expired — Renew Now"
                            expiryDaysLeft == 0 -> "Plan Expires Today!"
                            else -> "Plan Expires in $expiryDaysLeft Day${if (expiryDaysLeft == 1) "" else "s"}"
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("dashboard_renewal_banner")
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(headline, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent)
                                    Text(
                                        "${biz.planId} (${biz.subscriptionStatus}) • Keep uninterrupted billing & Khata access.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Button(
                                    onClick = { onNavigate(AppScreen.Subscription) },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("dashboard_renew_button")
                                ) {
                                    Text("Renew", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Calm Commercial Hero Card (Surface + hairline border + subtle mode accent strip)
                item {
                    Surface(
                        shape = RoundedCornerShape(AppRadii.sheet),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .background(profile.accentColor)
                            )
                            Column(
                                modifier = Modifier.padding(AppSpacing.xl),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (profile.showTablesKot) "Today's Orders" else "Today's Net Sales",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(AppRadii.pill),
                                                color = profile.accentColor.copy(alpha = 0.12f)
                                            ) {
                                                Text(
                                                    text = biz?.planId ?: "STARTER",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = profile.accentColor,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = formatPkr(todayNetSales),
                                            style = MaterialTheme.typography.displayLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (profile.showTablesKot) {
                                                "${todaySales.size} orders today • ${state.heldBills.size} open"
                                            } else {
                                                "${todaySales.size} bills today • ${profile.modeBadge}"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (state.isOwnerOrManager) {
                                        Surface(
                                            shape = RoundedCornerShape(AppRadii.button),
                                            color = SuccessGreen.copy(alpha = 0.12f),
                                            border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.25f))
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                horizontalAlignment = Alignment.End
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Filled.TrendingUp,
                                                        contentDescription = null,
                                                        tint = SuccessGreen,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = "Gross Profit",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Text(
                                                    text = formatPkr(todayGrossProfit),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = SuccessGreen
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (!profile.showKhataFocus) {
                                        HeroStatItem(
                                            label = profile.heldListLabel,
                                            value = "${state.heldBills.size} active",
                                            valueColor = WarningAmber,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onNavigate(AppScreen.Pos) }
                                        )
                                        HeroStatItem(
                                            label = "Today Expenses",
                                            value = formatPkr(todayExpenses),
                                            valueColor = ErrorRed,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onNavigate(AppScreen.Expenses) }
                                        )
                                        HeroStatItem(
                                            label = "Cash & Bank",
                                            value = formatPkr(cashAndBank),
                                            valueColor = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onNavigate(AppScreen.Expenses) }
                                        )
                                    } else {
                                        HeroStatItem(
                                            label = "You'll Get",
                                            value = formatPkr(receivables),
                                            valueColor = SuccessGreen,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onNavigate(AppScreen.Khata) }
                                        )
                                        HeroStatItem(
                                            label = "You'll Give",
                                            value = formatPkr(payables),
                                            valueColor = ErrorRed,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onNavigate(AppScreen.Khata) }
                                        )
                                        HeroStatItem(
                                            label = "Cash & Bank",
                                            value = formatPkr(cashAndBank),
                                            valueColor = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onNavigate(AppScreen.Expenses) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Prominent Near-Expiry & Low-Stock Warning Card for Grocery / Bakery / Pharmacy
                val expiredCount = expiryAlerts.count { it.daysLeft < 0 }
                val nearExpiryCount = expiryAlerts.count { it.daysLeft >= 0 }
                val stockWarnCount = lowStock.size + outOfStock.size
                if (profile.showExpiryFocus && (expiryAlerts.isNotEmpty() || stockWarnCount > 0)) {
                    item {
                        val isCritical = expiredCount > 0 || outOfStock.isNotEmpty()
                        val accent = if (isCritical) ErrorRed else WarningAmber
                        val bg = if (isCritical) ErrorContainer else WarningContainer
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAlertsDialog = true }
                                .testTag("dashboard_expiry_stock_alert_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (expiredCount > 0) "Expiry & Stock Action Required" else "Near-Expiry & Low-Stock Alert",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            expiredCount.takeIf { it > 0 }?.let { "$it expired" },
                                            nearExpiryCount.takeIf { it > 0 }?.let { "$it expiring soon" },
                                            outOfStock.size.takeIf { it > 0 }?.let { "$it out of stock" },
                                            lowStock.size.takeIf { it > 0 }?.let { "$it low stock" }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text("Review", style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // 4x2 Quick Action Grid (Tailored per Business Mode)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Quick Actions",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = profile.modeBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = profile.accentColor,
                                fontWeight = FontWeight.SemiBold,
                                modifier = if (state.isOwnerOrManager) {
                                    Modifier.clickable { onNavigate(AppScreen.StaffSettings) }
                                } else Modifier
                            )
                        }
                        val softAccent = profile.accentColor.copy(alpha = 0.12f)
                        val softNeutral = MaterialTheme.colorScheme.surfaceContainerLow
                        val softSuccess = SuccessGreen.copy(alpha = 0.12f)
                        val softWarning = WarningAmber.copy(alpha = 0.12f)
                        val softError = ErrorRed.copy(alpha = 0.12f)
                        val softInfo = InfoIndigo.copy(alpha = 0.12f)
                        when {
                            profile.showTablesKot -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionTile(
                                        icon = Icons.Filled.PointOfSale,
                                        label = profile.newSaleActionLabel,
                                        tint = profile.accentColor,
                                        bg = softAccent,
                                        testTag = "qa_new_sale",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Pos) }
                                    )
                                    QuickActionTile(
                                        icon = profile.icon,
                                        label = profile.navItemsLabel,
                                        tint = profile.accentColor,
                                        bg = softAccent,
                                        testTag = "qa_products",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Products) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.TableRestaurant,
                                        label = "Tables",
                                        tint = WarningAmber,
                                        bg = softWarning,
                                        testTag = "qa_tables",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Pos) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.MoneyOff,
                                        label = "Expenses",
                                        tint = ErrorRed,
                                        bg = softError,
                                        testTag = "qa_expenses",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Expenses) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionTile(
                                        icon = Icons.Filled.ShoppingBag,
                                        label = "Stock In",
                                        tint = InfoIndigo,
                                        bg = softInfo,
                                        testTag = "qa_purchase",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Purchases) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.BarChart,
                                        label = "Reports",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        bg = softNeutral,
                                        testTag = "qa_reports",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Reports) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.ReceiptLong,
                                        label = "Orders/Docs",
                                        tint = WarningAmber,
                                        bg = softWarning,
                                        testTag = "qa_docs",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Documents) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.Settings,
                                        label = if (state.isOwnerOrManager) "Mode" else "Settings",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        bg = softNeutral,
                                        testTag = "qa_mode",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(if (state.isOwnerOrManager) AppScreen.StaffSettings else AppScreen.More) }
                                    )
                                }
                            }
                            profile.showImeiWarranty -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionTile(
                                        icon = Icons.Filled.PointOfSale,
                                        label = profile.newSaleActionLabel,
                                        tint = profile.accentColor,
                                        bg = softAccent,
                                        testTag = "qa_new_sale",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Pos) }
                                    )
                                    QuickActionTile(
                                        icon = profile.icon,
                                        label = profile.navItemsLabel,
                                        tint = profile.accentColor,
                                        bg = softAccent,
                                        testTag = "qa_products",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Products) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.VerifiedUser,
                                        label = "Warranty",
                                        tint = SuccessGreen,
                                        bg = softSuccess,
                                        testTag = "qa_warranty",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Warranty) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.AccountBalanceWallet,
                                        label = "Khata",
                                        tint = MaterialTheme.colorScheme.primary,
                                        bg = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        testTag = "qa_khata",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Khata) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionTile(
                                        icon = Icons.Filled.ShoppingBag,
                                        label = "Purchase",
                                        tint = InfoIndigo,
                                        bg = softInfo,
                                        testTag = "qa_purchase",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Purchases) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.MoneyOff,
                                        label = "Expenses",
                                        tint = ErrorRed,
                                        bg = softError,
                                        testTag = "qa_expenses",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Expenses) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.BarChart,
                                        label = "Reports",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        bg = softNeutral,
                                        testTag = "qa_reports",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Reports) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.ReceiptLong,
                                        label = "Quotes/DC",
                                        tint = WarningAmber,
                                        bg = softWarning,
                                        testTag = "qa_docs",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Documents) }
                                    )
                                }
                            }
                            else -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionTile(
                                        icon = Icons.Filled.PointOfSale,
                                        label = profile.newSaleActionLabel,
                                        tint = profile.accentColor,
                                        bg = softAccent,
                                        testTag = "qa_new_sale",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Pos) }
                                    )
                                    QuickActionTile(
                                        icon = profile.icon,
                                        label = profile.navItemsLabel,
                                        tint = profile.accentColor,
                                        bg = softAccent,
                                        testTag = "qa_products",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Products) }
                                    )
                                    QuickActionTile(
                                        icon = if (profile.showDocumentsFocus) Icons.Filled.ReceiptLong else Icons.Filled.AccountBalanceWallet,
                                        label = if (profile.showDocumentsFocus) "Quotes/DC" else "Khata",
                                        tint = if (profile.showDocumentsFocus) WarningAmber else SuccessGreen,
                                        bg = if (profile.showDocumentsFocus) softWarning else softSuccess,
                                        testTag = if (profile.showDocumentsFocus) "qa_docs" else "qa_khata",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(if (profile.showDocumentsFocus) AppScreen.Documents else AppScreen.Khata) }
                                    )
                                    QuickActionTile(
                                        icon = if (profile.showDocumentsFocus) Icons.Filled.AccountBalanceWallet else Icons.Filled.ShoppingBag,
                                        label = if (profile.showDocumentsFocus) "Khata" else "Purchase",
                                        tint = if (profile.showDocumentsFocus) SuccessGreen else InfoIndigo,
                                        bg = if (profile.showDocumentsFocus) softSuccess else softInfo,
                                        testTag = if (profile.showDocumentsFocus) "qa_khata" else "qa_purchase",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(if (profile.showDocumentsFocus) AppScreen.Khata else AppScreen.Purchases) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    QuickActionTile(
                                        icon = Icons.Filled.MoneyOff,
                                        label = "Expenses",
                                        tint = ErrorRed,
                                        bg = softError,
                                        testTag = "qa_expenses",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Expenses) }
                                    )
                                    QuickActionTile(
                                        icon = if (profile.showDocumentsFocus) Icons.Filled.ShoppingBag else Icons.Filled.ReceiptLong,
                                        label = if (profile.showDocumentsFocus) "Purchase" else "Quotes",
                                        tint = if (profile.showDocumentsFocus) InfoIndigo else WarningAmber,
                                        bg = if (profile.showDocumentsFocus) softInfo else softWarning,
                                        testTag = if (profile.showDocumentsFocus) "qa_purchase" else "qa_docs",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(if (profile.showDocumentsFocus) AppScreen.Purchases else AppScreen.Documents) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.BarChart,
                                        label = "Reports",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        bg = softNeutral,
                                        testTag = "qa_reports",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.Reports) }
                                    )
                                    QuickActionTile(
                                        icon = Icons.Filled.Settings,
                                        label = "Settings",
                                        tint = profile.accentColor,
                                        bg = softAccent,
                                        testTag = "qa_settings",
                                        modifier = Modifier.weight(1f),
                                        onClick = { onNavigate(AppScreen.StaffSettings) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Sales Bar Chart (7 Days / Month)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Sales Overview", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = formatPkr(chartTotal),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PrimaryTeal
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    listOf("7D" to "7 Days", "MONTH" to "Month").forEach { (id, label) ->
                                        val selected = chartMode == id
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                            modifier = Modifier
                                                .clickable {
                                                    chartMode = id
                                                    selectedChartIdx = null
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) PrimaryTeal else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            selectedChartIdx?.let { selIdx ->
                                chartPoints.getOrNull(selIdx)?.let { (lbl, amt) ->
                                    Surface(
                                        shape = RoundedCornerShape(AppRadii.chip),
                                        color = profile.accentColor.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.30f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(lbl, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = profile.accentColor)
                                            Text(formatPkr(amt), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                chartPoints.forEachIndexed { idx, (label, value) ->
                                    val fraction = (value / maxChartVal).toFloat().coerceIn(0.06f, 1f)
                                    val isHighlight = if (selectedChartIdx != null) idx == selectedChartIdx else idx == chartPoints.lastIndex
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable { selectedChartIdx = if (selectedChartIdx == idx) null else idx },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.68f)
                                                .height((94 * fraction).dp)
                                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                .background(if (isHighlight) profile.accentColor else profile.accentColor.copy(alpha = 0.22f))
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isHighlight) profile.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isHighlight) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "Tap any bar for exact daily total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Business Alerts Center (Stock, Expiry & Due Khata)
                if (outOfStock.isNotEmpty() || lowStock.isNotEmpty() || expiryAlerts.isNotEmpty() || dueCustomers.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAlertsDialog = true }
                                .testTag("dashboard_alerts_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = WarningAmber)
                                        Text("Business Alerts Center", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        "View All",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PrimaryTeal
                                    )
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (outOfStock.isNotEmpty()) {
                                        item {
                                            Box(Modifier.clickable { onNavigate(AppScreen.Products) }) {
                                                StatusPill("${outOfStock.size} Out of Stock", BadgeTone.ERROR)
                                            }
                                        }
                                    }
                                    if (lowStock.isNotEmpty()) {
                                        item {
                                            Box(Modifier.clickable { onNavigate(AppScreen.Products) }) {
                                                StatusPill("${lowStock.size} Low Stock", BadgeTone.WARNING)
                                            }
                                        }
                                    }
                                    if (expiryAlerts.isNotEmpty()) {
                                        val expiredCount = expiryAlerts.count { it.daysLeft < 0 }
                                        item {
                                            Box(Modifier.clickable { onNavigate(AppScreen.Products) }) {
                                                StatusPill(
                                                    if (expiredCount > 0) "${expiryAlerts.size} Expiry ($expiredCount exp)" else "${expiryAlerts.size} Expiring",
                                                    if (expiredCount > 0) BadgeTone.ERROR else BadgeTone.WARNING
                                                )
                                            }
                                        }
                                    }
                                    if (dueCustomers.isNotEmpty()) {
                                        item {
                                            Box(Modifier.clickable { onNavigate(AppScreen.Khata) }) {
                                                StatusPill("${dueCustomers.size} Due Khata", BadgeTone.INFO)
                                            }
                                        }
                                    }
                                    if (dueRecurringBills.isNotEmpty()) {
                                        item {
                                            Box(Modifier.clickable { onNavigate(AppScreen.Expenses) }) {
                                                StatusPill("${dueRecurringBills.size} Due Bill${if (dueRecurringBills.size == 1) "" else "s"}", BadgeTone.WARNING)
                                            }
                                        }
                                    }
                                }
                                val previewItems = buildList {
                                    if (outOfStock.isNotEmpty() || lowStock.isNotEmpty()) {
                                        add((outOfStock + lowStock).take(2).joinToString(", ") { it.name })
                                    }
                                    if (expiryAlerts.isNotEmpty()) {
                                        add("Exp: ${expiryAlerts.first().product.name} (${expiryAlerts.first().product.expiryDate})")
                                    }
                                    if (dueCustomers.isNotEmpty()) {
                                        add("Dues: ${formatPkr(dueCustomers.sumOf { it.currentBalance })}")
                                    }
                                    if (dueRecurringBills.isNotEmpty()) {
                                        add("Bills: ${dueRecurringBills.take(2).joinToString(", ") { it.title }}")
                                    }
                                }.joinToString(" • ")
                                Text(
                                    text = previewItems,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (outOfStock.isEmpty() && lowStock.isEmpty() && expiryAlerts.isEmpty() && dueCustomers.isEmpty() && dueRecurringBills.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = WarningContainer,
                            border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onNavigate(AppScreen.Expenses) }
                                .testTag("dashboard_due_bills_banner")
                        ) {
                            Row(
                                Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = WarningAmber)
                                Column(Modifier.weight(1f)) {
                                    Text("${dueRecurringBills.size} Recurring Bill${if (dueRecurringBills.size == 1) "" else "s"} Due", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = WarningAmber)
                                    Text(dueRecurringBills.take(2).joinToString(", ") { "${it.title} (${formatPkr(it.amount)})" }, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("Pay", style = MaterialTheme.typography.labelLarge, color = PrimaryTeal, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Recent Transactions
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Recent Sales", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "View Reports",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PrimaryTeal,
                                    modifier = Modifier
                                        .clickable { onNavigate(AppScreen.Reports) }
                                        .padding(4.dp)
                                )
                            }
                            if (state.sales.isEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    Icon(Icons.Filled.AddShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "No sales recorded yet. Tap New Sale to create your first bill.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                state.sales.take(5).forEachIndexed { idx, sale ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${sale.invoiceNumber} • ${sale.customerName}",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${sale.paymentMethod} • ${formatTimestampTime(sale.createdAt?.toDate())}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = formatPkr(sale.grandTotal),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = PrimaryTeal
                                            )
                                            StatusPill(
                                                text = sale.paymentStatus,
                                                tone = when (sale.paymentStatus) {
                                                    "PAID" -> BadgeTone.SUCCESS
                                                    "PARTIAL" -> BadgeTone.WARNING
                                                    else -> BadgeTone.ERROR
                                                }
                                            )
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

    if (showAlertsDialog) {
        AlertsCenterDialog(
            businessName = biz?.name ?: "AT POS TRADER",
            lowAndOutProducts = outOfStock + lowStock,
            expiryAlerts = expiryAlerts,
            dueCustomers = dueCustomers,
            onDismiss = { showAlertsDialog = false },
            onNavigate = onNavigate,
            onSmartReorder = onSmartReorder
        )
    }

    if (showPrinterDialog) {
        BluetoothPrinterPickerDialog(
            businessName = biz?.name ?: "AT POS TRADER",
            onDismiss = {
                showPrinterDialog = false
                printerRefreshKey++
            },
            onPrinterSelected = { _, _ -> printerRefreshKey++ }
        )
    }
}

@Composable
private fun HeroStatItem(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
