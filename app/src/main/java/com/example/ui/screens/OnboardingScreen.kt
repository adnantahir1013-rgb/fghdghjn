package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.BusinessTemplates
import com.example.ui.components.AtPosHeader
import com.example.ui.theme.AppRadii
import com.example.ui.theme.LightTeal
import com.example.ui.theme.PrimaryTeal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    busy: Boolean,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onCreateBusiness: (
        name: String,
        businessType: String,
        phone: String,
        address: String,
        city: String,
        currency: String,
        taxEnabled: Boolean,
        taxRatePercent: Double,
        receiptFooter: String,
        referredByCode: String
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var selectedTypeId by remember { mutableStateOf(BusinessTemplates.allCategories.first().id) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Lahore") }
    var currency by remember { mutableStateOf("PKR") }
    var taxEnabled by remember { mutableStateOf(false) }
    var taxRateText by remember { mutableStateOf("18") }
    var receiptFooter by remember { mutableStateOf("Thank you for shopping with us!") }
    var referredByCode by remember { mutableStateOf("") }

    val template = remember(selectedTypeId) { BusinessTemplates.forType(selectedTypeId) }
    val stepTitles = listOf("Select Business Type", "Business Details", "Tax & Receipt Setup")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(
            title = "Setup Your Business",
            subtitle = "Step ${step + 1} of 3 • ${stepTitles[step]}",
            onBack = if (step > 0) ({ step -= 1 }) else if (canGoBack) onBack else null
        )

        LinearProgressIndicator(
            progress = { (step + 1) / 3f },
            color = PrimaryTeal,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (step) {
                    0 -> {
                        Text(
                            text = "Choose your industry template. Units, categories, and modules will be auto-configured for you.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            BusinessTemplates.allCategories.forEach { cat ->
                                val selected = cat.id == selectedTypeId
                                val catProfile = remember(cat.id) { com.example.core.IndustryProfiles.forType(cat.id) }
                                Surface(
                                    shape = RoundedCornerShape(AppRadii.button),
                                    color = if (selected) catProfile.accentColor.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) catProfile.accentColor else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier
                                        .clickable { selectedTypeId = cat.id }
                                        .testTag("biz_type_${cat.id.lowercase().replace(" ", "_")}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = catProfile.icon,
                                            contentDescription = null,
                                            tint = if (selected) catProfile.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = cat.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) catProfile.accentColor else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        // Auto-configured preview card with "What changes in POS"
                        val activeProf = remember(selectedTypeId) { com.example.core.IndustryProfiles.forType(selectedTypeId) }
                        val posChanges = remember(activeProf) {
                            buildList {
                                if (activeProf.showTablesKot) add("Dine-In / Takeaway / Delivery, T1–T12 occupancy & KOT print (no prices)")
                                if (activeProf.showWeightChips) add("One-tap 0.25 / 0.5 / 1 / 2 weight chips & live decimal pricing")
                                if (activeProf.showExpiryFocus) add("Batch & Expiry badges + expired batch warning (Owner override)")
                                if (activeProf.showImeiWarranty) add("IMEI / Serial search priority, duplicate block & warranty on receipt")
                                if (activeProf.showVariantFocus) add("Size / Color variant chips directly on product picker")
                                if (activeProf.defaultWholesaleOn) add("Wholesale rate default, bulk qty chips & CNIC/NTN at checkout")
                                if (isEmpty()) add("Ultra-fast 2-column grid billing with instant cash/digital checkout")
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = activeProf.softBg.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, activeProf.accentColor.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(activeProf.icon, contentDescription = null, tint = activeProf.accentColor)
                                    Text(
                                        text = "What changes in POS (${template.label})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = activeProf.accentColor
                                    )
                                }
                                Text(
                                    text = activeProf.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                posChanges.forEach { change ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = activeProf.accentColor, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                        Text(change, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                                Text(
                                    text = "Units: ${template.defaultUnits.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    1 -> {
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
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text("Business / Shop Name *") },
                                    placeholder = { Text("e.g. Al-Madina Traders") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("onboarding_business_name_input")
                                )
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    label = { Text("Phone / WhatsApp Number") },
                                    placeholder = { Text("0300-1234567") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text("City") },
                                    placeholder = { Text("Lahore / Karachi / Islamabad") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = address,
                                    onValueChange = { address = it },
                                    label = { Text("Shop Address") },
                                    placeholder = { Text("Main Bazaar, Block B") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = referredByCode,
                                    onValueChange = { referredByCode = it.uppercase().replace(" ", "").take(32) },
                                    label = { Text("Referral Code (Optional)") },
                                    placeholder = { Text("e.g. AT12AB34 — earn bonus days on upgrade") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("onboarding_referral_input")
                                )
                            }
                        }
                    }

                    else -> {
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
                                OutlinedTextField(
                                    value = currency,
                                    onValueChange = { currency = it.uppercase().take(5) },
                                    label = { Text("Currency Code") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Enable GST / Sales Tax", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Automatically add tax on POS bills",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                                }
                                if (taxEnabled) {
                                    OutlinedTextField(
                                        value = taxRateText,
                                        onValueChange = { taxRateText = it },
                                        label = { Text("Tax Rate (%)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                OutlinedTextField(
                                    value = receiptFooter,
                                    onValueChange = { receiptFooter = it },
                                    label = { Text("Receipt Footer Message") },
                                    minLines = 2,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = LightTeal,
                            border = BorderStroke(1.dp, PrimaryTeal.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Ready to Launch",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryTeal
                                )
                                Text(
                                    text = "${name.ifBlank { "Your Business" }} • ${template.label} • $city",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Includes 14-day free trial with POS, Khata, Inventory, Expenses, and Reports.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        when (step) {
                            0 -> step = 1
                            1 -> if (name.isNotBlank()) step = 2
                            else -> onCreateBusiness(
                                name.trim().ifBlank { "My Store" },
                                selectedTypeId,
                                phone.trim(),
                                address.trim(),
                                city.trim(),
                                currency.ifBlank { "PKR" },
                                taxEnabled,
                                taxRateText.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.0,
                                receiptFooter.trim(),
                                referredByCode.trim()
                            )
                        }
                    },
                    enabled = !busy && (step != 1 || name.isNotBlank()),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                    modifier = Modifier
                        .weight(if (step > 0) 2f else 1f)
                        .height(50.dp)
                        .testTag("onboarding_continue_button")
                ) {
                    if (busy) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    } else {
                        Text(
                            text = if (step < 2) "Continue" else "Complete Setup",
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
