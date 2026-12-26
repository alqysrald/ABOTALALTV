package com.example.server

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class ScreenBroadcastState(
    val isCapturing: Boolean = false,
    val isPaused: Boolean = false,
    val fpsTarget: Int = 10,
    val jpegQuality: Int = 72,
    val maxWidth: Int = 960,
    val frameCount: Long = 0L,
    val frameSizeBytes: Int = 0,
    val lastError: String? = null
)

class ScreenBroadcastManager(private val context: Context) {
    private val _state = MutableStateFlow(ScreenBroadcastState())
    val state: StateFlow<ScreenBroadcastState> = _state.asStateFlow()

    private val _latestFrame = MutableStateFlow<ByteArray?>(null)
    val latestFrame: StateFlow<ByteArray?> = _latestFrame.asStateFlow()

    private val frameSequence = AtomicLong(0L)
    val currentFrameSeq: Long get() = frameSequence.get()

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private val capturing = AtomicBoolean(false)
    private var lastFrameTimestampMs = 0L

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopCapture()
        }
    }

    fun updateSettings(fps: Int, quality: Int, maxWidth: Int) {
        _state.value = _state.value.copy(
            fpsTarget = fps.coerceIn(2, 24),
            jpegQuality = quality.coerceIn(35, 95),
            maxWidth = maxWidth.coerceIn(480, 1280)
        )
    }

    fun setPaused(paused: Boolean) {
        _state.value = _state.value.copy(isPaused = paused)
    }

    @SuppressLint("WrongConstant")
    fun startCapture(
        resultCode: Int,
        resultData: Intent,
        fps: Int = 10,
        quality: Int = 72,
        maxWidth: Int = 960
    ): Boolean {
        stopCapture()
        updateSettings(fps, quality, maxWidth)
        return try {
            val manager = context.getSystemService(MediaProjectionManager::class.java)
                ?: return fail("خدمة مشاركة الشاشة غير متاحة على هذا الجهاز")
            val projection = manager.getMediaProjection(resultCode, resultData)
                ?: return fail("تم رفض إذن مشاركة الشاشة")

            val thread = HandlerThread("AbotalalScreenCapture").apply { start() }
            val handler = Handler(thread.looper)
            captureThread = thread
            captureHandler = handler
            mediaProjection = projection
            projection.registerCallback(projectionCallback, handler)

            val displayManager = context.getSystemService(DisplayManager::class.java)
            val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            display?.getRealMetrics(metrics)
            val srcW = metrics.widthPixels.coerceAtLeast(720)
            val srcH = metrics.heightPixels.coerceAtLeast(1280)
            val density = metrics.densityDpi.coerceAtLeast(160)

            val targetW = _state.value.maxWidth.coerceAtMost(srcW)
            val scale = targetW.toFloat() / srcW.toFloat()
            val targetH = (srcH * scale).toInt().coerceAtLeast(360) and 0xFFFE.inv() + 2 // even

            val reader = ImageReader.newInstance(
                targetW.coerceAtLeast(320),
                targetH.coerceAtLeast(240),
                PixelFormat.RGBA_8888,
                2
            )
            imageReader = reader
            reader.setOnImageAvailableListener({ ir ->
                processImageFrame(ir)
            }, handler)

            virtualDisplay = projection.createVirtualDisplay(
                "ABOTALAL_TV_STUDIO",
                targetW.coerceAtLeast(320),
                targetH.coerceAtLeast(240),
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                handler
            )
            capturing.set(true)
            _state.value = _state.value.copy(
                isCapturing = true,
                isPaused = false,
                frameCount = 0L,
                lastError = null
            )
            true
        } catch (e: Exception) {
            stopCapture()
            fail(e.localizedMessage ?: "تعذر بدء بث الشاشة")
        }
    }

    private fun processImageFrame(reader: ImageReader) {
        val image = try {
            reader.acquireLatestImage()
        } catch (_: Exception) {
            null
        } ?: return

        try {
            if (!capturing.get() || _state.value.isPaused) return
            val now = System.currentTimeMillis()
            val minIntervalMs = (1000L / _state.value.fpsTarget.coerceIn(2, 24)).coerceAtLeast(40L)
            if (now - lastFrameTimestampMs < minIntervalMs) return
            lastFrameTimestampMs = now

            val plane = image.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * image.width
            val bitmapWidth = image.width + rowPadding / pixelStride

            val fullBitmap = Bitmap.createBitmap(bitmapWidth, image.height, Bitmap.Config.ARGB_8888)
            fullBitmap.copyPixelsFromBuffer(buffer)
            val cropped = if (bitmapWidth != image.width) {
                Bitmap.createBitmap(fullBitmap, 0, 0, image.width, image.height).also {
                    fullBitmap.recycle()
                }
            } else {
                fullBitmap
            }

            val baos = ByteArrayOutputStream(64 * 1024)
            cropped.compress(Bitmap.CompressFormat.JPEG, _state.value.jpegQuality.coerceIn(35, 95), baos)
            cropped.recycle()

            val bytes = baos.toByteArray()
            _latestFrame.value = bytes
            val seq = frameSequence.incrementAndGet()
            _state.value = _state.value.copy(
                frameCount = seq,
                frameSizeBytes = bytes.size
            )
        } catch (_: Exception) {
            // Skip corrupted frame silently
        } finally {
            runCatching { image.close() }
        }
    }

    fun stopCapture() {
        capturing.set(false)
        runCatching { imageReader?.setOnImageAvailableListener(null, null) }
        runCatching { virtualDisplay?.release() }
        runCatching { imageReader?.close() }
        runCatching { mediaProjection?.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection?.stop() }
        runCatching { captureThread?.quitSafely() }
        virtualDisplay = null
        imageReader = null
        mediaProjection = null
        captureHandler = null
        captureThread = null
        _state.value = _state.value.copy(
            isCapturing = false,
            isPaused = false
        )
    }

    private fun fail(message: String): Boolean {
        _state.value = _state.value.copy(
            isCapturing = false,
            isPaused = false,
            lastError = message
        )
        return false
    }
}
