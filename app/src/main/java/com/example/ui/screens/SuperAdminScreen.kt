package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.SubscriptionPlans
import com.example.core.formatPkr
import com.example.data.model.Business
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SupportTicket
import com.example.ui.components.AtPosHeader
import com.example.ui.state.AppUiState
import com.example.ui.state.AppViewModel
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryTeal

@Composable
fun SuperAdminScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onBack: () -> Unit,
    onSignOut: (() -> Unit)? = null
) {
    var tab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Stores, 2=Payments, 3=Tickets, 4=Analytics
    var selectedBusiness by remember { mutableStateOf<Business?>(null) }
    var selectedPayment by remember { mutableStateOf<SubscriptionPayment?>(null) }
    var selectedTicket by remember { mutableStateOf<SupportTicket?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(
            title = "Admin Command Center",
            subtitle = state.profile?.email?.ifBlank { "Super Admin Only" } ?: "Super Admin Only",
            onBack = if (onSignOut == null) onBack else null,
            actions = {
                IconButton(
                    onClick = { showExportDialog = true },
                    modifier = Modifier.testTag("admin_export_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = "Export admin CSV reports", tint = PrimaryTeal)
                }
                IconButton(
                    onClick = { viewModel.refreshAdminData(forceServer = true) },
                    modifier = Modifier.testTag("admin_refresh_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh admin data", tint = PrimaryTeal)
                }
                if (onSignOut != null) {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("admin_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out admin", tint = ErrorRed)
                    }
                }
            }
        )

        if (!state.isSuperAdmin) {
            Box(Modifier.padding(16.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "Access denied. Sign in with the authorized Super Admin account to manage businesses, payments, and support tickets.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            return
        }

        val approvedRevenue = remember(state.adminPayments) {
            state.adminPayments.filter { it.status == "APPROVED" }.sumOf { it.amountPkr }
        }
        val estimatedMrr = remember(state.adminBusinesses, state.platformConfig) {
            state.adminBusinesses
                .filter { it.subscriptionStatus == "ACTIVE" && it.businessStatus == "ACTIVE" }
                .sumOf { SubscriptionPlans.byIdWithConfig(it.planId, state.platformConfig).monthlyPricePkr }
        }
        val activeStores = remember(state.adminBusinesses) { state.adminBusinesses.count { it.businessStatus == "ACTIVE" } }
        val trialStores = remember(state.adminBusinesses) { state.adminBusinesses.count { it.subscriptionStatus == "TRIAL" } }
        val pendingPayments = remember(state.adminPayments) { state.adminPayments.count { it.status == "PENDING" } }
        val openTickets = remember(state.adminTickets) { state.adminTickets.count { it.status != "RESOLVED" } }

        // Enterprise Dark Teal Revenue Hero + KPI Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(DarkTeal)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Verified Subscription Revenue",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Text(
                        formatPkr(approvedRevenue),
                        style = MaterialTheme.typography.displayMedium,
                        color = Color(0xFF9DF8CC),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Est. MRR: ${formatPkr(estimatedMrr)}/mo • Live sync on",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
                Surface(shape = RoundedCornerShape(999.dp), color = PrimaryTeal) {
                    Text(
                        "${state.adminBusinesses.size} Stores",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminKpiChip("Active", "$activeStores", Color(0xFF9DF8CC), Modifier.weight(1f))
                AdminKpiChip("Trial", "$trialStores", Color(0xFFFFEEDB), Modifier.weight(1f))
                AdminKpiChip("Pending Pay", "$pendingPayments", Color(0xFFFFEEDB), Modifier.weight(1f))
                AdminKpiChip("Tickets", "$openTickets", Color(0xFFFFD3C9), Modifier.weight(1f))
            }
        }

        // Scrollable 7-Tab Bar
        val tabLabels = listOf(
            "Overview",
            "Stores (${state.adminBusinesses.size})",
            if (pendingPayments > 0) "Payments ($pendingPayments)" else "Payments",
            if (openTickets > 0) "Tickets ($openTickets)" else "Tickets",
            "Controls",
            "Audit Log",
            "Analytics"
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(tabLabels) { idx, label ->
                val selected = tab == idx
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) PrimaryTeal else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .clickable { tab = idx }
                        .testTag("admin_tab_$idx")
                ) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> AdminOverviewTab(
                    businesses = state.adminBusinesses,
                    payments = state.adminPayments,
                    tickets = state.adminTickets,
                    busy = state.busy,
                    onJumpToTab = { tab = it },
                    onOpenBusiness = { selectedBusiness = it },
                    onOpenPayment = { selectedPayment = it },
                    onExtend30Days = { b ->
                        viewModel.adminUpdateBusinessSubscription(
                            businessId = b.id,
                            planId = b.planId,
                            subscriptionStatus = "ACTIVE",
                            businessStatus = "ACTIVE",
                            extendDays = 30L
                        )
                    },
                    onOpenExport = { showExportDialog = true }
                )

                1 -> AdminStoresTab(
                    businesses = state.adminBusinesses,
                    busy = state.busy,
                    onOpenBusiness = { selectedBusiness = it },
                    onToggleStatus = { b ->
                        val next = if (b.businessStatus == "ACTIVE") "SUSPENDED" else "ACTIVE"
                        viewModel.adminToggleBusinessStatus(b.id, next)
                    }
                )

                2 -> AdminPaymentsTab(
                    payments = state.adminPayments,
                    busy = state.busy,
                    onOpenPayment = { selectedPayment = it },
                    onQuickReview = { p, status, note -> viewModel.adminReviewPayment(p, status, note) }
                )

                3 -> AdminTicketsTab(
                    tickets = state.adminTickets,
                    busy = state.busy,
                    onOpenTicket = { selectedTicket = it },
                    onQuickResolve = { t ->
                        viewModel.adminReplyTicket(t.id, "RESOLVED", "Issue reviewed and resolved by AT POS TRADER support.")
                    }
                )

                4 -> AdminControlsTab(
                    config = state.platformConfig,
                    coupons = state.adminCoupons,
                    busy = state.busy,
                    onSaveConfig = { cfg, summary -> viewModel.adminSavePlatformConfig(cfg, summary) },
                    onSaveCoupon = { code, desc, type, value, maxUses, expMs, onDone ->
                        viewModel.adminSavePromoCoupon(code, desc, type, value, maxUses, expMs, true, onDone)
                    },
                    onToggleCoupon = { c, active -> viewModel.adminTogglePromoCoupon(c, active) },
                    onDeleteCoupon = { code -> viewModel.adminDeletePromoCoupon(code) }
                )

                5 -> AdminAuditLogTab(logs = state.adminAuditLogs)

                else -> AdminAnalyticsTab(
                    businesses = state.adminBusinesses,
                    payments = state.adminPayments,
                    onOpenExport = { showExportDialog = true }
                )
            }
        }
    }

    selectedBusiness?.let { b ->
        val fresh = state.adminBusinesses.firstOrNull { it.id == b.id } ?: b
        AdminBusinessDetailDialog(
            business = fresh,
            payments = state.adminPayments,
            tickets = state.adminTickets,
            busy = state.busy,
            onDismiss = { selectedBusiness = null },
            onSave = { planId, subStatus, bizStatus, extendDays ->
                viewModel.adminUpdateBusinessSubscription(
                    businessId = fresh.id,
                    planId = planId,
                    subscriptionStatus = subStatus,
                    businessStatus = bizStatus,
                    extendDays = extendDays
                ) { selectedBusiness = null }
            }
        )
    }

    selectedPayment?.let { p ->
        val fresh = state.adminPayments.firstOrNull { it.id == p.id } ?: p
        val phone = state.adminBusinesses.firstOrNull { it.id == fresh.businessId }?.phone.orEmpty()
        val duplicates = remember(state.adminPayments, fresh.id, fresh.transactionId) {
            val tid = fresh.transactionId.trim().uppercase()
            if (tid.isBlank()) emptyList()
            else state.adminPayments.filter { it.id != fresh.id && it.transactionId.trim().uppercase() == tid }
        }
        AdminPaymentReviewDialog(
            payment = fresh,
            businessPhone = phone,
            duplicateMatches = duplicates,
            busy = state.busy,
            onDismiss = { selectedPayment = null },
            onReview = { status, note ->
                viewModel.adminReviewPayment(fresh, status, note)
                selectedPayment = null
            }
        )
    }

    selectedTicket?.let { t ->
        val fresh = state.adminTickets.firstOrNull { it.id == t.id } ?: t
        val phone = state.adminBusinesses.firstOrNull { it.id == fresh.businessId }?.phone.orEmpty()
        AdminTicketReplyDialog(
            ticket = fresh,
            businessPhone = phone,
            busy = state.busy,
            onDismiss = { selectedTicket = null },
            onSubmit = { status, reply ->
                viewModel.adminReplyTicket(fresh.id, status, reply) { selectedTicket = null }
            }
        )
    }

    if (showExportDialog) {
        AdminExportDialog(
            businesses = state.adminBusinesses,
            payments = state.adminPayments,
            tickets = state.adminTickets,
            onDismiss = { showExportDialog = false }
        )
    }
}

@Composable
private fun AdminKpiChip(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f), maxLines = 1)
        }
    }
}
