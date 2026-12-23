package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.HeldBill
import com.example.data.model.Product
import com.example.data.model.WarrantyRecord
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.state.CartItem
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.PrimaryTeal

private val WEIGHT_UNITS = setOf("kg", "kgs", "gm", "g", "ltr", "l", "ml", "lb", "lbs")
internal val QUICK_WEIGHT_STEPS = listOf(0.25, 0.5, 1.0, 2.0)

internal fun isWeightBasedUnit(unit: String): Boolean =
    unit.trim().lowercase() in WEIGHT_UNITS

internal fun formatWeightChipLabel(unit: String, qty: Double): String {
    val u = unit.trim().lowercase()
    return when {
        u == "kg" && qty == 0.25 -> "250g"
        u == "kg" && qty == 0.5 -> "500g"
        (u == "ltr" || u == "l") && qty == 0.25 -> "250ml"
        (u == "ltr" || u == "l") && qty == 0.5 -> "500ml"
        qty % 1.0 == 0.0 -> "${qty.toInt()} $unit"
        else -> "$qty $unit"
    }
}

internal fun parseVariantTokens(variantInfo: String): List<String> {
    if (variantInfo.isBlank()) return emptyList()
    return variantInfo
        .split(",", "/")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
}

private val TABLE_LABEL_REGEX = Regex("\\b(T(?:1[0-2]|[1-9]))\\b", RegexOption.IGNORE_CASE)

internal fun computeOccupiedTables(heldBills: List<HeldBill>): Set<String> {
    val out = mutableSetOf<String>()
    heldBills.forEach { bill ->
        if (bill.tableNumber.isNotBlank()) {
            out.add(bill.tableNumber.trim().uppercase())
        } else {
            TABLE_LABEL_REGEX.find(bill.label)?.groupValues?.getOrNull(1)?.let {
                out.add(it.uppercase())
            }
        }
    }
    return out
}

@Composable
internal fun ImeiWarrantyDialog(
    product: Product,
    existingWarranties: List<WarrantyRecord>,
    currentCart: List<CartItem>,
    accentColor: Color = PrimaryTeal,
    onDismiss: () -> Unit,
    onConfirm: (imei: String, warrantyMonths: Long) -> Unit
) {
    var imei by remember(product.id) { mutableStateOf(product.imeiOrSerial.trim()) }
    var warrantyMonths by remember(product.id) { mutableLongStateOf(12L) }
    var showImeiScanner by remember { mutableStateOf(false) }

    val normalized = imei.trim()
    val duplicateInRegistry = remember(normalized, existingWarranties) {
        normalized.isNotBlank() && existingWarranties.any {
            it.status.equals("ACTIVE", ignoreCase = true) &&
                it.imeiOrSerial.trim().equals(normalized, ignoreCase = true)
        }
    }
    val duplicateInCart = remember(normalized, currentCart) {
        normalized.isNotBlank() && currentCart.any {
            it.imeiOrSerial.trim().equals(normalized, ignoreCase = true)
        }
    }
    val hasDuplicate = duplicateInRegistry || duplicateInCart

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = accentColor)
                Text("IMEI / Serial & Warranty")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = imei,
                    onValueChange = { imei = it },
                    label = { Text("IMEI / Serial Number *") },
                    placeholder = { Text("Scan or enter unique IMEI") },
                    singleLine = true,
                    isError = hasDuplicate,
                    trailingIcon = {
                        IconButton(
                            onClick = { showImeiScanner = true },
                            modifier = Modifier.testTag("imei_dialog_scan_button")
                        ) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = "Scan IMEI", tint = accentColor)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("imei_dialog_input")
                )
                if (hasDuplicate) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ErrorContainer,
                        border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (duplicateInRegistry) "Blocked: IMEI $normalized is already registered as ACTIVE (sold)."
                            else "Blocked: IMEI $normalized is already added to this bill.",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Text("Warranty Duration", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(0L to "No War.", 6L to "6 Mo", 12L to "12 Mo", 24L to "24 Mo")) { (months, label) ->
                        FilterChip(
                            selected = warrantyMonths == months,
                            onClick = { warrantyMonths = months },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("imei_warranty_${months}m")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = normalized.length >= 2 && !hasDuplicate,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                onClick = { onConfirm(normalized.uppercase(), warrantyMonths) },
                modifier = Modifier.testTag("imei_dialog_confirm")
            ) {
                Text("Add to Bill")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showImeiScanner) {
        BarcodeScannerDialog(
            title = "Scan IMEI / Serial",
            subtitle = "Point camera at the device IMEI or serial barcode",
            allowBatchMode = false,
            onDismiss = { showImeiScanner = false },
            onBarcodeScanned = { code, _ ->
                imei = code.trim()
                showImeiScanner = false
            }
        )
    }
}
