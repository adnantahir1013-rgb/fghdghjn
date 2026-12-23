package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.BluetoothPrinterManager
import com.example.core.PairedPrinter
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.LightTeal
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.OnErrorContainer
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun BluetoothPrinterPickerDialog(
    businessName: String,
    onDismiss: () -> Unit,
    onPrinterSelected: ((PairedPrinter, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var hasPerms by remember { mutableStateOf(BluetoothPrinterManager.hasPermissions(context)) }
    var printers by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }
    var selected by remember { mutableStateOf(BluetoothPrinterManager.getSavedPrinter(context)) }
    var width by remember { mutableStateOf(BluetoothPrinterManager.getSavedWidth(context)) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var printing by remember { mutableStateOf(false) }

    val loadPaired: () -> Unit = {
        BluetoothPrinterManager.getPairedPrinters(context)
            .onSuccess {
                printers = it
                if (it.isEmpty()) {
                    statusMsg = "No paired Bluetooth printers found. Pair your printer in Phone Bluetooth Settings first."
                    statusIsError = false
                } else {
                    statusMsg = null
                }
            }
            .onFailure {
                statusMsg = it.message ?: "Could not list Bluetooth devices."
                statusIsError = true
            }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val ok = result.values.all { it }
        hasPerms = ok
        if (ok) {
            loadPaired()
        } else {
            statusMsg = "Bluetooth permission denied. Enable Nearby Devices permission to print."
            statusIsError = true
        }
    }

    LaunchedEffect(Unit) {
        if (hasPerms) {
            loadPaired()
        } else {
            val required = BluetoothPrinterManager.requiredPermissions()
            if (required.isNotEmpty()) permLauncher.launch(required)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Bluetooth, contentDescription = null, tint = PrimaryTeal)
                    Text("Thermal Printer")
                }
                IconButton(
                    onClick = {
                        if (hasPerms) loadPaired()
                        else {
                            val req = BluetoothPrinterManager.requiredPermissions()
                            if (req.isNotEmpty()) permLauncher.launch(req)
                        }
                    },
                    modifier = Modifier.testTag("bt_printer_refresh")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh printers", tint = PrimaryTeal)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Paper:", style = MaterialTheme.typography.labelLarge)
                    FilterChip(
                        selected = width == "58mm",
                        onClick = {
                            width = "58mm"
                            BluetoothPrinterManager.savePrinter(context, selected, "58mm")
                        },
                        label = { Text("58mm (32 col)") }
                    )
                    FilterChip(
                        selected = width == "80mm",
                        onClick = {
                            width = "80mm"
                            BluetoothPrinterManager.savePrinter(context, selected, "80mm")
                        },
                        label = { Text("80mm (48 col)") }
                    )
                }

                if (!hasPerms) {
                    Button(
                        onClick = {
                            val req = BluetoothPrinterManager.requiredPermissions()
                            if (req.isNotEmpty()) permLauncher.launch(req)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Allow Bluetooth Access")
                    }
                }

                statusMsg?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (statusIsError) ErrorContainer else SuccessContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (statusIsError) OnErrorContainer else Color(0xFF003825),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (printers.isNotEmpty()) {
                    Text(
                        "Paired Devices (${printers.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(printers, key = { it.address }) { p ->
                            val isSel = selected?.address == p.address
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) LightTeal else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, if (isSel) PrimaryTeal else MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected = p
                                        BluetoothPrinterManager.savePrinter(context, p, width)
                                        statusMsg = "Saved default printer: ${p.name}"
                                        statusIsError = false
                                    }
                                    .testTag("bt_device_${p.address}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(p.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(p.address, style = MonoCodeStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSel) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = SuccessGreen)
                                    }
                                }
                            }
                        }
                    }
                }

                selected?.let { target ->
                    OutlinedButton(
                        enabled = !printing,
                        onClick = {
                            printing = true
                            statusMsg = null
                            scope.launch {
                                BluetoothPrinterManager.printTestPage(context, target, width, businessName)
                                    .onSuccess {
                                        statusMsg = "Test receipt sent to ${target.name}!"
                                        statusIsError = false
                                    }
                                    .onFailure {
                                        statusMsg = it.message ?: "Test print failed."
                                        statusIsError = true
                                    }
                                printing = false
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("bt_test_print_button")
                    ) {
                        if (printing) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Test Print (${target.name})", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selected != null && !printing,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                onClick = {
                    val p = selected
                    if (p != null) {
                        BluetoothPrinterManager.savePrinter(context, p, width)
                        onPrinterSelected?.invoke(p, width)
                    }
                    onDismiss()
                },
                modifier = Modifier.testTag("bt_printer_save_button")
            ) {
                Text(if (onPrinterSelected != null) "Save & Print" else "Done")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
