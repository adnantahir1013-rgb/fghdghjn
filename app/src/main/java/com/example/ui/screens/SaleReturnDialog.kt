package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.data.model.Sale
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal

@Composable
internal fun SaleReturnDialog(
    sale: Sale,
    busy: Boolean,
    onDismiss: () -> Unit,
    onProcess: (
        returnAmount: Double,
        restockItems: Boolean,
        reason: String,
        refundMethod: String,
        returnedItems: Map<String, Double>,
        openExchangeInPos: Boolean
    ) -> Unit
) {
    val maxReturn = (sale.grandTotal - sale.returnedAmount).coerceAtLeast(0.0)
    val selectedQtyByProduct = remember(sale.id) {
        mutableStateMapOf<String, Double>().apply {
            sale.items.forEach { put(it.productId, 0.0) }
        }
    }
    var useCustomAmount by remember(sale.id) { mutableStateOf(false) }
    var customAmountText by remember(sale.id) { mutableStateOf(maxReturn.toInt().toString()) }
    var refundMethod by remember(sale.id) {
        mutableStateOf(
            when {
                sale.paymentMethod == "CREDIT" && sale.customerId.isNotBlank() -> "KHATA_ONLY"
                sale.paymentMethod in listOf("JAZZCASH", "EASYPAISA", "BANK_TRANSFER", "BANK", "CARD") -> "BANK"
                else -> "CASH"
            }
        )
    }
    var restock by remember(sale.id) { mutableStateOf(true) }
    var reason by remember(sale.id) { mutableStateOf("") }

    val computedItemsAmount = sale.items.sumOf { item ->
        val q = (selectedQtyByProduct[item.productId] ?: 0.0).coerceIn(0.0, item.qty)
        val unitNet = if (item.qty > 0.0) item.lineTotal / item.qty else item.unitPrice
        q * unitNet
    }
    val effectiveReturnAmount = (if (useCustomAmount) {
        customAmountText.toDoubleOrNull() ?: 0.0
    } else {
        computedItemsAmount
    }).coerceIn(0.0, maxReturn)

    val returnedMap: Map<String, Double> = if (useCustomAmount) {
        emptyMap()
    } else {
        selectedQtyByProduct.filterValues { it > 0.0 }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Return / Exchange", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${sale.invoiceNumber} • ${sale.customerName} • Max ${formatPkr(maxReturn)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Return All / Custom Amount toggles
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useCustomAmount,
                        onClick = { useCustomAmount = false },
                        label = { Text("By Item") },
                        modifier = Modifier.testTag("return_mode_items")
                    )
                    FilterChip(
                        selected = useCustomAmount,
                        onClick = { useCustomAmount = true },
                        label = { Text("Custom PKR") },
                        modifier = Modifier.testTag("return_mode_custom")
                    )
                    if (!useCustomAmount) {
                        TextButton(
                            onClick = {
                                sale.items.forEach { selectedQtyByProduct[it.productId] = it.qty }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("All", color = PrimaryTeal)
                        }
                    }
                }

                if (!useCustomAmount) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        sale.items.forEach { item ->
                            val qty = selectedQtyByProduct[item.productId] ?: 0.0
                            val unitNet = if (item.qty > 0.0) item.lineTotal / item.qty else item.unitPrice
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (qty > 0.0) LightTeal.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(
                                    1.dp,
                                    if (qty > 0.0) PrimaryTeal else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            item.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "Sold: ${formatQty(item.qty)} ${item.unit} • ${formatPkr(unitNet)} ea",
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                selectedQtyByProduct[item.productId] = (qty - 1.0).coerceAtLeast(0.0)
                                            },
                                            enabled = qty > 0.0
                                        ) {
                                            Icon(Icons.Filled.Remove, contentDescription = "Decrease return qty", modifier = Modifier.size(18.dp))
                                        }
                                        Text(
                                            formatQty(qty),
                                            style = MonoCodeStyle,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = {
                                                selectedQtyByProduct[item.productId] = (qty + 1.0).coerceAtMost(item.qty)
                                            },
                                            enabled = qty < item.qty
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = "Increase return qty", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = { customAmountText = it },
                        label = { Text("Return Amount (PKR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("return_custom_amount_input")
                    )
                }

                // Live refund total summary
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DarkTeal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Refund Total", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        Text(
                            formatPkr(effectiveReturnAmount),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF9DF8CC),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Text("Refund Method", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val methods = buildList {
                        add("CASH" to "Cash")
                        add("BANK" to "Bank")
                        if (sale.customerId.isNotBlank()) add("KHATA_ONLY" to "Khata")
                    }
                    methods.forEach { (id, label) ->
                        FilterChip(
                            selected = refundMethod == id,
                            onClick = { refundMethod = id },
                            label = { Text(label) },
                            modifier = Modifier.testTag("return_refund_${id.lowercase()}")
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = restock,
                        onCheckedChange = { restock = it },
                        colors = CheckboxDefaults.colors(checkedColor = PrimaryTeal)
                    )
                    Text("Restock returned items to inventory", style = MaterialTheme.typography.bodyMedium)
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason (Defective, Size change...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("return_reason_input")
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Return & Exchange action
                OutlinedButton(
                    enabled = !busy && effectiveReturnAmount > 0.0,
                    onClick = {
                        onProcess(
                            effectiveReturnAmount,
                            restock,
                            reason.ifBlank { "Item exchange" },
                            refundMethod,
                            returnedMap,
                            true
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("return_exchange_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = PrimaryTeal, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Return & Exchange in POS", color = PrimaryTeal)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !busy && effectiveReturnAmount > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = ErrorRed, contentColor = Color.White),
                onClick = {
                    onProcess(
                        effectiveReturnAmount,
                        restock,
                        reason.ifBlank { "Customer return" },
                        refundMethod,
                        returnedMap,
                        false
                    )
                },
                modifier = Modifier.testTag("return_confirm_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Process Return")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
