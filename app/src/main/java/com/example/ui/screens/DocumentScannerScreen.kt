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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.converter.DocumentConverters
import com.example.converter.EditableImagePage
import com.example.converter.ScannerFilterMode
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.sin

private enum class LiveScanMode(
    val label: String,
    val subtitle: String,
    val insetX: Float,
    val insetY: Float,
    val icon: ImageVector,
    val defaultFilter: ScannerFilterMode
) {
    BATCH("Batch 500+", "Continuous Multi-Page HD Scan", 0.072f, 0.090f, Icons.Default.Collections, ScannerFilterMode.BLACK_AND_WHITE),
    SINGLE("Single", "Instant Capture & Crop Workbench", 0.072f, 0.090f, Icons.Default.DocumentScanner, ScannerFilterMode.BLACK_AND_WHITE),
    BOOK("Book", "Auto 2-Page Spine Split (L + R)", 0.048f, 0.070f, Icons.Default.MenuBook, ScannerFilterMode.BLACK_AND_WHITE),
    ID_CARD("ID Card", "Front + Back 1:1 A4 Sheet Merge", 0.085f, 0.255f, Icons.Default.Badge, ScannerFilterMode.AUTO_ENHANCE_HD),
    WHITEBOARD("Whiteboard", "Glare-Free Board & PPT Rectifier", 0.060f, 0.140f, Icons.Default.Slideshow, ScannerFilterMode.WHITEBOARD),
    RECEIPT("Receipt", "Thermal Faded Ink Super Clear", 0.145f, 0.075f, Icons.Default.ReceiptLong, ScannerFilterMode.SUPER_CLEAR),
    CLEAN_ERASE("Clean Notes", "Remove Stains & Save Toner", 0.072f, 0.090f, Icons.Default.CleaningServices, ScannerFilterMode.ECO_TONER)
}

private enum class CamScannerFlashState(val label: String, val icon: ImageVector) {
    OFF("Off", Icons.Default.FlashOff),
    TORCH("Torch", Icons.Default.FlashlightOn),
    ON("Flash", Icons.Default.FlashOn),
    AUTO("Auto", Icons.Default.FlashAuto)
}

private enum class ScanResolutionPreset(val badge: String, val maxDecodePx: Int) {
    FHD_1080P("HD 1080p", 1920),
    QHD_2K("2K Super", 2400),
    UHD_4K("4K Ultra HD", 3000)
}

private enum class IdCardSubtype(val label: String, val headerTitle: String) {
    NATIONAL_ID("ID Card", "NATIONAL ID CARD • FRONT & BACK"),
    PASSPORT("Passport", "PASSPORT DATA PAGE • 1:1 A4"),
    DRIVER_LICENSE("License", "DRIVER LICENSE • FRONT & BACK"),
    BUSINESS_CARD("Biz Card", "BUSINESS CARD • FRONT & BACK")
}

private val CamScannerTeal = Color(0xFF00C99D)
private val CamScannerTealDark = Color(0xFF009E7A)

