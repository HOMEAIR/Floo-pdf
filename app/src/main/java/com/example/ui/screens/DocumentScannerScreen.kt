package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.CropFree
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
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.converter.DocumentConverters
import com.example.converter.EditableImagePage
import com.example.converter.PerspectiveQuad
import com.example.converter.ScannerFilterMode
import com.example.core.performance.SilentPerformanceBoosterEngine
import com.example.viewmodel.AppScreen
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private enum class LiveScanMode(
    val label: String,
    val subtitle: String,
    val defaultQuad: PerspectiveQuad,
    val icon: ImageVector,
    val defaultFilter: ScannerFilterMode
) {
    SCAN("Scan", "Strict Focus-Box HD Scan", PerspectiveQuad(0.10f, 0.10f, 0.90f, 0.10f, 0.90f, 0.88f, 0.10f, 0.88f), Icons.Default.DocumentScanner, ScannerFilterMode.AUTO_ENHANCE_HD),
    BATCH("Batch 500+", "Continuous Multi-Page HD", PerspectiveQuad(0.10f, 0.10f, 0.90f, 0.10f, 0.90f, 0.88f, 0.10f, 0.88f), Icons.Default.Collections, ScannerFilterMode.AUTO_ENHANCE_HD),
    BOOK("Book", "2-Page Spine Split (L + R)", PerspectiveQuad(0.06f, 0.10f, 0.94f, 0.10f, 0.94f, 0.88f, 0.06f, 0.88f), Icons.Default.MenuBook, ScannerFilterMode.AUTO_ENHANCE_HD),
    ID_CARD("ID Cards", "Front + Back A4 Merge", PerspectiveQuad(0.10f, 0.25f, 0.90f, 0.25f, 0.90f, 0.73f, 0.10f, 0.73f), Icons.Default.Badge, ScannerFilterMode.AUTO_ENHANCE_HD),
    SINGLE("Single", "Instant Capture & Edit", PerspectiveQuad(0.10f, 0.10f, 0.90f, 0.10f, 0.90f, 0.88f, 0.10f, 0.88f), Icons.Default.CropFree, ScannerFilterMode.AUTO_ENHANCE_HD),
    TEXT("OCR Text", "Searchable Text Scan", PerspectiveQuad(0.10f, 0.10f, 0.90f, 0.10f, 0.90f, 0.88f, 0.10f, 0.88f), Icons.Default.TextFields, ScannerFilterMode.AUTO_ENHANCE_HD),
    TO_WORD("To Word", "Editable Document Scan", PerspectiveQuad(0.10f, 0.10f, 0.90f, 0.10f, 0.90f, 0.88f, 0.10f, 0.88f), Icons.Default.Description, ScannerFilterMode.AUTO_ENHANCE_HD),
    SIGN("Sign", "Stamp & Signature Scan", PerspectiveQuad(0.12f, 0.12f, 0.88f, 0.12f, 0.88f, 0.86f, 0.12f, 0.86f), Icons.Default.Draw, ScannerFilterMode.AUTO_ENHANCE_HD),
    CLEAN_ERASE("Smart Erase", "Remove Stains & Watermarks", PerspectiveQuad(0.10f, 0.10f, 0.90f, 0.10f, 0.90f, 0.88f, 0.10f, 0.88f), Icons.Default.CleaningServices, ScannerFilterMode.ECO_TONER),
    WHITEBOARD("Whiteboard", "Glare-Free Board Rectifier", PerspectiveQuad(0.08f, 0.14f, 0.92f, 0.14f, 0.92f, 0.84f, 0.08f, 0.84f), Icons.Default.Slideshow, ScannerFilterMode.WHITEBOARD),
    RECEIPT("Receipt", "Faded Ink Super Clear", PerspectiveQuad(0.16f, 0.10f, 0.84f, 0.10f, 0.84f, 0.88f, 0.16f, 0.88f), Icons.Default.ReceiptLong, ScannerFilterMode.SUPER_CLEAR)
}

