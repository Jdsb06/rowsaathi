package org.rowsaathi.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import org.rowsaathi.capture.CameraSession
import org.rowsaathi.core.OcrFrame
import org.rowsaathi.databinding.ActivityMainBinding
import org.rowsaathi.ocr.MlKitReader

/**
 * Vertical slice (milestone 1): camera preview → bundled offline OCR → recognised words and boxes on
 * screen, with per-call latency. Matching/verification are layered on in later milestones.
 */
class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private lateinit var reader: MlKitReader
    private lateinit var camera: CameraSession
    private val ocrTimes = ArrayList<Long>()

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else b.permissionPanel.isVisible = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        reader = MlKitReader()
        camera = CameraSession(this, reader)
        camera.listener = CameraSession.FrameListener { frame, bmp -> runOnUiThread { onFrame(frame, bmp) } }

        b.trainInput.doAfterTextChanged { e ->
            val digits = e?.toString().orEmpty()
            b.digitReadback.text = if (digits.isEmpty()) "" else digits.toCharArray().joinToString(" ")
            b.digitReadback.contentDescription = "Train " + digits.toCharArray().joinToString(" ")
        }
        b.scanButton.setOnClickListener { toggleScan() }
        b.grantButton.setOnClickListener { askCamera.launch(Manifest.permission.CAMERA) }

        if (hasCamera()) startCamera() else askCamera.launch(Manifest.permission.CAMERA)
    }

    private fun hasCamera() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun startCamera() {
        b.permissionPanel.isVisible = false
        camera.start(this, b.previewView) { t -> b.statusText.text = "Camera unavailable: ${t.javaClass.simpleName}" }
    }

    private fun toggleScan() {
        camera.analysing = !camera.analysing
        b.scanButton.setText(if (camera.analysing) org.rowsaathi.R.string.stop else org.rowsaathi.R.string.scan)
        if (!camera.analysing) b.overlay.clear()
        b.statusText.text = if (camera.analysing) "Reading…" else ""
    }

    private fun onFrame(frame: OcrFrame, bmp: Bitmap?) {
        bmp?.recycle()
        if (!camera.analysing) return
        ocrTimes += frame.ocrMillis
        val target = b.trainInput.text?.toString().orEmpty()
        val items = frame.tokens.map { BoxOverlay.Item(it.box, target.length == 5 && it.text == target) }
        b.overlay.show(frame.width, frame.height, items)
        val hits = items.count { it.highlight }
        b.statusText.text = when {
            target.length != 5 -> "${frame.tokens.size} words read"
            hits == 1 -> "Train $target found"
            hits > 1 -> "Train $target appears $hits times"
            else -> "Train $target not visible"
        }
        val sorted = ocrTimes.sorted()
        val p50 = sorted[sorted.size / 2]
        b.debugText.text = buildString {
            append("frame ${frame.width}x${frame.height}  ocr ${frame.ocrMillis} ms  p50 $p50 ms  n=${sorted.size}  ")
            append("accepted ${camera.acceptedFrames} dropped ${camera.droppedFrames}\n")
            append(frame.tokens.joinToString(" ") { it.text }.take(400))
        }
    }

    override fun onStop() {
        super.onStop()
        // Privacy: nothing about the scan outlives the foreground session.
        if (camera.analysing) toggleScan()
    }

    override fun onDestroy() {
        camera.shutdown()
        reader.close()
        super.onDestroy()
    }
}
