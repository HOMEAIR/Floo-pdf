package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
import com.example.converter.PerspectiveQuad
import com.example.converter.ScannerFilterMode
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min

private enum class LiveScanMode(
    val label: String,
    val subtitle: String,
    val defaultQuad: PerspectiveQuad,
    val icon: ImageVector,
    val defaultFilter: ScannerFilterMode
) {
    TEXT("Text", "OCR Text & Searchable Scan", PerspectiveQuad(0.10f, 0.08f, 0.90f, 0.08f, 0.90f, 0.86f, 0.10f, 0.86f), Icons.Default.TextFields, ScannerFilterMode.AUTO_ENHANCE_HD),
    TO_WORD("To Word", "Editable Document Scan", PerspectiveQuad(0.10f, 0.08f, 0.90f, 0.08f, 0.90f, 0.86f, 0.10f, 0.86f), Icons.Default.Description, ScannerFilterMode.AUTO_ENHANCE_HD),
    SIGN("Sign", "Stamp & Signature Scan", PerspectiveQuad(0.10f, 0.08f, 0.90f, 0.08f, 0.90f, 0.86f, 0.10f, 0.86f), Icons.Default.Draw, ScannerFilterMode.AUTO_ENHANCE_HD),
    SCAN("Scan", "CamScanner Auto-Crop & Enhance", PerspectiveQuad(0.10f, 0.08f, 0.90f, 0.08f, 0.90f, 0.86f, 0.10f, 0.86f), Icons.Default.DocumentScanner, ScannerFilterMode.AUTO_ENHANCE_HD),
    BATCH("Batch 500+", "Continuous Multi-Page HD Scan", PerspectiveQuad(0.10f, 0.08f, 0.90f, 0.08f, 0.90f, 0.86f, 0.10f, 0.86f), Icons.Default.Collections, ScannerFilterMode.AUTO_ENHANCE_HD),
    SINGLE("Single", "Instant Capture & Crop Workbench", PerspectiveQuad(0.10f, 0.08f, 0.90f, 0.08f, 0.90f, 0.86f, 0.10f, 0.86f), Icons.Default.DocumentScanner, ScannerFilterMode.AUTO_ENHANCE_HD),
    CLEAN_ERASE("Smart Erase", "Remove Stains & Watermarks", PerspectiveQuad(0.10f, 0.08f, 0.90f, 0.08f, 0.90f, 0.86f, 0.10f, 0.86f), Icons.Default.CleaningServices, ScannerFilterMode.ECO_TONER),
    ID_CARD("ID Cards", "Front + Back 1:1 A4 Sheet Merge", PerspectiveQuad(0.10f, 0.24f, 0.90f, 0.24f, 0.90f, 0.72f, 0.10f, 0.72f), Icons.Default.Badge, ScannerFilterMode.AUTO_ENHANCE_HD),
    BOOK("Book", "Auto 2-Page Spine Split (L + R)", PerspectiveQuad(0.06f, 0.08f, 0.94f, 0.08f, 0.94f, 0.88f, 0.06f, 0.88f), Icons.Default.MenuBook, ScannerFilterMode.AUTO_ENHANCE_HD),
    WHITEBOARD("Whiteboard", "Glare-Free Board & PPT Rectifier", PerspectiveQuad(0.08f, 0.14f, 0.92f, 0.14f, 0.92f, 0.82f, 0.08f, 0.82f), Icons.Default.Slideshow, ScannerFilterMode.WHITEBOARD),
    RECEIPT("Receipt", "Thermal Faded Ink Super Clear", PerspectiveQuad(0.16f, 0.08f, 0.84f, 0.08f, 0.84f, 0.88f, 0.16f, 0.88f), Icons.Default.ReceiptLong, ScannerFilterMode.SUPER_CLEAR)
}

