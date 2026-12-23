package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.core.CsvExportManager
import com.example.core.ProofImageHelper
import com.example.core.formatPkr
import com.example.core.formatTimestampDate
import com.example.core.shareText
import com.example.core.shareViaWhatsApp
import com.example.data.model.Business
import com.example.data.model.SubscriptionPayment
import com.example.data.model.SupportTicket
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.google.firebase.Timestamp

internal fun adminExpiryDaysLeft(business: Business): Int? {
    val target: Timestamp? = when (business.subscriptionStatus) {
        "TRIAL" -> business.trialEndsAt ?: business.subscriptionEndsAt
        else -> business.subscriptionEndsAt ?: business.trialEndsAt
    }
    val date = target?.toDate() ?: return null
    val diffMs = date.time - System.currentTimeMillis()
    return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
}

internal fun adminDaysSinceUpdate(business: Business): Int? {
    val date = (business.updatedAt ?: business.createdAt)?.toDate() ?: return null
    val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
    return (diffMs / (24L * 60L * 60L * 1000L)).toInt()
}

internal fun adminDuplicateTidMap(payments: List<SubscriptionPayment>): Map<String, List<SubscriptionPayment>> {
    return payments
        .filter { it.transactionId.trim().isNotBlank() }
        .groupBy { it.transactionId.trim().uppercase() }
        .filterValues { it.size > 1 }
}

