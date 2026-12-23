package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.BluetoothPrinterManager
import com.example.core.InvoiceMetadataPrefs
import com.example.core.SoundFxManager
import com.example.core.buildReceiptText
import com.example.core.formatPkr
import com.example.core.formatQty
import com.example.core.formatTimestampDate
import com.example.core.formatTimestampTime
import com.example.core.printInvoicePdf
import com.example.core.shareText
import com.example.core.shareViaWhatsApp
import com.example.data.model.Business
import com.example.data.model.Sale
import com.example.ui.components.AtPosHeader
import com.example.ui.components.BluetoothPrinterPickerDialog
import com.example.ui.components.ReceiptBarcodeCanvas
import kotlinx.coroutines.launch
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen

private data class PayMethodOption(val id: String, val label: String, val icon: ImageVector)

private val PaymentMethods = listOf(
    PayMethodOption("CASH", "Cash", Icons.Filled.Payments),
    PayMethodOption("JAZZCASH", "JazzCash", Icons.Filled.Smartphone),
    PayMethodOption("EASYPAISA", "Easypaisa", Icons.Filled.AccountBalanceWallet),
    PayMethodOption("BANK_TRANSFER", "Bank Transfer", Icons.Filled.AccountBalance),
    PayMethodOption("CARD", "Card", Icons.Filled.CreditCard),
    PayMethodOption("CREDIT", "Credit / Udhaar", Icons.Filled.Payments)
)

