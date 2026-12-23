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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BluetoothPrinterManager
import com.example.core.IndustryProfiles
import com.example.core.ShiftLockManager
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.AtPosHeader
import com.example.ui.components.BluetoothPrinterPickerDialog
import com.example.ui.state.AppScreen
import com.example.ui.state.AppUiState
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.LocalBottomDockPadding
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun MoreScreen(
    state: AppUiState,
    onNavigate: (AppScreen) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val biz = state.activeBusiness
    val profile = remember(biz?.businessType) { IndustryProfiles.forBusiness(biz) }
    val shiftState by ShiftLockManager.state.collectAsStateWithLifecycle()
    var showPrinterDialog by remember { mutableStateOf(false) }
    val savedPrinter = remember(showPrinterDialog) { BluetoothPrinterManager.getSavedPrinter(context) }
    val savedWidth = remember(showPrinterDialog) { BluetoothPrinterManager.getSavedWidth(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(
            title = "More Modules",
            subtitle = biz?.name,
            badgeText = profile.shortLabel
        )

        val bottomDockPad = LocalBottomDockPadding.current
        LazyColumn(
            contentPadding = PaddingValues(
                start = AppSpacing.lg,
                end = AppSpacing.lg,
                top = AppSpacing.lg,
                bottom = AppSpacing.lg + bottomDockPad
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(AppRadii.card),
                    color = profile.accentColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, profile.accentColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (state.isOwnerOrManager) Modifier.clickable { onNavigate(AppScreen.StaffSettings) } else Modifier)
                        .testTag("more_active_mode_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(profile.accentColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = profile.icon,
                                contentDescription = profile.modeBadge,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = profile.modeBadge,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = profile.accentColor
                            )
                            Text(
                                text = profile.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (state.isOwnerOrManager) {
                            Text(
                                text = "Switch",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = profile.accentColor
                            )
                        } else {
                            Icon(Icons.Filled.Lock, contentDescription = "Owner or Manager only", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            item {
                Text("Operations", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val softAccent = profile.accentColor.copy(alpha = 0.14f)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModuleTile(profile.icon, profile.navItemsLabel, profile.accentColor, softAccent, Modifier.weight(1f)) { onNavigate(AppScreen.Products) }
                        if (profile.showKhataFocus) {
                            ModuleTile(Icons.Filled.AccountBalanceWallet, "Khata", SuccessGreen, SuccessGreen.copy(alpha = 0.14f), Modifier.weight(1f)) { onNavigate(AppScreen.Khata) }
                        } else if (state.isOwnerOrManager) {
                            ModuleTile(Icons.Filled.Settings, "Mode", profile.accentColor, softAccent, Modifier.weight(1f)) { onNavigate(AppScreen.StaffSettings) }
                        } else {
                            ModuleTile(Icons.Filled.Inventory2, "POS", profile.accentColor, softAccent, Modifier.weight(1f)) { onNavigate(AppScreen.Pos) }
                        }
                        ModuleTile(Icons.Filled.ShoppingBag, if (profile.showTablesKot) "Stock In" else "Purchases", InfoIndigo, InfoIndigo.copy(alpha = 0.14f), Modifier.weight(1f)) { onNavigate(AppScreen.Purchases) }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModuleTile(Icons.Filled.MoneyOff, "Expenses", ErrorRed, ErrorRed.copy(alpha = 0.14f), Modifier.weight(1f)) { onNavigate(AppScreen.Expenses) }
                        ModuleTile(Icons.Filled.ReceiptLong, if (profile.showDocumentsFocus) "Quotes/DC" else "Documents", WarningAmber, WarningAmber.copy(alpha = 0.14f), Modifier.weight(1f)) { onNavigate(AppScreen.Documents) }
                        ModuleTile(Icons.Filled.Settings, "Settings", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), Modifier.weight(1f)) { onNavigate(AppScreen.StaffSettings) }
                    }
                }
            }

            item {
                Text("Account & Settings", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        if (!profile.showTablesKot) {
                            SettingsRow(
                                Icons.Filled.VerifiedUser,
                                "IMEI & Warranty Tracker",
                                if (profile.showImeiWarranty) "Primary tool • ${state.warrantyRecords.size} serials tracked"
                                else "${state.warrantyRecords.size} serials tracked • Search & claim slips",
                                "more_warranty",
                                tint = if (profile.showImeiWarranty) profile.accentColor else MaterialTheme.colorScheme.onSurface
                            ) {
                                onNavigate(AppScreen.Warranty)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        SettingsRow(Icons.Filled.Settings, "Staff, Mode & Settings", "Switch shop type, roles, tax & footer", "more_settings") {
                            onNavigate(AppScreen.StaffSettings)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRow(
                            Icons.Filled.Bluetooth,
                            "Thermal Printer ($savedWidth)",
                            savedPrinter?.name ?: "Pair 58mm / 80mm Bluetooth printer",
                            "more_thermal_printer"
                        ) {
                            showPrinterDialog = true
                        }
                        if (shiftState.pinEnabled) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsRow(
                                Icons.Filled.Lock,
                                "Lock Counter",
                                "Active cashier: ${shiftState.activeCashierName}",
                                "more_lock_counter"
                            ) {
                                ShiftLockManager.lockCounter()
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRow(Icons.Filled.WorkspacePremium, "Subscription & Plans", "${biz?.planId ?: "STARTER"} • ${biz?.subscriptionStatus ?: "TRIAL"}", "more_subscription") {
                            onNavigate(AppScreen.Subscription)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRow(Icons.AutoMirrored.Filled.HelpOutline, "Support & Help", "Submit ticket & view admin replies", "more_support") {
                            onNavigate(AppScreen.Support)
                        }
                        if (state.isSuperAdmin) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SettingsRow(Icons.Filled.AdminPanelSettings, "Super Admin Panel", "Businesses, payments & support tickets", "more_super_admin", PrimaryTeal) {
                                onNavigate(AppScreen.SuperAdmin)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRow(Icons.Filled.SwapHoriz, "Switch Business", "Manage another store or create new", "more_switch_biz") {
                            onNavigate(AppScreen.BusinessPicker)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsRow(Icons.AutoMirrored.Filled.Logout, "Sign Out", state.profile?.email.orEmpty(), "more_sign_out", ErrorRed) {
                            onSignOut()
                        }
                    }
                }
            }
        }
    }

    if (showPrinterDialog) {
        BluetoothPrinterPickerDialog(
            businessName = biz?.name ?: "AT POS TRADER",
            onDismiss = { showPrinterDialog = false }
        )
    }
}

@Composable
private fun ModuleTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (tint == ErrorRed) ErrorRed else PrimaryTeal, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = tint)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