internal fun dialPhone(context: Context, phone: String) {
    val digits = phone.trim()
    if (digits.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
    if (intent.resolveActivity(context.packageManager) != null) {
        context.startActivity(intent)
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminBusinessDetailDialog(
    business: Business,
    payments: List<SubscriptionPayment>,
    tickets: List<SupportTicket>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (planId: String, subStatus: String, bizStatus: String, extendDays: Long?) -> Unit
) {
    val context = LocalContext.current
    var planId by remember(business.id) { mutableStateOf(business.planId.ifBlank { "STARTER" }) }
    var subStatus by remember(business.id) { mutableStateOf(business.subscriptionStatus.ifBlank { "TRIAL" }) }
    var bizStatus by remember(business.id) { mutableStateOf(business.businessStatus.ifBlank { "ACTIVE" }) }
    var extendDays by remember(business.id) { mutableStateOf<Long?>(null) }

    val daysLeft = remember(business) { adminExpiryDaysLeft(business) }
    val storePayments = remember(payments, business.id) { payments.filter { it.businessId == business.id } }
    val storeTickets = remember(tickets, business.id) { tickets.filter { it.businessId == business.id } }
    val totalPaid = remember(storePayments) { storePayments.filter { it.status == "APPROVED" }.sumOf { it.amountPkr } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(business.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    listOfNotNull(
                        business.businessType.replace("_", " "),
                        business.city.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LightTeal.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Phone: ${business.phone.ifBlank { "Not provided" }}", style = MaterialTheme.typography.labelMedium)
                        if (business.address.isNotBlank()) {
                            Text("Address: ${business.address}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "Products: ${business.productCount} • Staff: ${business.staffCount} • Paid: ${formatPkr(totalPaid)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryTeal
                        )
                        Text(
                            "Joined: ${formatTimestampDate(business.createdAt?.toDate())}" +
                                if (daysLeft != null) {
                                    " • ${if (daysLeft < 0) "Expired ${-daysLeft}d ago" else "Ends in ${daysLeft}d"}"
                                } else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (daysLeft != null && daysLeft <= 5) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("ID: ${business.id}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (business.phone.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { dialPhone(context, business.phone) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Call", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val msg = "Assalam o Alaikum ${business.name}! AT POS TRADER support ki taraf se rabta kar rahe hain. Aap ka current plan ${business.planId} (${business.subscriptionStatus}) hai."
                                shareViaWhatsApp(context, business.phone, msg)
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", color = SuccessGreen, maxLines = 1)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Plan Tier", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("STARTER", "PROFESSIONAL", "BUSINESS").forEach { p ->
                        FilterChip(selected = planId == p, onClick = { planId = p }, label = { Text(p.take(5).lowercase().replaceFirstChar { it.uppercase() } + if (p == "PROFESSIONAL") " (Pro)" else "") })
                    }
                }

                Text("Subscription Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ACTIVE", "TRIAL", "EXPIRED", "SUSPENDED").forEach { s ->
                        FilterChip(selected = subStatus == s, onClick = { subStatus = s }, label = { Text(s) })
                    }
                }

                Text("Extend Subscription / Trial", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple(null as Long?, "No change", false),
                        Triple(7L, "+7d Trial", true),
                        Triple(14L, "+14d Trial", true),
                        Triple(30L, "+30d Paid", false),
                        Triple(90L, "+90d Paid", false),
                        Triple(365L, "+1 Yr Paid", false)
                    ).forEach { (d, lbl, isTrial) ->
                        val selected = extendDays == d && (d == null || (isTrial == (subStatus == "TRIAL")))
                        FilterChip(selected = selected, onClick = {
                            extendDays = d
                            if (d != null) subStatus = if (isTrial) "TRIAL" else "ACTIVE"
                        }, label = { Text(lbl) })
                    }
                }

                Text("Business Access", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = bizStatus == "ACTIVE", onClick = { bizStatus = "ACTIVE" }, label = { Text("ACTIVE") })
                    FilterChip(selected = bizStatus == "SUSPENDED", onClick = { bizStatus = "SUSPENDED" }, label = { Text("SUSPENDED") })
                }

                // Read-only Support Diagnostics
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("admin_biz_diagnostics")
                ) {
                    val lastActiveDays = adminDaysSinceUpdate(business)
                    val openTkt = storeTickets.count { it.status != "RESOLVED" }
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Read-Only Support Diagnostics", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = DarkTeal)
                        Text(
                            "Last activity: ${if (lastActiveDays != null) "${lastActiveDays}d ago (${formatTimestampDate(business.updatedAt?.toDate())})" else "Unknown"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (lastActiveDays != null && lastActiveDays >= 14) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Bills issued: ${business.invoiceSeq} • Setup: ${if (business.setupComplete) "Complete" else "Incomplete"} • Open tickets: $openTkt",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Tax/GST: ${if (business.taxEnabled) "${business.taxRatePercent}%" else "Off"} • Neg stock: ${if (business.allowNegativeStock) "Allowed" else "Blocked"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Referrals: ${business.referralCount} (Code: ${business.referralCode.ifBlank { "—" }}) • Modules: ${business.enabledModules.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (storePayments.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Payments (${storePayments.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    storePayments.take(4).forEach { p ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${p.planId} • ${formatPkr(p.amountPkr)} • ${p.transactionId}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            StatusPill(
                                p.status,
                                when (p.status) {
                                    "APPROVED" -> BadgeTone.SUCCESS
                                    "PENDING" -> BadgeTone.WARNING
                                    else -> BadgeTone.ERROR
                                }
                            )
                        }
                    }
                }

                if (storeTickets.isNotEmpty()) {
                    Text("Support Tickets (${storeTickets.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    storeTickets.take(3).forEach { t ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(t.subject, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            StatusPill(t.status, if (t.status == "RESOLVED") BadgeTone.SUCCESS else BadgeTone.WARNING)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                onClick = { onSave(planId, subStatus, bizStatus, extendDays) },
                modifier = Modifier.testTag("admin_biz_save_button")
            ) { Text(if (busy) "Saving..." else "Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminPaymentReviewDialog(
    payment: SubscriptionPayment,
    businessPhone: String,
    duplicateMatches: List<SubscriptionPayment> = emptyList(),
    busy: Boolean,
    onDismiss: () -> Unit,
    onReview: (status: String, note: String) -> Unit
) {
    val context = LocalContext.current
    var note by remember(payment.id) { mutableStateOf(payment.adminNote) }
    var noteError by remember(payment.id) { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    var showFullProof by remember { mutableStateOf(false) }
    val proofBitmap = remember(payment.id, payment.proofImageBase64) {
        ProofImageHelper.decodeBase64ToBitmap(payment.proofImageBase64)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Review Payment", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${payment.businessName} • ${payment.planId} (${payment.billingCycle})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkTeal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Amount", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
                            Text(formatPkr(payment.amountPkr), style = MaterialTheme.typography.headlineSmall, color = Color(0xFF9DF8CC), fontWeight = FontWeight.Bold)
                            if (payment.promoCode.isNotBlank() && payment.discountAmountPkr > 0.0) {
                                Text(
                                    "Coupon ${payment.promoCode}: -${formatPkr(payment.discountAmountPkr)} (orig ${formatPkr(payment.originalAmountPkr)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFEEDB)
                                )
                            }
                        }
                        StatusPill(
                            payment.status,
                            when (payment.status) {
                                "APPROVED" -> BadgeTone.SUCCESS
                                "PENDING" -> BadgeTone.WARNING
                                else -> BadgeTone.ERROR
                            }
                        )
                    }
                }

                if (proofBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, PrimaryTeal.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showFullProof = true }
                            .testTag("admin_pay_proof_thumb")
                    ) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Receipt Screenshot Proof", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = PrimaryTeal)
                                Text("Tap to zoom", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Image(
                                bitmap = proofBitmap.asImageBitmap(),
                                contentDescription = "Payment receipt screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Method: ${payment.paymentMethod.replace("_", " ")}", style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("TID: ${payment.transactionId}", style = MonoCodeStyle, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                copyToClipboard(context, "Transaction ID", payment.transactionId)
                                copied = true
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Transaction ID", tint = PrimaryTeal, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (copied) Text("TID copied!", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                        if (payment.notes.isNotBlank()) Text("Sender Name / Note: ${payment.notes}", style = MaterialTheme.typography.labelMedium)
                        Text("Submitted: ${formatTimestampDate(payment.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (duplicateMatches.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFEDEB),
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().testTag("admin_pay_duplicate_warning")
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Duplicate Transaction ID Detected (${duplicateMatches.size + 1} total)",
                                style = MaterialTheme.typography.labelLarge,
                                color = ErrorRed,
                                fontWeight = FontWeight.Bold
                            )
                            duplicateMatches.take(3).forEach { m ->
                                Text(
                                    "• ${m.businessName} — ${formatPkr(m.amountPkr)} (${m.status}) on ${formatTimestampDate(m.createdAt?.toDate())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = {
                        note = it
                        if (it.trim().length >= 5) noteError = null
                    },
                    label = { Text("Admin Verification Note / Rejection Reason") },
                    isError = noteError != null,
                    supportingText = noteError?.let { msg -> { Text(msg, color = ErrorRed) } },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("admin_pay_note_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Verified & activated", "TID not found", "Duplicate TID", "Amount mismatch", "Please send screenshot").forEach { tpl ->
                        FilterChip(selected = note == tpl, onClick = { note = tpl; noteError = null }, label = { Text(tpl, style = MaterialTheme.typography.labelSmall) })
                    }
                }

                if (businessPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val msg = "Assalam o Alaikum ${payment.businessName}! Aap ki ${payment.planId} (${formatPkr(payment.amountPkr)}, TID: ${payment.transactionId}) payment ke bare mein rabta hai."
                            shareViaWhatsApp(context, businessPhone, msg)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp Business Owner", color = SuccessGreen, maxLines = 1)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        onClick = {
                            noteError = null
                            onReview("APPROVED", note.trim().ifBlank { "Verified & activated" })
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_pay_dialog_approve")
                    ) { Text(if (busy) "Updating..." else "Approve & Activate ${payment.planId}") }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                val reason = note.trim()
                                if (reason.length < 5) {
                                    noteError = "Enter a reason (min 5 chars) before requesting info."
                                } else {
                                    onReview("INFO_REQUIRED", reason)
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_pay_dialog_info")
                        ) { Text("Need Info", color = WarningAmber, maxLines = 1) }

                        OutlinedButton(
                            enabled = !busy,
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                val reason = note.trim()
                                if (reason.length < 5) {
                                    noteError = "Rejection reason is required (min 5 chars)."
                                } else {
                                    onReview("REJECTED", reason)
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_pay_dialog_reject")
                        ) { Text("Reject", color = ErrorRed, maxLines = 1) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    if (showFullProof && proofBitmap != null) {
        Dialog(onDismissRequest = { showFullProof = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black,
                modifier = Modifier.fillMaxWidth().clickable { showFullProof = false }
            ) {
                Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        bitmap = proofBitmap.asImageBitmap(),
                        contentDescription = "Full payment screenshot proof",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(420.dp)
                    )
                    TextButton(onClick = { showFullProof = false }) {
                        Text("Close Preview", color = Color.White)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminTicketReplyDialog(
    ticket: SupportTicket,
    businessPhone: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (status: String, reply: String) -> Unit
) {
    val context = LocalContext.current
    var status by remember(ticket.id) { mutableStateOf(ticket.status.ifBlank { "OPEN" }) }
    var reply by remember(ticket.id) { mutableStateOf(ticket.adminReply) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(ticket.subject, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${ticket.businessName} • ${formatTimestampDate(ticket.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(ticket.message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                }

                Text("Status", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("OPEN", "IN_PROGRESS", "RESOLVED").forEach { s ->
                        FilterChip(selected = status == s, onClick = { status = s }, label = { Text(s.replace("_", " ")) })
                    }
                }

                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    label = { Text("Admin Reply") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("admin_ticket_reply_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Issue resolved. Please restart the app.",
                        "Our team is checking this right now.",
                        "Please share a screenshot on WhatsApp."
                    ).forEach { tpl ->
                        FilterChip(selected = reply == tpl, onClick = { reply = tpl }, label = { Text(tpl.take(24) + if (tpl.length > 24) "..." else "", style = MaterialTheme.typography.labelSmall) })
                    }
                }

                if (businessPhone.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val msg = "Assalam o Alaikum ${ticket.businessName}! Ticket '${ticket.subject}': ${reply.ifBlank { "Hum aap ka masla check kar rahe hain." }}"
                            shareViaWhatsApp(context, businessPhone, msg)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Reply via WhatsApp", color = SuccessGreen, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && reply.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                onClick = { onSubmit(status, reply.trim()) },
                modifier = Modifier.testTag("admin_ticket_save_button")
            ) { Text(if (busy) "Saving..." else "Save Reply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
internal fun AdminExportDialog(
    businesses: List<Business>,
    payments: List<SubscriptionPayment>,
    tickets: List<SupportTicket>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val approvedRev = payments.filter { it.status == "APPROVED" }.sumOf { it.amountPkr }
    val pendingRev = payments.filter { it.status == "PENDING" }.sumOf { it.amountPkr }
    val summary = remember(businesses, payments, tickets) {
        buildString {
            appendLine("AT POS TRADER — SUPER ADMIN REPORT")
            appendLine("==================================")
            appendLine("Total Businesses : ${businesses.size}")
            appendLine("Active Stores    : ${businesses.count { it.businessStatus == "ACTIVE" }}")
            appendLine("Trial Stores     : ${businesses.count { it.subscriptionStatus == "TRIAL" }}")
            appendLine("Paid Active      : ${businesses.count { it.subscriptionStatus == "ACTIVE" }}")
            appendLine("Suspended        : ${businesses.count { it.businessStatus != "ACTIVE" }}")
            appendLine("----------------------------------")
            appendLine("Approved Revenue : ${formatPkr(approvedRev)}")
            appendLine("Pending Payments : ${payments.count { it.status == "PENDING" }} (${formatPkr(pendingRev)})")
            appendLine("Open Tickets     : ${tickets.count { it.status != "RESOLVED" }}")
            appendLine("==================================")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Download, contentDescription = null, tint = PrimaryTeal)
                Text("Export Admin Data")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("Businesses CSV", "${businesses.size} stores • plans, phones & expiry") {
                        CsvExportManager.exportAdminBusinessesCsv(context, businesses)
                    },
                    Triple("Subscription Payments CSV", "${payments.size} proofs • TID, status & revenue") {
                        CsvExportManager.exportAdminPaymentsCsv(context, payments)
                    },
                    Triple("Support Tickets CSV", "${tickets.size} tickets • replies & statuses") {
                        CsvExportManager.exportAdminTicketsCsv(context, tickets)
                    }
                ).forEach { (title, sub, action) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LightTeal.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, PrimaryTeal.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth().clickable { action() }
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(title, style = MaterialTheme.typography.labelLarge, color = PrimaryTeal, fontWeight = FontWeight.Bold)
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                OutlinedButton(
                    onClick = { shareText(context, "AT POS TRADER Admin Summary", summary) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Executive Text Summary")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