@Composable
fun PosPaymentView(
    grandTotal: Double,
    customerSelected: Boolean,
    customerName: String,
    busy: Boolean,
    showCustomerTaxId: Boolean = false,
    customerTaxId: String = "",
    onCustomerTaxIdChange: (String) -> Unit = {},
    orderLabel: String = "",
    onBack: () -> Unit,
    onSelectCustomerClick: () -> Unit,
    onConfirmPayment: (method: String, amountReceived: Double, notes: String) -> Unit
) {
    var selectedMethod by remember { mutableStateOf("CASH") }
    var receivedText by remember(grandTotal) { mutableStateOf(grandTotal.toInt().toString()) }
    var notes by remember { mutableStateOf("") }

    val received = receivedText.toDoubleOrNull() ?: 0.0
    val change = (received - grandTotal).coerceAtLeast(0.0)
    val remaining = (grandTotal - received).coerceAtLeast(0.0)
    val subtitleText = listOfNotNull(
        customerName.takeIf { it.isNotBlank() },
        orderLabel.takeIf { it.isNotBlank() }
    ).joinToString(" • ")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(title = "Payment", subtitle = subtitleText, onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Total Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DarkTeal,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Total Payable", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.78f))
                    Text(formatPkr(grandTotal), style = MaterialTheme.typography.displayLarge, color = Color.White)
                }
            }

            // 6-method Grid (3 rows of 2)
            Text("Select Payment Method", style = MaterialTheme.typography.titleMedium)
            PaymentMethods.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    row.forEach { method ->
                        val selected = selectedMethod == method.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) LightTeal else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) PrimaryTeal else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedMethod = method.id
                                    if (method.id == "CREDIT") receivedText = "0"
                                    else if (receivedText == "0") receivedText = grandTotal.toInt().toString()
                                }
                                .testTag("pay_method_${method.id.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    method.icon,
                                    contentDescription = null,
                                    tint = if (selected) PrimaryTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    method.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) PrimaryTeal else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (selectedMethod == "CREDIT" && !customerSelected) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCustomerClick() }
                ) {
                    Text(
                        "Credit / Udhaar requires a Khata customer. Tap here to select one.",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Amount Received & Change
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
                        value = receivedText,
                        onValueChange = { receivedText = it },
                        label = { Text("Amount Received (PKR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pay_amount_received_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(grandTotal, 500.0, 1000.0, 5000.0).distinct().forEach { preset ->
                            val isSelected = received.toInt() == preset.toInt()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) PrimaryTeal else LightTeal,
                                border = BorderStroke(1.dp, PrimaryTeal.copy(alpha = if (isSelected) 1f else 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { receivedText = preset.toInt().toString() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        if (preset == grandTotal) "Exact" else "${preset.toInt()}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) Color.White else PrimaryTeal,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (remaining > 0) MaterialTheme.colorScheme.errorContainer else SuccessContainer,
                        border = BorderStroke(1.dp, (if (remaining > 0) ErrorRed else SuccessGreen).copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (remaining > 0) "Balance Due (Udhaar)" else "Change Due",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (remaining > 0) MaterialTheme.colorScheme.onErrorContainer else Color(0xFF065F46),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                formatPkr(if (remaining > 0) remaining else change),
                                style = MaterialTheme.typography.displayMedium,
                                color = if (remaining > 0) ErrorRed else SuccessGreen
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Payment Reference / Note (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (showCustomerTaxId) {
                        OutlinedTextField(
                            value = customerTaxId,
                            onValueChange = onCustomerTaxIdChange,
                            label = { Text("Customer CNIC / NTN (Wholesale)") },
                            placeholder = { Text("e.g. 35202-1234567-1 / 1234567-8") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pay_customer_tax_id_input")
                        )
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { onConfirmPayment(selectedMethod, received, notes.trim()) },
                enabled = !busy && !(selectedMethod == "CREDIT" && !customerSelected),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(16.dp)
                    .height(54.dp)
                    .testTag("confirm_sale_button")
            ) {
                if (busy) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Complete Sale", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun PosReceiptSuccessView(
    business: Business,
    sale: Sale,
    customerPhone: String = "",
    onNewSale: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var paperFormat by remember { mutableStateOf(BluetoothPrinterManager.getSavedWidth(context)) } // 58mm | 80mm
    var popped by remember(sale.id) { mutableStateOf(false) }
    var showPrinterDialog by remember { mutableStateOf(false) }
    var pendingPrintKot by remember { mutableStateOf(false) }
    var showWaPhoneDialog by remember { mutableStateOf(false) }
    var btStatusMsg by remember { mutableStateOf<String?>(null) }
    var btPrinting by remember { mutableStateOf(false) }

    val sendBluetoothPrint: () -> Unit = {
        val saved = BluetoothPrinterManager.getSavedPrinter(context)
        if (saved == null || !BluetoothPrinterManager.hasPermissions(context)) {
            pendingPrintKot = false
            showPrinterDialog = true
        } else {
            btPrinting = true
            btStatusMsg = null
            scope.launch {
                BluetoothPrinterManager.printSaleReceipt(context, business, sale, saved, paperFormat)
                    .onSuccess {
                        btStatusMsg = "Printed on ${saved.name} ($paperFormat)!"
                    }
                    .onFailure {
                        btStatusMsg = it.message ?: "Bluetooth print failed."
                    }
                btPrinting = false
            }
        }
    }

    val sendKotPrint: () -> Unit = {
        val saved = BluetoothPrinterManager.getSavedPrinter(context)
        if (saved == null || !BluetoothPrinterManager.hasPermissions(context)) {
            pendingPrintKot = true
            showPrinterDialog = true
        } else {
            btPrinting = true
            btStatusMsg = null
            scope.launch {
                BluetoothPrinterManager.printKotTicket(
                    context = context,
                    businessName = business.name,
                    orderType = sale.orderType.ifBlank { "Dine-In" },
                    tableNumber = sale.tableNumber,
                    kotNotes = sale.kotNotes,
                    items = sale.items,
                    cashierName = sale.cashierName,
                    printer = saved,
                    width = paperFormat
                )
                    .onSuccess { btStatusMsg = "KOT sent to ${saved.name} ($paperFormat) — prices omitted." }
                    .onFailure { btStatusMsg = it.message ?: "KOT print failed." }
                btPrinting = false
            }
        }
    }

    LaunchedEffect(sale.id) {
        popped = true
        SoundFxManager.playCheckoutSuccess(context)
    }

    val checkScale by animateFloatAsState(
        targetValue = if (popped) 1f else 0.3f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "receipt_check_scale"
    )
    val receiptScale by animateFloatAsState(
        targetValue = if (popped) 1f else 0.94f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "receipt_card_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AtPosHeader(title = "Sale Completed", subtitle = sale.invoiceNumber, badgeText = sale.paymentStatus)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated Success Banner
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SuccessContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer(scaleX = checkScale, scaleY = checkScale)
                    )
                    Column {
                        Text("Payment Recorded!", style = MaterialTheme.typography.titleLarge, color = Color(0xFF003825), fontWeight = FontWeight.Bold)
                        Text(
                            "${sale.invoiceNumber} • ${sale.paymentMethod} • ${formatPkr(sale.grandTotal)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF003825)
                        )
                    }
                }
            }

            // Thermal Paper Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Receipt width:", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = paperFormat == "58mm", onClick = { paperFormat = "58mm" }, label = { Text("58mm") })
                FilterChip(selected = paperFormat == "80mm", onClick = { paperFormat = "80mm" }, label = { Text("80mm") })
            }

            // Proper Thermal Receipt Card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer(scaleX = receiptScale, scaleY = receiptScale)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(business.name.uppercase(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color(0xFF182B32))
                    if (business.address.isNotBlank()) {
                        Text(business.address, style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    if (business.phone.isNotBlank() || business.city.isNotBlank()) {
                        Text(
                            listOf(business.phone, business.city).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MonoCodeStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val fbrMeta = remember(context) { InvoiceMetadataPrefs.load(context) }
                    if (fbrMeta.hasAnyValue) {
                        val taxLine = listOfNotNull(
                            fbrMeta.ntn.takeIf { it.isNotBlank() }?.let { "NTN: $it" },
                            fbrMeta.strn.takeIf { it.isNotBlank() }?.let { "STRN: $it" }
                        ).joinToString("  ")
                        if (taxLine.isNotBlank()) {
                            Text(taxLine, style = MonoCodeStyle, color = Color(0xFF182B32), textAlign = TextAlign.Center)
                        }
                        if (fbrMeta.fbrPosId.isNotBlank()) {
                            Text("FBR POS ID: ${fbrMeta.fbrPosId}", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = Color(0xFF182B32), textAlign = TextAlign.Center)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = Color(0xFF182B32).copy(alpha = 0.25f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Inv: ${sale.invoiceNumber}", style = MonoCodeStyle, fontWeight = FontWeight.Bold)
                        Text(formatTimestampDate(sale.createdAt?.toDate()), style = MonoCodeStyle)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Cust: ${sale.customerName}", style = MonoCodeStyle)
                        Text(formatTimestampTime(sale.createdAt?.toDate()), style = MonoCodeStyle)
                    }
                    if (sale.customerTaxId.isNotBlank()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CNIC/NTN: ${sale.customerTaxId}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (sale.orderType.isNotBlank()) {
                        val orderText = if (sale.tableNumber.isNotBlank()) "${sale.orderType} (${sale.tableNumber})" else sale.orderType
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Order: $orderText", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = PrimaryTeal)
                        }
                    }
                    if (sale.cashierName.isNotBlank()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cashier: ${sale.cashierName}", style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(sale.paymentStatus, style = MonoCodeStyle, color = if (sale.paymentStatus == "PAID") SuccessGreen else ErrorRed, fontWeight = FontWeight.Bold)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = Color(0xFF182B32).copy(alpha = 0.25f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("ITEM / QTY x RATE", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = Color(0xFF515F74))
                        Text("AMOUNT", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = Color(0xFF515F74))
                    }
                    sale.items.forEach { item ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(
                                item.name +
                                    (if (item.variantInfo.isNotBlank()) " [${item.variantInfo}]" else "") +
                                    (if (item.wholesaleRateUsed) " (WS)" else ""),
                                style = MonoCodeStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF182B32)
                            )
                            if (item.batchNumber.isNotBlank() || item.expiryDate.isNotBlank()) {
                                Text(
                                    "  " + listOfNotNull(
                                        item.batchNumber.takeIf { it.isNotBlank() }?.let { "Batch: $it" },
                                        item.expiryDate.takeIf { it.isNotBlank() }?.let { "Exp: $it" }
                                    ).joinToString(" · "),
                                    style = MonoCodeStyle,
                                    color = Color(0xFF515F74)
                                )
                            }
                            if (item.imeiOrSerial.isNotBlank() || item.warrantyMonths > 0L) {
                                Text(
                                    "  " + listOfNotNull(
                                        item.imeiOrSerial.takeIf { it.isNotBlank() }?.let { "IMEI: $it" },
                                        item.warrantyMonths.takeIf { it > 0L }?.let { "War: ${it}m" }
                                    ).joinToString(" · "),
                                    style = MonoCodeStyle,
                                    color = Color(0xFF515F74)
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("  ${formatQty(item.qty)} ${item.unit} × ${formatPkr(item.unitPrice)}", style = MonoCodeStyle, color = Color(0xFF515F74))
                                Text(formatPkr(item.lineTotal), style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = Color(0xFF182B32))
                            }
                        }
                    }
                    if (sale.kotNotes.isNotBlank()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp), color = Color(0xFF182B32).copy(alpha = 0.25f))
                        Text("KOT Notes: ${sale.kotNotes}", style = MonoCodeStyle, color = Color(0xFF182B32), modifier = Modifier.fillMaxWidth())
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = Color(0xFF182B32).copy(alpha = 0.25f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Items (${sale.items.size} lines)", style = MonoCodeStyle, color = Color(0xFF515F74))
                        Text("Qty: ${formatQty(sale.items.sumOf { it.qty })}", style = MonoCodeStyle, color = Color(0xFF515F74))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MonoCodeStyle)
                        Text(formatPkr(sale.subtotal), style = MonoCodeStyle)
                    }
                    if (sale.discountAmount > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Discount", style = MonoCodeStyle, color = PrimaryTeal)
                            Text("-${formatPkr(sale.discountAmount)}", style = MonoCodeStyle, color = PrimaryTeal)
                        }
                    }
                    if (sale.taxAmount > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tax" + if (business.taxEnabled && business.taxRatePercent > 0) " (${business.taxRatePercent}%)" else "", style = MonoCodeStyle)
                            Text(formatPkr(sale.taxAmount), style = MonoCodeStyle)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = DarkTeal,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("GRAND TOTAL", style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = Color.White)
                            Text(formatPkr(sale.grandTotal), style = MonoCodeStyle.copy(fontWeight = FontWeight.Bold), color = Color(0xFF9DF8CC))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paid (${sale.paymentMethod})", style = MonoCodeStyle)
                        Text(formatPkr(sale.paidAmount), style = MonoCodeStyle, color = SuccessGreen, fontWeight = FontWeight.Bold)
                    }
                    if (sale.dueAmount > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Balance Due", style = MonoCodeStyle, color = ErrorRed)
                            Text(formatPkr(sale.dueAmount), style = MonoCodeStyle, color = ErrorRed, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (sale.changeAmount > 0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Change", style = MonoCodeStyle)
                            Text(formatPkr(sale.changeAmount), style = MonoCodeStyle)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ReceiptBarcodeCanvas(code = sale.invoiceNumber)
                    Text(sale.invoiceNumber, style = MonoCodeStyle, color = Color(0xFF515F74))
                    Text(
                        business.receiptFooter.ifBlank { "Thank you for shopping with us!" },
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Powered by AT POS TRADER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            btStatusMsg?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (msg.startsWith("Printed")) SuccessContainer else LightTeal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(msg, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(10.dp))
                }
            }

            // Print / Bluetooth / PDF / WhatsApp / Share actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val printFailed = btStatusMsg != null && !btStatusMsg!!.startsWith("Printed") && !btStatusMsg!!.startsWith("KOT sent")
                Button(
                    onClick = sendBluetoothPrint,
                    enabled = !btPrinting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (printFailed) ErrorRed else DarkTeal,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.35f).height(48.dp).testTag("receipt_bt_print_button")
                ) {
                    if (btPrinting) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(if (printFailed) "Retry Print $paperFormat" else "Print $paperFormat", maxLines = 1)
                }
                IconButton(
                    onClick = {
                        pendingPrintKot = false
                        showPrinterDialog = true
                    },
                    modifier = Modifier.testTag("receipt_bt_settings_button")
                ) {
                    Icon(Icons.Filled.Bluetooth, contentDescription = "Select Bluetooth printer", tint = PrimaryTeal)
                }
            }
            if (sale.orderType.isNotBlank()) {
                OutlinedButton(
                    onClick = sendKotPrint,
                    enabled = !btPrinting,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("receipt_print_kot_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Print KOT (Kitchen — No Prices)", maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { printInvoicePdf(context, business, sale, paperFormat) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PDF $paperFormat", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { printInvoicePdf(context, business, sale, "A4") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("A4 PDF", maxLines = 1)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (customerPhone.isNotBlank()) {
                            shareViaWhatsApp(context, customerPhone, buildReceiptText(business, sale, paperFormat))
                        } else {
                            showWaPhoneDialog = true
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.2f).height(48.dp).testTag("receipt_whatsapp_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp Bill", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { shareText(context, "Receipt ${sale.invoiceNumber}", buildReceiptText(business, sale, paperFormat)) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", maxLines = 1)
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onNewSale,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal, contentColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(16.dp)
                    .height(52.dp)
                    .testTag("pos_new_sale_button")
            ) {
                Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start New Sale", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showPrinterDialog) {
        BluetoothPrinterPickerDialog(
            businessName = business.name,
            onDismiss = { showPrinterDialog = false },
            onPrinterSelected = { printer, width ->
                paperFormat = width
                btPrinting = true
                scope.launch {
                    val result = if (pendingPrintKot) {
                        BluetoothPrinterManager.printKotTicket(
                            context = context,
                            businessName = business.name,
                            orderType = sale.orderType.ifBlank { "Dine-In" },
                            tableNumber = sale.tableNumber,
                            kotNotes = sale.kotNotes,
                            items = sale.items,
                            cashierName = sale.cashierName,
                            printer = printer,
                            width = width
                        )
                    } else {
                        BluetoothPrinterManager.printSaleReceipt(context, business, sale, printer, width)
                    }
                    result
                        .onSuccess {
                            btStatusMsg = if (pendingPrintKot) "KOT sent to ${printer.name} ($width) — prices omitted."
                            else "Printed on ${printer.name} ($width)!"
                        }
                        .onFailure { btStatusMsg = it.message ?: "Bluetooth print failed." }
                    pendingPrintKot = false
                    btPrinting = false
                }
            }
        )
    }

    if (showWaPhoneDialog) {
        var waPhone by remember { mutableStateOf(customerPhone) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showWaPhoneDialog = false },
            title = { Text("Send Bill on WhatsApp") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter customer WhatsApp number (optional — leave blank to pick a chat in WhatsApp).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = waPhone,
                        onValueChange = { waPhone = it },
                        label = { Text("WhatsApp Number (e.g. 03001234567)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("wa_phone_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                    onClick = {
                        showWaPhoneDialog = false
                        shareViaWhatsApp(context, waPhone.trim(), buildReceiptText(business, sale, paperFormat))
                    }
                ) { Text("Send") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showWaPhoneDialog = false }) { Text("Cancel") }
            }
        )
    }
}
