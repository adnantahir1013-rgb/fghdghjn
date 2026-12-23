package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.ProofImageHelper
import com.example.core.SubscriptionPlans
import com.example.core.formatPkr
import com.example.core.formatTimestampDate
import com.example.core.shareViaWhatsApp
import com.example.data.model.PromoCoupon
import com.example.ui.components.AtPosHeader
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.state.AppUiState
import com.example.ui.state.AppViewModel
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun SubscriptionScreen(
    state: AppUiState,
    viewModel: AppViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val biz = state.activeBusiness
    val cfg = state.platformConfig
    val plansList = remember(cfg) { SubscriptionPlans.allWithConfig(cfg) }
    val currentPlan = remember(biz?.planId, cfg) { SubscriptionPlans.byIdWithConfig(biz?.planId ?: "STARTER", cfg) }

    var cycle by remember { mutableStateOf("MONTHLY") } // MONTHLY | YEARLY
    var selectedPlanId by remember { mutableStateOf(currentPlan.id) }
    var method by remember { mutableStateOf("JAZZCASH") }
    var txnId by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var couponInput by remember { mutableStateOf("") }
    var appliedCoupon by remember { mutableStateOf<PromoCoupon?>(null) }
    var couponError by remember { mutableStateOf<String?>(null) }
    var proofBase64 by remember { mutableStateOf("") }
    var proofError by remember { mutableStateOf<String?>(null) }
    var compressing by remember { mutableStateOf(false) }
    var copiedAccount by remember { mutableStateOf(false) }
    var copiedReferral by remember { mutableStateOf(false) }

    val proofBitmap = remember(proofBase64) { ProofImageHelper.decodeBase64ToBitmap(proofBase64) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            compressing = true
            proofError = null
            scope.launch {
                val res = ProofImageHelper.compressUriToBase64(context, uri)
                compressing = false
                res.onSuccess { proofBase64 = it }
                    .onFailure { proofError = it.message ?: "Could not load screenshot." }
            }
        }
    }

    val selectedPlan = remember(selectedPlanId, cfg) { SubscriptionPlans.byIdWithConfig(selectedPlanId, cfg) }
    val originalAmountPkr = if (cycle == "YEARLY") selectedPlan.yearlyPricePkr else selectedPlan.monthlyPricePkr
    val discountAmountPkr = remember(appliedCoupon, originalAmountPkr) {
        val c = appliedCoupon ?: return@remember 0.0
        val raw = if (c.discountType == "FIXED") c.discountValue else originalAmountPkr * (c.discountValue / 100.0)
        raw.coerceIn(0.0, (originalAmountPkr - 1.0).coerceAtLeast(0.0))
    }
    val amountPkr = (originalAmountPkr - discountAmountPkr).coerceAtLeast(1.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(
            title = "Subscription & Plans",
            subtitle = "Current: ${currentPlan.name} (${biz?.subscriptionStatus ?: "TRIAL"})",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Current Plan Banner
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = com.example.ui.theme.DarkTeal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Current Plan", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                            Text(currentPlan.name, style = MaterialTheme.typography.headlineLarge, color = Color.White)
                            Text(
                                "${biz?.subscriptionStatus ?: "TRIAL"} · ${biz?.name.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                        StatusPill(
                            text = biz?.subscriptionStatus ?: "TRIAL",
                            tone = if (biz?.subscriptionStatus == "ACTIVE") BadgeTone.SUCCESS else BadgeTone.WARNING,
                            icon = Icons.Filled.CheckCircle
                        )
                    }
                }
            }

            // Usage Meter
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Plan Usage (${currentPlan.name})", style = MaterialTheme.typography.titleMedium)
                        Text("Products: ${state.products.size} / ${currentPlan.maxProducts}", style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(
                            progress = { (state.products.size.toFloat() / currentPlan.maxProducts.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            color = PrimaryTeal,
                            modifier = Modifier.fillMaxWidth().height(6.dp)
                        )
                        Text("Staff: ${state.staff.size} / ${currentPlan.maxStaff} • Branches: ${state.branches.size} / ${currentPlan.maxBranches}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Refer & Earn Card (#4)
            if (biz != null && biz.referralCode.isNotBlank() && cfg.referralBonusDays > 0L) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFE7F9F1),
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = SuccessGreen)
                                    Text("Refer & Earn +${cfg.referralBonusDays} Days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SuccessGreen)
                                }
                                StatusPill("${biz.referralCount} Referred", BadgeTone.SUCCESS)
                            }
                            Text(
                                "Share your code with another shopkeeper. When their first plan upgrade is approved, both stores get +${cfg.referralBonusDays} bonus days free!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(biz.referralCode, style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = PrimaryTeal)
                                        if (copiedReferral) {
                                            Text("Code copied!", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                                        }
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cm?.setPrimaryClip(ClipData.newPlainText("Referral Code", biz.referralCode))
                                                copiedReferral = true
                                            },
                                            modifier = Modifier.testTag("sub_copy_referral")
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy referral code", tint = PrimaryTeal)
                                        }
                                        IconButton(
                                            onClick = {
                                                val msg = "Assalam-o-Alaikum! Use AT POS TRADER for your shop billing & Khata. Enter my referral code ${biz.referralCode} during setup and both of us get +${cfg.referralBonusDays} bonus days free on plan upgrade!"
                                                shareViaWhatsApp(context, "", msg)
                                            },
                                            modifier = Modifier.testTag("sub_share_referral")
                                        ) {
                                            Icon(Icons.Filled.Share, contentDescription = "Share referral code on WhatsApp", tint = SuccessGreen)
                                        }
                                    }
                                }
                            }
                            if (biz.referredByCode.isNotBlank() && !biz.referralRewarded) {
                                Text(
                                    "Referred by ${biz.referredByCode} — bonus unlocks on your first approved upgrade.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryTeal
                                )
                            }
                        }
                    }
                }
            }

            // Billing Cycle Toggle
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = cycle == "MONTHLY", onClick = { cycle = "MONTHLY" }, label = { Text("Monthly") })
                    FilterChip(selected = cycle == "YEARLY", onClick = { cycle = "YEARLY" }, label = { Text("Yearly (Save More)") })
                }
            }

            // Dynamic Plan Cards
            items(plansList, key = { it.id }) { plan ->
                val selected = plan.id == selectedPlanId
                val isCurrent = plan.id == currentPlan.id
                val price = if (cycle == "YEARLY") plan.yearlyPricePkr else plan.monthlyPricePkr
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) LightTeal else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (selected || isCurrent) 2.dp else 1.dp,
                        if (selected || isCurrent) PrimaryTeal else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPlanId = plan.id }
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(plan.name, style = MaterialTheme.typography.titleLarge)
                                if (isCurrent) {
                                    StatusPill("Current", BadgeTone.NEUTRAL)
                                }
                            }
                            Text("${formatPkr(price)}/${if (cycle == "YEARLY") "yr" else "mo"}", style = MaterialTheme.typography.titleMedium, color = PrimaryTeal, fontWeight = FontWeight.Bold)
                        }
                        plan.highlights.forEach { h ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                Text(h, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            // Manual Payment Proof Submission (Dynamic Accounts + Promo Coupon + Screenshot Proof)
            item {
                val (accTitle, accNumber, accExtra) = when (method) {
                    "EASYPAISA" -> Triple(cfg.easypaisaName.ifBlank { "AT POS TRADER" }, cfg.easypaisaNumber, "Easypaisa")
                    "BANK_TRANSFER" -> Triple(cfg.bankAccountTitle.ifBlank { "AT POS TRADER" }, cfg.bankAccountNumber, cfg.bankName.ifBlank { "Bank Transfer" })
                    else -> Triple(cfg.jazzCashName.ifBlank { "AT POS TRADER" }, cfg.jazzCashNumber, "JazzCash")
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Submit Manual Payment Proof", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Send ${formatPkr(amountPkr)} via JazzCash / Easypaisa / Bank Transfer and submit your Transaction ID & screenshot below for quick verification.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("JAZZCASH" to "JazzCash", "EASYPAISA" to "Easypaisa", "BANK_TRANSFER" to "Bank").forEach { (id, label) ->
                                FilterChip(
                                    selected = method == id,
                                    onClick = { method = id; copiedAccount = false },
                                    label = { Text(label) }
                                )
                            }
                        }

                        // Live Admin-Configured Payment Account Card
                        if (accNumber.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = LightTeal.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, PrimaryTeal.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(12.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("$accExtra • $accTitle", style = MaterialTheme.typography.labelLarge, color = PrimaryTeal, fontWeight = FontWeight.Bold)
                                        Text(accNumber, style = MonoCodeStyle)
                                        if (copiedAccount) {
                                            Text("Account number copied!", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText(accExtra, accNumber))
                                            copiedAccount = true
                                        }
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy account number", tint = PrimaryTeal)
                                    }
                                }
                            }
                        }

                        // Promo / Discount Coupon Input
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = couponInput,
                                onValueChange = {
                                    couponInput = it.uppercase().replace(" ", "")
                                    couponError = null
                                },
                                label = { Text("Promo Code (optional)") },
                                leadingIcon = { Icon(Icons.Filled.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("sub_coupon_input")
                            )
                            if (appliedCoupon != null) {
                                TextButton(onClick = { appliedCoupon = null; couponInput = ""; couponError = null }) {
                                    Text("Remove", color = ErrorRed)
                                }
                            } else {
                                OutlinedButton(
                                    enabled = !state.busy && couponInput.trim().length >= 3,
                                    shape = RoundedCornerShape(10.dp),
                                    onClick = {
                                        viewModel.validatePromoCoupon(couponInput) { c, err ->
                                            appliedCoupon = c
                                            couponError = err
                                        }
                                    },
                                    modifier = Modifier.height(52.dp).testTag("sub_coupon_apply")
                                ) { Text("Apply") }
                            }
                        }
                        if (couponError != null) {
                            Text(couponError!!, style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                        }
                        if (appliedCoupon != null && discountAmountPkr > 0.0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFE7F9F1),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Coupon ${appliedCoupon!!.code} applied! Original ${formatPkr(originalAmountPkr)} − ${formatPkr(discountAmountPkr)} = ${formatPkr(amountPkr)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        OutlinedTextField(txnId, { txnId = it }, label = { Text("Transaction / TID Reference *") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("sub_txn_id_input"))
                        OutlinedTextField(notes, { notes = it }, label = { Text("Sender Name / Account Note") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                        // Zero-Permission Photo Picker Screenshot Proof
                        if (proofBitmap != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, PrimaryTeal.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Receipt Screenshot Attached", style = MaterialTheme.typography.labelLarge, color = SuccessGreen, fontWeight = FontWeight.Bold)
                                        IconButton(onClick = { proofBase64 = ""; proofError = null }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Remove screenshot", tint = ErrorRed)
                                        }
                                    }
                                    Image(
                                        bitmap = proofBitmap.asImageBitmap(),
                                        contentDescription = "Selected payment receipt screenshot",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                enabled = !compressing,
                                shape = RoundedCornerShape(12.dp),
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sub_pick_screenshot_button")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (compressing) "Optimizing screenshot..." else "Attach Receipt Screenshot (Optional)")
                            }
                        }
                        if (proofError != null) {
                            Text(proofError!!, style = MaterialTheme.typography.labelSmall, color = ErrorRed)
                        }

                        Button(
                            onClick = {
                                viewModel.submitSubscriptionPayment(
                                    planId = selectedPlanId,
                                    cycle = cycle,
                                    amountPkr = amountPkr,
                                    method = method,
                                    txnId = txnId.trim(),
                                    notes = notes.trim(),
                                    originalAmountPkr = originalAmountPkr,
                                    discountAmountPkr = discountAmountPkr,
                                    promoCode = appliedCoupon?.code.orEmpty(),
                                    proofImageBase64 = proofBase64
                                ) {
                                    txnId = ""
                                    notes = ""
                                    appliedCoupon = null
                                    couponInput = ""
                                    proofBase64 = ""
                                }
                            },
                            enabled = !state.busy && !compressing && txnId.trim().length >= 3,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sub_submit_proof_button")
                        ) { Text("Submit ${formatPkr(amountPkr)} Proof") }
                    }
                }
            }

            if (state.subscriptionPayments.isNotEmpty()) {
                item { Text("Payment Verification History", style = MaterialTheme.typography.titleMedium) }
                items(state.subscriptionPayments, key = { it.id }) { p ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${p.planId} (${p.billingCycle}) • ${formatPkr(p.amountPkr)}", style = MaterialTheme.typography.labelLarge)
                                Text("${p.paymentMethod.replace("_", " ")} • TID: ${p.transactionId} • ${formatTimestampDate(p.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (p.promoCode.isNotBlank() || p.proofImageBase64.isNotBlank()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                        if (p.promoCode.isNotBlank()) StatusPill("Coupon: ${p.promoCode}", BadgeTone.SUCCESS)
                                        if (p.proofImageBase64.isNotBlank()) StatusPill("Screenshot", BadgeTone.NEUTRAL)
                                    }
                                }
                                if (p.notes.isNotBlank()) Text("Sender: ${p.notes}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (p.adminNote.isNotBlank()) Text("Admin: ${p.adminNote}", style = MaterialTheme.typography.labelSmall, color = PrimaryTeal)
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
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

