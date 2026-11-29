package com.example.ui.screens

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Ultra-smooth, silent, fast-forwarded video splash overlay.
 * Renders frame 0 instantly via splash_video_first_frame behind the TextureView
 * so there is zero blank flash between native window launch and video playback,
 * then cross-fades cleanly into the live app once the fast-forwarded animation completes.
 */
@Composable
fun FolioVideoSplashOverlay(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val overlayAlpha = remember { Animatable(1f) }
    var isVideoRendering by remember { mutableStateOf(false) }
    var isFinishing by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }

    fun triggerSmoothExit() {
        if (isFinishing) return
        isFinishing = true
        scope.launch {
            overlayAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            )
            onFinished()
        }
    }

    // Safety watchdog so splash never lingers if a hardware decoder fails
    LaunchedEffect(Unit) {
        delay(3600L)
        triggerSmoothExit()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayerRef?.stop() }
            runCatching { mediaPlayerRef?.release() }
            mediaPlayerRef = null
            runCatching { surfaceRef?.release() }
            surfaceRef = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = overlayAlpha.value }
            .background(Color(0xFF040818))
    ) {
        // Instant Frame-0 still underneath so there is zero black flash while MediaPlayer prepares
        Image(
            painter = painterResource(id = R.drawable.splash_video_first_frame),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (isVideoRendering) 1f else 0f },
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false

                    fun applyCenterCropTransform(
                        viewWidth: Int,
                        viewHeight: Int,
                        videoWidth: Int,
                        videoHeight: Int
                    ) {
                        if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
                        val viewRatio = viewWidth.toFloat() / viewHeight.toFloat()
                        val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
                        val scaleX: Float
                        val scaleY: Float
                        if (videoRatio > viewRatio) {
                            scaleX = videoRatio / viewRatio
                            scaleY = 1f
                        } else {
                            scaleX = 1f
                            scaleY = viewRatio / videoRatio
                        }
                        val matrix = Matrix()
                        matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
                        setTransform(matrix)
                    }

                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            runCatching {
                                val surface = Surface(surfaceTexture)
                                surfaceRef = surface
                                val mp = MediaPlayer()
                                mediaPlayerRef = mp
                                val afd = context.resources.openRawResourceFd(R.raw.folio_splash_video)
                                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                afd.close()
                                mp.setSurface(surface)
                                mp.setVolume(0f, 0f)
                                mp.isLooping = false
                                mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                    post { applyCenterCropTransform(width, height, vw, vh) }
                                }
                                mp.setOnInfoListener { _, what, _ ->
                                    if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                        isVideoRendering = true
                                    }
                                    false
                                }
                                mp.setOnPreparedListener { player ->
                                    post {
                                        applyCenterCropTransform(
                                            width,
                                            height,
                                            player.videoWidth,
                                            player.videoHeight
                                        )
                                    }
                                    player.start()
                                    // Fallback reveal in case OEM decoder skips VIDEO_RENDERING_START
                                    postDelayed({ isVideoRendering = true }, 70L)
                                }
                                mp.setOnCompletionListener {
                                    triggerSmoothExit()
                                }
                                mp.setOnErrorListener { _, _, _ ->
                                    triggerSmoothExit()
                                    true
                                }
                                mp.prepareAsync()
                            }.onFailure {
                                triggerSmoothExit()
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            val mp = mediaPlayerRef ?: return
                            applyCenterCropTransform(width, height, mp.videoWidth, mp.videoHeight)
                        }

                        override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                            runCatching { mediaPlayerRef?.stop() }
                            runCatching { mediaPlayerRef?.release() }
                            mediaPlayerRef = null
                            runCatching { surfaceRef?.release() }
                            surfaceRef = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) {
                            if (!isVideoRendering) {
                                isVideoRendering = true
                            }
                        }
                    }
                }
            }
        )
    }
}
