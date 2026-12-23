package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.InvoiceTaxMetadata
import com.example.core.formatPkr
import com.example.ui.theme.AppElevation
import com.example.ui.theme.AppRadii
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.text.DecimalFormat

/**
 * Persistent Offline-First Sync Status Pill.
 * Green = Online & synced, Amber = Offline (shows queued count when present).
 */
@Composable
fun SyncStatusPill(
    isOnline: Boolean,
    queuedCount: Int = 0,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = if (isOnline && queuedCount == 0) SuccessGreen else WarningAmber,
        label = "sync_dot_color"
    )
    val label = when {
        !isOnline && queuedCount > 0 -> "Offline · $queuedCount queued"
        !isOnline -> "Offline"
        queuedCount > 0 -> "Syncing $queuedCount"
        else -> "Online"
    }
    Surface(
        shape = RoundedCornerShape(AppRadii.pill),
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.30f)),
        modifier = modifier.testTag("sync_status_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 4.dp else 5.dp
            )
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            if (!compact) {
                Icon(
                    imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = label,
                    tint = dotColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = dotColor,
                maxLines = 1
            )
        }
    }
}

/**
 * WYSIWYG monospaced (Source Code Pro, tabular numerals) 58mm / 80mm thermal receipt
 * preview card for Store Settings and Receipt inspection before printing.
 */
@Composable
fun ThermalReceiptLivePreview(
    businessName: String,
    address: String,
    phone: String,
    city: String,
    paperWidth: String,
    taxEnabled: Boolean,
    taxRatePercent: Double,
    footer: String,
    fbrMeta: InvoiceTaxMetadata = InvoiceTaxMetadata(),
    accentColor: Color = PrimaryTeal,
    modifier: Modifier = Modifier
) {
    val is58 = paperWidth == "58mm"
    val paperMaxWidth = if (is58) 280.dp else 360.dp
    val sampleSubtotal = 2450.0
    val sampleTax = if (taxEnabled && taxRatePercent > 0.0) sampleSubtotal * (taxRatePercent / 100.0) else 0.0
    val sampleTotal = sampleSubtotal + sampleTax
    val ink = Color(0xFF0F172A)
    val mutedInk = Color(0xFF475569)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFFFFEFA),
            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
            shadowElevation = AppElevation.card,
            modifier = Modifier
                .widthIn(max = paperMaxWidth)
                .fillMaxWidth()
                .testTag("thermal_receipt_preview")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(AppRadii.pill),
                    color = accentColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "$paperWidth LIVE PREVIEW",
                        style = MonoCodeStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = businessName.ifBlank { "YOUR SHOP NAME" }.uppercase(),
                    style = MonoCodeStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = ink,
                    textAlign = TextAlign.Center
                )
                if (address.isNotBlank()) {
                    Text(address, style = MonoCodeStyle.copy(fontSize = 11.sp), color = mutedInk, textAlign = TextAlign.Center)
                }
                val contact = listOf(phone, city).filter { it.isNotBlank() }.joinToString(" | ")
                if (contact.isNotBlank()) {
                    Text(contact, style = MonoCodeStyle.copy(fontSize = 11.sp), color = mutedInk, textAlign = TextAlign.Center)
                }
                if (fbrMeta.hasAnyValue) {
                    val taxIds = listOfNotNull(
                        fbrMeta.ntn.takeIf { it.isNotBlank() }?.let { "NTN:$it" },
                        fbrMeta.strn.takeIf { it.isNotBlank() }?.let { "STRN:$it" }
                    ).joinToString("  ")
                    if (taxIds.isNotBlank()) {
                        Text(taxIds, style = MonoCodeStyle.copy(fontSize = 10.sp), color = ink, textAlign = TextAlign.Center)
                    }
                    if (fbrMeta.fbrPosId.isNotBlank()) {
                        Text("FBR POS ID: ${fbrMeta.fbrPosId}", style = MonoCodeStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = ink)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = ink.copy(alpha = 0.25f))
                PreviewRow("Inv: INV-1042", "Walk-in", mutedInk)
                PreviewRow("ITEM x QTY", "TOTAL", ink, bold = true)
                HorizontalDivider(color = ink.copy(alpha = 0.15f))
                PreviewRow("Sample Item A x2", formatPkr(1600.0), ink)
                PreviewRow("Sample Item B x1", formatPkr(850.0), ink)
                HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp), color = ink.copy(alpha = 0.25f))
                PreviewRow("Subtotal", formatPkr(sampleSubtotal), mutedInk)
                if (sampleTax > 0.0) {
                    PreviewRow("GST ($taxRatePercent%)", formatPkr(sampleTax), mutedInk)
                }
                PreviewRow("GRAND TOTAL", formatPkr(sampleTotal), ink, bold = true)
                Spacer(Modifier.height(4.dp))
                ReceiptBarcodeCanvas(code = "INV-1042", modifier = Modifier.height(30.dp))
                Text(
                    text = footer.ifBlank { "Thank you for shopping with us!" },
                    style = MonoCodeStyle.copy(fontSize = 10.sp),
                    color = mutedInk,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Powered by AT POS TRADER",
                    style = MonoCodeStyle.copy(fontSize = 9.sp),
                    color = mutedInk.copy(alpha = 0.75f)
                )
            }
        }
    }
}

