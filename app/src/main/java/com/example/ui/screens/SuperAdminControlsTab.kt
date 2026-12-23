package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.formatPkr
import com.example.core.formatTimestampDate
import com.example.core.formatTimestampTime
import com.example.data.model.AdminAuditLog
import com.example.data.model.PlatformConfig
import com.example.data.model.PromoCoupon
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminControlsTab(
    config: PlatformConfig,
    coupons: List<PromoCoupon>,
    busy: Boolean,
    onSaveConfig: (PlatformConfig, String) -> Unit,
    onSaveCoupon: (code: String, desc: String, type: String, value: Double, maxUses: Long, expiresAtMillis: Long, onDone: () -> Unit) -> Unit,
    onToggleCoupon: (PromoCoupon, Boolean) -> Unit,
    onDeleteCoupon: (String) -> Unit
) {
    var section by remember { mutableStateOf("BROADCAST") } // BROADCAST | PRICING | COUPONS
    var showCouponDialog by remember { mutableStateOf(false) }

    // Draft announcement state synced when server config changes
    var annEnabled by remember(config.announcementEnabled, config.updatedAt?.seconds) { mutableStateOf(config.announcementEnabled) }
    var annTitle by remember(config.announcementTitle, config.updatedAt?.seconds) { mutableStateOf(config.announcementTitle) }
    var annMessage by remember(config.announcementMessage, config.updatedAt?.seconds) { mutableStateOf(config.announcementMessage) }
    var annType by remember(config.announcementType, config.updatedAt?.seconds) { mutableStateOf(config.announcementType.ifBlank { "INFO" }) }

    // Draft accounts & pricing state
    var jcName by remember(config.jazzCashName, config.updatedAt?.seconds) { mutableStateOf(config.jazzCashName) }
    var jcNum by remember(config.jazzCashNumber, config.updatedAt?.seconds) { mutableStateOf(config.jazzCashNumber) }
    var epName by remember(config.easypaisaName, config.updatedAt?.seconds) { mutableStateOf(config.easypaisaName) }
    var epNum by remember(config.easypaisaNumber, config.updatedAt?.seconds) { mutableStateOf(config.easypaisaNumber) }
    var bankName by remember(config.bankName, config.updatedAt?.seconds) { mutableStateOf(config.bankName) }
    var bankTitle by remember(config.bankAccountTitle, config.updatedAt?.seconds) { mutableStateOf(config.bankAccountTitle) }
    var bankNum by remember(config.bankAccountNumber, config.updatedAt?.seconds) { mutableStateOf(config.bankAccountNumber) }
    var supportWa by remember(config.supportWhatsapp, config.updatedAt?.seconds) { mutableStateOf(config.supportWhatsapp) }
    var trialDays by remember(config.trialDays, config.updatedAt?.seconds) { mutableStateOf(config.trialDays.toString()) }
    var starterMo by remember(config.starterMonthly, config.updatedAt?.seconds) { mutableStateOf(config.starterMonthly.toLong().toString()) }
    var starterYr by remember(config.starterYearly, config.updatedAt?.seconds) { mutableStateOf(config.starterYearly.toLong().toString()) }
    var proMo by remember(config.proMonthly, config.updatedAt?.seconds) { mutableStateOf(config.proMonthly.toLong().toString()) }
    var proYr by remember(config.proYearly, config.updatedAt?.seconds) { mutableStateOf(config.proYearly.toLong().toString()) }
    var bizMo by remember(config.businessMonthly, config.updatedAt?.seconds) { mutableStateOf(config.businessMonthly.toLong().toString()) }
    var bizYr by remember(config.businessYearly, config.updatedAt?.seconds) { mutableStateOf(config.businessYearly.toLong().toString()) }

    // Draft maintenance, update alert & referral bonus state
    var maintEnabled by remember(config.maintenanceEnabled, config.updatedAt?.seconds) { mutableStateOf(config.maintenanceEnabled) }
    var maintMessage by remember(config.maintenanceMessage, config.updatedAt?.seconds) { mutableStateOf(config.maintenanceMessage) }
    var minVerCode by remember(config.minVersionCode, config.updatedAt?.seconds) { mutableStateOf(config.minVersionCode.toString()) }
    var updateMessage by remember(config.updateMessage, config.updatedAt?.seconds) { mutableStateOf(config.updateMessage) }
    var refBonusDays by remember(config.referralBonusDays, config.updatedAt?.seconds) { mutableStateOf(config.referralBonusDays.toString()) }

    fun buildUpdatedConfig(): PlatformConfig = config.copy(
        announcementEnabled = annEnabled,
        announcementTitle = annTitle.trim(),
        announcementMessage = annMessage.trim(),
        announcementType = annType,
        jazzCashName = jcName.trim(),
        jazzCashNumber = jcNum.trim(),
        easypaisaName = epName.trim(),
        easypaisaNumber = epNum.trim(),
        bankName = bankName.trim(),
        bankAccountTitle = bankTitle.trim(),
        bankAccountNumber = bankNum.trim(),
        supportWhatsapp = supportWa.trim(),
        trialDays = (trialDays.toLongOrNull() ?: config.trialDays).coerceIn(1L, 90L),
        starterMonthly = (starterMo.toDoubleOrNull() ?: config.starterMonthly).coerceAtLeast(1.0),
        starterYearly = (starterYr.toDoubleOrNull() ?: config.starterYearly).coerceAtLeast(1.0),
        proMonthly = (proMo.toDoubleOrNull() ?: config.proMonthly).coerceAtLeast(1.0),
        proYearly = (proYr.toDoubleOrNull() ?: config.proYearly).coerceAtLeast(1.0),
        businessMonthly = (bizMo.toDoubleOrNull() ?: config.businessMonthly).coerceAtLeast(1.0),
        businessYearly = (bizYr.toDoubleOrNull() ?: config.businessYearly).coerceAtLeast(1.0),
        maintenanceEnabled = maintEnabled,
        maintenanceMessage = maintMessage.trim(),
        minVersionCode = (minVerCode.toLongOrNull() ?: config.minVersionCode).coerceAtLeast(0L),
        updateMessage = updateMessage.trim(),
        referralBonusDays = (refBonusDays.toLongOrNull() ?: config.referralBonusDays).coerceIn(0L, 90L)
    )

    Column {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = section == "BROADCAST",
                    onClick = { section = "BROADCAST" },
                    label = { Text("Broadcast") },
                    leadingIcon = { Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("admin_ctrl_broadcast")
                )
            }
            item {
                FilterChip(
                    selected = section == "PRICING",
                    onClick = { section = "PRICING" },
                    label = { Text("Plans & Accounts") },
                    leadingIcon = { Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("admin_ctrl_pricing")
                )
            }
            item {
                FilterChip(
                    selected = section == "COUPONS",
                    onClick = { section = "COUPONS" },
                    label = { Text("Coupons (${coupons.size})") },
                    leadingIcon = { Icon(Icons.Filled.ConfirmationNumber, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("admin_ctrl_coupons")
                )
            }
            item {
                FilterChip(
                    selected = section == "SYSTEM",
                    onClick = { section = "SYSTEM" },
                    label = { Text("System & Ref") },
                    leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("admin_ctrl_system")
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when (section) {
            "BROADCAST" -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Broadcast Banner", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("Show notice live on every shop dashboard", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = annEnabled,
                                        onCheckedChange = { annEnabled = it },
                                        modifier = Modifier.testTag("admin_ann_switch")
                                    )
                                }

                                Text("Banner Tone", style = MaterialTheme.typography.labelLarge)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("INFO" to "Info Notice", "PROMO" to "Offer / Eid", "ALERT" to "Maintenance").forEach { (id, lbl) ->
                                        FilterChip(selected = annType == id, onClick = { annType = id }, label = { Text(lbl) })
                                    }
                                }

                                OutlinedTextField(
                                    value = annTitle,
                                    onValueChange = { annTitle = it },
                                    label = { Text("Headline (e.g. Eid Mubarak Offer!)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_ann_title")
                                )
                                OutlinedTextField(
                                    value = annMessage,
                                    onValueChange = { annMessage = it },
                                    label = { Text("Message to all businesses") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_ann_message")
                                )

                                // Live preview
                                if (annTitle.isNotBlank() || annMessage.isNotBlank()) {
                                    Text("Preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    AnnouncementPreviewCard(
                                        title = annTitle.ifBlank { "Announcement" },
                                        message = annMessage,
                                        type = annType
                                    )
                                }

                                Button(
                                    enabled = !busy && (!annEnabled || annMessage.trim().length >= 3),
                                    onClick = {
                                        val updated = buildUpdatedConfig()
                                        val summary = if (updated.announcementEnabled) {
                                            "Broadcast ON (${updated.announcementType}): ${updated.announcementTitle.ifBlank { updated.announcementMessage.take(40) }}"
                                        } else "Broadcast banner turned OFF"
                                        onSaveConfig(updated, summary)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_ann_save")
                                ) {
                                    Text(if (busy) "Saving..." else if (annEnabled) "Publish Broadcast Live" else "Save (Hidden)")
                                }
                            }
                        }
                    }
                }
            }

            "PRICING" -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Payment Accounts (Live in App)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Shopkeepers see these accounts directly on the Subscription screen.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedTextField(jcName, { jcName = it }, label = { Text("JazzCash Account Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(jcNum, { jcNum = it }, label = { Text("JazzCash Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(epName, { epName = it }, label = { Text("Easypaisa Account Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(epNum, { epNum = it }, label = { Text("Easypaisa Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(bankName, { bankName = it }, label = { Text("Bank Name (e.g. Meezan / HBL)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(bankTitle, { bankTitle = it }, label = { Text("Bank Account Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(bankNum, { bankNum = it }, label = { Text("Bank Account / IBAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(supportWa, { supportWa = it }, label = { Text("Support WhatsApp Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Plan Pricing & Trial Days", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    trialDays,
                                    { trialDays = it.filter { c -> c.isDigit() } },
                                    label = { Text("Free Trial Days (new stores)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                PricePairRow("Starter", starterMo, { starterMo = it }, starterYr, { starterYr = it })
                                PricePairRow("Professional", proMo, { proMo = it }, proYr, { proYr = it })
                                PricePairRow("Business", bizMo, { bizMo = it }, bizYr, { bizYr = it })

                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        val updated = buildUpdatedConfig()
                                        val summary = "Updated pricing/accounts (Starter ${updated.starterMonthly.toLong()}, Pro ${updated.proMonthly.toLong()}, Biz ${updated.businessMonthly.toLong()}, Trial ${updated.trialDays}d)"
                                        onSaveConfig(updated, summary)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_pricing_save")
                                ) {
                                    Text(if (busy) "Saving..." else "Save Plans & Accounts Live")
                                }
                            }
                        }
                    }
                }
            }

            "SYSTEM" -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (maintEnabled) ErrorRed.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Filled.Build, contentDescription = null, tint = if (maintEnabled) ErrorRed else PrimaryTeal)
                                        Column {
                                            Text("Maintenance Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("Pause access for non-admin shops during upgrades", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Switch(
                                        checked = maintEnabled,
                                        onCheckedChange = { maintEnabled = it },
                                        modifier = Modifier.testTag("admin_maint_switch")
                                    )
                                }
                                OutlinedTextField(
                                    value = maintMessage,
                                    onValueChange = { maintMessage = it },
                                    label = { Text("Maintenance Message") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_maint_message")
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = PrimaryTeal)
                                    Column {
                                        Text("App Update Alert", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("Warn shops running below minimum version code", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                OutlinedTextField(
                                    value = minVerCode,
                                    onValueChange = { minVerCode = it.filter { c -> c.isDigit() } },
                                    label = { Text("Minimum Version Code (current build: ${com.example.BuildConfig.VERSION_CODE})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_min_version_input")
                                )
                                OutlinedTextField(
                                    value = updateMessage,
                                    onValueChange = { updateMessage = it },
                                    label = { Text("Update Alert Message") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_update_message")
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = SuccessGreen)
                                    Column {
                                        Text("Refer & Earn Program", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("Bonus days awarded to both stores on first approved upgrade", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                OutlinedTextField(
                                    value = refBonusDays,
                                    onValueChange = { refBonusDays = it.filter { c -> c.isDigit() } },
                                    label = { Text("Referral Bonus Days (0–90)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("admin_ref_bonus_input")
                                )
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        val updated = buildUpdatedConfig()
                                        val summary = "System: Maintenance=${if (updated.maintenanceEnabled) "ON" else "OFF"}, MinVer=${updated.minVersionCode}, RefBonus=${updated.referralBonusDays}d"
                                        onSaveConfig(updated, summary)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("admin_system_save")
                                ) {
                                    Text(if (busy) "Saving..." else "Save System & Referral Settings")
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Button(
                            onClick = { showCouponDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_new_coupon_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create Promo / Discount Coupon")
                        }
                    }
                    if (coupons.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "No promo coupons yet. Create one (e.g. EID20) so shopkeepers get a discount on subscription upgrades.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                    items(coupons, key = { it.code }) { c ->
                        val expired = c.expiresAtMillis > 0L && System.currentTimeMillis() > c.expiresAtMillis
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(c.code, style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = PrimaryTeal)
                                        StatusPill(
                                            when {
                                                expired -> "EXPIRED"
                                                c.active -> "ACTIVE"
                                                else -> "PAUSED"
                                            },
                                            when {
                                                expired -> BadgeTone.ERROR
                                                c.active -> BadgeTone.SUCCESS
                                                else -> BadgeTone.WARNING
                                            }
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = c.active,
                                            onCheckedChange = { onToggleCoupon(c, it) }
                                        )
                                        IconButton(onClick = { onDeleteCoupon(c.code) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete coupon ${c.code}", tint = ErrorRed)
                                        }
                                    }
                                }
                                Text(
                                    (if (c.discountType == "FIXED") "${formatPkr(c.discountValue)} OFF" else "${c.discountValue.toInt()}% OFF") +
                                        " • Used: ${c.usedCount}/${if (c.maxUses == 0L) "∞" else c.maxUses}" +
                                        if (c.expiresAtMillis > 0L) " • Ends: ${formatTimestampDate(java.util.Date(c.expiresAtMillis))}" else "",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                if (c.description.isNotBlank()) {
                                    Text(c.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCouponDialog) {
        CreateCouponDialog(
            busy = busy,
            onDismiss = { showCouponDialog = false },
            onSave = { code, desc, type, value, maxUses, expiresAtMillis ->
                onSaveCoupon(code, desc, type, value, maxUses, expiresAtMillis) {
                    showCouponDialog = false
                }
            }
        )
    }
}

@Composable
private fun PricePairRow(
    planLabel: String,
    monthly: String,
    onMonthlyChange: (String) -> Unit,
    yearly: String,
    onYearlyChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$planLabel Plan (PKR)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = monthly,
                onValueChange = { onMonthlyChange(it.filter { c -> c.isDigit() }) },
                label = { Text("Monthly") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = yearly,
                onValueChange = { onYearlyChange(it.filter { c -> c.isDigit() }) },
                label = { Text("Yearly") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun AnnouncementPreviewCard(title: String, message: String, type: String) {
    val (bg, tint, icon) = when (type) {
        "PROMO" -> Triple(Color(0xFFE7F9F1), SuccessGreen, Icons.Filled.LocalOffer)
        "ALERT" -> Triple(Color(0xFFFFEDE8), ErrorRed, Icons.Filled.Warning)
        else -> Triple(LightTeal, PrimaryTeal, Icons.Filled.Info)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = tint, fontWeight = FontWeight.Bold)
                if (message.isNotBlank()) {
                    Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCouponDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (code: String, desc: String, type: String, value: Double, maxUses: Long, expiresAtMillis: Long) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("PERCENT") } // PERCENT | FIXED
    var value by remember { mutableStateOf("20") }
    var maxUses by remember { mutableStateOf("50") }
    var validityDays by remember { mutableStateOf("30") }

    val cleanCode = code.trim().uppercase()
    val valNum = value.toDoubleOrNull() ?: 0.0
    val valid = cleanCode.matches(Regex("^[A-Z0-9_\\-]{3,32}$")) &&
        valNum > 0.0 && (type != "PERCENT" || valNum <= 95.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Promo Coupon", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    code, { code = it.uppercase().replace(" ", "") },
                    label = { Text("Coupon Code (e.g. EID20) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_coupon_code_input")
                )
                OutlinedTextField(
                    desc, { desc = it },
                    label = { Text("Short description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == "PERCENT", onClick = { type = "PERCENT" }, label = { Text("Percentage %") })
                    FilterChip(selected = type == "FIXED", onClick = { type = "FIXED" }, label = { Text("Fixed PKR") })
                }
                OutlinedTextField(
                    value, { value = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(if (type == "PERCENT") "Discount % (1–95) *" else "Discount PKR *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_coupon_value_input")
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        maxUses, { maxUses = it.filter { c -> c.isDigit() } },
                        label = { Text("Max Uses (0=∞)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        validityDays, { validityDays = it.filter { c -> c.isDigit() } },
                        label = { Text("Valid Days (0=∞)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && valid,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                onClick = {
                    val days = validityDays.toLongOrNull() ?: 0L
                    val expiresMs = if (days > 0L) System.currentTimeMillis() + days * 24L * 60L * 60L * 1000L else 0L
                    onSave(cleanCode, desc.trim(), type, valNum, maxUses.toLongOrNull() ?: 0L, expiresMs)
                },
                modifier = Modifier.testTag("admin_coupon_save_button")
            ) { Text("Save Coupon") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
internal fun AdminAuditLogTab(logs: List<AdminAuditLog>) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val filtered = remember(logs, query, filter) {
        val q = query.trim().lowercase()
        logs.filter { log ->
            val matchF = filter == "ALL" || log.targetType == filter
            val matchQ = q.isEmpty() || log.action.lowercase().contains(q) ||
                log.summary.lowercase().contains(q) || log.adminEmail.lowercase().contains(q)
            matchF && matchQ
        }
    }

    Column {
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
                placeholder = { Text("Search audit actions or summaries...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("admin_audit_search")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "PAYMENT", "BUSINESS", "TICKET", "CONFIG", "COUPON").forEach { id ->
                    item {
                        FilterChip(
                            selected = filter == id,
                            onClick = { filter = id },
                            label = { Text(if (id == "ALL") "All (${logs.size})" else id.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = PrimaryTeal)
                            Text("No admin activity recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            items(filtered, key = { it.id }) { log ->
                val tone = when {
                    log.action.contains("APPROVED") || log.action.contains("ACTIVATED") || log.action.contains("CREATED") -> BadgeTone.SUCCESS
                    log.action.contains("REJECTED") || log.action.contains("SUSPENDED") || log.action.contains("DELETED") -> BadgeTone.ERROR
                    else -> BadgeTone.WARNING
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            StatusPill(log.action.replace("_", " "), tone)
                            Text(
                                "${formatTimestampDate(log.createdAt?.toDate())} ${formatTimestampTime(log.createdAt?.toDate())}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${log.targetType} • ${log.adminEmail.ifBlank { "Super Admin" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
