package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LabelPrintItem
import com.example.core.formatPkr
import com.example.core.printBarcodeLabelsPdf
import com.example.data.model.Product
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal

@Composable
fun BarcodeLabelSheetDialog(
    businessName: String,
    products: List<Product>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val copiesMap = remember { mutableStateMapOf<String, Int>() }
    val activeProducts = remember(products) { products.filter { it.active } }
    val totalLabels = copiesMap.values.sum()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Print Barcode Sticker Sheet") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Select products and label copies (24 stickers per A4 sheet).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            activeProducts.forEach { copiesMap[it.id] = 4 }
                        }
                    ) { Text("Select All (×4)") }
                    TextButton(onClick = { copiesMap.clear() }) { Text("Clear") }
                }

                if (activeProducts.isEmpty()) {
                    Text("No active products to print labels for.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeProducts, key = { it.id }) { p ->
                            val count = copiesMap[p.id] ?: 0
                            val checked = count > 0
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (checked) LightTeal.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, if (checked) PrimaryTeal else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            if (it) copiesMap[p.id] = 4 else copiesMap.remove(p.id)
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = PrimaryTeal)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            p.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${formatPkr(p.retailPrice)} • ${p.barcode.ifBlank { p.sku.ifBlank { "Auto" } }}",
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (checked) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    val next = (count - 1).coerceAtLeast(0)
                                                    if (next == 0) copiesMap.remove(p.id) else copiesMap[p.id] = next
                                                }
                                            ) {
                                                Icon(Icons.Filled.Remove, contentDescription = "Fewer labels", tint = PrimaryTeal)
                                            }
                                            Text("$count", style = MonoCodeStyle, fontWeight = FontWeight.Bold)
                                            IconButton(
                                                onClick = { copiesMap[p.id] = (count + 1).coerceAtMost(48) }
                                            ) {
                                                Icon(Icons.Filled.Add, contentDescription = "More labels", tint = PrimaryTeal)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = totalLabels > 0,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                onClick = {
                    val selected = activeProducts.mapNotNull { p ->
                        val c = copiesMap[p.id] ?: 0
                        if (c > 0) LabelPrintItem(p, c) else null
                    }
                    printBarcodeLabelsPdf(context, businessName, selected)
                    onDismiss()
                },
                modifier = Modifier.testTag("print_barcode_labels_confirm")
            ) {
                Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Print $totalLabels Labels")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
