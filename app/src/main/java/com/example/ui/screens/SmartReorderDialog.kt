package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.buildReorderWhatsAppMessage
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.core.shareViaWhatsApp
import com.example.data.model.Product
import com.example.data.model.PurchaseLineItem
import com.example.data.model.Supplier
import com.example.ui.components.BadgeTone
import com.example.ui.components.StatusPill
import com.example.ui.theme.LightTeal
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SmartReorderDialog(
    businessName: String,
    products: List<Product>,
    suppliers: List<Supplier>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreatePo: (Supplier, List<PurchaseLineItem>) -> Unit
) {
    val context = LocalContext.current
    val lowProducts = remember(products) {
        products.filter { it.stockQty <= it.minStock }.sortedBy { it.stockQty - it.minStock }
    }

    val selectedMap = remember(lowProducts) {
        mutableStateMapOf<String, Boolean>().apply {
            lowProducts.forEach { put(it.id, true) }
        }
    }
    val qtyMap = remember(lowProducts) {
        mutableStateMapOf<String, Double>().apply {
            lowProducts.forEach { p ->
                val suggested = max(1.0, (p.minStock * 2.0) - p.stockQty)
                put(p.id, suggested)
            }
        }
    }

    var supExpanded by remember { mutableStateOf(false) }
    var selectedSupplier by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()) }

    val chosenItems = lowProducts.filter { selectedMap[it.id] == true }
    val estimatedCost = chosenItems.sumOf { p ->
        val q = qtyMap[p.id] ?: 1.0
        q * p.purchasePrice.coerceAtLeast(0.0)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Smart Low-Stock Reorder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "${lowProducts.size} item(s) at or below minimum stock",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (lowProducts.isEmpty()) {
                    Text(
                        "All products are currently above their low-stock alert threshold.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (suppliers.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = supExpanded,
                            onExpandedChange = { supExpanded = !supExpanded }
                        ) {
                            OutlinedTextField(
                                value = selectedSupplier?.name ?: "Select Supplier",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Supplier") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(supExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("reorder_supplier_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = supExpanded,
                                onDismissRequest = { supExpanded = false }
                            ) {
                                suppliers.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(if (s.phone.isNotBlank()) "${s.name} • ${s.phone}" else s.name) },
                                        onClick = { selectedSupplier = s; supExpanded = false }
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            "Tip: Add a supplier in Khata to create a Purchase Bill directly. You can still send the list on WhatsApp now.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(lowProducts, key = { it.id }) { p ->
                            val checked = selectedMap[p.id] == true
                            val qty = qtyMap[p.id] ?: 1.0
                            val isOut = p.stockQty <= 0.0
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (checked) LightTeal.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, if (checked) PrimaryTeal.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { selectedMap[p.id] = it }
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                p.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "Left: ${formatQty(p.stockQty)} • Min: ${formatQty(p.minStock)} ${p.unit}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            if (isOut) "OUT" else "LOW",
                                            if (isOut) BadgeTone.ERROR else BadgeTone.WARNING
                                        )
                                    }
                                    if (checked) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(start = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Est: ${formatPkr(qty * p.purchasePrice.coerceAtLeast(0.0))}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PrimaryTeal
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { qtyMap[p.id] = max(1.0, qty - 1.0) },
                                                    modifier = Modifier.testTag("reorder_dec_${p.id}")
                                                ) {
                                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease reorder quantity", tint = PrimaryTeal)
                                                }
                                                Text(
                                                    "${formatQty(qty)} ${p.unit}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                IconButton(
                                                    onClick = { qtyMap[p.id] = qty + 1.0 },
                                                    modifier = Modifier.testTag("reorder_inc_${p.id}")
                                                ) {
                                                    Icon(Icons.Filled.Add, contentDescription = "Increase reorder quantity", tint = PrimaryTeal)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Selected: ${chosenItems.size} item(s)", style = MaterialTheme.typography.labelLarge)
                        Text(formatPkr(estimatedCost), style = MaterialTheme.typography.titleMedium, color = PrimaryTeal, fontWeight = FontWeight.Bold)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            enabled = chosenItems.isNotEmpty(),
                            onClick = {
                                val msg = buildReorderWhatsAppMessage(
                                    businessName = businessName,
                                    supplierName = selectedSupplier?.name ?: "Supplier",
                                    items = chosenItems.map { p ->
                                        Triple(
                                            if (p.variantInfo.isNotBlank()) "${p.name} (${p.variantInfo})" else p.name,
                                            qtyMap[p.id] ?: 1.0,
                                            p.unit
                                        )
                                    }
                                )
                                shareViaWhatsApp(context, selectedSupplier?.phone.orEmpty(), msg)
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reorder_whatsapp_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Order via WhatsApp", color = SuccessGreen, maxLines = 1)
                        }

                        Button(
                            enabled = !busy && chosenItems.isNotEmpty() && selectedSupplier != null,
                            onClick = {
                                val sup = selectedSupplier ?: return@Button
                                val lines = chosenItems.map { p ->
                                    val q = qtyMap[p.id] ?: 1.0
                                    val cost = p.purchasePrice.coerceAtLeast(0.0)
                                    PurchaseLineItem(p.id, p.name, p.unit, q, cost, q * cost)
                                }
                                onCreatePo(sup, lines)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reorder_create_po_button")
                        ) {
                            Icon(Icons.Filled.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Create Purchase Bill (PO)", maxLines = 1)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
