package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.BiometricHelper
import com.example.core.ShiftLockManager
import com.example.core.SoundFxManager
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkTeal
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ShiftPinLockOverlay(
    businessName: String,
    cashierOptions: List<String>,
    activeCashier: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var selectedCashier by remember(activeCashier) { mutableStateOf(activeCashier) }
    val shakeOffset = remember { Animatable(0f) }
    val bioAvailable = remember(context) { BiometricHelper.isAvailable(context) }

    val triggerShake: () -> Unit = {
        scope.launch {
            listOf(-18f, 18f, -12f, 12f, -6f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(42))
            }
        }
    }

    val tryUnlock: (String) -> Unit = { candidate ->
        if (ShiftLockManager.unlockCounter(context, candidate, selectedCashier)) {
            SoundFxManager.playCheckoutSuccess(context)
            pin = ""
            errorMsg = null
        } else {
            SoundFxManager.playError(context)
            pin = ""
            errorMsg = "Wrong PIN. Please try again."
            triggerShake()
        }
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = PrimaryTeal.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Lock,
                            contentDescription = "Counter locked",
                            tint = SuccessGreen,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Text(
                    businessName.ifBlank { "AT POS TRADER" },
                    style = MaterialTheme.typography.headlineLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Counter Locked · Select Cashier & Enter PIN",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.72f)
                )

                if (cashierOptions.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(cashierOptions) { name ->
                            val selected = selectedCashier == name
                            val initial = name.trim().firstOrNull()?.uppercase() ?: "C"
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) PrimaryTeal.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, if (selected) SuccessGreen else Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .clickable { selectedCashier = name }
                                    .height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(start = 6.dp, end = 14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) SuccessGreen else Color.White.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(initial, color = if (selected) Color(0xFF022C22) else Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Text(name, color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }

                // 4-dot PIN indicator with shake animation
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                ) {
                    repeat(4) { idx ->
                        val filled = idx < pin.length
                        val hasError = errorMsg != null
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        hasError -> ErrorRed.copy(alpha = 0.55f)
                                        filled -> SuccessGreen
                                        else -> Color.White.copy(alpha = 0.20f)
                                    }
                                )
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = ErrorRed,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Spacer(Modifier.height(16.dp))
                }

                // Large 3×4 numeric keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            row.forEach { key ->
                                Surface(
                                    shape = CircleShape,
                                    color = DarkTeal.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                    modifier = Modifier
                                        .size(76.dp)
                                        .clickable {
                                            errorMsg = null
                                            when (key) {
                                                "C" -> pin = ""
                                                "DEL" -> if (pin.isNotEmpty()) pin = pin.dropLast(1)
                                                else -> {
                                                    if (pin.length < 4) {
                                                        val next = pin + key
                                                        pin = next
                                                        SoundFxManager.playAddTick(context)
                                                        if (next.length == 4) {
                                                            tryUnlock(next)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = Color.White)
                                        } else {
                                            Text(
                                                text = key,
                                                style = MonoCodeStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                                                color = if (key == "C") ErrorRed else Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (bioAvailable) {
                    OutlinedButton(
                        onClick = {
                            BiometricHelper.prompt(
                                context = context,
                                title = "Unlock $businessName",
                                subtitle = "Switch to $selectedCashier",
                                onSuccess = {
                                    SoundFxManager.playCheckoutSuccess(context)
                                    ShiftLockManager.setActiveCashier(context, selectedCashier)
                                    ShiftLockManager.unlockWithBiometric()
                                },
                                onError = { msg -> errorMsg = msg }
                            )
                        },
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SuccessGreen),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pin_biometric_button")
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Unlock with Biometric", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun SetupShiftPinDialog(
    pinAlreadyEnabled: Boolean,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (pinAlreadyEnabled) "Change Counter PIN" else "Set 4-Digit Counter PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Protects quick cashier switching and counter lock on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (pinAlreadyEnabled) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) currentPin = it },
                        label = { Text("Current 4-digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("New 4-digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm New PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth()
                )
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = ErrorRed)
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                onClick = {
                    if (pinAlreadyEnabled && !ShiftLockManager.verifyPin(context, currentPin)) {
                        errorMsg = "Current PIN is incorrect."
                        return@Button
                    }
                    if (newPin.length != 4) {
                        errorMsg = "PIN must be exactly 4 digits."
                        return@Button
                    }
                    if (newPin != confirmPin) {
                        errorMsg = "PINs do not match."
                        return@Button
                    }
                    ShiftLockManager.setPin(context, newPin)
                    onSaved("Counter PIN saved.")
                    onDismiss()
                }
            ) { Text("Save PIN") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pinAlreadyEnabled) {
                    TextButton(
                        colors = ButtonDefaults.textButtonColors(contentColor = ErrorRed),
                        onClick = {
                            if (!ShiftLockManager.verifyPin(context, currentPin)) {
                                errorMsg = "Enter current PIN to disable."
                            } else {
                                ShiftLockManager.clearPin(context)
                                onSaved("Counter PIN disabled.")
                                onDismiss()
                            }
                        }
                    ) { Text("Disable") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
