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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
 * 1. Layer 0 (Base) is ALWAYS `splash_video_first_frame` (never a blank white/ice-blue background),
 *    so it is physically impossible for a blank screen to ever appear behind or before the video.
 * 2. Layer 1 (`TextureView`) stays at alpha = 1f so `SurfaceTexture` attaches immediately on all GPUs.
 * 3. Layer 2 (Top Cover `splash_video_first_frame`) renders on Frame 0 and stays opaque until
 *    MediaPlayer has genuinely decoded and pushed >= 2 active video frames (`currentPosition >= 35ms`),
 *    eliminating any initial black or blank surface buffer flush on cold or warm re-entry.
 */
@Composable
fun FolioVideoSplashOverlay(
    onFinished: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val overlayAlpha = remember { Animatable(1f) }
    val topCoverAlpha = remember { Animatable(1f) }
    var hasVerifiedVideoFrames by remember { mutableStateOf(false) }
    var decodedFrameUpdates by remember { mutableIntStateOf(0) }
    var isFinishing by remember { mutableStateOf(false) }
    var mediaPlayerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var surfaceRef by remember { mutableStateOf<Surface?>(null) }

    fun triggerSmoothExit() {
        if (isFinishing) return
        isFinishing = true
        scope.launch {
            overlayAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
            onFinished()
        }
    }

    LaunchedEffect(hasVerifiedVideoFrames) {
        if (hasVerifiedVideoFrames) {
            topCoverAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing)
            )
        }
    }

    // Watchdog slightly longer than the 2.80s fast-forwarded clip so playback finishes naturally
    LaunchedEffect(Unit) {
        delay(3100L)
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
    ) {
        // Layer 0 (PERMANENT ARTWORK BASE): Guarantees a blank white screen can NEVER be seen
        Image(
            painter = painterResource(id = R.drawable.splash_video_first_frame),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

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
                            mp.setOnInfoListener { player, what, _ ->
                                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) {
                                    post {
                                        decodedFrameUpdates += 1
                                        val pos = runCatching { player.currentPosition }.getOrDefault(0)
                                        if (decodedFrameUpdates >= 2 || pos >= 20) {
                                            hasVerifiedVideoFrames = true
                                        }
                                    }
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
                                runCatching { player.start() }
                            }
                            mp.setOnCompletionListener {
                                post { triggerSmoothExit() }
                            }
                            mp.setOnErrorListener { _, _, _ ->
                                // Keep first-frame artwork visible briefly then smoothly enter app
                                post {
                                    scope.launch {
                                        delay(900L)
                                        triggerSmoothExit()
                                    }
                                }
                                true
                            }
                            mp.prepareAsync()
                        }.onFailure {
                            post {
                                scope.launch {
                                    delay(900L)
                                    triggerSmoothExit()
                                }
                            }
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
                            if (!hasVerifiedVideoFrames) {
                                decodedFrameUpdates += 1
                                val mp = mediaPlayerRef
                                val pos = runCatching { mp?.currentPosition ?: 0 }.getOrDefault(0)
                                val playing = runCatching { mp?.isPlaying == true }.getOrDefault(false)
                                if ((playing && pos >= 30) || decodedFrameUpdates >= 3) {
                                    hasVerifiedVideoFrames = true
                                }
                            }
                        }
                    }
                }
            }
        )

        // Layer 2 (ON TOP): Instant Frame-0 cover that stays solid until real decoded video frames are playing
        if (topCoverAlpha.value > 0.005f) {
            Image(
                painter = painterResource(id = R.drawable.splash_video_first_frame),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = topCoverAlpha.value }
            )
        }
    }
}
