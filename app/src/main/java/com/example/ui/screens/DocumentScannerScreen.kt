package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.converter.EditableImagePage
import com.example.converter.ScannerFilterMode
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.delay
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private enum class LiveScanMode(val label: String, val insetX: Float, val insetY: Float) {
    SINGLE("Single", 0.075f, 0.095f),
    BATCH("Batch 500+", 0.075f, 0.095f),
    BOOK("Book Page", 0.055f, 0.07f),
    ID_CARD("ID Card", 0.09f, 0.28f)
}

/**
 * Pro Live Document Scanner with CameraX:
 * - Full-bleed edge-to-edge preview with clean statusBars & navigationBars HUD insets
 * - Tap-to-focus reticle, pinch-to-zoom & 1x/2x zoom toggle
 * - 3x3 framing grid, animated scan beam, 4 scan modes (Single / Batch / Book / ID Card)
 * - 3-second hands-free stability timer & instant pro filter selection
 */
@Composable
fun DocumentScannerScreen(
    viewModel: FolioViewModel,
    capturedPages: List<EditableImagePage>,
    onRequestPickImages: () -> Unit,
    onRequestSystemCamera: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var scanMode by remember { mutableStateOf(LiveScanMode.BATCH) }
    var activeFilter by remember { mutableStateOf(ScannerFilterMode.BLACK_AND_WHITE) }
    var autoCropEnabled by remember { mutableStateOf(true) }
    var hdDeblurEnabled by remember { mutableStateOf(true) }
    var torchEnabled by remember { mutableStateOf(false) }
    var showGrid by remember { mutableStateOf(false) }
    var timerModeEnabled by remember { mutableStateOf(false) }
    var countdownSec by remember { mutableIntStateOf(0) }
    var cameraZoomRatio by remember { mutableFloatStateOf(1f) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var flashShutterAlpha by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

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

    LaunchedEffect(flashShutterAlpha) {
        if (flashShutterAlpha) {
            delay(140L)
            flashShutterAlpha = false
        }
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(1100L)
            focusPoint = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(torchEnabled, boundCamera) {
        runCatching { boundCamera?.cameraControl?.enableTorch(torchEnabled) }
    }

    LaunchedEffect(cameraZoomRatio, boundCamera) {
        runCatching {
            val maxZ = boundCamera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 4f
            boundCamera?.cameraControl?.setZoomRatio(cameraZoomRatio.coerceIn(1f, maxZ.coerceAtMost(4.5f)))
        }
    }

    fun executeActualCapture() {
        val capture = imageCapture
        if (capture == null || isCapturing) {
            onRequestSystemCamera()
            return
        }
        isCapturing = true
        flashShutterAlpha = true
        viewModel.soundEngine.triggerHaptic(18L, 100)

        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bmp = imageProxyToRotatedBitmap(image)
                    image.close()
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        if (bmp != null) {
                            viewModel.addCapturedCameraBitmap(
                                bitmap = bmp,
                                filterMode = activeFilter,
                                autoEdgeCrop = autoCropEnabled,
                                deblur = if (hdDeblurEnabled) 0.94f else 0.35f,
                                sharpen = if (hdDeblurEnabled) 0.72f else 0.45f
                            )
                            viewModel.showBanner(
                                "Scanned #${capturedPages.size + 1}/${com.example.converter.DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} • ${activeFilter.displayName}${if (hdDeblurEnabled) " + HD Deblur" else ""}"
                            )
                            if (scanMode == LiveScanMode.SINGLE) {
                                viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF)
                            }
                        } else {
                            viewModel.showBanner("Could not decode scan frame")
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        viewModel.showBanner("Camera capture failed, opening fallback camera")
                        onRequestSystemCamera()
                    }
                }
            }
        )
    }

    // 3-Second Hands-Free Stability Countdown
    LaunchedEffect(countdownSec) {
        if (countdownSec > 0) {
            delay(1000L)
            if (countdownSec == 1) {
                countdownSec = 0
                executeActualCapture()
            } else {
                countdownSec -= 1
            }
        }
    }

    fun triggerShutter() {
        if (isCapturing || countdownSec > 0) return
        if (timerModeEnabled) {
            countdownSec = 3
        } else {
            executeActualCapture()
        }
    }

    // Smooth animated laser scan line gliding across viewfinder
    val infiniteTransition = rememberInfiniteTransition(label = "scan_beam_anim")
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_beam_y"
    )
    val guideInsetX by animateFloatAsState(
        targetValue = scanMode.insetX,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "guide_inset_x"
    )
    val guideInsetY by animateFloatAsState(
        targetValue = scanMode.insetY,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "guide_inset_y"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
    ) {
        if (!hasCameraPermission) {
            // Permission Request Card
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF059669).copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = Color(0xFF34D399),
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Pro Document Camera",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Allow camera access to scan books, handwritten notes, receipts, and ID cards directly into crisp shadow-free PDFs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("grant_camera_permission_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enable Live Scanner", maxLines = 1, softWrap = false)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRequestPickImages,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import Photos Instead", color = Color.White, maxLines = 1, softWrap = false)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Back", color = Color.White, maxLines = 1, softWrap = false)
                }
            }
        } else {
            // 1. Full-Bleed Live CameraX Viewfinder with Tap-to-Focus & Pinch-to-Zoom
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(boundCamera, previewViewRef) {
                        detectTapGestures { offset ->
                            focusPoint = offset
                            val pv = previewViewRef
                            val cam = boundCamera
                            if (pv != null && cam != null) {
                                runCatching {
                                    val factory = pv.meteringPointFactory
                                    val point = factory.createPoint(offset.x, offset.y)
                                    val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()
                                    cam.cameraControl.startFocusAndMetering(action)
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom != 1f) {
                                cameraZoomRatio = (cameraZoomRatio * zoom).coerceIn(1f, 4f)
                            }
                        }
                    }
            ) {
                if (cameraError == null) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }
                            previewViewRef = previewView
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener({
                                try {
                                    val provider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val capture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                                        .build()
                                    imageCapture = capture
                                    provider.unbindAll()
                                    boundCamera = provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        capture
                                    )
                                } catch (e: Exception) {
                                    cameraError = e.message ?: "Camera unavailable"
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Camera preview unavailable on this device.", color = Color.White)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onRequestSystemCamera) {
                            Text("Use System Camera", maxLines = 1, softWrap = false)
                        }
                    }
                }

                // 2. Smart Framing Brackets, 3x3 Grid, Animated Scan Laser & Tap-to-Focus Reticle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val left = size.width * guideInsetX
                    val top = size.height * (guideInsetY + 0.055f)
                    val right = size.width * (1f - guideInsetX)
                    val bottom = size.height * (1f - guideInsetY - 0.165f)
                    val frameW = (right - left).coerceAtLeast(40f)
                    val frameH = (bottom - top).coerceAtLeast(40f)

                    // Subtle vignette dim outside scan frame
                    val dimColor = Color.Black.copy(alpha = 0.34f)
                    drawRect(dimColor, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, top))
                    drawRect(dimColor, Offset(0f, bottom), androidx.compose.ui.geometry.Size(size.width, size.height - bottom))
                    drawRect(dimColor, Offset(0f, top), androidx.compose.ui.geometry.Size(left, frameH))
                    drawRect(dimColor, Offset(right, top), androidx.compose.ui.geometry.Size(size.width - right, frameH))

                    // Subtle border rect
                    drawRect(
                        color = Color.White.copy(alpha = 0.25f),
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(frameW, frameH),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Optional 3x3 alignment grid
                    if (showGrid) {
                        val gridColor = Color.White.copy(alpha = 0.32f)
                        for (i in 1..2) {
                            val gx = left + frameW * (i / 3f)
                            val gy = top + frameH * (i / 3f)
                            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = 1.dp.toPx())
                            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = 1.dp.toPx())
                        }
                    }

                    // Live Animated Laser Sweep Beam
                    val beamY = top + frameH * beamProgress
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color(0xFF34D399).copy(alpha = 0.85f), Color(0xFFF97316), Color(0xFF34D399).copy(alpha = 0.85f), Color.Transparent),
                            startX = left,
                            endX = right
                        ),
                        start = Offset(left + 8f, beamY),
                        end = Offset(right - 8f, beamY),
                        strokeWidth = 2.dp.toPx()
                    )

                    // Crisp glowing L-corner alignment brackets
                    val corner = 30.dp.toPx()
                    val strokeW = 3.5.dp.toPx()
                    val accent = Color(0xFFF97316)

                    fun drawCorner(p1: Offset, vertex: Offset, p2: Offset) {
                        val path = Path().apply {
                            moveTo(p1.x, p1.y)
                            lineTo(vertex.x, vertex.y)
                            lineTo(p2.x, p2.y)
                        }
                        drawPath(path, accent, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                    }
                    drawCorner(Offset(left, top + corner), Offset(left, top), Offset(left + corner, top))
                    drawCorner(Offset(right - corner, top), Offset(right, top), Offset(right, top + corner))
                    drawCorner(Offset(left, bottom - corner), Offset(left, bottom), Offset(left + corner, bottom))
                    drawCorner(Offset(right - corner, bottom), Offset(right, bottom), Offset(right, bottom - corner))

                    // Tap-to-Focus Reticle Ring
                    focusPoint?.let { fp ->
                        drawCircle(
                            color = Color(0xFFFACC15),
                            radius = 28.dp.toPx(),
                            center = fp,
                            style = Stroke(width = 2.dp.toPx())
                        )
                        drawCircle(
                            color = Color(0xFFFACC15),
                            radius = 3.dp.toPx(),
                            center = fp
                        )
                    }
                }

                // Shutter flash feedback
                if (flashShutterAlpha) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.55f)))
                }

                // Countdown Timer Overlay
                if (countdownSec > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .border(2.5.dp, Color(0xFFF97316), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$countdownSec",
                            color = Color.White,
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Top Control HUD (Cleanly padded below Android Status Bar!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("scanner_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Compact Zoom Pill (1.0x -> 1.5x -> 2.0x)
                        Surface(
                            onClick = {
                                cameraZoomRatio = when {
                                    cameraZoomRatio < 1.35f -> 1.5f
                                    cameraZoomRatio < 1.85f -> 2.0f
                                    else -> 1.0f
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        ) {
                            Text(
                                text = String.format(java.util.Locale.US, "%.1fx", cameraZoomRatio),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }

                        // Batch 500+ & CamScanner HD Deblur Live Status Pill
                        Surface(
                            onClick = { hdDeblurEnabled = !hdDeblurEnabled },
                            shape = RoundedCornerShape(16.dp),
                            color = if (hdDeblurEnabled) Color(0xFF059669).copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (hdDeblurEnabled) Color(0xFF34D399) else Color.White.copy(alpha = 0.25f),
                                    RoundedCornerShape(16.dp)
                                )
                                .testTag("scanner_hd_deblur_toggle")
                        ) {
                            Text(
                                text = "${capturedPages.size}/${com.example.converter.DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} • ${if (hdDeblurEnabled) "HD Deblur ON" else "Deblur OFF"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        // Auto-Crop Toggle
                        IconButton(
                            onClick = { autoCropEnabled = !autoCropEnabled },
                            modifier = Modifier.size(40.dp).testTag("scanner_auto_crop_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = "Auto crop borders",
                                tint = if (autoCropEnabled) Color(0xFF34D399) else Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        // 3x3 Grid Toggle
                        IconButton(
                            onClick = { showGrid = !showGrid },
                            modifier = Modifier.size(40.dp).testTag("scanner_grid_toggle")
                        ) {
                            Icon(
                                imageVector = if (showGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                                contentDescription = "Toggle grid",
                                tint = if (showGrid) Color(0xFFFACC15) else Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        // 3s Hands-Free Timer Toggle
                        IconButton(
                            onClick = { timerModeEnabled = !timerModeEnabled },
                            modifier = Modifier.size(40.dp).testTag("scanner_timer_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "3 second timer",
                                tint = if (timerModeEnabled) Color(0xFFF97316) else Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        // Torch Flash Toggle
                        IconButton(
                            onClick = { torchEnabled = !torchEnabled },
                            modifier = Modifier.size(40.dp).testTag("scanner_torch_toggle")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = "Toggle flash",
                                tint = if (torchEnabled) Color(0xFFFACC15) else Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // Scan Mode Selector Pills (Single / Batch / Book Page / ID Card)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(LiveScanMode.entries) { mode ->
                        val isSel = scanMode == mode
                        Surface(
                            onClick = { scanMode = mode },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f),
                            modifier = Modifier.border(
                                1.dp,
                                if (isSel) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.22f),
                                RoundedCornerShape(18.dp)
                            )
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 4. Bottom Pro Scanner Capture Deck (Cleanly padded above Android Navigation Bar!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f), Color(0xF50A0A0D))
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Live Captured Page Mini Strip (when batch scanning)
                AnimatedVisibility(visible = capturedPages.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(capturedPages, key = { it.id }) { pg ->
                            Box(
                                modifier = Modifier
                                    .size(44.dp, 58.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            ) {
                                Image(
                                    bitmap = pg.rawBitmap.asImageBitmap(),
                                    contentDescription = "Captured page",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.75f))
                                        .clickable { viewModel.removeImagePage(pg.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Remove page",
                                        tint = Color.White,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Filter Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        listOf(
                            ScannerFilterMode.BLACK_AND_WHITE,
                            ScannerFilterMode.MAGIC_COLOR,
                            ScannerFilterMode.CRISP_INK,
                            ScannerFilterMode.ANTI_SHADOW,
                            ScannerFilterMode.ORIGINAL
                        )
                    ) { filter ->
                        val selected = activeFilter == filter
                        Surface(
                            onClick = { activeFilter = filter },
                            shape = RoundedCornerShape(20.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = filter.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Main Shutter Row: Gallery | Pro Shutter | Review & Export Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Import Gallery Button
                    Surface(
                        onClick = onRequestPickImages,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.15f),
                        modifier = Modifier.size(50.dp).testTag("scanner_import_gallery")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Import from gallery",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    // Tactile Ring Shutter Button
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(4.dp, Color.White, CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(if (isCapturing || countdownSec > 0) MaterialTheme.colorScheme.primary else Color.White)
                            .clickable(enabled = !isCapturing) { triggerShutter() }
                            .testTag("scanner_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (timerModeEnabled) {
                            Icon(
                                imageVector = Icons.Default.Timer,
                                contentDescription = "Timed capture",
                                tint = if (countdownSec > 0) Color.White else Color.Black,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Batch Review & Enhance Studio Pill
                    if (capturedPages.isNotEmpty()) {
                        Button(
                            onClick = { viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("scanner_done_review_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Edit (${capturedPages.size})",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(50.dp))
                    }
                }
            }
        }
    }
}

private fun imageProxyToRotatedBitmap(image: ImageProxy): Bitmap? {
    return try {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        // Decode at Full HD+ resolution (maxDim = 2800px) so 500+ batch pages remain razor-sharp and memory-safe
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        var sampleSize = 1
        val maxEdge = kotlin.math.max(boundsOpts.outWidth, boundsOpts.outHeight)
        while (maxEdge / sampleSize > 2800) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        val rot = image.imageInfo.rotationDegrees
        if (rot == 0) {
            raw
        } else {
            val m = Matrix().apply { postRotate(rot.toFloat()) }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
            if (rotated !== raw && !raw.isRecycled) {
                raw.recycle()
            }
            rotated
        }
    } catch (_: Exception) {
        null
    }
}