@Composable
private fun PreviewRow(left: String, right: String, color: Color, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = left,
            style = MonoCodeStyle.copy(fontSize = 11.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = right,
            style = MonoCodeStyle.copy(fontSize = 11.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
            color = color,
            maxLines = 1
        )
    }
}

/**
 * Floating Quick Calculator overlay for fast counter arithmetic inside POS without
 * leaving or disturbing the active cart.
 */
@Composable
fun QuickCalculatorOverlayDialog(
    accentColor: Color = PrimaryTeal,
    onDismiss: () -> Unit
) {
    var display by remember { mutableStateOf("0") }
    var expression by remember { mutableStateOf("") }
    var storedValue by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }

    val fmt = remember { DecimalFormat("#,##0.####") }

    fun formatNum(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "Error"
        return fmt.format(v)
    }

    fun compute(a: Double, b: Double, op: String): Double = when (op) {
        "+" -> a + b
        "−" -> a - b
        "×" -> a * b
        "÷" -> if (b == 0.0) Double.NaN else a / b
        else -> b
    }

    fun currentNumeric(): Double = display.replace(",", "").toDoubleOrNull() ?: 0.0

    fun onKey(key: String) {
        when (key) {
            "C" -> {
                display = "0"
                expression = ""
                storedValue = null
                pendingOp = null
                resetOnNextDigit = false
            }
            "DEL" -> {
                if (resetOnNextDigit || display == "Error") {
                    display = "0"
                    resetOnNextDigit = false
                } else {
                    display = display.dropLast(1).ifBlank { "0" }
                }
            }
            "%" -> {
                val res = currentNumeric() / 100.0
                display = formatNum(res)
                resetOnNextDigit = true
            }
            "+", "−", "×", "÷" -> {
                val cur = currentNumeric()
                val base = if (storedValue != null && pendingOp != null && !resetOnNextDigit) {
                    compute(storedValue!!, cur, pendingOp!!)
                } else cur
                storedValue = base
                pendingOp = key
                expression = "${formatNum(base)} $key"
                display = formatNum(base)
                resetOnNextDigit = true
            }
            "=" -> {
                val op = pendingOp ?: return
                val a = storedValue ?: return
                val b = currentNumeric()
                val res = compute(a, b, op)
                expression = "${formatNum(a)} $op ${formatNum(b)} ="
                display = formatNum(res)
                storedValue = null
                pendingOp = null
                resetOnNextDigit = true
            }
            "." -> {
                if (resetOnNextDigit || display == "Error") {
                    display = "0."
                    resetOnNextDigit = false
                } else if (!display.contains(".")) {
                    display += "."
                }
            }
            else -> {
                if (resetOnNextDigit || display == "0" || display == "Error") {
                    display = key
                    resetOnNextDigit = false
                } else if (display.length < 12) {
                    display += key
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(AppRadii.sheet),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = AppElevation.dock,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.lg)
                .testTag("quick_calculator_dialog")
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick Calculator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close calculator")
                    }
                }

                // Tabular readout screen
                Surface(
                    shape = RoundedCornerShape(AppRadii.card),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = expression.ifBlank { " " },
                            style = MonoCodeStyle.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = display,
                            style = MonoCodeStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("calc_display")
                        )
                    }
                }

                val rows = listOf(
                    listOf("C", "DEL", "%", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "−"),
                    listOf("1", "2", "3", "+"),
                    listOf("0", "00", ".", "=")
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { key ->
                            val isEquals = key == "="
                            val isOp = key in listOf("÷", "×", "−", "+")
                            val isClear = key == "C"
                            val bg = when {
                                isEquals -> accentColor
                                isOp -> accentColor.copy(alpha = 0.14f)
                                isClear -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            }
                            val fg = when {
                                isEquals -> Color.White
                                isOp -> accentColor
                                isClear -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            Surface(
                                shape = RoundedCornerShape(AppRadii.button),
                                color = bg,
                                border = if (!isEquals) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .clickable { onKey(key) }
                                    .testTag("calc_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (key == "DEL") {
                                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Delete digit", tint = fg, modifier = Modifier.size(20.dp))
                                    } else {
                                        Text(
                                            text = key,
                                            style = MonoCodeStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                            color = fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