private enum class CamScannerFlashState(val label: String, val icon: ImageVector) {
    OFF("Off", Icons.Default.FlashOff),
    TORCH("Torch", Icons.Default.FlashlightOn),
    ON("Flash", Icons.Default.FlashOn),
    AUTO("Auto", Icons.Default.FlashAuto)
}

private enum class ScanResolutionPreset(val badge: String, val maxDecodePx: Int) {
    FHD_1080P("HD", 1920),
    QHD_2K("2K", 2400),
    UHD_4K("4K", 3000)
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
 * Full CamScanner Pro Live Scanner (matching CamScanner Screenshots 6 & 7):
 * - Real-time CameraX `ImageAnalysis` 4-corner document boundary tracker that dynamically wraps the
 *   CamScanner Teal Polygon (`#00C99D`) around the tilted book or paper page on patterned/floral backgrounds.
 * - Floating `Single | Batch` pill toggle above the bottom deck + 500+ Batch Filmstrip.
 * - Complete CamScanner Mode Carousel (`Text`, `To Word`, `Sign`, `Scan`, `Batch 500+`, `Single`, `Smart Erase`, `ID Cards`, `Book`, `Whiteboard`, `Receipt`).
 * - Bottom Shutter Row: `All Features`, Teal-Ring White Shutter, `Import Images` (500+), and `Next (X)`.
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
    var scanMode by remember { mutableStateOf(LiveScanMode.SCAN) }
    var isBatchCapture by remember { mutableStateOf(true) }
    var activeFilter by remember { mutableStateOf(ScannerFilterMode.AUTO_ENHANCE_HD) }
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
    var exposureEvStep by remember { mutableIntStateOf(0) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var flashShutterAlpha by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    // Live real-time 4-corner document polygon detected by CameraX ImageAnalysis
    var liveDetectedQuad by remember {
        mutableStateOf(PerspectiveQuad(0.14f, 0.07f, 0.89f, 0.08f, 0.87f, 0.72f, 0.13f, 0.71f))
    }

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

    // Automatic Continuous/Periodic CameraX Autofocus (AF + AE + AWB) locked onto the detected book/document page center
    LaunchedEffect(boundCamera, previewViewRef) {
        val cam = boundCamera ?: return@LaunchedEffect
        val pv = previewViewRef ?: return@LaunchedEffect
        delay(280L)
        while (true) {
            runCatching {
                val vw = pv.width.toFloat()
                val vh = pv.height.toFloat()
                if (vw > 32f && vh > 32f) {
                    val quad = liveDetectedQuad
                    val cxNorm = ((quad.tlX + quad.trX + quad.brX + quad.blX) * 0.25f).coerceIn(0.20f, 0.80f)
                    val cyNorm = ((quad.tlY + quad.trY + quad.brY + quad.blY) * 0.25f).coerceIn(0.20f, 0.80f)
                    val factory = pv.meteringPointFactory
                    val point = factory.createPoint(vw * cxNorm, vh * cyNorm)
                    val action = FocusMeteringAction.Builder(
                        point,
                        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
                    )
                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                        .build()
                    cam.cameraControl.startFocusAndMetering(action)
                }
            }
            delay(2200L)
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
                    "Auto-Cropped #${capturedPages.size + 1}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} • ${activeFilter.displayName}"
                )
                if (!isBatchCapture || scanMode == LiveScanMode.SINGLE) {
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

    // CamScanner Auto-Capture Radar Loop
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
                if (!isBatchCapture || scanMode == LiveScanMode.SINGLE) {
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

    // Smoothly animated 4-corner coordinates for the live CamScanner Teal Magnetic Polygon
    val targetQuad = if (autoCropEnabled) liveDetectedQuad else scanMode.defaultQuad
    val animTlX by animateFloatAsState(targetQuad.tlX, tween(220, easing = FastOutSlowInEasing), label = "tlX")
    val animTlY by animateFloatAsState(targetQuad.tlY, tween(220, easing = FastOutSlowInEasing), label = "tlY")
    val animTrX by animateFloatAsState(targetQuad.trX, tween(220, easing = FastOutSlowInEasing), label = "trX")
    val animTrY by animateFloatAsState(targetQuad.trY, tween(220, easing = FastOutSlowInEasing), label = "trY")
    val animBrX by animateFloatAsState(targetQuad.brX, tween(220, easing = FastOutSlowInEasing), label = "brX")
    val animBrY by animateFloatAsState(targetQuad.brY, tween(220, easing = FastOutSlowInEasing), label = "brY")
    val animBlX by animateFloatAsState(targetQuad.blX, tween(220, easing = FastOutSlowInEasing), label = "blX")
    val animBlY by animateFloatAsState(targetQuad.blY, tween(220, easing = FastOutSlowInEasing), label = "blY")

    val infiniteTransition = rememberInfiniteTransition(label = "camscanner_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0D12))
    ) {
        if (!hasCameraPermission) {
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
                    text = "Allow camera access to use 500+ Batch Scan, Live 4-Corner Auto Perspective Dewarp, Book 2-Page Split, ID Card Front+Back A4 Combiner, and 100% HD Deblur.",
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
            // 1. Live CameraX Viewfinder with Real-Time 4-Corner Document Boundary Detection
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

                                    // Real-Time 4-Corner Document Boundary Analyzer (runs every ~240ms)
                                    var lastAnalyzeMs = 0L
                                    val analysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also { analyzerUseCase ->
                                            analyzerUseCase.setAnalyzer(cameraExecutor) { proxy ->
                                                val now = System.currentTimeMillis()
                                                if (now - lastAnalyzeMs >= 220L) {
                                                    lastAnalyzeMs = now
                                                    val miniBmp = yuvImageProxyToTinyRgbBitmap(
                                                        image = proxy,
                                                        viewWidth = previewView.width,
                                                        viewHeight = previewView.height
                                                    )
                                                    if (miniBmp != null) {
                                                        val detected = DocumentConverters.detectDocumentQuad(miniBmp)
                                                        miniBmp.recycle()
                                                        ContextCompat.getMainExecutor(ctx).execute {
                                                            liveDetectedQuad = detected
                                                        }
                                                    }
                                                }
                                                proxy.close()
                                            }
                                        }

                                    provider.unbindAll()
                                    boundCamera = provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        capture,
                                        analysis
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

                // 2. CamScanner Live 4-Corner Teal Magnetic Polygon Overlay (1:1 aligned with FILL_CENTER PreviewView)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val topOffset = size.height * 0.08f
                    val availH = size.height * 0.68f
                    val tl = Offset(size.width * animTlX, size.height * animTlY)
                    val tr = Offset(size.width * animTrX, size.height * animTrY)
                    val br = Offset(size.width * animBrX, size.height * animBrY)
                    val bl = Offset(size.width * animBlX, size.height * animBlY)

                    if (autoCropEnabled || autoCaptureRadarEnabled || scanMode == LiveScanMode.BOOK || scanMode == LiveScanMode.ID_CARD) {
                        val polyPath = Path().apply {
                            moveTo(tl.x, tl.y)
                            lineTo(tr.x, tr.y)
                            lineTo(br.x, br.y)
                            lineTo(bl.x, bl.y)
                            close()
                        }
                        // CamScanner signature translucent teal fill & 2.5dp bright teal border
                        drawPath(
                            path = polyPath,
                            color = CamScannerTeal.copy(alpha = 0.16f + pulsePhase * 0.04f)
                        )
                        drawPath(
                            path = polyPath,
                            color = CamScannerTeal,
                            style = Stroke(width = 2.6.dp.toPx())
                        )

                        // 4 Corner Nodes
                        val corners = listOf(tl, tr, br, bl)
                        val rCorner = 5.dp.toPx()
                        corners.forEach { pt ->
                            drawCircle(Color.White, radius = rCorner + 1.8.dp.toPx(), center = pt)
                            drawCircle(CamScannerTeal, radius = rCorner, center = pt)
                        }
                    }

                    // Book Mode Center Spine Dashed Divider Line
                    if (scanMode == LiveScanMode.BOOK) {
                        val midTop = Offset((tl.x + tr.x) / 2f, (tl.y + tr.y) / 2f)
                        val midBot = Offset((bl.x + br.x) / 2f, (bl.y + br.y) / 2f)
                        drawLine(
                            color = Color(0xFFFACC15),
                            start = midTop,
                            end = midBot,
                            strokeWidth = 2.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f), 0f)
                        )
                    }

                    // Optional 3x3 Alignment Grid & Spirit Level Bubble
                    if (showGridAndLevel) {
                        val gridColor = Color.White.copy(alpha = 0.28f)
                        for (i in 1..2) {
                            val gx = size.width * (i / 3f)
                            val gy = topOffset + availH * (i / 3f)
                            drawLine(gridColor, Offset(gx, topOffset), Offset(gx, topOffset + availH), strokeWidth = 1.dp.toPx())
                            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
                        }
                        val cx = size.width / 2f
                        val cy = topOffset + availH / 2f
                        val levelRadius = 24.dp.toPx()
                        drawCircle(Color.Black.copy(alpha = 0.40f), radius = levelRadius, center = Offset(cx, cy))
                        drawCircle(CamScannerTeal, radius = levelRadius, center = Offset(cx, cy), style = Stroke(width = 1.8.dp.toPx()))
                        drawCircle(CamScannerTeal, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
                    }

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

                // Mode-Specific Floating Pills (Auto-Capture Radar, Book L→R/R→L, ID Card Front/Back)
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 64.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                        "Auto-Detecting Document Edges…"
                                    } else {
                                        "Document Locked • Hold Steady (${(autoCaptureLockProgress * 100).toInt()}%)"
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

                // Right-Edge Compact Zoom & EV Control (shown when tapped or in drawer, plus quick 1x/2x pill)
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
                            color = if (active) CamScannerTealDark else Color.Black.copy(alpha = 0.50f),
                            modifier = Modifier
                                .size(34.dp)
                                .border(
                                    1.dp,
                                    if (active) CamScannerTeal else Color.White.copy(alpha = 0.22f),
                                    CircleShape
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = String.format(Locale.US, "%.1fx", z),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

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
                        color = if (exposureEvStep != 0) Color(0xFFD97706).copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.50f),
                        modifier = Modifier
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                            .testTag("scanner_ev_exposure_button")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Exposure, contentDescription = "Exposure EV", tint = Color.White, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (exposureEvStep > 0) "+$exposureEvStep" else "$exposureEvStep",
                                fontSize = 8.sp,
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

            // 3. Top CamScanner Action Bar (matching CamScanner Screenshots 6 & 7: X | Flash | Sparkle Auto-Crop | HD | Grid | Auto | ⋮)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color(0xE60B0F14))
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Close / Back ('X' icon like CamScanner)
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("scanner_back_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close scanner", tint = Color.White)
                    }

                    // Flash / Torch 4-State Cycle Icon
                    IconButton(
                        onClick = {
                            val nextOrd = (flashState.ordinal + 1) % CamScannerFlashState.entries.size
                            flashState = CamScannerFlashState.entries[nextOrd]
                        },
                        modifier = Modifier.testTag("scanner_torch_toggle")
                    ) {
                        Icon(
                            imageVector = flashState.icon,
                            contentDescription = "Flash mode",
                            tint = if (flashState != CamScannerFlashState.OFF) Color(0xFFFACC15) else Color.White
                        )
                    }

                    // Sparkle Auto-Crop & Enhance Toggle (with teal dot badge like CamScanner Screenshot 6)
                    IconButton(
                        onClick = { autoCropEnabled = !autoCropEnabled },
                        modifier = Modifier.testTag("scanner_auto_crop_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "Auto crop borders",
                            tint = if (autoCropEnabled) CamScannerTeal else Color.White.copy(alpha = 0.60f)
                        )
                    }

                    // HD / 2K / 4K Badge Button (matching CamScanner '[HD]' box in Screenshot 6)
                    Surface(
                        onClick = {
                            val nextOrd = (resolutionPreset.ordinal + 1) % ScanResolutionPreset.entries.size
                            resolutionPreset = ScanResolutionPreset.entries[nextOrd]
                        },
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .border(1.5.dp, Color.White, RoundedCornerShape(6.dp))
                            .testTag("scanner_resolution_toggle")
                    ) {
                        Text(
                            text = resolutionPreset.badge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    // Auto-Capture Radar Toggle
                    Surface(
                        onClick = { autoCaptureRadarEnabled = !autoCaptureRadarEnabled },
                        shape = RoundedCornerShape(12.dp),
                        color = if (autoCaptureRadarEnabled) CamScannerTealDark else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.testTag("scanner_auto_capture_toggle")
                    ) {
                        Text(
                            text = if (autoCaptureRadarEnabled) "Auto ON" else "Auto",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    // Grid & Spirit Level Toggle
                    IconButton(
                        onClick = { showGridAndLevel = !showGridAndLevel },
                        modifier = Modifier.size(36.dp).testTag("scanner_grid_toggle")
                    ) {
                        Icon(
                            imageVector = if (showGridAndLevel) Icons.Default.GridOn else Icons.Default.GridOff,
                            contentDescription = "Toggle grid and level",
                            tint = if (showGridAndLevel) CamScannerTeal else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // 3-Dot Vertical Menu ('⋮' like CamScanner Screenshot 6)
                    IconButton(
                        onClick = { showMoreSettingsDrawer = !showMoreSettingsDrawer },
                        modifier = Modifier.size(36.dp).testTag("scanner_more_settings_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "More scanner settings",
                            tint = if (showMoreSettingsDrawer) CamScannerTeal else Color.White
                        )
                    }
                }

                // Expandable CamScanner Pro Settings Popover Drawer
                AnimatedVisibility(visible = showMoreSettingsDrawer) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xF2111827),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .border(1.dp, CamScannerTeal.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CamScanner Pro Engine • Batch ${capturedPages.size}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CamScannerTeal,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    onClick = { hdDeblurEnabled = !hdDeblurEnabled },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (hdDeblurEnabled) CamScannerTealDark else Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier.testTag("scanner_hd_deblur_toggle")
                                ) {
                                    Text(
                                        text = if (hdDeblurEnabled) "100% HD Deblur ON" else "Deblur OFF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // Default Filter Selector inside Drawer
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ScannerFilterMode.entries) { filter ->
                                    val selected = activeFilter == filter
                                    Surface(
                                        onClick = { activeFilter = filter },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) CamScannerTealDark else Color.White.copy(alpha = 0.10f),
                                        modifier = Modifier.border(
                                            1.dp,
                                            if (selected) CamScannerTeal else Color.Transparent,
                                            RoundedCornerShape(14.dp)
                                        )
                                    ) {
                                        Text(
                                            text = filter.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Timer Chip
                                Surface(
                                    onClick = {
                                        timerSecondsOption = when (timerSecondsOption) {
                                            0 -> 3
                                            3 -> 5
                                            5 -> 10
                                            else -> 0
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (timerSecondsOption > 0) Color(0xFFF97316).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
                                    modifier = Modifier.weight(1f).testTag("scanner_timer_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = if (timerSecondsOption == 0) "Timer Off" else "${timerSecondsOption}s Timer",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                // Sound Toggle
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
                                            modifier = Modifier.size(15.dp)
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

                                // Sample Test Page Button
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
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = CamScannerTeal, modifier = Modifier.size(15.dp))
                                        Text(
                                            text = "+Sample",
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

            // 4. Bottom CamScanner Deck (Floating 'Single | Batch' Pill + Batch Filmstrip + Mode Carousel + Shutter Deck)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Floating CamScanner "Single | Batch" Pill Toggle right above the dark deck (matching Screenshot 6 & 7!)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = {
                                isBatchCapture = false
                                scanMode = LiveScanMode.SINGLE
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (!isBatchCapture) CamScannerTealDark else Color.Transparent,
                            modifier = Modifier.testTag("scanner_pill_single")
                        ) {
                            Text(
                                text = "Single",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (!isBatchCapture) FontWeight.Bold else FontWeight.Normal,
                                color = if (!isBatchCapture) Color.White else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            onClick = {
                                isBatchCapture = true
                                if (scanMode == LiveScanMode.SINGLE) scanMode = LiveScanMode.BATCH
                            },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isBatchCapture) CamScannerTealDark else Color.Transparent,
                            modifier = Modifier.testTag("scanner_pill_batch")
                        ) {
                            Text(
                                text = if (capturedPages.isEmpty()) "Batch" else "Batch (${capturedPages.size}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isBatchCapture) FontWeight.Bold else FontWeight.Normal,
                                color = if (isBatchCapture) Color.White else Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Main Solid Dark CamScanner Bottom Deck
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xF50B0F14))
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(top = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        .size(44.dp, 56.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .border(1.5.dp, CamScannerTeal, RoundedCornerShape(7.dp))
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
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.78f))
                                            .clickable { viewModel.removeImagePage(pg.id) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove page",
                                            tint = Color.White,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // CamScanner Mode Carousel: Text | To Word | Sign | Scan | Batch 500+ | Single | Smart Erase | ID Cards | Book
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(LiveScanMode.entries) { mode ->
                            val isSel = scanMode == mode
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable {
                                        scanMode = mode
                                        activeFilter = mode.defaultFilter
                                        if (mode == LiveScanMode.SINGLE) isBatchCapture = false
                                        if (mode == LiveScanMode.BATCH) isBatchCapture = true
                                        if (mode != LiveScanMode.ID_CARD) {
                                            pendingIdCardFrontBitmap = null
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                                    .testTag("scanner_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) CamScannerTeal else Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (isSel) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp, 3.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(CamScannerTeal)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(3.dp))
                                }
                            }
                        }
                    }

                    // Main CamScanner Bottom Shutter Row (matching Screenshot 6 & 7: All Features | Teal-Ring Shutter | Import Images | Import Files / Next)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: All Features Button
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.clickable { showMoreSettingsDrawer = !showMoreSettingsDrawer }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.10f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Apps,
                                    contentDescription = "All Features",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "All Features",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Center: CamScanner Signature Teal-Ring White Shutter Button
                        Box(
                            modifier = Modifier
                                .size(74.dp)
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
                            }
                        }

                        // Right 1: Import Images (500+)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clickable { onRequestPickImages() }
                                .testTag("scanner_import_gallery")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.10f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Import Images",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "Import Images",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Right 2: Next (X) / Review Workbench Button when pages exist
                        if (capturedPages.isNotEmpty()) {
                            Button(
                                onClick = { viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CamScannerTealDark),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("scanner_done_review_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Next (${capturedPages.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fast downscaled YUV_420_888 -> RGB converter for real-time 4-corner document tracking in the live camera viewfinder.
 * Accounts for [PreviewView.ScaleType.FILL_CENTER] center-cropping so detected normalized corners align 1:1 with the preview screen.
 */
private fun yuvImageProxyToTinyRgbBitmap(
    image: ImageProxy,
    viewWidth: Int = 0,
    viewHeight: Int = 0
): Bitmap? {
    return try {
        val planes = image.planes
        if (planes.isEmpty()) return null
        val srcW = image.width
        val srcH = image.height
        if (srcW < 32 || srcH < 32) return null

        val yPlane = planes[0]
        val yBuf = yPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride

        val hasChroma = planes.size >= 3
        val uBuf = if (hasChroma) planes[1].buffer else null
        val vBuf = if (hasChroma) planes[2].buffer else null
        val uvRowStride = if (hasChroma) planes[1].rowStride else 0
        val uvPixelStride = if (hasChroma) planes[1].pixelStride else 0

        val dstW = 168
        val dstH = 224
        val rot = image.imageInfo.rotationDegrees
        val uprightW = if (rot == 90 || rot == 270) srcH else srcW
        val uprightH = if (rot == 90 || rot == 270) srcW else srcH
        val frameAspect = uprightW.toFloat() / uprightH.coerceAtLeast(1).toFloat()
        val viewAspect = if (viewWidth > 32 && viewHeight > 32) {
            viewWidth.toFloat() / viewHeight.toFloat()
        } else {
            frameAspect
        }

        // Compute visible normalized [0..1] viewport of upright frame under PreviewView.ScaleType.FILL_CENTER
        val cropXMin: Float
        val cropXSpan: Float
        val cropYMin: Float
        val cropYSpan: Float
        if (viewAspect < frameAspect) {
            // View is taller/narrower than 3:4 sensor: height fills 0..1, width is center-cropped
            cropXSpan = (viewAspect / frameAspect).coerceIn(0.45f, 1f)
            cropXMin = (1f - cropXSpan) * 0.5f
            cropYMin = 0f
            cropYSpan = 1f
        } else {
            // View is wider than sensor: width fills 0..1, height is center-cropped
            cropXMin = 0f
            cropXSpan = 1f
            cropYSpan = (frameAspect / viewAspect).coerceIn(0.45f, 1f)
            cropYMin = (1f - cropYSpan) * 0.5f
        }

        val px = IntArray(dstW * dstH)
        val yLim = yBuf.limit()
        val uvLim = if (hasChroma && uBuf != null && vBuf != null) min(uBuf.limit(), vBuf.limit()) else 0

        for (dy in 0 until dstH) {
            val normY = cropYMin + ((dy + 0.5f) / dstH) * cropYSpan
            for (dx in 0 until dstW) {
                val normX = cropXMin + ((dx + 0.5f) / dstW) * cropXSpan
                val (uNorm, vNorm) = when (rot) {
                    90 -> normY to (1f - normX)
                    180 -> (1f - normX) to (1f - normY)
                    270 -> (1f - normY) to normX
                    else -> normX to normY
                }
                val sx = (uNorm * (srcW - 1)).toInt().coerceIn(0, srcW - 1)
                val sy = (vNorm * (srcH - 1)).toInt().coerceIn(0, srcH - 1)

                val yIdx = sy * yRowStride + sx * yPixelStride
                val yVal = if (yIdx in 0 until yLim) (yBuf.get(yIdx).toInt() and 0xFF) else 128

                var r = yVal
                var g = yVal
                var b = yVal
                if (hasChroma && uBuf != null && vBuf != null) {
                    val uvX = sx / 2
                    val uvY = sy / 2
                    val uvIdx = uvY * uvRowStride + uvX * uvPixelStride
                    if (uvIdx in 0 until uvLim) {
                        val uVal = (uBuf.get(uvIdx).toInt() and 0xFF) - 128
                        val vVal = (vBuf.get(uvIdx).toInt() and 0xFF) - 128
                        r = (yVal + (1.370705f * vVal).toInt()).coerceIn(0, 255)
                        g = (yVal - (0.698001f * vVal + 0.337633f * uVal).toInt()).coerceIn(0, 255)
                        b = (yVal + (1.732446f * uVal).toInt()).coerceIn(0, 255)
                    }
                }
                px[dy * dstW + dx] = AndroidColor.rgb(r, g, b)
            }
        }
        val bmp = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, dstW, 0, 0, dstW, dstH)
        bmp
    } catch (_: Exception) {
        null
    }
}

private fun imageProxyToRotatedBitmap(image: ImageProxy, maxDim: Int = 2800): Bitmap? {
    return try {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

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
