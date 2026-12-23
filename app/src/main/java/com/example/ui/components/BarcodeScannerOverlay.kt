package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.SoundFxManager
import com.example.ui.theme.PrimaryTeal
import com.example.ui.theme.SuccessGreen
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScannerDialog(
    title: String = "Scan Barcode",
    subtitle: String = "Align barcode or QR code inside the frame",
    allowBatchMode: Boolean = false,
    onDismiss: () -> Unit,
    onBarcodeScanned: (code: String, isBatch: Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var batchMode by remember { mutableStateOf(allowBatchMode) }
    var torchOn by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var manualCode by remember { mutableStateOf("") }
    var lastCode by remember { mutableStateOf("") }
    var lastScanTime by remember { mutableLongStateOf(0L) }
    var flashLocked by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember { BarcodeScanning.getClient() }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraRef?.cameraControl?.enableTorch(false)
            } catch (_: Throwable) {}
            barcodeScanner.close()
            analysisExecutor.shutdown()
        }
    }

    LaunchedEffect(flashLocked) {
        if (flashLocked) {
            delay(450)
            flashLocked = false
        }
    }

    val handleDetected: (String) -> Unit = { raw ->
        val code = raw.trim()
        val now = System.currentTimeMillis()
        val isDuplicate = code == lastCode && (now - lastScanTime) < 1350L
        if (code.isNotEmpty() && !isDuplicate) {
            lastCode = code
            lastScanTime = now
            scannedCount += 1
            flashLocked = true
            SoundFxManager.playScanBeep(context)
            onBarcodeScanned(code, batchMode)
            if (!batchMode) {
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A1418))
        ) {
            if (hasCameraPermission && cameraError == null) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val provider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                val selector = ResolutionSelector.Builder()
                                    .setResolutionStrategy(
                                        ResolutionStrategy(
                                            Size(1280, 720),
                                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                        )
                                    )
                                    .build()
                                val analysis = ImageAnalysis.Builder()
                                    .setResolutionSelector(selector)
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null) {
                                        val input = InputImage.fromMediaImage(
                                            mediaImage,
                                            imageProxy.imageInfo.rotationDegrees
                                        )
                                        barcodeScanner.process(input)
                                            .addOnSuccessListener { barcodes ->
                                                val value = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                                if (!value.isNullOrBlank()) {
                                                    previewView.post { handleDetected(value) }
                                                }
                                            }
                                            .addOnCompleteListener {
                                                imageProxy.close()
                                            }
                                    } else {
                                        imageProxy.close()
                                    }
                                }
                                provider.unbindAll()
                                cameraRef = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            } catch (e: Exception) {
                                cameraError = e.localizedMessage ?: "Unable to start camera preview."
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Permission or Camera Unavailable Fallback
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = PrimaryTeal.copy(alpha = 0.2f),
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = Color(0xFF9DF8CC),
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Text(
                        text = if (cameraError != null) "Camera Unavailable" else "Camera Permission Required",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = cameraError ?: "Allow camera access to scan product barcodes instantly, or type the code below.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                    if (!hasCameraPermission) {
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Grant Camera Permission")
                        }
                    }
                }
            }

            // Animated Reticle + Sweeping Laser Line
            if (hasCameraPermission && cameraError == null) {
                ScannerReticleOverlay(
                    isLocked = flashLocked,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            // Top Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("scanner_close_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close scanner", tint = Color.White)
                        }
                    }
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    }
                }
                if (hasCameraPermission && cameraError == null) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                        IconButton(
                            onClick = {
                                torchOn = !torchOn
                                try {
                                    cameraRef?.cameraControl?.enableTorch(torchOn)
                                } catch (_: Throwable) {}
                            },
                            modifier = Modifier.testTag("scanner_torch_button")
                        ) {
                            Icon(
                                if (torchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                contentDescription = "Toggle flashlight",
                                tint = if (torchOn) Color(0xFFFFE082) else Color.White
                            )
                        }
                    }
                }
            }

            // Scan Confirmation Pill
            AnimatedVisibility(
                visible = flashLocked && lastCode.isNotBlank(),
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(250)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 270.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SuccessGreen
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Scanned: $lastCode", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }

            // Bottom Controls: Batch Mode + Manual Input
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = Color(0xFF102026).copy(alpha = 0.94f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (allowBatchMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = batchMode,
                                onClick = { batchMode = !batchMode },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryTeal,
                                    selectedLabelColor = Color.White,
                                    labelColor = Color.White.copy(alpha = 0.85f)
                                ),
                                label = { Text(if (batchMode) "Batch Scan ON (Multi-Item)" else "Single Scan Mode") }
                            )
                            if (scannedCount > 0) {
                                Text(
                                    "$scannedCount scanned",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFF9DF8CC)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it },
                            placeholder = { Text("Enter barcode / SKU manually", color = Color.White.copy(alpha = 0.6f)) },
                            leadingIcon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = Color(0xFF9DF8CC)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF9DF8CC),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).testTag("scanner_manual_input")
                        )
                        Button(
                            onClick = {
                                val code = manualCode.trim()
                                if (code.isNotEmpty()) {
                                    manualCode = ""
                                    handleDetected(code)
                                }
                            },
                            enabled = manualCode.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryTeal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(54.dp).testTag("scanner_manual_submit")
                        ) {
                            Text("Use")
                        }
                    }
                    if (allowBatchMode && batchMode) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (scannedCount > 0) "Done ($scannedCount added)" else "Done Scanning")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay(
    isLocked: Boolean,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "scanner_laser")
    val laserProgress by infinite.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(1550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_y"
    )
    val glowAlpha by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow"
    )
    val frameColor by animateColorAsState(
        targetValue = if (isLocked) SuccessGreen else Color(0xFF4DE0EE),
        animationSpec = tween(180),
        label = "frame_color"
    )

    Box(
        modifier = modifier
            .size(width = 280.dp, height = 190.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val stroke = 4.dp.toPx()
            val corner = 28.dp.toPx()

            // Subtle rounded frame
            drawRoundRect(
                color = frameColor.copy(alpha = 0.35f),
                style = Stroke(width = 1.5.dp.toPx()),
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
            )

            // 4 Bold animated corners
            val cColor = frameColor.copy(alpha = if (isLocked) 1f else glowAlpha)
            // Top-left
            drawLine(cColor, Offset(0f, corner), Offset(0f, 0f), stroke, StrokeCap.Round)
            drawLine(cColor, Offset(0f, 0f), Offset(corner, 0f), stroke, StrokeCap.Round)
            // Top-right
            drawLine(cColor, Offset(w - corner, 0f), Offset(w, 0f), stroke, StrokeCap.Round)
            drawLine(cColor, Offset(w, 0f), Offset(w, corner), stroke, StrokeCap.Round)
            // Bottom-left
            drawLine(cColor, Offset(0f, h - corner), Offset(0f, h), stroke, StrokeCap.Round)
            drawLine(cColor, Offset(0f, h), Offset(corner, h), stroke, StrokeCap.Round)
            // Bottom-right
            drawLine(cColor, Offset(w - corner, h), Offset(w, h), stroke, StrokeCap.Round)
            drawLine(cColor, Offset(w, h - corner), Offset(w, h), stroke, StrokeCap.Round)

            // Laser line sweeping smoothly
            val y = h * laserProgress
            drawLine(
                color = if (isLocked) SuccessGreen else Color(0xFFFF5A5A),
                start = Offset(14.dp.toPx(), y),
                end = Offset(w - 14.dp.toPx(), y),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = (if (isLocked) SuccessGreen else Color(0xFFFF5A5A)).copy(alpha = 0.28f),
                start = Offset(10.dp.toPx(), y),
                end = Offset(w - 10.dp.toPx(), y),
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
