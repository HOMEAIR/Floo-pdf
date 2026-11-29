package com.example.ui.screens

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Bulletproof, zero-blank-frame, compressed fast-forward video launch splash overlay.
 *
 * Key Android rendering guarantees:
 * 1. TextureView ALWAYS stays at alpha = 1f (never alpha = 0f, which prevents SurfaceTexture creation
 *    on several Android GPUs/compositors).
 * 2. Frame-0 still image (`splash_video_first_frame`) renders ON TOP of TextureView immediately on
 *    Frame 0, then hides instantaneously on the first decoded video frame (`onSurfaceTextureUpdated`),
 *    eliminating any black/blank flash before MediaPlayer draws frame 1.
 * 3. Uses H.264 Constrained Baseline Level 3.1 (540x960, 30fps, 0 B-frames, ~246KB, 2.8s fast-forward)
 *    with FD + Uri fallback for universal hardware/software decode reliability.
 */
@Composable
fun FolioVideoSplashOverlay(
    onFinished: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val overlayAlpha = remember { Animatable(1f) }
    var hasFirstVideoFrame by remember { mutableStateOf(false) }
    var isFinishing by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }

    fun triggerSmoothExit() {
        if (isFinishing) return
        isFinishing = true
        scope.launch {
            overlayAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            )
            onFinished()
        }
    }

    // Watchdog slightly longer than the 2.80s fast-forwarded clip so playback finishes naturally
    LaunchedEffect(Unit) {
        delay(3500L)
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
            .background(Color(0xFFF6FAFF))
    ) {
        // Layer 1: Always-visible TextureView (alpha = 1f so SurfaceTexture attaches immediately)
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = true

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

                    fun startPlayback(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                        runCatching {
                            runCatching { mediaPlayerRef?.release() }
                            runCatching { surfaceRef?.release() }

                            val surface = Surface(surfaceTexture)
                            surfaceRef = surface

                            val mp = MediaPlayer()
                            mediaPlayerRef = mp
                            try {
                                val afd = ctx.resources.openRawResourceFd(R.raw.folio_splash_video)
                                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                afd.close()
                            } catch (_: Throwable) {
                                val uri = Uri.parse("android.resource://${ctx.packageName}/${R.raw.folio_splash_video}")
                                mp.setDataSource(ctx, uri)
                            }

                            mp.setSurface(surface)
                            mp.setVolume(0f, 0f)
                            mp.isLooping = false
                            mp.setOnVideoSizeChangedListener { _, vw, vh ->
                                post { applyCenterCropTransform(width, height, vw, vh) }
                            }
                            mp.setOnInfoListener { _, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                    post { hasFirstVideoFrame = true }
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
                            }
                            mp.setOnCompletionListener {
                                post { triggerSmoothExit() }
                            }
                            mp.setOnErrorListener { _, _, _ ->
                                post { triggerSmoothExit() }
                                true
                            }
                            mp.prepareAsync()
                        }.onFailure {
                            post { triggerSmoothExit() }
                        }
                    }

                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surfaceTexture: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            startPlayback(surfaceTexture, width, height)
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
                            if (!hasFirstVideoFrame) {
                                hasFirstVideoFrame = true
                            }
                        }
                    }
                }
            }
        )

        // Layer 2 (ON TOP): Instant Frame-0 cover that vanishes the millisecond video frame 1 renders
        if (!hasFirstVideoFrame) {
            Image(
                painter = painterResource(id = R.drawable.splash_video_first_frame),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