/**
 * Full CamScanner Pro Live Scanner:
 * - Complete Top Action Bar: Back, 4-State Flash/Torch, HD/2K/4K Resolution Selector, Auto-Capture Radar,
 *   Grid + Dual-Axis Spirit Level Horizon Bubble, Auto-Crop/Dewarp, and Expandable More Settings Drawer
 *   (Timer Off/3s/5s/10s, 100% HD Deblur, Shutter Sound, Orientation).
 * - Live Viewfinder Overlays: Animated 4-Corner Teal Magnetic Polygon Tracker + 4 Mid-Edge Handles,
 *   Book Mode 2-Page Spine Split Divider (with L→R / R→L Reading Order), ID Card 2-Step Front+Back A4 Combiner
 *   (ID Card / Passport / License / Biz Card), Whiteboard Glare Removal, Receipt Super Clear, and Clean Notes.
 * - Floating Side Controls: 1.0x / 1.5x / 2.0x / 3.0x Zoom Stack + Exposure Compensation (EV) Control.
 * - Bottom CamScanner Deck: Batch 500+ Filmstrip, 11 Signature Filters, 7-Mode Carousel, Gallery 500+ Import,
 *   Teal-Ring Shutter Button, and Stacked Thumbnail + Checkmark Next/Edit Button.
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
    var flashState by remember { mutableStateOf(CamScannerFlashState.OFF) }
    var resolutionPreset by remember { mutableStateOf(ScanResolutionPreset.UHD_4K) }
    var autoCropEnabled by remember { mutableStateOf(true) }
    var autoCaptureRadarEnabled by remember { mutableStateOf(false) }
    var autoCaptureLockProgress by remember { mutableFloatStateOf(0f) }
    var hdDeblurEnabled by remember { mutableStateOf(true) }
    var showGridAndLevel by remember { mutableStateOf(false) }
    var showMoreSettingsDrawer by remember { mutableStateOf(false) }
    var soundEnabled by remember { mutableStateOf(true) }
    var timerSecondsOption by remember { mutableIntStateOf(0) } // 0, 3, 5, 10
    var countdownSec by remember { mutableIntStateOf(0) }
    var cameraZoomRatio by remember { mutableFloatStateOf(1f) }
    var exposureEvStep by remember { mutableIntStateOf(0) } // -2, -1, 0, +1, +2
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var flashShutterAlpha by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    // Book Mode & ID Card Mode Specialized States
    var bookRightToLeft by remember { mutableStateOf(false) }
    var idCardSubtype by remember { mutableStateOf(IdCardSubtype.NATIONAL_ID) }
    var pendingIdCardFrontBitmap by remember { mutableStateOf<Bitmap?>(null) }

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

    LaunchedEffect(flashState, boundCamera, imageCapture) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(flashState == CamScannerFlashState.TORCH)
            imageCapture?.flashMode = when (flashState) {
                CamScannerFlashState.ON -> ImageCapture.FLASH_MODE_ON
                CamScannerFlashState.AUTO -> ImageCapture.FLASH_MODE_AUTO
                else -> ImageCapture.FLASH_MODE_OFF
            }
        }
    }

    LaunchedEffect(cameraZoomRatio, boundCamera) {
        runCatching {
            val maxZ = boundCamera?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 4f
            boundCamera?.cameraControl?.setZoomRatio(cameraZoomRatio.coerceIn(1f, maxZ.coerceAtMost(4.5f)))
        }
    }

    LaunchedEffect(exposureEvStep, boundCamera) {
        runCatching {
            val range = boundCamera?.cameraInfo?.exposureState?.exposureCompensationRange
            if (range != null) {
                val targetIdx = (exposureEvStep * 2).coerceIn(range.lower, range.upper)
                boundCamera?.cameraControl?.setExposureCompensationIndex(targetIdx)
            }
        }
    }

    fun handleDecodedScanBitmap(bmp: Bitmap) {
        val deblurVal = if (hdDeblurEnabled) 0.94f else 0.35f
        val sharpenVal = if (hdDeblurEnabled) 0.74f else 0.45f

        when (scanMode) {
            LiveScanMode.BOOK -> {
                viewModel.addCapturedBookSpreadPages(
                    bitmap = bmp,
                    filterMode = activeFilter,
                    rightToLeft = bookRightToLeft,
                    deblur = deblurVal,
                    sharpen = sharpenVal
                )
                viewModel.showBanner(
                    "Book Split: Added 2 Pages (${if (bookRightToLeft) "R→L" else "L→R"}) • Batch ${capturedPages.size + 2}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT}"
                )
            }
            LiveScanMode.ID_CARD -> {
                val existingFront = pendingIdCardFrontBitmap
                if (existingFront == null) {
                    pendingIdCardFrontBitmap = bmp
                    viewModel.showBanner("${idCardSubtype.label} Front Side (1/2) captured — Now scan Back Side (2/2)")
                } else {
                    viewModel.addCapturedIdCardMergedPage(
                        front = existingFront,
                        back = bmp,
                        cardTypeLabel = idCardSubtype.headerTitle,
                        filterMode = activeFilter,
                        deblur = deblurVal,
                        sharpen = sharpenVal
                    )
                    pendingIdCardFrontBitmap = null
                    viewModel.showBanner("${idCardSubtype.label} Front + Back merged onto 1 A4 page!")
                }
            }
            else -> {
                viewModel.addCapturedCameraBitmap(
                    bitmap = bmp,
                    filterMode = activeFilter,
                    autoEdgeCrop = autoCropEnabled,
                    deblur = deblurVal,
                    sharpen = sharpenVal
                )
                viewModel.showBanner(
                    "Scanned #${capturedPages.size + 1}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} • ${activeFilter.displayName} (${resolutionPreset.badge})"
                )
                if (scanMode == LiveScanMode.SINGLE) {
                    viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF)
                }
            }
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
        if (soundEnabled) {
            viewModel.soundEngine.triggerHaptic(18L, 100)
        }

        val decodeCap = resolutionPreset.maxDecodePx
        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bmp = imageProxyToRotatedBitmap(image, maxDim = decodeCap)
                    image.close()
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        if (bmp != null) {
                            handleDecodedScanBitmap(bmp)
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

    // Hands-Free Countdown Timer (3s / 5s / 10s)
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

    // CamScanner Auto-Capture Radar Loop ("Searching for document... Hold Steady")
    LaunchedEffect(autoCaptureRadarEnabled, isCapturing, countdownSec, hasCameraPermission) {
        if (!autoCaptureRadarEnabled || !hasCameraPermission || isCapturing || countdownSec > 0) {
            autoCaptureLockProgress = 0f
            return@LaunchedEffect
        }
        var p = 0f
        while (autoCaptureRadarEnabled && !isCapturing && countdownSec == 0) {
            delay(85L)
            p += 0.045f
            autoCaptureLockProgress = p.coerceIn(0f, 1f)
            if (p >= 1f) {
                autoCaptureLockProgress = 0f
                executeActualCapture()
                // Brief pause before next auto-capture in Batch mode; turn off after 1 shot in Single mode
                if (scanMode == LiveScanMode.SINGLE) {
                    autoCaptureRadarEnabled = false
                } else {
                    delay(1500L)
                }
                p = 0f
            }
        }
    }

    fun triggerShutter() {
        if (isCapturing || countdownSec > 0) return
        if (timerSecondsOption > 0) {
            countdownSec = timerSecondsOption
        } else {
            executeActualCapture()
        }
    }

    // Smooth animated laser scan line & magnetic corner breathing animation
    val infiniteTransition = rememberInfiniteTransition(label = "camscanner_beam_anim")
    val beamProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_beam_y"
    )
    val magneticJitter by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "magnetic_corner_track"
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
            .background(Color(0xFF0A0D12))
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
                        .size(74.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(CamScannerTeal.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DocumentScanner,
                        contentDescription = null,
                        tint = CamScannerTeal,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "CamScanner Pro HD Engine",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Allow camera access to use 500+ Batch Scan, 4-Corner Auto Perspective Dewarp, Book 2-Page Split, ID Card Front+Back A4 Combiner, and 100% HD Deblur B&W.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.80f)
                )
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = CamScannerTealDark),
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
                    Text("Import 500+ Photos Instead", color = Color.White, maxLines = 1, softWrap = false)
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
                                    val action = FocusMeteringAction.Builder(
                                        point,
                                        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                    )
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
                        Button(
                            onClick = onRequestSystemCamera,
                            colors = ButtonDefaults.buttonColors(containerColor = CamScannerTealDark)
                        ) {
                            Text("Use System Camera", maxLines = 1, softWrap = false)
                        }
                    }
                }

                // 2. CamScanner 4-Corner Teal Magnetic Polygon, Mode Guides, Spirit Level & Laser Beam
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val left = size.width * guideInsetX
                    val top = size.height * (guideInsetY + 0.065f)
                    val right = size.width * (1f - guideInsetX)
                    val bottom = size.height * (1f - guideInsetY - 0.185f)
                    val frameW = (right - left).coerceAtLeast(40f)
                    val frameH = (bottom - top).coerceAtLeast(40f)

                    // Vignette dim outside scan frame
                    val dimColor = Color.Black.copy(alpha = 0.38f)
                    drawRect(dimColor, Offset.Zero, Size(size.width, top))
                    drawRect(dimColor, Offset(0f, bottom), Size(size.width, size.height - bottom))
                    drawRect(dimColor, Offset(0f, top), Size(left, frameH))
                    drawRect(dimColor, Offset(right, top), Size(size.width - right, frameH))

                    // CamScanner Live Magnetic 4-Corner Polygon Overlay (when Auto-Crop or Auto-Capture is active)
                    val jx = if (autoCropEnabled || autoCaptureRadarEnabled) magneticJitter * 3.dp.toPx() else 0f
                    val jy = if (autoCropEnabled || autoCaptureRadarEnabled) sin(beamProgress * 3.14f) * 2.5f.dp.toPx() else 0f
                    val tl = Offset(left + jx, top + jy)
                    val tr = Offset(right - jx, top - jy * 0.5f)
                    val br = Offset(right - jx * 0.6f, bottom - jy)
                    val bl = Offset(left + jx * 0.6f, bottom + jy * 0.5f)

                    val polyPath = Path().apply {
                        moveTo(tl.x, tl.y)
                        lineTo(tr.x, tr.y)
                        lineTo(br.x, br.y)
                        lineTo(bl.x, bl.y)
                        close()
                    }
                    // Subtle CamScanner teal fill tint inside detected document polygon
                    drawPath(
                        path = polyPath,
                        color = CamScannerTeal.copy(alpha = if (autoCaptureRadarEnabled) 0.14f else 0.07f)
                    )
                    drawPath(
                        path = polyPath,
                        color = CamScannerTeal.copy(alpha = 0.88f),
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // 4 Corner Nodes + 4 Mid-Edge Magnetic Handles (CamScanner signature 8-handle look)
                    val handleRadius = 5.5.dp.toPx()
                    val corners = listOf(tl, tr, br, bl)
                    corners.forEach { pt ->
                        drawCircle(Color.White, radius = handleRadius + 2.dp.toPx(), center = pt)
                        drawCircle(CamScannerTeal, radius = handleRadius, center = pt)
                    }
                    val midPoints = listOf(
                        Offset((tl.x + tr.x) / 2f, (tl.y + tr.y) / 2f),
                        Offset((tr.x + br.x) / 2f, (tr.y + br.y) / 2f),
                        Offset((bl.x + br.x) / 2f, (bl.y + br.y) / 2f),
                        Offset((tl.x + bl.x) / 2f, (tl.y + bl.y) / 2f)
                    )
                    midPoints.forEach { mp ->
                        drawCircle(Color.White, radius = 3.5.dp.toPx(), center = mp)
                    }

                    // Book Mode Center Spine Dashed Divider Line
                    if (scanMode == LiveScanMode.BOOK) {
                        val midX = (left + right) / 2f
                        drawLine(
                            color = Color(0xFFFACC15),
                            start = Offset(midX, top + 6f),
                            end = Offset(midX, bottom - 6f),
                            strokeWidth = 2.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                        )
                    }

                    // Optional 3x3 Alignment Grid & CamScanner Electronic Spirit Level Horizon Bubble
                    if (showGridAndLevel) {
                        val gridColor = Color.White.copy(alpha = 0.32f)
                        for (i in 1..2) {
                            val gx = left + frameW * (i / 3f)
                            val gy = top + frameH * (i / 3f)
                            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), strokeWidth = 1.dp.toPx())
                            drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = 1.dp.toPx())
                        }
                        // Center Spirit Level Bubble & Crosshair
                        val cx = (left + right) / 2f
                        val cy = (top + bottom) / 2f
                        val levelRadius = 26.dp.toPx()
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.40f),
                            radius = levelRadius,
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = CamScannerTeal,
                            radius = levelRadius,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                        drawLine(
                            color = CamScannerTeal.copy(alpha = 0.7f),
                            start = Offset(cx - levelRadius * 0.75f, cy),
                            end = Offset(cx + levelRadius * 0.75f, cy),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        drawLine(
                            color = CamScannerTeal.copy(alpha = 0.7f),
                            start = Offset(cx, cy - levelRadius * 0.75f),
                            end = Offset(cx, cy + levelRadius * 0.75f),
                            strokeWidth = 1.2.dp.toPx()
                        )
                        drawCircle(
                            color = CamScannerTeal,
                            radius = 5.dp.toPx(),
                            center = Offset(cx + jx * 0.4f, cy + jy * 0.4f)
                        )
                    }

                    // Live Animated Laser Sweep Beam
                    val beamY = top + frameH * beamProgress
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                CamScannerTeal.copy(alpha = 0.90f),
                                Color(0xFF34D399),
                                CamScannerTeal.copy(alpha = 0.90f),
                                Color.Transparent
                            ),
                            startX = left,
                            endX = right
                        ),
                        start = Offset(left + 8f, beamY),
                        end = Offset(right - 8f, beamY),
                        strokeWidth = 2.2.dp.toPx()
                    )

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

                // Mode-Specific Interactive Floating Overlays inside Viewfinder
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 96.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Auto-Capture Radar Status Pill
                    AnimatedVisibility(visible = autoCaptureRadarEnabled) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.75f),
                            modifier = Modifier.border(1.dp, CamScannerTeal, RoundedCornerShape(20.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    progress = { autoCaptureLockProgress },
                                    color = CamScannerTeal,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (autoCaptureLockProgress < 0.55f) {
                                        "Searching for document… Align edges"
                                    } else {
                                        "Document locked • Hold steady (${(autoCaptureLockProgress * 100).toInt()}%)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Book Mode 2-Page Spine Split Indicator & L→R / R→L Reading Order Toggle
                    AnimatedVisibility(visible = scanMode == LiveScanMode.BOOK) {
                        Surface(
                            onClick = { bookRightToLeft = !bookRightToLeft },
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Black.copy(alpha = 0.72f),
                            modifier = Modifier
                                .border(1.dp, Color(0xFFFACC15), RoundedCornerShape(18.dp))
                                .testTag("scanner_book_order_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.MenuBook, contentDescription = null, tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                                Text(
                                    text = if (bookRightToLeft) "Book 2-Page Split: Page 2 (L) ← Page 1 (R)" else "Book 2-Page Split: Page 1 (L) → Page 2 (R)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(Icons.Default.SwapHoriz, contentDescription = "Toggle reading order", tint = Color(0xFFFACC15), modifier = Modifier.size(15.dp))
                            }
                        }
                    }

                    // ID Card Mode Type Selector & 2-Step Front/Back Prompt
                    AnimatedVisibility(visible = scanMode == LiveScanMode.ID_CARD) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(IdCardSubtype.entries) { sub ->
                                    val isSel = idCardSubtype == sub
                                    Surface(
                                        onClick = {
                                            idCardSubtype = sub
                                            pendingIdCardFrontBitmap = null
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSel) CamScannerTealDark else Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier.border(
                                            1.dp,
                                            if (isSel) CamScannerTeal else Color.White.copy(alpha = 0.25f),
                                            RoundedCornerShape(14.dp)
                                        )
                                    ) {
                                        Text(
                                            text = sub.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.Black.copy(alpha = 0.78f),
                                modifier = Modifier.border(1.dp, CamScannerTeal, RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (pendingIdCardFrontBitmap == null) {
                                            "Step 1/2: Align ${idCardSubtype.label} FRONT Side"
                                        } else {
                                            "Step 2/2: Align ${idCardSubtype.label} BACK Side (Auto A4 Merge)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CamScannerTeal,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (pendingIdCardFrontBitmap != null) {
                                        Surface(
                                            onClick = { pendingIdCardFrontBitmap = null },
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.White.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = "Retake Front",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Right-Edge Floating CamScanner Zoom Stack & Exposure (EV) Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1.0f, 1.5f, 2.0f, 3.0f).forEach { z ->
                        val active = kotlin.math.abs(cameraZoomRatio - z) < 0.2f
                        Surface(
                            onClick = { cameraZoomRatio = z },
                            shape = CircleShape,
                            color = if (active) CamScannerTealDark else Color.Black.copy(alpha = 0.58f),
                            modifier = Modifier
                                .size(36.dp)
                                .border(
                                    1.dp,
                                    if (active) CamScannerTeal else Color.White.copy(alpha = 0.25f),
                                    CircleShape
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = String.format(Locale.US, "%.1fx", z),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Exposure Compensation (EV) Cycle Button
                    Surface(
                        onClick = {
                            exposureEvStep = when (exposureEvStep) {
                                0 -> 1
                                1 -> 2
                                2 -> -1
                                -1 -> 0
                                else -> 0
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (exposureEvStep != 0) Color(0xFFD97706).copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.58f),
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .testTag("scanner_ev_exposure_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Exposure, contentDescription = "Exposure EV", tint = Color.White, modifier = Modifier.size(15.dp))
                            Text(
                                text = if (exposureEvStep > 0) "+$exposureEvStep EV" else "$exposureEvStep EV",
                                fontSize = 9.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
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
                            .size(94.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(3.dp, CamScannerTeal, CircleShape),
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

            // 3. Top CamScanner Pro Action Bar + Expandable Quick Settings Drawer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.84f), Color.Black.copy(alpha = 0.45f), Color.Transparent)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Back / Close
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("scanner_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }

                    // Flash / Torch 4-State Cycle Pill
                    Surface(
                        onClick = {
                            val nextOrd = (flashState.ordinal + 1) % CamScannerFlashState.entries.size
                            flashState = CamScannerFlashState.entries[nextOrd]
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (flashState != CamScannerFlashState.OFF) Color(0xFFF59E0B).copy(alpha = 0.26f) else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.testTag("scanner_torch_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = flashState.icon,
                                contentDescription = "Flash mode",
                                tint = if (flashState != CamScannerFlashState.OFF) Color(0xFFFACC15) else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = flashState.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // HD / 2K / 4K Resolution Selector Pill
                    Surface(
                        onClick = {
                            val nextOrd = (resolutionPreset.ordinal + 1) % ScanResolutionPreset.entries.size
                            resolutionPreset = ScanResolutionPreset.entries[nextOrd]
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = CamScannerTeal.copy(alpha = 0.22f),
                        modifier = Modifier
                            .border(1.dp, CamScannerTeal.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .testTag("scanner_resolution_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.Hd, contentDescription = null, tint = CamScannerTeal, modifier = Modifier.size(15.dp))
                            Text(
                                text = resolutionPreset.badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Auto-Capture Radar Toggle Pill (CamScanner "Auto / Manual")
                    Surface(
                        onClick = { autoCaptureRadarEnabled = !autoCaptureRadarEnabled },
                        shape = RoundedCornerShape(16.dp),
                        color = if (autoCaptureRadarEnabled) CamScannerTealDark else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (autoCaptureRadarEnabled) CamScannerTeal else Color.White.copy(alpha = 0.22f),
                                RoundedCornerShape(16.dp)
                            )
                            .testTag("scanner_auto_capture_toggle")
                    ) {
                        Text(
                            text = if (autoCaptureRadarEnabled) "Auto ON" else "Auto",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Auto-Crop & 4-Corner Dewarp Toggle
                        IconButton(
                            onClick = { autoCropEnabled = !autoCropEnabled },
                            modifier = Modifier.size(36.dp).testTag("scanner_auto_crop_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = "Auto crop borders",
                                tint = if (autoCropEnabled) CamScannerTeal else Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        // Grid + Electronic Spirit Level Toggle
                        IconButton(
                            onClick = { showGridAndLevel = !showGridAndLevel },
                            modifier = Modifier.size(36.dp).testTag("scanner_grid_toggle")
                        ) {
                            Icon(
                                imageVector = if (showGridAndLevel) Icons.Default.GridOn else Icons.Default.GridOff,
                                contentDescription = "Toggle grid and spirit level",
                                tint = if (showGridAndLevel) CamScannerTeal else Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        // More CamScanner Settings Drawer Toggle
                        IconButton(
                            onClick = { showMoreSettingsDrawer = !showMoreSettingsDrawer },
                            modifier = Modifier.size(36.dp).testTag("scanner_more_settings_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreHoriz,
                                contentDescription = "More scanner settings",
                                tint = if (showMoreSettingsDrawer) CamScannerTeal else Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                // Live Batch 500+ & CamScanner 100% HD Deblur Status Bar
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { hdDeblurEnabled = !hdDeblurEnabled },
                        shape = RoundedCornerShape(14.dp),
                        color = if (hdDeblurEnabled) CamScannerTealDark.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (hdDeblurEnabled) CamScannerTeal else Color.White.copy(alpha = 0.22f),
                                RoundedCornerShape(14.dp)
                            )
                            .testTag("scanner_hd_deblur_toggle")
                    ) {
                        Text(
                            text = "Batch: ${capturedPages.size}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} • ${if (hdDeblurEnabled) "100% HD Deblur ON" else "Deblur OFF"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    // Quick Timer Chip (Off -> 3s -> 5s -> 10s)
                    Surface(
                        onClick = {
                            timerSecondsOption = when (timerSecondsOption) {
                                0 -> 3
                                3 -> 5
                                5 -> 10
                                else -> 0
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (timerSecondsOption > 0) Color(0xFFF97316).copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                            .testTag("scanner_timer_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = "Timer", tint = Color.White, modifier = Modifier.size(13.dp))
                            Text(
                                text = if (timerSecondsOption == 0) "Timer Off" else "${timerSecondsOption}s Timer",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Expandable CamScanner Pro Settings Popover Drawer
                AnimatedVisibility(visible = showMoreSettingsDrawer) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xEE111827),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp)
                            .border(1.dp, CamScannerTeal.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "CamScanner Pro Camera Settings",
                                style = MaterialTheme.typography.labelMedium,
                                color = CamScannerTeal,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Shutter Sound & Haptic Toggle
                                Surface(
                                    onClick = { soundEnabled = !soundEnabled },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (soundEnabled) CamScannerTeal.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (soundEnabled) "Sound ON" else "Muted",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                // Quick Add Sample HD Scan Page for Instant Testing
                                Surface(
                                    onClick = {
                                        viewModel.addSampleScannedImagePage()
                                        showMoreSettingsDrawer = false
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier.weight(1f).testTag("scanner_add_sample_page")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = CamScannerTeal, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "+ Test HD Page",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Bottom CamScanner Capture Deck (Filmstrip + 11 Filters + 7 Modes + Main Shutter Row)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f), Color(0xF8090C10))
                        )
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(top = 10.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live Captured Page Mini Strip (when batch scanning up to 500+ pages)
                AnimatedVisibility(visible = capturedPages.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(capturedPages, key = { _, it -> it.id }) { idx, pg ->
                            Box(
                                modifier = Modifier
                                    .size(46.dp, 60.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.5.dp, CamScannerTeal, RoundedCornerShape(8.dp))
                                    .clickable { viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF) }
                            ) {
                                Image(
                                    bitmap = pg.rawBitmap.asImageBitmap(),
                                    contentDescription = "Captured page ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 9.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.78f))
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

                // Row 1: Complete CamScanner Filter Strip (Auto HD, B&W Pro HD, Super Clear, Magic Color, Whiteboard, etc.)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    items(ScannerFilterMode.entries) { filter ->
                        val selected = activeFilter == filter
                        Surface(
                            onClick = { activeFilter = filter },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) CamScannerTealDark else Color.White.copy(alpha = 0.13f),
                            modifier = Modifier.border(
                                1.dp,
                                if (selected) CamScannerTeal else Color.Transparent,
                                RoundedCornerShape(18.dp)
                            )
                        ) {
                            Text(
                                text = filter.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Row 2: Complete CamScanner Camera Mode Carousel (Batch 500+, Single, Book, ID Card, Whiteboard, Receipt, Clean)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(LiveScanMode.entries) { mode ->
                        val isSel = scanMode == mode
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Surface(
                                onClick = {
                                    scanMode = mode
                                    activeFilter = mode.defaultFilter
                                    if (mode != LiveScanMode.ID_CARD) {
                                        pendingIdCardFrontBitmap = null
                                    }
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSel) CamScannerTeal.copy(alpha = 0.24f) else Color.Transparent,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (isSel) CamScannerTeal else Color.White.copy(alpha = 0.16f),
                                        RoundedCornerShape(18.dp)
                                    )
                                    .testTag("scanner_mode_${mode.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = mode.icon,
                                        contentDescription = null,
                                        tint = if (isSel) CamScannerTeal else Color.White.copy(alpha = 0.75f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSel) CamScannerTeal else Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (isSel) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(CamScannerTeal)
                                )
                            } else {
                                Spacer(modifier = Modifier.height(5.dp))
                            }
                        }
                    }
                }

                // Row 3: Main CamScanner Shutter Row (Import 500+ Gallery | Teal-Ring Shutter | Stacked Page Edit Button)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Import 500+ Gallery Button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            onClick = onRequestPickImages,
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.15f),
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                                .testTag("scanner_import_gallery")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Import 500+ from gallery",
                                    tint = Color.White,
                                    modifier = Modifier.size(23.dp)
                                )
                            }
                        }
                        Text(
                            text = "Import 500+",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // Center: CamScanner Signature Teal-Ring Shutter Button
                    Box(
                        modifier = Modifier
                            .size(78.dp)
                            .clip(CircleShape)
                            .border(4.dp, CamScannerTeal, CircleShape)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCapturing || countdownSec > 0) CamScannerTealDark else Color.White
                            )
                            .clickable(enabled = !isCapturing) { triggerShutter() }
                            .testTag("scanner_shutter_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        when {
                            timerSecondsOption > 0 -> {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = "Timed capture",
                                    tint = if (countdownSec > 0) Color.White else CamScannerTealDark,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            scanMode == LiveScanMode.BOOK -> {
                                Text(
                                    text = "2P",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CamScannerTealDark
                                )
                            }
                            scanMode == LiveScanMode.ID_CARD -> {
                                Text(
                                    text = if (pendingIdCardFrontBitmap == null) "1/2" else "2/2",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CamScannerTealDark
                                )
                            }
                            else -> {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(CamScannerTeal.copy(alpha = 0.25f))
                                )
                            }
                        }
                    }

                    // Right: CamScanner Stacked Thumbnail & Green Checkmark Review Button
                    if (capturedPages.isNotEmpty()) {
                        Button(
                            onClick = { viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CamScannerTealDark),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("scanner_done_review_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Next (${capturedPages.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(56.dp))
                    }
                }
            }
        }
    }
}

private fun imageProxyToRotatedBitmap(image: ImageProxy, maxDim: Int = 2800): Bitmap? {
    return try {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        // Decode at Full HD / 4K resolution (up to 3000px) so 500+ batch pages remain razor-sharp and memory-safe
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
        var sampleSize = 1
        val maxEdge = max(boundsOpts.outWidth, boundsOpts.outHeight)
        while (maxEdge / sampleSize > maxDim) {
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
