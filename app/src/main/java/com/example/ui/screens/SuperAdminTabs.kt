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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.formatPkr
import com.example.core.formatTimestampDate
import com.example.core.shareViaWhatsApp
import com.example.data.model.Business
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SupportTicket
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
internal fun AdminOverviewTab(
    businesses: List<Business>,
    payments: List<SubscriptionPayment>,
    tickets: List<SupportTicket>,
    busy: Boolean,
    onJumpToTab: (Int) -> Unit,
    onOpenBusiness: (Business) -> Unit,
    onOpenPayment: (SubscriptionPayment) -> Unit,
    onExtend30Days: (Business) -> Unit,
    onOpenExport: () -> Unit
) {
    val context = LocalContext.current
    val pendingPayments = remember(payments) { payments.filter { it.status == "PENDING" } }
    val pendingAmount = remember(pendingPayments) { pendingPayments.sumOf { it.amountPkr } }
    val openTickets = remember(tickets) { tickets.filter { it.status != "RESOLVED" } }
    val expiringStores = remember(businesses) {
        businesses.mapNotNull { b ->
            val d = adminExpiryDaysLeft(b)
            if (d != null && d <= 7 && b.businessStatus == "ACTIVE") b to d else null
        }.sortedBy { it.second }
    }
    val inactiveStores = remember(businesses) {
        businesses.filter { b ->
            if (b.businessStatus != "ACTIVE") return@filter false
            val idleDays = adminDaysSinceUpdate(b) ?: return@filter false
            idleDays >= 14 || (b.productCount == 0L && idleDays >= 3)
        }
    }
    val recentStores = remember(businesses) { businesses.take(4) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QueueActionCard(
                    title = "Pending Payments",
                    count = "${pendingPayments.size}",
                    subtitle = formatPkr(pendingAmount),
                    icon = Icons.Filled.Payments,
                    accent = if (pendingPayments.isNotEmpty()) WarningAmber else SuccessGreen,
                    modifier = Modifier.weight(1f).testTag("admin_overview_pending_pay")
                ) { onJumpToTab(2) }
                QueueActionCard(
                    title = "Open Tickets",
                    count = "${openTickets.size}",
                    subtitle = if (openTickets.isEmpty()) "All clear" else "Needs reply",
                    icon = Icons.Filled.SupportAgent,
                    accent = if (openTickets.isNotEmpty()) ErrorRed else SuccessGreen,
                    modifier = Modifier.weight(1f).testTag("admin_overview_open_tickets")
                ) { onJumpToTab(3) }
            }
        }

        if (pendingPayments.isNotEmpty()) {
            item { Text("Payments Waiting Approval", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(pendingPayments.take(3), key = { "ov_pay_${it.id}" }) { p ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenPayment(p) }
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text("${p.businessName} • ${p.planId}", style = MaterialTheme.typography.labelLarge)
                            Text("${formatPkr(p.amountPkr)} • ${p.paymentMethod.replace("_", " ")} • TID: ${p.transactionId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill("Review", BadgeTone.WARNING)
                    }
                }
            }
        }

        if (expiringStores.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                    Text("Expiring Soon / Expired (${expiringStores.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            items(expiringStores.take(5), key = { "exp_${it.first.id}" }) { (b, days) ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenBusiness(b) }
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b.name, style = MaterialTheme.typography.labelLarge)
                                Text("${b.planId} • ${b.subscriptionStatus} • ${b.phone.ifBlank { "No phone" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(if (days < 0) "Expired ${-days}d" else "${days}d left", if (days < 0) BadgeTone.ERROR else BadgeTone.WARNING)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (b.phone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val msg = "Assalam o Alaikum ${b.name}! Aap ka AT POS TRADER ${b.planId} plan ${if (days < 0) "expire ho chuka hai" else "$days din mein expire hone wala hai"}. Service jari rakhne ke liye renew karwa lein. Shukriya!"
                                        shareViaWhatsApp(context, b.phone, msg)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Remind", color = SuccessGreen, maxLines = 1)
                                }
                            }
                            Button(
                                enabled = !busy,
                                onClick = { onExtend30Days(b) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("+30 Days", maxLines = 1) }
                        }
                    }
                }
            }
        }

        if (inactiveStores.isNotEmpty()) {
            item {
                Text("Inactive / Onboarding Alerts (${inactiveStores.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(inactiveStores.take(4), key = { "inact_${it.id}" }) { b ->
                val idleDays = adminDaysSinceUpdate(b) ?: 0
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenBusiness(b) }.testTag("admin_inactive_store_${b.id}")
                ) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name, style = MaterialTheme.typography.labelLarge)
                            Text(
                                if (b.productCount == 0L) "No products added yet • Joined ${idleDays}d ago"
                                else "No activity for ${idleDays}d • ${b.planId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(if (b.productCount == 0L) "No Stock" else "Idle ${idleDays}d", BadgeTone.WARNING)
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenExport,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_overview_export_button")
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp), tint = PrimaryTeal)
                Spacer(Modifier.width(8.dp))
                Text("Export Stores, Payments & Tickets CSV", color = PrimaryTeal)
            }
        }

        if (recentStores.isNotEmpty()) {
            item { Text("Recent Businesses", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(recentStores, key = { "rec_${it.id}" }) { b ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenBusiness(b) }
                ) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name, style = MaterialTheme.typography.labelLarge)
                            Text("${b.businessType.replace("_", " ")} • ${b.city.ifBlank { "PK" }} • Joined ${formatTimestampDate(b.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusPill("${b.planId}", if (b.subscriptionStatus == "ACTIVE") BadgeTone.SUCCESS else BadgeTone.NEUTRAL)
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueActionCard(
    title: String,
    count: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(count, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
            }
            Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
internal fun AdminStoresTab(
    businesses: List<Business>,
    busy: Boolean,
    onOpenBusiness: (Business) -> Unit,
    onToggleStatus: (Business) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var sortBy by remember { mutableStateOf("NEWEST") }

    val filtered = remember(businesses, query, filter, sortBy) {
        val q = query.trim().lowercase()
        val list = businesses.filter { b ->
            val matchQ = q.isEmpty() || b.name.lowercase().contains(q) ||
                b.businessType.lowercase().contains(q) || b.city.lowercase().contains(q) ||
                b.phone.lowercase().contains(q) || b.planId.lowercase().contains(q)
            val days = adminExpiryDaysLeft(b)
            val idleDays = adminDaysSinceUpdate(b) ?: 0
            val matchF = when (filter) {
                "ACTIVE" -> b.businessStatus == "ACTIVE"
                "PAID" -> b.subscriptionStatus == "ACTIVE"
                "TRIAL" -> b.subscriptionStatus == "TRIAL"
                "EXPIRING" -> days != null && days <= 7
                "INACTIVE" -> b.businessStatus == "ACTIVE" && (idleDays >= 14 || (b.productCount == 0L && idleDays >= 3))
                "SUSPENDED" -> b.businessStatus != "ACTIVE"
                else -> true
            }
            matchQ && matchF
        }
        when (sortBy) {
            "NAME" -> list.sortedBy { it.name.lowercase() }
            "EXPIRING" -> list.sortedBy { adminExpiryDaysLeft(it) ?: Int.MAX_VALUE }
            "PRODUCTS" -> list.sortedByDescending { it.productCount }
            else -> list.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    Column {
        Column(
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search store, city, phone or plan...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_biz_search")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All (${businesses.size})", "PAID" to "Paid", "TRIAL" to "Trial", "EXPIRING" to "Expiring", "INACTIVE" to "Inactive", "ACTIVE" to "Active", "SUSPENDED" to "Suspended").forEach { (id, lbl) ->
                    item { FilterChip(selected = filter == id, onClick = { filter = id }, label = { Text(lbl) }) }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("NEWEST" to "Newest", "NAME" to "A-Z", "EXPIRING" to "Expiry", "PRODUCTS" to "Products").forEach { (id, lbl) ->
                    item { FilterChip(selected = sortBy == id, onClick = { sortBy = id }, label = { Text("Sort: $lbl", style = MaterialTheme.typography.labelSmall) }) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { b ->
                val days = adminExpiryDaysLeft(b)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenBusiness(b) }.testTag("admin_store_card_${b.id}")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(b.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(b.businessType.replace("_", " "), b.city.takeIf { it.isNotBlank() }, b.phone.takeIf { it.isNotBlank() }).joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill("${b.planId} (${b.subscriptionStatus})", if (b.subscriptionStatus == "ACTIVE") BadgeTone.SUCCESS else BadgeTone.NEUTRAL)
                                    if (days != null) {
                                        StatusPill(if (days < 0) "Exp ${-days}d" else "${days}d left", if (days < 0) BadgeTone.ERROR else if (days <= 7) BadgeTone.WARNING else BadgeTone.SUCCESS)
                                    }
                                }
                            }
                            StatusPill(b.businessStatus, if (b.businessStatus == "ACTIVE") BadgeTone.SUCCESS else BadgeTone.ERROR)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { onOpenBusiness(b) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Manage Plan", maxLines = 1) }
                            OutlinedButton(
                                enabled = !busy,
                                onClick = { onToggleStatus(b) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text(if (b.businessStatus == "ACTIVE") "Suspend" else "Activate", color = if (b.businessStatus == "ACTIVE") ErrorRed else SuccessGreen, maxLines = 1) }
                            if (b.phone.isNotBlank()) {
                                IconButton(onClick = {
                                    shareViaWhatsApp(context, b.phone, "Assalam o Alaikum ${b.name}! AT POS TRADER support se rabta hai.")
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "WhatsApp store owner", tint = SuccessGreen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminPaymentsTab(
    payments: List<SubscriptionPayment>,
    busy: Boolean,
    onOpenPayment: (SubscriptionPayment) -> Unit,
    onQuickReview: (SubscriptionPayment, String, String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val pendingCount = remember(payments) { payments.count { it.status == "PENDING" } }
    val approvedCount = remember(payments) { payments.count { it.status == "APPROVED" } }
    val infoCount = remember(payments) { payments.count { it.status == "INFO_REQUIRED" } }
    val rejectedCount = remember(payments) { payments.count { it.status == "REJECTED" } }
    val pendingVal = remember(payments) { payments.filter { it.status == "PENDING" }.sumOf { it.amountPkr } }
    val duplicateTidMap = remember(payments) { adminDuplicateTidMap(payments) }

    val filtered = remember(payments, query, filter) {
        val q = query.trim().lowercase()
        payments.filter { p ->
            val matchQ = q.isEmpty() || p.businessName.lowercase().contains(q) ||
                p.transactionId.lowercase().contains(q) || p.notes.lowercase().contains(q) ||
                p.planId.lowercase().contains(q)
            val matchF = filter == "ALL" || p.status == filter
            matchQ && matchF
        }
    }

    Column {
        Column(
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search business, TID, sender or plan...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_pay_search")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "ALL" to "All (${payments.size})",
                    "PENDING" to "Pending ($pendingCount)",
                    "APPROVED" to "Approved ($approvedCount)",
                    "INFO_REQUIRED" to "Need Info ($infoCount)",
                    "REJECTED" to "Rejected ($rejectedCount)"
                ).forEach { (id, lbl) ->
                    item { FilterChip(selected = filter == id, onClick = { filter = id }, label = { Text(lbl) }) }
                }
            }
            if (pendingCount > 0) {
                Text("Pending queue value: ${formatPkr(pendingVal)}", style = MaterialTheme.typography.labelMedium, color = WarningAmber, fontWeight = FontWeight.Bold)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { p ->
                val dupCount = duplicateTidMap[p.transactionId.trim().uppercase()]?.size ?: 0
                val isDupTid = dupCount > 1
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (isDupTid) ErrorRed.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenPayment(p) }.testTag("admin_pay_card_${p.id}")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${p.businessName} • ${p.planId} (${p.billingCycle})", style = MaterialTheme.typography.titleMedium)
                                Text("${formatPkr(p.amountPkr)} via ${p.paymentMethod.replace("_", " ")} • TID: ${p.transactionId}", style = MaterialTheme.typography.labelSmall)
                                if (isDupTid || p.promoCode.isNotBlank() || p.proofImageBase64.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        if (isDupTid) {
                                            StatusPill("Duplicate TID ($dupCount)", BadgeTone.ERROR)
                                        }
                                        if (p.promoCode.isNotBlank()) {
                                            StatusPill("Coupon: ${p.promoCode}", BadgeTone.SUCCESS)
                                        }
                                        if (p.proofImageBase64.isNotBlank()) {
                                            StatusPill("Screenshot", BadgeTone.NEUTRAL)
                                        }
                                    }
                                }
                                if (p.notes.isNotBlank()) Text("Sender: ${p.notes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (p.adminNote.isNotBlank()) Text("Note: ${p.adminNote}", style = MaterialTheme.typography.labelSmall, color = PrimaryTeal)
                            }
                            StatusPill(
                                p.status.replace("_", " "),
                                when (p.status) {
                                    "APPROVED" -> BadgeTone.SUCCESS
                                    "PENDING", "INFO_REQUIRED" -> BadgeTone.WARNING
                                    else -> BadgeTone.ERROR
                                }
                            )
                        }
                        if (p.status == "PENDING" || p.status == "INFO_REQUIRED") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = !busy,
                                    onClick = { onQuickReview(p, "APPROVED", "Verified & activated") },
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_approve_${p.id}")
                                ) { Text(if (busy) "Updating..." else "Approve") }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = { onOpenPayment(p) },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("admin_reject_${p.id}")
                                ) { Text("Reject / Note", color = ErrorRed) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminTicketsTab(
    tickets: List<SupportTicket>,
    busy: Boolean,
    onOpenTicket: (SupportTicket) -> Unit,
    onQuickResolve: (SupportTicket) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val openCount = remember(tickets) { tickets.count { it.status == "OPEN" } }
    val progCount = remember(tickets) { tickets.count { it.status == "IN_PROGRESS" } }
    val resCount = remember(tickets) { tickets.count { it.status == "RESOLVED" } }

    val filtered = remember(tickets, query, filter) {
        val q = query.trim().lowercase()
        tickets.filter { t ->
            val matchQ = q.isEmpty() || t.businessName.lowercase().contains(q) ||
                t.subject.lowercase().contains(q) || t.message.lowercase().contains(q)
            val matchF = filter == "ALL" || t.status == filter
            matchQ && matchF
        }
    }

    Column {
        Column(
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search business, subject or message...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_ticket_search")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "ALL" to "All (${tickets.size})",
                    "OPEN" to "Open ($openCount)",
                    "IN_PROGRESS" to "In Progress ($progCount)",
                    "RESOLVED" to "Resolved ($resCount)"
                ).forEach { (id, lbl) ->
                    item { FilterChip(selected = filter == id, onClick = { filter = id }, label = { Text(lbl) }) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { t ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenTicket(t) }
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${t.businessName}: ${t.subject}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            StatusPill(t.status.replace("_", " "), when (t.status) {
                                "RESOLVED" -> BadgeTone.SUCCESS
                                "IN_PROGRESS" -> BadgeTone.NEUTRAL
                                else -> BadgeTone.WARNING
                            })
                        }
                        Text(t.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (t.adminReply.isNotBlank()) Text("Reply: ${t.adminReply}", style = MaterialTheme.typography.labelSmall, color = PrimaryTeal)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onOpenTicket(t) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) { Text("Reply", maxLines = 1) }
                            if (t.status != "RESOLVED") {
                                Button(
                                    enabled = !busy,
                                    onClick = { onQuickResolve(t) },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) { Text("Resolve", maxLines = 1) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminAnalyticsTab(
    businesses: List<Business>,
    payments: List<SubscriptionPayment>,
    onOpenExport: () -> Unit
) {
    val totalBiz = businesses.size.coerceAtLeast(1)
    val approvedPayments = remember(payments) { payments.filter { it.status == "APPROVED" } }
    val totalRev = remember(approvedPayments) { approvedPayments.sumOf { it.amountPkr }.coerceAtLeast(1.0) }

    val planRev = remember(approvedPayments) {
        listOf("BUSINESS", "PROFESSIONAL", "STARTER").map { plan ->
            plan to approvedPayments.filter { it.planId.equals(plan, ignoreCase = true) }.sumOf { it.amountPkr }
        }
    }
    val methodRev = remember(approvedPayments) {
        listOf("JAZZCASH", "EASYPAISA", "BANK_TRANSFER").map { m ->
            m to approvedPayments.filter { it.paymentMethod.equals(m, ignoreCase = true) }.sumOf { it.amountPkr }
        }
    }
    val monthlyBars = remember(approvedPayments) {
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val lblFmt = SimpleDateFormat("MMM", Locale.US)
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -5)
        (0..5).map {
            val key = keyFmt.format(cal.time)
            val lbl = lblFmt.format(cal.time)
            val sum = approvedPayments.filter { p -> p.createdAt?.toDate()?.let { keyFmt.format(it) } == key }.sumOf { it.amountPkr }
            cal.add(Calendar.MONTH, 1)
            lbl to sum
        }
    }
    val maxMonth = (monthlyBars.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    val topIndustries = remember(businesses) {
        businesses.groupingBy { it.businessType.ifBlank { "General" }.replace("_", " ") }
            .eachCount().entries.sortedByDescending { it.value }.take(6)
    }
    val topCities = remember(businesses) {
        businesses.map { it.city.ifBlank { "Unspecified" } }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(5)
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("6-Month Revenue Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        monthlyBars.forEach { (lbl, value) ->
                            val frac = (value / maxMonth).toFloat().coerceIn(0.05f, 1f)
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                if (value > 0) Text("${(value / 1000).toInt()}k", style = MaterialTheme.typography.labelSmall, color = PrimaryTeal)
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.fillMaxWidth(0.68f).height((78f * frac).dp).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)).background(if (value > 0) PrimaryTeal else LightTeal))
                                Spacer(Modifier.height(4.dp))
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        item {
            AnalyticsProgressCard("Revenue by Plan", planRev.map { (k, v) -> k to (v / totalRev).toFloat() to formatPkr(v) })
        }
        item {
            AnalyticsProgressCard("Revenue by Payment Method", methodRev.map { (k, v) -> k.replace("_", " ") to (v / totalRev).toFloat() to formatPkr(v) })
        }
        if (topIndustries.isNotEmpty()) {
            item {
                AnalyticsProgressCard("Top Industries", topIndustries.map { (k, v) -> k to (v.toFloat() / totalBiz) to "$v stores" })
            }
        }
        if (topCities.isNotEmpty()) {
            item {
                AnalyticsProgressCard("Top Cities", topCities.map { (k, v) -> k to (v.toFloat() / totalBiz) to "$v stores" })
            }
        }
        item {
            Button(
                onClick = onOpenExport,
                colors = ButtonDefaults.buttonColors(containerColor = DarkTeal, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export Full Reports & Summary")
            }
        }
    }
}

@Composable
private fun AnalyticsProgressCard(title: String, rows: List<Pair<Pair<String, Float>, String>>) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            rows.forEach { (pair, trailing) ->
                val (label, ratio) = pair
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                        Text(trailing, style = MaterialTheme.typography.labelLarge, color = PrimaryTeal)
                    }
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        color = PrimaryTeal,
                        trackColor = LightTeal,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                    )
                }
            }
        }
    }
}
