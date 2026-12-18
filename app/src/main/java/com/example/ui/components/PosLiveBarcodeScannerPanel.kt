package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.Product
import com.example.model.RetailDomainLogic
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RetailGoDeepGreen
import com.example.ui.theme.RetailGoFreshGreen
import com.example.ui.theme.RetailGoOrange
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import java.util.Locale

enum class PosScanOutcome {
    ADDED,
    WEIGHT_NEEDED,
    UNKNOWN,
    OUT_OF_STOCK,
    RECALLED
}

data class PosScanFeedback(
    val code: String,
    val outcome: PosScanOutcome,
    val message: String,
    val product: Product? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

@Composable
fun PosLiveBarcodeScannerPanel(
    currency: String,
    lastFeedback: PosScanFeedback?,
    cartQtyForProduct: (String) -> Double,
    suspendScanning: Boolean,
    onCodeScanned: (rawCode: String, onOutcome: (PosScanOutcome) -> Unit) -> Unit,
    onQuickAdjustQty: (Product, Double) -> Unit,
    onAddUnknownProduct: (String) -> Unit,
    onExpandFullScreen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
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
    var isPaused by remember { mutableStateOf(false) }
    var beepEnabled by remember { mutableStateOf(true) }
    var cameraUnavailableMsg by remember { mutableStateOf<String?>(null) }

    var lastAcceptedCode by remember { mutableStateOf<String?>(null) }
    var lastAcceptedAtMs by remember { mutableLongStateOf(0L) }

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }.getOrNull()
    }

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_CODABAR,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(LifecycleCameraController.IMAGE_ANALYSIS)
        }
    }

    val latestPaused by rememberUpdatedState(isPaused || suspendScanning)
    val latestBeepEnabled by rememberUpdatedState(beepEnabled)
    val latestOnCodeScanned by rememberUpdatedState(onCodeScanned)
    val latestHaptics by rememberUpdatedState(haptics)

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraController.clearImageAnalysisAnalyzer() }
            runCatching { cameraController.unbind() }
            runCatching { barcodeScanner.close() }
            runCatching { toneGenerator?.release() }
        }
    }

    LaunchedEffect(hasCameraPermission, useFrontCamera) {
        if (!hasCameraPermission) return@LaunchedEffect
        cameraUnavailableMsg = null
        val preferred = if (useFrontCamera) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }
        val bound = runCatching {
            cameraController.cameraSelector = preferred
            cameraController.bindToLifecycle(lifecycleOwner)
        }
        if (bound.isFailure && !useFrontCamera) {
            val fallback = runCatching {
                cameraController.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
                cameraController.bindToLifecycle(lifecycleOwner)
            }
            if (fallback.isFailure) {
                cameraUnavailableMsg = "Camera preview unavailable on this device. Use the Barcode / SKC box above."
            }
        } else if (bound.isFailure) {
            cameraUnavailableMsg = "Camera preview unavailable on this device. Use the Barcode / SKC box above."
        }
    }

    LaunchedEffect(torchEnabled, hasCameraPermission) {
        if (hasCameraPermission) {
            runCatching { cameraController.enableTorch(torchEnabled) }
        }
    }

    val borderColor by animateColorAsState(
        targetValue = when {
            isPaused || suspendScanning -> Color(0xFF94A3B8)
            lastFeedback == null -> RetailGoFreshGreen
            lastFeedback.outcome == PosScanOutcome.ADDED || lastFeedback.outcome == PosScanOutcome.WEIGHT_NEEDED -> Color(0xFF22C55E)
            lastFeedback.outcome == PosScanOutcome.UNKNOWN -> RetailGoOrange
            else -> MaterialTheme.colorScheme.error
        },
        animationSpec = tween(220),
        label = "scannerBorder"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("pos_live_scanner_panel"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0B1F16),
        border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.85f)),
        tonalElevation = 4.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact control bar (all icon buttons retain 48.dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F291E))
                    .padding(start = 12.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isPaused || suspendScanning) RetailGoOrange else Color(0xFF4ADE80))
                    )
                    Text(
                        text = when {
                            suspendScanning -> "SCAN PAUSED"
                            isPaused -> "PAUSED"
                            else -> "ML KIT LIVE SCAN"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { beepEnabled = !beepEnabled },
                        modifier = Modifier.testTag("pos_live_scan_beep_btn")
                    ) {
                        Icon(
                            if (beepEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (beepEnabled) "Mute scan beep" else "Unmute scan beep",
                            tint = if (beepEnabled) Color(0xFF86EFAC) else Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier.testTag("pos_live_scan_torch_btn")
                    ) {
                        Icon(
                            if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle flash torch",
                            tint = if (torchEnabled) Color(0xFFFDE047) else Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        modifier = Modifier.testTag("pos_live_scan_switch_cam_btn")
                    ) {
                        Icon(
                            Icons.Default.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = { isPaused = !isPaused },
                        modifier = Modifier.testTag("pos_live_scan_pause_btn")
                    ) {
                        Icon(
                            if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            contentDescription = if (isPaused) "Resume scanning" else "Pause scanning",
                            tint = if (isPaused) RetailGoOrange else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onExpandFullScreen,
                        modifier = Modifier.testTag("pos_live_scan_expand_btn")
                    ) {
                        Icon(
                            Icons.Default.OpenInFull,
                            contentDescription = "Expand full-screen scanner",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("pos_live_scan_close_btn")
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Close live scanner",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            // Live Camera Viewfinder
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(Color(0xFF07130E)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !hasCameraPermission -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Default.PhotoCamera,
                                contentDescription = "Camera permission required",
                                tint = Color(0xFF86EFAC),
                                modifier = Modifier.size(30.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "Allow camera for instant checkout scanning",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Reads EAN-13, UPC, Code-128 & QR continuously.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFBBF7D0)
                                )
                            }
                            FilledTonalButton(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier.testTag("pos_live_scan_permission_btn")
                            ) {
                                Text("Enable")
                            }
                        }
                    }

                    cameraUnavailableMsg != null -> {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = RetailGoOrange,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                cameraUnavailableMsg.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }

                    else -> {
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
                                            if (latestPaused) return@MlKitAnalyzer
                                            val barcodes = result.getValue(barcodeScanner)
                                            val raw = barcodes?.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                                ?: return@MlKitAnalyzer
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
                                            val normalized = RetailDomainLogic.normalizeScanCode(raw)
                                            latestOnCodeScanned(normalized) { outcome ->
                                                latestHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                if (latestBeepEnabled) {
                                                    runCatching {
                                                        val tone = when (outcome) {
                                                            PosScanOutcome.ADDED, PosScanOutcome.WEIGHT_NEEDED ->
                                                                ToneGenerator.TONE_PROP_BEEP
                                                            else -> ToneGenerator.TONE_SUP_ERROR
                                                        }
                                                        toneGenerator?.startTone(tone, 110)
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Subtle vignette scrim + animated laser viewfinder
                        ScannerViewfinderOverlay(
                            accentColor = borderColor,
                            isScanning = !isPaused && !suspendScanning,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Live last-scanned feedback & instant cart control strip
            val fb = lastFeedback
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F291E))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (fb == null) {
                    Text(
                        text = "Align EAN-13, UPC, Code-128, or QR inside frame to add directly to cart.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFBBF7D0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                    )
                } else {
                    val isPositive = fb.outcome == PosScanOutcome.ADDED || fb.outcome == PosScanOutcome.WEIGHT_NEEDED
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isPositive) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = when {
                                isPositive -> Color(0xFF4ADE80)
                                fb.outcome == PosScanOutcome.UNKNOWN -> RetailGoOrange
                                else -> Color(0xFFFCA5A5)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fb.message,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val p = fb.product
                            val sub = if (p != null) {
                                val qty = cartQtyForProduct(p.id)
                                val qtyText = if (qty % 1.0 == 0.0) qty.toInt().toString()
                                else String.format(Locale.US, "%.2f", qty)
                                "${formatMoney(p.sellingPrice, currency)} • Qty in cart: $qtyText"
                            } else {
                                "Code: ${fb.code}"
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = Color(0xFFDCFCE7),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val prod = fb.product
                    if (fb.outcome == PosScanOutcome.ADDED && prod != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onQuickAdjustQty(prod, -1.0) },
                                modifier = Modifier.testTag("pos_live_scan_undo_btn")
                            ) {
                                Icon(
                                    Icons.Default.Remove,
                                    contentDescription = "Undo last scanned unit",
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onQuickAdjustQty(prod, 1.0) },
                                modifier = Modifier.testTag("pos_live_scan_plus_btn")
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = "Add one more unit",
                                    tint = Color(0xFF4ADE80),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else if (fb.outcome == PosScanOutcome.UNKNOWN) {
                        Button(
                            onClick = { onAddUnknownProduct(fb.code) },
                            colors = ButtonDefaults.buttonColors(containerColor = RetailGoOrange, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("pos_live_scan_add_unknown_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Item", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        TextButton(onClick = { onAddUnknownProduct(fb.code) }) {
                            Text("Lookup", color = Color(0xFF86EFAC))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScannerViewfinderOverlay(
    accentColor: Color,
    isScanning: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "laserSweep")
    val sweepFraction by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laserLineY"
    )

    Canvas(modifier = modifier) {
        val frameWidth = size.width * 0.72f
        val frameHeight = size.height * 0.74f
        val left = (size.width - frameWidth) / 2f
        val top = (size.height - frameHeight) / 2f
        val right = left + frameWidth
        val bottom = top + frameHeight
        val cornerLen = (minOf(frameWidth, frameHeight) * 0.24f).coerceIn(16f, 34f)
        val strokePx = 4.dp.toPx()

        // Dim outer edges softly to focus the eye on the reticle
        val scrimColor = Color.Black.copy(alpha = 0.32f)
        drawRect(scrimColor, topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, top))
        drawRect(scrimColor, topLeft = Offset(0f, bottom), size = androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
        drawRect(scrimColor, topLeft = Offset(0f, top), size = androidx.compose.ui.geometry.Size(left, frameHeight))
        drawRect(scrimColor, topLeft = Offset(right, top), size = androidx.compose.ui.geometry.Size(size.width - right, frameHeight))

        // Corner brackets
        // Top-left
        drawLine(accentColor, Offset(left, top), Offset(left + cornerLen, top), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(left, top), Offset(left, top + cornerLen), strokeWidth = strokePx, cap = StrokeCap.Round)
        // Top-right
        drawLine(accentColor, Offset(right, top), Offset(right - cornerLen, top), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(right, top), Offset(right, top + cornerLen), strokeWidth = strokePx, cap = StrokeCap.Round)
        // Bottom-left
        drawLine(accentColor, Offset(left, bottom), Offset(left + cornerLen, bottom), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(left, bottom), Offset(left, bottom - cornerLen), strokeWidth = strokePx, cap = StrokeCap.Round)
        // Bottom-right
        drawLine(accentColor, Offset(right, bottom), Offset(right - cornerLen, bottom), strokeWidth = strokePx, cap = StrokeCap.Round)
        drawLine(accentColor, Offset(right, bottom), Offset(right, bottom - cornerLen), strokeWidth = strokePx, cap = StrokeCap.Round)

        // Animated laser line while actively scanning
        if (isScanning) {
            val lineY = top + (frameHeight * sweepFraction)
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, accentColor, Color(0xFFFDE047), accentColor, Color.Transparent),
                    startX = left + 8f,
                    endX = right - 8f
                ),
                start = Offset(left + 8f, lineY),
                end = Offset(right - 8f, lineY),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
