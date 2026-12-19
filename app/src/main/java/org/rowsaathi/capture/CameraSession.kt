package org.rowsaathi.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.mlkit.vision.common.InputImage
import org.rowsaathi.core.OcrFrame
import org.rowsaathi.ocr.MlKitReader
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Binds Preview + ImageAnalysis (KEEP_ONLY_LATEST) to a lifecycle. At most one OCR call is in flight;
 * frames arriving while busy or within [minIntervalMs] of the last accepted frame are closed without
 * any allocation. Every ImageProxy is closed exactly once.
 */
class CameraSession(
    private val context: Context,
    private val reader: MlKitReader,
    private val minIntervalMs: Long = 200L,
) {
    /** Called on the analysis thread's callback (main thread for ML Kit listeners). */
    fun interface FrameListener {
        /** [upright] is a copy of the analysed pixels, valid only when [wantBitmap] returned true. */
        fun onFrame(frame: OcrFrame, upright: Bitmap?)
    }

    @Volatile var listener: FrameListener? = null
    @Volatile var analysing: Boolean = false
    /** When true, the upright bitmap of each analysed frame is also produced (needed for strip reread). */
    @Volatile var wantBitmap: Boolean = false

    var analysisSize: Size? = null
        private set
    var droppedFrames = 0L
        private set
    var acceptedFrames = 0L
        private set

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val inFlight = AtomicBoolean(false)
    private var lastAcceptedMs = 0L
    private var provider: ProcessCameraProvider? = null
    private var cam: androidx.camera.core.Camera? = null
    private var analysisUse: ImageAnalysis? = null
    @Volatile private var deviceRotation: Int = android.view.Surface.ROTATION_0

    /**
     * The UI is locked to portrait, but a wide board fills far more sensor pixels when the phone is
     * held sideways (1920 px across instead of 1080). Following the physical rotation keeps the
     * analysis frames upright, so OCR and the row geometry see the board the right way up (ADR-019).
     */
    fun setDeviceRotation(surfaceRotation: Int) {
        if (surfaceRotation == deviceRotation) return
        deviceRotation = surfaceRotation
        analysisUse?.targetRotation = surfaceRotation
    }

    /**
     * Digital zoom for small or distant boards. Applies to preview and analysis alike, so OCR gets
     * larger digits. Clamped to what the camera supports. Returns the ratio actually requested.
     */
    fun setZoom(ratio: Float): Float {
        val c = cam ?: return 1f
        val st = c.cameraInfo.zoomState.value
        val r = if (st == null) ratio else ratio.coerceIn(st.minZoomRatio, st.maxZoomRatio)
        c.cameraControl.setZoomRatio(r)
        return r
    }

    fun start(owner: LifecycleOwner, previewView: PreviewView, onError: (Throwable) -> Unit) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val selector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        // Portrait: the upright frame is 1080 px wide, so a wide board keeps about the same digit
                        // size it had at 1280×720 in landscape (ADR-016).
                        ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                    ).build()
                val preview = Preview.Builder().setResolutionSelector(selector).build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(selector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setTargetRotation(deviceRotation)
                    .build()
                analysisUse = analysis
                analysis.setAnalyzer(executor, ::analyse)
                p.unbindAll()
                cam = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (t: Throwable) {
                onError(t)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyse(proxy: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        val media = proxy.image
        if (!analysing || media == null || now - lastAcceptedMs < minIntervalMs || !inFlight.compareAndSet(false, true)) {
            droppedFrames++
            proxy.close()
            return
        }
        lastAcceptedMs = now
        acceptedFrames++
        val rotation = proxy.imageInfo.rotationDegrees
        val upright = rotation % 180 == 0
        val w = if (upright) proxy.width else proxy.height
        val h = if (upright) proxy.height else proxy.width
        analysisSize = Size(w, h)
        val ts = proxy.imageInfo.timestamp
        val bitmap: Bitmap? = if (wantBitmap) uprightBitmap(proxy, rotation) else null
        val input = InputImage.fromMediaImage(media, rotation)
        reader.process(input, w, h, ts) { result ->
            proxy.close()
            inFlight.set(false)
            result.onSuccess { listener?.onFrame(it, bitmap) }
                .onFailure { bitmap?.recycle() }
        }
    }

    private fun uprightBitmap(proxy: ImageProxy, rotation: Int): Bitmap {
        val raw = proxy.toBitmap()
        if (rotation == 0) return raw
        val m = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true).also { raw.recycle() }
    }

    fun stop() {
        analysing = false
        provider?.unbindAll()
    }

    fun shutdown() {
        stop()
        executor.shutdown()
    }
}
