package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.CsvExportManager
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.core.romanUrduPaymentReminder
import com.example.core.shareViaWhatsApp
import com.example.data.model.Customer
import com.example.data.model.Product
import com.example.ui.state.AppScreen
import com.example.ui.state.AppUiState
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ExpiryAlertItem(
    val product: Product,
    val daysLeft: Int
)

fun computeExpiryAlerts(products: List<Product>, horizonDays: Int = 60): List<ExpiryAlertItem> {
    val today = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val fmtFull = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val fmtYm = SimpleDateFormat("yyyy-MM", Locale.US)
    return products.mapNotNull { p ->
        val raw = p.expiryDate.trim()
        if (raw.isEmpty()) return@mapNotNull null
        val parsed = runCatching {
            if (raw.length >= 10) fmtFull.parse(raw.take(10)) else fmtYm.parse(raw.take(7))
        }.getOrNull() ?: return@mapNotNull null
        val days = ((parsed.time - today) / (24L * 60L * 60L * 1000L)).toInt()
        if (days <= horizonDays) ExpiryAlertItem(p, days) else null
    }.sortedBy { it.daysLeft }
}

@Composable
fun AlertsCenterDialog(
    businessName: String,
    lowAndOutProducts: List<Product>,
    expiryAlerts: List<ExpiryAlertItem>,
    dueCustomers: List<Customer>,
    onDismiss: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onSmartReorder: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=Stock, 1=Expiry, 2=Due Khata

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = WarningAmber)
                Text("Business Alerts Center")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text("Stock (${lowAndOutProducts.size})") }
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        label = { Text("Expiry (${expiryAlerts.size})") }
                    )
                    FilterChip(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        label = { Text("Dues (${dueCustomers.size})") }
                    )
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 310.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (tab) {
                        0 -> {
                            if (lowAndOutProducts.isEmpty()) {
                                item { Text("All products are well stocked!", style = MaterialTheme.typography.bodyMedium) }
                            } else {
                                items(lowAndOutProducts, key = { it.id }) { p ->
                                    val isOut = p.stockQty <= 0.0
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onDismiss()
                                                onNavigate(AppScreen.Products)
                                            }
                                    ) {
                                        Row(
                                            Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(p.name, style = MaterialTheme.typography.labelLarge)
                                                Text(
                                                    "Stock: ${formatQty(p.stockQty)} ${p.unit} (Alert ≤ ${formatQty(p.minStock)})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                if (isOut) "OUT" else "LOW",
                                                if (isOut) BadgeTone.ERROR else BadgeTone.WARNING
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            if (expiryAlerts.isEmpty()) {
                                item { Text("No items expiring within 60 days.", style = MaterialTheme.typography.bodyMedium) }
                            } else {
                                items(expiryAlerts, key = { it.product.id }) { e ->
                                    val expired = e.daysLeft < 0
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onDismiss()
                                                onNavigate(AppScreen.Products)
                                            }
                                    ) {
                                        Row(
                                            Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(e.product.name, style = MaterialTheme.typography.labelLarge)
                                                Text(
                                                    "Exp: ${e.product.expiryDate}" +
                                                        if (e.product.batchNumber.isNotBlank()) " • Batch ${e.product.batchNumber}" else "",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                if (expired) "Expired" else "${e.daysLeft}d left",
                                                if (expired) BadgeTone.ERROR else BadgeTone.WARNING,
                                                Icons.Filled.EventBusy
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            if (dueCustomers.isEmpty()) {
                                item { Text("No pending customer khata balances!", style = MaterialTheme.typography.bodyMedium) }
                            } else {
                                items(dueCustomers.sortedByDescending { it.currentBalance }, key = { it.id }) { c ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        onDismiss()
                                                        onNavigate(AppScreen.Khata)
                                                    }
                                            ) {
                                                Text(c.name, style = MaterialTheme.typography.labelLarge)
                                                Text(
                                                    formatPkr(c.currentBalance),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = ErrorRed,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    val msg = romanUrduPaymentReminder(c.name, c.currentBalance, businessName)
                                                    shareViaWhatsApp(context, c.phone, msg)
                                                },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.Chat,
                                                    contentDescription = "Send WhatsApp reminder",
                                                    tint = SuccessGreen,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("Remind", color = SuccessGreen)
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
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (tab == 0 && lowAndOutProducts.isNotEmpty() && onSmartReorder != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onSmartReorder()
                        },
                        modifier = Modifier.testTag("alerts_smart_reorder_button")
                    ) {
                        Text("Reorder", color = PrimaryTeal, fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = {
                    onDismiss()
                    when (tab) {
                        0, 1 -> onNavigate(AppScreen.Products)
                        else -> onNavigate(AppScreen.Khata)
                    }
                }) {
                    Text(if (tab == 2) "Open Khata" else "Open Products")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun CsvExportDialog(
    state: AppUiState,
    onShareTextSummary: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bizName = state.activeBusiness?.name ?: "AT POS TRADER"

    val options = listOf(
        Triple("Products Catalog CSV", "${state.products.size} items • stock, barcode & prices") {
            CsvExportManager.exportProductsCsv(context, bizName, state.products)
        },
        Triple("Sales Invoices CSV", "${state.sales.size} invoices • profit, tax & dues") {
            CsvExportManager.exportSalesCsv(context, bizName, state.sales)
        },
        Triple("Expenses Log CSV", "${state.expenses.size} entries • categories & dates") {
            CsvExportManager.exportExpensesCsv(context, bizName, state.expenses)
        },
        Triple("Customers Khata CSV", "${state.customers.size} parties • receivable balances") {
            CsvExportManager.exportCustomersCsv(context, bizName, state.customers)
        },
        Triple("Suppliers Khata CSV", "${state.suppliers.size} parties • payable balances") {
            CsvExportManager.exportSuppliersCsv(context, bizName, state.suppliers)
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Download, contentDescription = null, tint = PrimaryTeal)
                Text("Export & Backup (CSV / Excel)")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Files export as Excel-compatible UTF-8 CSV ready to save to Drive or share on WhatsApp.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                options.forEach { (title, subtitle, action) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LightTeal.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, PrimaryTeal.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { action() }
                            .testTag("export_${title.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(title, style = MaterialTheme.typography.labelLarge, color = PrimaryTeal, fontWeight = FontWeight.Bold)
                                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Filled.Inventory2, contentDescription = null, tint = PrimaryTeal, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onShareTextSummary()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Share P&L Text Summary", style = MaterialTheme.typography.labelLarge)
                            Text("Quick WhatsApp text report", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.Share, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
