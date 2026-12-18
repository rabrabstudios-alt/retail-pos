package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.RetailDomainLogic
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun CameraBarcodeScannerDialog(
    title: String = "Camera Barcode & QR Scanner",
    continuousMode: Boolean = false,
    lastScanStatus: String? = null,
    lastScanSuccess: Boolean = true,
    cartCount: Int = 0,
    onOpenCart: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onBarcodeCaptured: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var manualBarcode by remember { mutableStateOf("") }
    var detectedHint by remember {
        mutableStateOf(
            if (continuousMode) "Rapid Scan Active — scan items one after another"
            else "Point camera at EAN-13, UPC, Code-128, or QR"
        )
    }

    val handled = remember { AtomicBoolean(false) }
    var lastAcceptedCode by remember { mutableStateOf<String?>(null) }
    var lastAcceptedAtMs by remember { mutableLongStateOf(0L) }
    val latestContinuous by rememberUpdatedState(continuousMode)
    val latestOnCaptured by rememberUpdatedState(onBarcodeCaptured)
    val latestHaptics by rememberUpdatedState(haptics)

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(LifecycleCameraController.IMAGE_ANALYSIS)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraController.clearImageAnalysisAnalyzer() }
            runCatching { cameraController.unbind() }
            runCatching { barcodeScanner.close() }
        }
    }

    LaunchedEffect(hasCameraPermission, useFrontCamera) {
        if (hasCameraPermission) {
            val primary = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            val bound = runCatching {
                cameraController.cameraSelector = primary
                cameraController.bindToLifecycle(lifecycleOwner)
            }
            if (bound.isFailure && !useFrontCamera) {
                val fallback = runCatching {
                    cameraController.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                    cameraController.bindToLifecycle(lifecycleOwner)
                }
                if (fallback.isFailure) {
                    detectedHint = "Camera preview unavailable — enter barcode below"
                }
            } else if (bound.isFailure) {
                detectedHint = "Camera preview unavailable — enter barcode below"
            }
        }
    }

    LaunchedEffect(torchEnabled, hasCameraPermission) {
        if (hasCameraPermission) {
            runCatching { cameraController.enableTorch(torchEnabled) }
        }
    }

    val overlayAccent = when {
        lastScanStatus == null -> RetailGoFreshGreen
        lastScanSuccess -> Color(0xFF4ADE80)
        else -> RetailGoOrange
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.QrCodeScanner,
                            contentDescription = "Scanner",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_camera_scanner")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close scanner")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (continuousMode) 310.dp else 270.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPermission) {
                        AndroidView(
                            factory = { ctx ->
                                PreviewView(ctx).apply {
                                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                    controller = cameraController
                                    val executor = ContextCompat.getMainExecutor(ctx)
                                    cameraController.setImageAnalysisAnalyzer(
                                        executor,
                                        MlKitAnalyzer(
                                            listOf(barcodeScanner),
                                            ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                                            executor
                                        ) { result ->
                                            val list = result.getValue(barcodeScanner)
                                            val raw = list?.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue?.trim()
                                                ?: return@MlKitAnalyzer
                                            if (latestContinuous) {
                                                val now = SystemClock.elapsedRealtime()
                                                if (!RetailDomainLogic.shouldAcceptContinuousScan(
                                                        newCode = raw,
                                                        lastCode = lastAcceptedCode,
                                                        lastAcceptedAtMs = lastAcceptedAtMs,
                                                        nowMs = now
                                                    )
                                                ) {
                                                    return@MlKitAnalyzer
                                                }
                                                lastAcceptedCode = raw
                                                lastAcceptedAtMs = now
                                                detectedHint = "Scanned: $raw"
                                                latestHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                latestOnCaptured(raw)
                                            } else if (handled.compareAndSet(false, true)) {
                                                detectedHint = "Detected: $raw"
                                                latestHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                latestOnCaptured(raw)
                                            }
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        ScannerViewfinderOverlay(
                            accentColor = overlayAccent,
                            isScanning = true,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Top right camera controls
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Black.copy(alpha = 0.55f)
                            ) {
                                IconButton(
                                    onClick = { torchEnabled = !torchEnabled },
                                    modifier = Modifier.testTag("toggle_torch_btn")
                                ) {
                                    Icon(
                                        if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                        contentDescription = "Toggle flash torch",
                                        tint = if (torchEnabled) Color(0xFFFDE047) else Color.White
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Black.copy(alpha = 0.55f)
                            ) {
                                IconButton(
                                    onClick = { useFrontCamera = !useFrontCamera },
                                    modifier = Modifier.testTag("switch_camera_btn")
                                ) {
                                    Icon(
                                        Icons.Default.Cameraswitch,
                                        contentDescription = "Switch camera",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = lastScanStatus ?: detectedHint,
                                color = if (lastScanStatus != null && !lastScanSuccess) Color(0xFFFDBA74) else Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.PhotoCamera,
                                contentDescription = "Camera permission needed",
                                modifier = Modifier.size(38.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Camera access lets SANTRIX read product barcodes and auto-gather SKU & SKC details.",
                                style = MaterialTheme.typography.bodySmall
                            )
                            FilledTonalButton(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier.testTag("grant_camera_permission_btn")
                            ) {
                                Text("Enable Camera")
                            }
                        }
                    }
                }

                // Manual / Emulator fallback entry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = manualBarcode,
                        onValueChange = { manualBarcode = it },
                        label = { Text("Or enter barcode / SKC") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("scanner_manual_input")
                    )
                    Button(
                        onClick = {
                            val code = manualBarcode.trim()
                            if (code.isNotEmpty()) {
                                if (continuousMode) {
                                    onBarcodeCaptured(code)
                                    manualBarcode = ""
                                } else if (handled.compareAndSet(false, true)) {
                                    onBarcodeCaptured(code)
                                }
                            }
                        },
                        enabled = manualBarcode.isNotBlank(),
                        modifier = Modifier.testTag("scanner_use_barcode_btn")
                    ) {
                        Text(if (continuousMode) "Add" else "Gather")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (continuousMode && onOpenCart != null) {
                        Button(
                            onClick = {
                                onDismiss()
                                onOpenCart()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RetailGoFreshGreen, contentColor = Color.White),
                            modifier = Modifier.testTag("scanner_done_view_cart_btn")
                        ) {
                            Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cart ($cartCount)")
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (handled.compareAndSet(false, true)) {
                                    onBarcodeCaptured("5449000000996")
                                }
                            },
                            modifier = Modifier.testTag("scanner_test_ean_btn")
                        ) {
                            Text("Test EAN Lookup")
                        }
                    }
                    OutlinedButton(onClick = onDismiss) {
                        Text(if (continuousMode) "Done" else "Cancel")
                    }
                }
            }
        }
    }
}