private enum class StudioFlashState(val label: String, val icon: ImageVector) {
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

private val StudioObsidian = Color(0xFF070A10)
private val StudioSurface = Color(0xFF101520)
private val StudioEmerald = Color(0xFF10B981)
private val StudioEmeraldDeep = Color(0xFF059669)
private val StudioCyan = Color(0xFF38BDF8)
private val StudioAmber = Color(0xFFF59E0B)

/**
 * Redesigned Optical Studio Live Scanner:
 * - Clean 3-Zone Studio Architecture (Top Telemetry & Control Bar | Unobstructed Framed Optical Viewfinder | Bottom Capture Deck)
 *   with zero overlapping pills blocking document edges.
 * - Enhanced Optical Auto-Focus & Focus-Box Detection Engine:
 *   1. Real-time 168x224 FILL_CENTER-aligned document boundary tracking with temporal EMA stabilization & corner stability lock.
 *   2. Real-time Laplacian Variance sharpness metering strictly inside the Focus Box + automatic CameraX AF/AE/AWB lock feedback.
 *   3. Darkened outside-spotlight mask (`PathOperation.Difference`) visually proving ONLY the bright interior will be captured.
 *   4. Interactive 4-corner draggable handles right on the live preview for instant precision framing.
 * - STRICT FOCUS-BOX-ONLY CAPTURE GUARANTEE:
 *   Maps the exact live viewfinder Focus Box quad into the full-resolution captured JPEG and perspective-warps/crops ONLY
 *   the pixels strictly inside the Focus Box — ZERO outside pixels ever leak into the saved scan.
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
    var flashState by remember { mutableStateOf(StudioFlashState.OFF) }
    var resolutionPreset by remember { mutableStateOf(ScanResolutionPreset.UHD_4K) }
    var autoCropEnabled by remember { mutableStateOf(true) }
    var manualFocusBoxOverride by remember { mutableStateOf(false) }
    var autoCaptureRadarEnabled by remember { mutableStateOf(false) }
    var autoCaptureLockProgress by remember { mutableFloatStateOf(0f) }
    var hdDeblurEnabled by remember { mutableStateOf(true) }
    var marginGuardEnabled by remember { mutableStateOf(true) }
    var dewarpCurvedPageEnabled by remember { mutableStateOf(true) }
    var acneRemoverEnabled by remember { mutableStateOf(true) }
    var whiteSmootherEnabled by remember { mutableStateOf(true) }
    var colorAccuracyEnabled by remember { mutableStateOf(true) }
    var ultraSharpTextEnabled by remember { mutableStateOf(true) }
    var showGridAndLevel by remember { mutableStateOf(true) }
    var showMoreSettingsDrawer by remember { mutableStateOf(false) }
    var soundEnabled by remember { mutableStateOf(true) }
    var timerSecondsOption by remember { mutableIntStateOf(0) }
    var countdownSec by remember { mutableIntStateOf(0) }
    var cameraZoomRatio by remember { mutableFloatStateOf(1f) }
    var exposureEvStep by remember { mutableIntStateOf(0) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var flashShutterAlpha by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    // Enhanced Real-Time Optical Focus, Margin Guard & Hardware Tilt Telemetry
    var liveDetectedQuad by remember {
        mutableStateOf(PerspectiveQuad(0.11f, 0.10f, 0.89f, 0.10f, 0.89f, 0.86f, 0.11f, 0.86f))
    }
    var manualQuad by remember {
        mutableStateOf(PerspectiveQuad(0.11f, 0.10f, 0.89f, 0.10f, 0.89f, 0.86f, 0.11f, 0.86f))
    }
    var draggingCornerIndex by remember { mutableIntStateOf(-1) }
    var focusSharpnessScore by remember { mutableFloatStateOf(0.75f) }
    var boxStabilityScore by remember { mutableFloatStateOf(0.80f) }
    var paperConfidenceScore by remember { mutableFloatStateOf(0.85f) }
    var detectedCurveAngleDeg by remember { mutableFloatStateOf(0f) }
    var detectedMarginSafe by remember { mutableStateOf(true) }
    var deviceRollTiltDeg by remember { mutableFloatStateOf(0f) }
    var afHardwareLocked by remember { mutableStateOf(false) }
    var lastAutoFocusMs by remember { mutableLongStateOf(0L) }
    var lastFocusedCenter by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }

    // Book Mode & ID Card Mode Specialized States
    var bookRightToLeft by remember { mutableStateOf(false) }
    var idCardSubtype by remember { mutableStateOf(IdCardSubtype.NATIONAL_ID) }
    var pendingIdCardFrontBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    val activeFocusQuad = when {
        manualFocusBoxOverride -> manualQuad
        autoCropEnabled -> liveDetectedQuad
        else -> scanMode.defaultQuad
    }
    val latestActiveFocusQuad by rememberUpdatedState(activeFocusQuad)
    val latestManualOverride by rememberUpdatedState(manualFocusBoxOverride)
    val latestAutoCropEnabled by rememberUpdatedState(autoCropEnabled)
    val latestMarginGuardEnabled by rememberUpdatedState(marginGuardEnabled)
    val latestScanMode by rememberUpdatedState(scanMode)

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
            delay(130L)
            flashShutterAlpha = false
        }
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(1100L)
            focusPoint = null
        }
    }

    DisposableEffect(context) {
        val sensorMgr = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val gravitySensor = sensorMgr?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorMgr?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values.getOrNull(0) ?: return
                val y = event.values.getOrNull(1) ?: return
                val roll = (atan2(x.toDouble(), max(0.8, abs(y.toDouble()))) * (180.0 / Math.PI)).toFloat()
                deviceRollTiltDeg = deviceRollTiltDeg * 0.78f + roll * 0.22f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (sensorMgr != null && gravitySensor != null) {
            runCatching {
                sensorMgr.registerListener(listener, gravitySensor, SensorManager.SENSOR_DELAY_UI)
            }
        }
        onDispose {
            runCatching { sensorMgr?.unregisterListener(listener) }
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(flashState, boundCamera, imageCapture) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(flashState == StudioFlashState.TORCH)
            imageCapture?.flashMode = when (flashState) {
                StudioFlashState.ON -> ImageCapture.FLASH_MODE_ON
                StudioFlashState.AUTO -> ImageCapture.FLASH_MODE_AUTO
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

    fun triggerHardwareAutoFocusAt(normX: Float, normY: Float, showReticle: Boolean = false) {
        val cam = boundCamera ?: return
        val pv = previewViewRef ?: return
        val vw = pv.width.toFloat()
        val vh = pv.height.toFloat()
        if (vw < 32f || vh < 32f) return
        val clampedX = normX.coerceIn(0.12f, 0.88f)
        val clampedY = normY.coerceIn(0.12f, 0.88f)
        if (showReticle) {
            focusPoint = Offset(vw * clampedX, vh * clampedY)
        }
        lastAutoFocusMs = System.currentTimeMillis()
        lastFocusedCenter = Offset(clampedX, clampedY)
        runCatching {
            val factory = pv.meteringPointFactory
            val pt = factory.createPoint(vw * clampedX, vh * clampedY)
            val action = FocusMeteringAction.Builder(
                pt,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE or FocusMeteringAction.FLAG_AWB
            )
                .setAutoCancelDuration(3500L, TimeUnit.MILLISECONDS)
                .build()
            val future = cam.cameraControl.startFocusAndMetering(action)
            future.addListener({
                val focused = runCatching { future.get().isFocusSuccessful }.getOrDefault(false)
                afHardwareLocked = focused
            }, ContextCompat.getMainExecutor(context))
        }
    }

    // Reactive Optical Auto-Focus Loop:
    // Automatically locks hardware AF+AE+AWB onto the Focus Box center on startup, whenever sharpness dips (< 40%),
    // whenever the document/focus box shifts (> 5%), or every 2.2s while unlocked.
    LaunchedEffect(boundCamera, previewViewRef, cameraZoomRatio) {
        if (boundCamera == null || previewViewRef == null) return@LaunchedEffect
        delay(240L)
        while (true) {
            val now = System.currentTimeMillis()
            val quad = latestActiveFocusQuad
            val cx = ((quad.tlX + quad.trX + quad.brX + quad.blX) * 0.25f).coerceIn(0.18f, 0.82f)
            val cy = ((quad.tlY + quad.trY + quad.brY + quad.blY) * 0.25f).coerceIn(0.18f, 0.82f)
            val centerShift = hypot(cx - lastFocusedCenter.x, cy - lastFocusedCenter.y)
            val elapsed = now - lastAutoFocusMs
            val needsRefocus =
                lastAutoFocusMs == 0L ||
                    (focusSharpnessScore < 0.38f && elapsed >= 950L) ||
                    (centerShift > 0.055f && elapsed >= 850L) ||
                    (!afHardwareLocked && elapsed >= 1800L) ||
                    elapsed >= 3400L

            if (needsRefocus && !isCapturing && draggingCornerIndex < 0) {
                triggerHardwareAutoFocusAt(cx, cy, showReticle = false)
            }
            delay(350L)
        }
    }

    fun handleStrictlyCroppedFocusBitmap(strictCroppedBmp: Bitmap) {
        val deblurVal = if (hdDeblurEnabled) 0.94f else 0.35f
        val sharpenVal = when {
            ultraSharpTextEnabled -> 0.88f
            hdDeblurEnabled -> 0.74f
            else -> 0.45f
        }

        when (scanMode) {
            LiveScanMode.BOOK -> {
                viewModel.addCapturedBookSpreadPages(
                    bitmap = strictCroppedBmp,
                    filterMode = activeFilter,
                    rightToLeft = bookRightToLeft,
                    deblur = deblurVal,
                    sharpen = sharpenVal,
                    alreadyFocusBoxCropped = true,
                    marginGuard = marginGuardEnabled,
                    dewarpCurvedPage = dewarpCurvedPageEnabled,
                    acneRemover = acneRemoverEnabled,
                    whiteSmoother = whiteSmootherEnabled,
                    colorAccuracy = colorAccuracyEnabled,
                    ultraSharpText = ultraSharpTextEnabled
                )
                viewModel.showBanner(
                    "Book Focus-Box Split: Added 2 Pages (${if (bookRightToLeft) "R→L" else "L→R"}) • Batch ${capturedPages.size + 2}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT}"
                )
            }
            LiveScanMode.ID_CARD -> {
                val existingFront = pendingIdCardFrontBitmap
                if (existingFront == null) {
                    pendingIdCardFrontBitmap = strictCroppedBmp
                    viewModel.showBanner("${idCardSubtype.label} Front (1/2) captured inside Focus Box — Now scan Back (2/2)")
                } else {
                    viewModel.addCapturedIdCardMergedPage(
                        front = existingFront,
                        back = strictCroppedBmp,
                        cardTypeLabel = idCardSubtype.headerTitle,
                        filterMode = activeFilter,
                        deblur = deblurVal,
                        sharpen = sharpenVal,
                        alreadyFocusBoxCropped = true,
                        marginGuard = marginGuardEnabled,
                        dewarpCurvedPage = dewarpCurvedPageEnabled,
                        acneRemover = acneRemoverEnabled,
                        whiteSmoother = whiteSmootherEnabled,
                        colorAccuracy = colorAccuracyEnabled,
                        ultraSharpText = ultraSharpTextEnabled
                    )
                    pendingIdCardFrontBitmap = null
                    viewModel.showBanner("${idCardSubtype.label} Front + Back merged onto 1 A4 page!")
                }
            }
            else -> {
                // autoEdgeCrop = false because strictCroppedBmp is ALREADY 100% strictly cropped & curved-page dewarped
                // to ONLY the interior of the active live Focus Box — ZERO outside pixels ever exist!
                viewModel.addCapturedCameraBitmap(
                    bitmap = strictCroppedBmp,
                    filterMode = activeFilter,
                    autoEdgeCrop = false,
                    deblur = deblurVal,
                    sharpen = sharpenVal,
                    marginGuard = marginGuardEnabled,
                    dewarpCurvedPage = dewarpCurvedPageEnabled,
                    acneRemover = acneRemoverEnabled,
                    whiteSmoother = whiteSmootherEnabled,
                    colorAccuracy = colorAccuracyEnabled,
                    ultraSharpText = ultraSharpTextEnabled
                )
                viewModel.showBanner(
                    "Captured Focus Box #${capturedPages.size + 1}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT} • ${activeFilter.displayName}"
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
            viewModel.soundEngine.triggerHaptic(18L, 105)
        }

        // Snapshot the EXACT live Focus Box quad, dewarp preference & PreviewView dimensions at shutter press
        val snapQuad = activeFocusQuad
        val snapDewarp = dewarpCurvedPageEnabled
        val snapViewW = previewViewRef?.width?.takeIf { it > 16 } ?: viewfinderSize.width
        val snapViewH = previewViewRef?.height?.takeIf { it > 16 } ?: viewfinderSize.height
        val decodeCap = resolutionPreset.maxDecodePx

        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rawBmp = imageProxyToRotatedBitmap(image, maxDim = decodeCap)
                    image.close()
                    val strictlyCroppedBmp = if (rawBmp != null) {
                        val cropped = DocumentConverters.cropStrictlyToFocusBox(
                            capturedBitmap = rawBmp,
                            previewQuad = snapQuad,
                            previewWidth = snapViewW,
                            previewHeight = snapViewH,
                            dewarpCurvedPage = snapDewarp
                        )
                        if (cropped !== rawBmp) {
                            rawBmp.recycle()
                        }
                        cropped
                    } else {
                        null
                    }
                    ContextCompat.getMainExecutor(context).execute {
                        isCapturing = false
                        if (strictlyCroppedBmp != null) {
                            handleStrictlyCroppedFocusBitmap(strictlyCroppedBmp)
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

    // Smart Auto-Capture Radar Loop (waits for both Box Stability + Optical Sharpness before capturing!)
    LaunchedEffect(autoCaptureRadarEnabled, isCapturing, countdownSec, hasCameraPermission) {
        if (!autoCaptureRadarEnabled || !hasCameraPermission || isCapturing || countdownSec > 0) {
            autoCaptureLockProgress = 0f
            return@LaunchedEffect
        }
        var p = 0f
        while (autoCaptureRadarEnabled && !isCapturing && countdownSec == 0) {
            delay(75L)
            val isReady = boxStabilityScore >= 0.72f && (focusSharpnessScore >= 0.36f || afHardwareLocked)
            p = if (isReady) p + 0.065f else (p - 0.08f).coerceAtLeast(0f)
            autoCaptureLockProgress = p.coerceIn(0f, 1f)
            if (p >= 1f) {
                autoCaptureLockProgress = 0f
                executeActualCapture()
                if (!isBatchCapture || scanMode == LiveScanMode.SINGLE) {
                    autoCaptureRadarEnabled = false
                } else {
                    delay(1450L)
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

    // Smoothly animated Focus Box coordinates (instantaneous when manually dragging corners!)
    val animDuration = if (draggingCornerIndex >= 0) 0 else 150
    val animTlX by animateFloatAsState(activeFocusQuad.tlX, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "tlX")
    val animTlY by animateFloatAsState(activeFocusQuad.tlY, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "tlY")
    val animTrX by animateFloatAsState(activeFocusQuad.trX, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "trX")
    val animTrY by animateFloatAsState(activeFocusQuad.trY, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "trY")
    val animBrX by animateFloatAsState(activeFocusQuad.brX, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "brX")
    val animBrY by animateFloatAsState(activeFocusQuad.brY, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "brY")
    val animBlX by animateFloatAsState(activeFocusQuad.blX, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "blX")
    val animBlY by animateFloatAsState(activeFocusQuad.blY, spring(stiffness = if (draggingCornerIndex >= 0) 10000f else Spring.StiffnessMediumLow), label = "blY")
    val focusReticleScale by animateFloatAsState(
        targetValue = if (focusPoint != null) 1f else 0.45f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "focus_reticle_scale"
    )

    val isFocusAndBoxLocked = (afHardwareLocked || focusSharpnessScore >= 0.44f) &&
        (manualFocusBoxOverride || (boxStabilityScore >= 0.70f && paperConfidenceScore >= 0.55f))

    val boxAccentColor by animateColorAsState(
        targetValue = when {
            manualFocusBoxOverride -> StudioAmber
            !detectedMarginSafe && marginGuardEnabled -> Color(0xFFFB923C)
            isFocusAndBoxLocked -> StudioEmerald
            else -> StudioCyan
        },
        animationSpec = tween(220),
        label = "focus_box_accent"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "studio_scanner_pulse")
    val scanBeamPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_beam_phase"
    )
    val lockPulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lock_pulse_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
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
                        .size(78.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(listOf(StudioEmerald.copy(alpha = 0.28f), StudioCyan.copy(alpha = 0.18f)))
                        )
                        .border(1.dp, StudioEmerald.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CenterFocusStrong,
                        contentDescription = null,
                        tint = StudioEmerald,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Optical Studio Scanner",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Allow camera access for real-time optical auto-focus, strict Focus-Box-only cropping, 500+ batch scanning, and 4K HD deblur.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioEmeraldDeep),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("grant_camera_permission_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Enable Live Scanner", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRequestPickImages,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import 500+ Photos Instead", color = Color.White, maxLines = 1, softWrap = false)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onBack,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Back", color = Color.White.copy(alpha = 0.85f), maxLines = 1, softWrap = false)
                }
            }
        } else {
            // ==================== BRAND-NEW 3-ZONE OPTICAL STUDIO LAYOUT ====================
            // Zone 1: Dedicated Top Telemetry & Control Bar (NEVER overlaps document top edge)
            // Zone 2: Unobstructed Framed Optical Viewfinder with Spotlight Mask & Draggable Focus Box
            // Zone 3: Dedicated Bottom Capture Deck (NEVER overlaps document bottom edge)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian)
            ) {
                // ==================== ZONE 1: TOP OPTICAL TELEMETRY & CONTROLS ====================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioObsidian)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Close button
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = StudioSurface,
                            modifier = Modifier
                                .size(40.dp)
                                .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                .testTag("scanner_back_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Close, contentDescription = "Close scanner", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }

                        // Center Optical Focus & Strict Box-Crop Telemetry Pill
                        Surface(
                            onClick = {
                                val cx = ((activeFocusQuad.tlX + activeFocusQuad.trX + activeFocusQuad.brX + activeFocusQuad.blX) * 0.25f)
                                val cy = ((activeFocusQuad.tlY + activeFocusQuad.trY + activeFocusQuad.brY + activeFocusQuad.blY) * 0.25f)
                                triggerHardwareAutoFocusAt(cx, cy, showReticle = true)
                            },
                            shape = RoundedCornerShape(20.dp),
                            color = StudioSurface,
                            modifier = Modifier
                                .border(1.dp, boxAccentColor.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                .testTag("scanner_auto_crop_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(boxAccentColor)
                                )
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text(
                                        text = when {
                                            manualFocusBoxOverride -> "Manual Box • Sharp ${(focusSharpnessScore * 100).toInt()}%"
                                            !detectedMarginSafe && marginGuardEnabled -> "Margin Alert • Step Back"
                                            isFocusAndBoxLocked -> "Paper Locked • Sharp ${(focusSharpnessScore * 100).toInt()}%"
                                            else -> "Detecting Paper Margins…"
                                        },
                                        fontSize = 11.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    val tiltTag = if (abs(deviceRollTiltDeg) < 2.2f) "Level" else String.format(Locale.US, "Tilt %.0f°", deviceRollTiltDeg)
                                    val curveTag = if (dewarpCurvedPageEnabled && abs(detectedCurveAngleDeg) >= 2f) "Dewarp" else "Margin Safe"
                                    Text(
                                        text = "$curveTag • $tiltTag • ${if (ultraSharpTextEnabled) "200% Text" else "HD"}",
                                        fontSize = 9.sp,
                                        lineHeight = 11.sp,
                                        color = boxAccentColor.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Right Compact Hardware Controls: Flash | Resolution | Grid | Settings
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    val nextOrd = (flashState.ordinal + 1) % StudioFlashState.entries.size
                                    flashState = StudioFlashState.entries[nextOrd]
                                },
                                shape = CircleShape,
                                color = if (flashState != StudioFlashState.OFF) StudioAmber.copy(alpha = 0.22f) else StudioSurface,
                                modifier = Modifier
                                    .size(36.dp)
                                    .border(
                                        1.dp,
                                        if (flashState != StudioFlashState.OFF) StudioAmber else Color.White.copy(alpha = 0.10f),
                                        CircleShape
                                    )
                                    .testTag("scanner_torch_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = flashState.icon,
                                        contentDescription = "Flash mode",
                                        tint = if (flashState != StudioFlashState.OFF) StudioAmber else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    val nextOrd = (resolutionPreset.ordinal + 1) % ScanResolutionPreset.entries.size
                                    resolutionPreset = ScanResolutionPreset.entries[nextOrd]
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = StudioSurface,
                                modifier = Modifier
                                    .height(36.dp)
                                    .border(1.dp, StudioCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    .testTag("scanner_resolution_toggle")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = resolutionPreset.badge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                onClick = { showGridAndLevel = !showGridAndLevel },
                                shape = CircleShape,
                                color = if (showGridAndLevel) StudioEmerald.copy(alpha = 0.22f) else StudioSurface,
                                modifier = Modifier
                                    .size(36.dp)
                                    .border(
                                        1.dp,
                                        if (showGridAndLevel) StudioEmerald else Color.White.copy(alpha = 0.10f),
                                        CircleShape
                                    )
                                    .testTag("scanner_grid_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (showGridAndLevel) Icons.Default.GridOn else Icons.Default.GridOff,
                                        contentDescription = "Toggle grid",
                                        tint = if (showGridAndLevel) StudioEmerald else Color.White.copy(alpha = 0.85f),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { showMoreSettingsDrawer = !showMoreSettingsDrawer },
                                shape = CircleShape,
                                color = if (showMoreSettingsDrawer) StudioEmeraldDeep else StudioSurface,
                                modifier = Modifier
                                    .size(36.dp)
                                    .border(
                                        1.dp,
                                        if (showMoreSettingsDrawer) StudioEmerald else Color.White.copy(alpha = 0.10f),
                                        CircleShape
                                    )
                                    .testTag("scanner_more_settings_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Scanner settings",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Expandable Optical Studio Settings Drawer (slides cleanly above the viewfinder)
                    AnimatedVisibility(visible = showMoreSettingsDrawer) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StudioSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StudioEmerald.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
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
                                        text = "Studio Optical Engine • ${capturedPages.size}/${DocumentConverters.DISPLAY_SCANNER_BATCH_LIMIT}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StudioEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        onClick = { hdDeblurEnabled = !hdDeblurEnabled },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (hdDeblurEnabled) StudioEmeraldDeep else Color.White.copy(alpha = 0.10f),
                                        modifier = Modifier.testTag("scanner_hd_deblur_toggle")
                                    ) {
                                        Text(
                                            text = if (hdDeblurEnabled) "HD Deblur ON" else "Deblur OFF",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                // Modern Optical Engine Modules & Scanner Utilities Strip
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val utilityItems = listOf(
                                        Triple("200% Text", ultraSharpTextEnabled, "scanner_ultra_sharp_toggle") to {
                                            ultraSharpTextEnabled = !ultraSharpTextEnabled
                                        },
                                        Triple("Curve Dewarp", dewarpCurvedPageEnabled, "scanner_curve_dewarp_toggle") to {
                                            dewarpCurvedPageEnabled = !dewarpCurvedPageEnabled
                                        },
                                        Triple("Acne Clean", acneRemoverEnabled, "scanner_acne_clean_toggle") to {
                                            acneRemoverEnabled = !acneRemoverEnabled
                                        },
                                        Triple("White Smooth", whiteSmootherEnabled, "scanner_white_smooth_toggle") to {
                                            whiteSmootherEnabled = !whiteSmootherEnabled
                                        },
                                        Triple("True Color", colorAccuracyEnabled, "scanner_color_accuracy_toggle") to {
                                            colorAccuracyEnabled = !colorAccuracyEnabled
                                        },
                                        Triple("Margin Guard", marginGuardEnabled, "scanner_margin_guard_toggle") to {
                                            marginGuardEnabled = !marginGuardEnabled
                                        }
                                    )
                                    items(utilityItems) { (meta, onToggle) ->
                                        val (label, enabled, tag) = meta
                                        Surface(
                                            onClick = onToggle,
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (enabled) StudioEmeraldDeep.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
                                            modifier = Modifier
                                                .border(
                                                    1.dp,
                                                    if (enabled) StudioEmerald else Color.White.copy(alpha = 0.14f),
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .testTag(tag)
                                        ) {
                                            Text(
                                                text = if (enabled) "✓ $label" else label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                // Filter Quick Selector
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(ScannerFilterMode.entries) { filter ->
                                        val selected = activeFilter == filter
                                        Surface(
                                            onClick = { activeFilter = filter },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) StudioEmeraldDeep else Color.White.copy(alpha = 0.08f),
                                            modifier = Modifier.border(
                                                1.dp,
                                                if (selected) StudioEmerald else Color.Transparent,
                                                RoundedCornerShape(10.dp)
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
                                        color = if (timerSecondsOption > 0) StudioAmber.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
                                        modifier = Modifier.weight(1f).testTag("scanner_timer_toggle")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.Timer, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (timerSecondsOption == 0) "Timer Off" else "${timerSecondsOption}s",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = { soundEnabled = !soundEnabled },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (soundEnabled) StudioEmerald.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (soundEnabled) "Sound" else "Muted",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    Surface(
                                        onClick = {
                                            viewModel.addSampleScannedImagePage()
                                            showMoreSettingsDrawer = false
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.10f),
                                        modifier = Modifier.weight(1f).testTag("scanner_add_sample_page")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = StudioEmerald, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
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

                // ==================== ZONE 2: UNOBSTRUCTED FRAMED OPTICAL VIEWFINDER ====================
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black)
                        .border(1.5.dp, boxAccentColor.copy(alpha = 0.38f), RoundedCornerShape(22.dp))
                        .onSizeChanged { viewfinderSize = it }
                        .pointerInput(boundCamera, previewViewRef) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val q = latestActiveFocusQuad

                                // Hit-test the 4 Focus Box corners (generous 44dp touch radius!)
                                val hitRadiusPx = 44.dp.toPx()
                                val corners = arrayOf(
                                    Offset(q.tlX * w, q.tlY * h),
                                    Offset(q.trX * w, q.trY * h),
                                    Offset(q.brX * w, q.brY * h),
                                    Offset(q.blX * w, q.blY * h)
                                )
                                var hitIdx = -1
                                var bestDist = hitRadiusPx
                                for (i in corners.indices) {
                                    val d = hypot(down.position.x - corners[i].x, down.position.y - corners[i].y)
                                    if (d < bestDist) {
                                        bestDist = d
                                        hitIdx = i
                                    }
                                }

                                if (hitIdx >= 0) {
                                    // Direct Corner Drag -> Manual Precision Focus-Box Adjustment!
                                    manualFocusBoxOverride = true
                                    manualQuad = q
                                    draggingCornerIndex = hitIdx
                                    down.consume()
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val active = ev.changes.firstOrNull { it.pressed } ?: break
                                        val nx = (active.position.x / w).coerceIn(0.02f, 0.98f)
                                        val ny = (active.position.y / h).coerceIn(0.02f, 0.98f)
                                        val cur = manualQuad
                                        manualQuad = when (hitIdx) {
                                            0 -> cur.copy(
                                                tlX = nx.coerceAtMost(cur.trX - 0.14f),
                                                tlY = ny.coerceAtMost(cur.blY - 0.14f)
                                            )
                                            1 -> cur.copy(
                                                trX = nx.coerceAtLeast(cur.tlX + 0.14f),
                                                trY = ny.coerceAtMost(cur.brY - 0.14f)
                                            )
                                            2 -> cur.copy(
                                                brX = nx.coerceAtLeast(cur.blX + 0.14f),
                                                brY = ny.coerceAtLeast(cur.trY + 0.14f)
                                            )
                                            else -> cur.copy(
                                                blX = nx.coerceAtMost(cur.brX - 0.14f),
                                                blY = ny.coerceAtLeast(cur.tlY + 0.14f)
                                            )
                                        }
                                        active.consume()
                                    }
                                    draggingCornerIndex = -1
                                    // Immediately re-focus hardware lens onto the newly adjusted Focus Box center!
                                    val updated = manualQuad
                                    val cx = (updated.tlX + updated.trX + updated.brX + updated.blX) * 0.25f
                                    val cy = (updated.tlY + updated.trY + updated.brY + updated.blY) * 0.25f
                                    triggerHardwareAutoFocusAt(cx, cy, showReticle = false)
                                } else {
                                    // Tap-to-Focus OR 2-Finger Pinch Zoom inside viewfinder
                                    var pinched = false
                                    var moved = false
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val pressed = ev.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        if (pressed.size >= 2) {
                                            pinched = true
                                            val z = ev.calculateZoom()
                                            if (z != 1f) {
                                                cameraZoomRatio = (cameraZoomRatio * z).coerceIn(1f, 4f)
                                            }
                                            ev.changes.forEach { it.consume() }
                                        } else {
                                            val p = pressed.first()
                                            if (hypot(p.position.x - down.position.x, p.position.y - down.position.y) > 18f) {
                                                moved = true
                                            }
                                        }
                                    }
                                    if (!pinched && !moved) {
                                        triggerHardwareAutoFocusAt(
                                            normX = down.position.x / w,
                                            normY = down.position.y / h,
                                            showReticle = true
                                        )
                                    }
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

                                        // Enhanced 125ms Zero-Allocation Optical Analyzer (Live Paper Detector + Margin Guard + Focus Sharpness)
                                        var lastAnalyzeMs = 0L
                                        var smoothQuad: PerspectiveQuad? = null
                                        val analysis = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                            .also { analyzerUseCase ->
                                                analyzerUseCase.setAnalyzer(cameraExecutor) { proxy ->
                                                    val now = System.currentTimeMillis()
                                                    if (now - lastAnalyzeMs >= 125L) {
                                                        lastAnalyzeMs = now
                                                        val miniBmp = yuvImageProxyToViewportRgbBitmap(
                                                            image = proxy,
                                                            viewWidth = previewView.width,
                                                            viewHeight = previewView.height
                                                        )
                                                        if (miniBmp != null) {
                                                            val detection = DocumentConverters.detectPaperWithMarginGuard(
                                                                src = miniBmp,
                                                                marginGuard = latestMarginGuardEnabled
                                                            )
                                                            val rawQuad = detection.quad
                                                            val prev = smoothQuad
                                                            val stabilized: PerspectiveQuad
                                                            val stability: Float
                                                            if (prev == null) {
                                                                stabilized = rawQuad
                                                                stability = 0.58f
                                                            } else {
                                                                val delta = (
                                                                    abs(rawQuad.tlX - prev.tlX) + abs(rawQuad.tlY - prev.tlY) +
                                                                        abs(rawQuad.trX - prev.trX) + abs(rawQuad.trY - prev.trY) +
                                                                        abs(rawQuad.brX - prev.brX) + abs(rawQuad.brY - prev.brY) +
                                                                        abs(rawQuad.blX - prev.blX) + abs(rawQuad.blY - prev.blY)
                                                                    ) * 0.125f
                                                                val alpha = when {
                                                                    delta < 0.012f -> 0.24f
                                                                    delta < 0.050f -> 0.44f
                                                                    else -> 0.65f
                                                                }
                                                                stabilized = PerspectiveQuad(
                                                                    tlX = prev.tlX + (rawQuad.tlX - prev.tlX) * alpha,
                                                                    tlY = prev.tlY + (rawQuad.tlY - prev.tlY) * alpha,
                                                                    trX = prev.trX + (rawQuad.trX - prev.trX) * alpha,
                                                                    trY = prev.trY + (rawQuad.trY - prev.trY) * alpha,
                                                                    brX = prev.brX + (rawQuad.brX - prev.brX) * alpha,
                                                                    brY = prev.brY + (rawQuad.brY - prev.brY) * alpha,
                                                                    blX = prev.blX + (rawQuad.blX - prev.blX) * alpha,
                                                                    blY = prev.blY + (rawQuad.blY - prev.blY) * alpha
                                                                )
                                                                stability = (1f - (delta * 13f)).coerceIn(0f, 1f)
                                                            }
                                                            smoothQuad = stabilized
                                                            val evalQuad = if (latestManualOverride) latestActiveFocusQuad else stabilized
                                                            val sharpness = DocumentConverters.computeFocusSharpnessScore(miniBmp, evalQuad)
                                                            SilentPerformanceBoosterEngine.releasePooledBitmap(miniBmp)

                                                            ContextCompat.getMainExecutor(ctx).execute {
                                                                if (!latestManualOverride && latestAutoCropEnabled) {
                                                                    liveDetectedQuad = stabilized
                                                                }
                                                                boxStabilityScore = boxStabilityScore * 0.45f + stability * 0.55f
                                                                focusSharpnessScore = focusSharpnessScore * 0.40f + sharpness * 0.60f
                                                                paperConfidenceScore = detection.confidence
                                                                detectedCurveAngleDeg = detection.curveAngleDeg
                                                                detectedMarginSafe = detection.marginSafe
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
                            modifier = Modifier.fillMaxSize().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("Camera preview unavailable on this device.", color = Color.White)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onRequestSystemCamera,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioEmeraldDeep)
                            ) {
                                Text("Use System Camera", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    // OPTICAL SPOTLIGHT FOCUS-BOX OVERLAY:
                    // Dims everything OUTSIDE the Focus Box (58% obsidian scrim) so ONLY the exact capture region shines!
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val tl = Offset(size.width * animTlX, size.height * animTlY)
                        val tr = Offset(size.width * animTrX, size.height * animTrY)
                        val br = Offset(size.width * animBrX, size.height * animBrY)
                        val bl = Offset(size.width * animBlX, size.height * animBlY)

                        val focusPoly = Path().apply {
                            moveTo(tl.x, tl.y)
                            lineTo(tr.x, tr.y)
                            lineTo(br.x, br.y)
                            lineTo(bl.x, bl.y)
                            close()
                        }
                        val fullRectPath = Path().apply {
                            addRect(Rect(0f, 0f, size.width, size.height))
                        }
                        val outsideDimMask = Path().apply {
                            op(fullRectPath, focusPoly, PathOperation.Difference)
                        }

                        // 1. Darken everything OUTSIDE the Focus Box (proves visually that outside will NOT be captured!)
                        drawPath(
                            path = outsideDimMask,
                            color = Color(0x9605080E)
                        )

                        // 2. Subtle optical scanline pulse INSIDE the bright Focus Box while auto-focusing / locking
                        if (!isFocusAndBoxLocked || autoCaptureRadarEnabled) {
                            val beamStart = Offset(
                                tl.x + (bl.x - tl.x) * scanBeamPhase,
                                tl.y + (bl.y - tl.y) * scanBeamPhase
                            )
                            val beamEnd = Offset(
                                tr.x + (br.x - tr.x) * scanBeamPhase,
                                tr.y + (br.y - tr.y) * scanBeamPhase
                            )
                            drawLine(
                                color = boxAccentColor.copy(alpha = 0.42f),
                                start = beamStart,
                                end = beamEnd,
                                strokeWidth = 1.8.dp.toPx()
                            )
                        }

                        // 3. Crisp glowing Focus Box perimeter border + subtle lock aura
                        drawPath(
                            path = focusPoly,
                            color = boxAccentColor.copy(alpha = if (isFocusAndBoxLocked) lockPulseAlpha * 0.45f else 0.16f),
                            style = Stroke(width = 6.dp.toPx())
                        )
                        drawPath(
                            path = focusPoly,
                            color = boxAccentColor,
                            style = Stroke(width = 2.4.dp.toPx())
                        )

                        // 4. Precision Corner L-Brackets + Draggable Handles
                        fun drawCornerBracket(corner: Offset, towardA: Offset, towardB: Offset, isDragging: Boolean) {
                            val armLen = 22.dp.toPx()
                            val dirA = towardA - corner
                            val lenA = hypot(dirA.x, dirA.y).coerceAtLeast(1f)
                            val dirB = towardB - corner
                            val lenB = hypot(dirB.x, dirB.y).coerceAtLeast(1f)
                            val pA = Offset(corner.x + dirA.x / lenA * armLen, corner.y + dirA.y / lenA * armLen)
                            val pB = Offset(corner.x + dirB.x / lenB * armLen, corner.y + dirB.y / lenB * armLen)
                            val bracketStroke = if (isDragging) 4.4.dp.toPx() else 3.6.dp.toPx()
                            drawLine(Color.White, corner, pA, strokeWidth = bracketStroke + 1.5.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(Color.White, corner, pB, strokeWidth = bracketStroke + 1.5.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(boxAccentColor, corner, pA, strokeWidth = bracketStroke, cap = StrokeCap.Round)
                            drawLine(boxAccentColor, corner, pB, strokeWidth = bracketStroke, cap = StrokeCap.Round)

                            val nodeRadius = if (isDragging) 9.dp.toPx() else 6.dp.toPx()
                            drawCircle(Color.White, radius = nodeRadius + 2.dp.toPx(), center = corner)
                            drawCircle(boxAccentColor, radius = nodeRadius, center = corner)
                        }

                        drawCornerBracket(tl, tr, bl, draggingCornerIndex == 0)
                        drawCornerBracket(tr, tl, br, draggingCornerIndex == 1)
                        drawCornerBracket(br, bl, tr, draggingCornerIndex == 2)
                        drawCornerBracket(bl, br, tl, draggingCornerIndex == 3)

                        // 5. Book Mode Center Spine Dashed Guide
                        if (scanMode == LiveScanMode.BOOK) {
                            val midTop = Offset((tl.x + tr.x) * 0.5f, (tl.y + tr.y) * 0.5f)
                            val midBot = Offset((bl.x + br.x) * 0.5f, (bl.y + br.y) * 0.5f)
                            drawLine(
                                color = StudioAmber,
                                start = midTop,
                                end = midBot,
                                strokeWidth = 2.2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f), 0f)
                            )
                        }

                        // 6. Optional 3x3 Alignment Grid & Hardware Horizon Level Reticle
                        if (showGridAndLevel) {
                            val gridColor = Color.White.copy(alpha = 0.22f)
                            for (i in 1..2) {
                                val t = i / 3f
                                val topPt = Offset(tl.x + (tr.x - tl.x) * t, tl.y + (tr.y - tl.y) * t)
                                val botPt = Offset(bl.x + (br.x - bl.x) * t, bl.y + (br.y - bl.y) * t)
                                val leftPt = Offset(tl.x + (bl.x - tl.x) * t, tl.y + (bl.y - tl.y) * t)
                                val rightPt = Offset(tr.x + (br.x - tr.x) * t, tr.y + (br.y - tr.y) * t)
                                drawLine(gridColor, topPt, botPt, strokeWidth = 1.dp.toPx())
                                drawLine(gridColor, leftPt, rightPt, strokeWidth = 1.dp.toPx())
                            }
                            // Center Hardware Gravity Level Bar
                            val center = Offset(
                                (tl.x + tr.x + br.x + bl.x) * 0.25f,
                                (tl.y + tr.y + br.y + bl.y) * 0.25f
                            )
                            val isLevel = abs(deviceRollTiltDeg) < 2.2f
                            val levelColor = if (isLevel) StudioEmerald.copy(alpha = 0.85f) else StudioAmber.copy(alpha = 0.85f)
                            val tiltRad = Math.toRadians(deviceRollTiltDeg.toDouble().coerceIn(-25.0, 25.0))
                            val barHalf = 18.dp.toPx()
                            val dx = (kotlin.math.cos(tiltRad) * barHalf).toFloat()
                            val dy = (kotlin.math.sin(tiltRad) * barHalf).toFloat()
                            drawLine(levelColor, Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                            drawCircle(levelColor, radius = 3.dp.toPx(), center = center)
                        }

                        // 7. Animated Tap-to-Focus Reticle Ring
                        focusPoint?.let { fp ->
                            drawCircle(
                                color = StudioAmber,
                                radius = (26.dp.toPx() * focusReticleScale).coerceAtLeast(10f),
                                center = fp,
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawCircle(
                                color = StudioAmber,
                                radius = 3.5.dp.toPx(),
                                center = fp
                            )
                        }
                    }

                    // Compact Top-Inside Viewfinder Status Chips (ONLY when Manual Box / Auto-Capture / Book / ID Card active)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp, start = 12.dp, end = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedVisibility(visible = manualFocusBoxOverride) {
                            Surface(
                                onClick = {
                                    manualFocusBoxOverride = false
                                    autoCropEnabled = true
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = StudioObsidian.copy(alpha = 0.84f),
                                modifier = Modifier.border(1.dp, StudioAmber, RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "Manual Box Locked • Tap for Auto-Track",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = autoCaptureRadarEnabled) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = StudioObsidian.copy(alpha = 0.84f),
                                modifier = Modifier.border(1.dp, StudioEmerald, RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        progress = { autoCaptureLockProgress },
                                        color = StudioEmerald,
                                        strokeWidth = 2.4.dp,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = if (autoCaptureLockProgress < 0.40f) {
                                            "Hold Steady • Focusing Inside Box…"
                                        } else {
                                            "Sharp & Locked • Capturing (${(autoCaptureLockProgress * 100).toInt()}%)"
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
                                shape = RoundedCornerShape(16.dp),
                                color = StudioObsidian.copy(alpha = 0.82f),
                                modifier = Modifier
                                    .border(1.dp, StudioAmber, RoundedCornerShape(16.dp))
                                    .testTag("scanner_book_order_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.MenuBook, contentDescription = null, tint = StudioAmber, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (bookRightToLeft) "Book Split: P2 (L) ← P1 (R)" else "Book Split: P1 (L) → P2 (R)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Swap book order", tint = StudioAmber, modifier = Modifier.size(14.dp))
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
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSel) StudioEmeraldDeep else StudioObsidian.copy(alpha = 0.78f),
                                            modifier = Modifier.border(
                                                1.dp,
                                                if (isSel) StudioEmerald else Color.White.copy(alpha = 0.22f),
                                                RoundedCornerShape(12.dp)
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
                                    shape = RoundedCornerShape(14.dp),
                                    color = StudioObsidian.copy(alpha = 0.84f),
                                    modifier = Modifier.border(1.dp, StudioEmerald, RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (pendingIdCardFrontBitmap == null) {
                                                "Step 1/2: Frame ${idCardSubtype.label} FRONT in Box"
                                            } else {
                                                "Step 2/2: Frame ${idCardSubtype.label} BACK in Box"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioEmerald,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        if (pendingIdCardFrontBitmap != null) {
                                            Surface(
                                                onClick = { pendingIdCardFrontBitmap = null },
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.White.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "Retake",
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

                    // Subtle bottom-inside hint chip when corners aren't dragged yet
                    if (!manualFocusBoxOverride && draggingCornerIndex < 0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StudioObsidian.copy(alpha = 0.70f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "Drag any corner to resize • Tap to refocus",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                                .background(StudioObsidian.copy(alpha = 0.80f))
                                .border(3.dp, StudioEmerald, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$countdownSec",
                                color = Color.White,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // ==================== ZONE 3: DEDICATED BOTTOM STUDIO CAPTURE DECK ====================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioObsidian)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(top = 6.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Row 1: Compact Horizontal Zoom Strip + EV + Auto-Capture + Single/Batch Toggle
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Zoom Lens Selector Pill
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = StudioSurface,
                                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(1.0f, 1.5f, 2.0f, 3.0f).forEach { z ->
                                        val active = abs(cameraZoomRatio - z) < 0.2f
                                        Surface(
                                            onClick = { cameraZoomRatio = z },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (active) StudioEmeraldDeep else Color.Transparent
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%.1fx", z),
                                                fontSize = 10.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = if (active) Color.White else Color.White.copy(alpha = 0.72f),
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // EV Exposure Button
                        item {
                            Surface(
                                onClick = {
                                    exposureEvStep = when (exposureEvStep) {
                                        0 -> 1
                                        1 -> 2
                                        2 -> -1
                                        else -> 0
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (exposureEvStep != 0) StudioAmber.copy(alpha = 0.24f) else StudioSurface,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (exposureEvStep != 0) StudioAmber else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .testTag("scanner_ev_exposure_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(Icons.Default.Exposure, contentDescription = "Exposure EV", tint = if (exposureEvStep != 0) StudioAmber else Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (exposureEvStep > 0) "+$exposureEvStep" else "$exposureEvStep",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Auto-Capture Radar Toggle
                        item {
                            Surface(
                                onClick = { autoCaptureRadarEnabled = !autoCaptureRadarEnabled },
                                shape = RoundedCornerShape(14.dp),
                                color = if (autoCaptureRadarEnabled) StudioEmeraldDeep else StudioSurface,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (autoCaptureRadarEnabled) StudioEmerald else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .testTag("scanner_auto_capture_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = if (autoCaptureRadarEnabled) "Auto Shoot ON" else "Auto Shoot",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Optical Utilities Quick Chip (opens studio toggles for 200% Text, Curve Dewarp, Acne Clean, White Smooth)
                        item {
                            val activeUtilities = listOf(
                                ultraSharpTextEnabled,
                                dewarpCurvedPageEnabled,
                                acneRemoverEnabled,
                                whiteSmootherEnabled,
                                colorAccuracyEnabled,
                                marginGuardEnabled
                            ).count { it }
                            Surface(
                                onClick = { showMoreSettingsDrawer = !showMoreSettingsDrawer },
                                shape = RoundedCornerShape(14.dp),
                                color = if (showMoreSettingsDrawer) StudioEmeraldDeep else StudioSurface,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (showMoreSettingsDrawer) StudioEmerald else StudioCyan.copy(alpha = 0.45f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .testTag("scanner_utilities_quick_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Tune, contentDescription = null, tint = StudioCyan, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "Pro Engine $activeUtilities/6",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Single / Batch 500+ Toggle Pill
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StudioSurface,
                                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            ) {
                                Row(
                                    modifier = Modifier.padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = {
                                            isBatchCapture = false
                                            scanMode = LiveScanMode.SINGLE
                                        },
                                        shape = RoundedCornerShape(11.dp),
                                        color = if (!isBatchCapture) StudioEmeraldDeep else Color.Transparent,
                                        modifier = Modifier.testTag("scanner_pill_single")
                                    ) {
                                        Text(
                                            text = "Single",
                                            fontSize = 10.sp,
                                            fontWeight = if (!isBatchCapture) FontWeight.Bold else FontWeight.Medium,
                                            color = if (!isBatchCapture) Color.White else Color.White.copy(alpha = 0.72f),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            isBatchCapture = true
                                            if (scanMode == LiveScanMode.SINGLE) scanMode = LiveScanMode.BATCH
                                        },
                                        shape = RoundedCornerShape(11.dp),
                                        color = if (isBatchCapture) StudioEmeraldDeep else Color.Transparent,
                                        modifier = Modifier.testTag("scanner_pill_batch")
                                    ) {
                                        Text(
                                            text = if (capturedPages.isEmpty()) "Batch 500+" else "Batch (${capturedPages.size})",
                                            fontSize = 10.sp,
                                            fontWeight = if (isBatchCapture) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isBatchCapture) Color.White else Color.White.copy(alpha = 0.72f),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Live Captured Strictly-Cropped Filmstrip (when batch scanning up to 500+ pages)
                    AnimatedVisibility(visible = capturedPages.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(capturedPages, key = { _, it -> it.id }) { idx, pg ->
                                Box(
                                    modifier = Modifier
                                        .size(42.dp, 54.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.5.dp, StudioEmerald, RoundedCornerShape(8.dp))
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
                                            .background(StudioObsidian.copy(alpha = 0.78f))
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
                                            .background(StudioObsidian.copy(alpha = 0.82f))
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

                    // Row 2: Modern Capsule Mode Selector Rail
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(LiveScanMode.entries) { mode ->
                            val isSel = scanMode == mode
                            Surface(
                                onClick = {
                                    scanMode = mode
                                    activeFilter = mode.defaultFilter
                                    if (mode == LiveScanMode.SINGLE) isBatchCapture = false
                                    if (mode == LiveScanMode.BATCH) isBatchCapture = true
                                    if (mode != LiveScanMode.ID_CARD) {
                                        pendingIdCardFrontBitmap = null
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSel) StudioEmerald.copy(alpha = 0.18f) else Color.Transparent,
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (isSel) StudioEmerald else Color.Transparent,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .testTag("scanner_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) StudioEmerald else Color.White.copy(alpha = 0.72f),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Row 3: Primary Studio Shutter Deck
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Gallery Import 500+
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clickable { onRequestPickImages() }
                                .testTag("scanner_import_gallery")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(StudioSurface)
                                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Import 500+ Photos",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "Import 500+",
                                fontSize = 10.sp,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        // Center: Dual-Ring Precision Optical Shutter (Outer Ring Glows Emerald When AF + Box Locked!)
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .border(4.dp, boxAccentColor, CircleShape)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isCapturing || countdownSec > 0) StudioEmeraldDeep else Color.White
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
                                        tint = if (countdownSec > 0) Color.White else StudioEmeraldDeep,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                scanMode == LiveScanMode.BOOK -> {
                                    Text(
                                        text = "2P",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = StudioEmeraldDeep
                                    )
                                }
                                scanMode == LiveScanMode.ID_CARD -> {
                                    Text(
                                        text = if (pendingIdCardFrontBitmap == null) "1/2" else "2/2",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = StudioEmeraldDeep
                                    )
                                }
                                else -> {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, boxAccentColor.copy(alpha = 0.55f), CircleShape)
                                    )
                                }
                            }
                        }

                        // Right: Done / Review Workbench Pill (when pages captured) OR Filter Quick Switcher
                        if (capturedPages.isNotEmpty()) {
                            Button(
                                onClick = { viewModel.navigateToScreen(AppScreen.IMAGE_TO_PDF) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StudioEmeraldDeep),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Done (${capturedPages.size})",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.clickable { showMoreSettingsDrawer = !showMoreSettingsDrawer }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(StudioSurface)
                                        .border(1.dp, StudioEmerald.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoFixHigh,
                                        contentDescription = "Filters & Engine",
                                        tint = StudioEmerald,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Text(
                                    text = activeFilter.displayName,
                                    fontSize = 10.sp,
                                    color = Color.White.copy(alpha = 0.80f),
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
}

/**
 * Fast downscaled YUV_420_888 -> RGB converter for real-time 4-corner document tracking & focus sharpness metering.
 * Accounts for [PreviewView.ScaleType.FILL_CENTER] center-cropping so detected normalized corners align 1:1 with the preview screen.
 */
private fun yuvImageProxyToViewportRgbBitmap(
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

        val cropXMin: Float
        val cropXSpan: Float
        val cropYMin: Float
        val cropYSpan: Float
        if (viewAspect < frameAspect) {
            cropXSpan = (viewAspect / frameAspect).coerceIn(0.35f, 1f)
            cropXMin = (1f - cropXSpan) * 0.5f
            cropYMin = 0f
            cropYSpan = 1f
        } else {
            cropXMin = 0f
            cropXSpan = 1f
            cropYSpan = (frameAspect / viewAspect).coerceIn(0.35f, 1f)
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
        val bmp = SilentPerformanceBoosterEngine.acquirePooledBitmap(dstW, dstH)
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

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null

        val rot = image.imageInfo.rotationDegrees
        if (rot == 0) {
            raw
        } else {
            val matrix = Matrix().apply { postRotate(rot.toFloat()) }
            val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (rotated !== raw) raw.recycle()
            rotated
        }
    } catch (_: Exception) {
        null
    }
}
