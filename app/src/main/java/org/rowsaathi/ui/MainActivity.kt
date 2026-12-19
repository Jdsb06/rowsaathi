package org.rowsaathi.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.rowsaathi.R
import org.rowsaathi.capture.CameraSession
import org.rowsaathi.core.OcrFrame
import org.rowsaathi.core.ScanController
import org.rowsaathi.core.ScanController.RetryReason
import org.rowsaathi.core.ScanController.State
import org.rowsaathi.databinding.ActivityMainBinding
import org.rowsaathi.i18n.AppLanguage
import org.rowsaathi.i18n.Lang
import org.rowsaathi.i18n.Lines
import org.rowsaathi.i18n.ResSource
import org.rowsaathi.i18n.VoiceState
import org.rowsaathi.ocr.MlKitReader
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private lateinit var reader: MlKitReader
    private lateinit var camera: CameraSession
    private lateinit var out: AccessibleOutput
    private lateinit var lang: Lang
    private lateinit var lines: Lines
    private val scan by lazy { ScanController(led = org.rowsaathi.core.LedBoard(org.rowsaathi.core.LedNet(assets.open("lednet.bin")))) }
    /** One worker, so frames are decided in order and off the UI thread. */
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var lastDecideMs = 0L
    private val main = Handler(Looper.getMainLooper())

    private var gen = 0
    private var tapNanos = 0L
    private var lastBitmap: Bitmap? = null
    private var stripBitmap: Bitmap? = null
    private val cues = org.rowsaathi.core.CueGate(repeats = 3)
    private val ocrTimes = ArrayList<Long>()
    private var lastStripMs = 0L
    private var zoomed = false

    private val askCamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else b.permissionPanel.isVisible = true
    }

    private val ticker = object : Runnable {
        override fun run() {
            val before = scan.state
            val after = scan.onTick(SystemClock.elapsedRealtimeNanos())
            if (after != before) render(after)
            if (after is State.Scanning || after is State.CheckingStrip) main.postDelayed(this, 100)
        }
    }
    private val expire = Runnable {
        if (scan.state is State.Read) { scan.cancel(); clearResult(); b.statusText.text = getString(R.string.expired) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        // Edge-to-edge (targetSdk 36): pad for the status/navigation bars and the keyboard ourselves.
        // While the keyboard is up, the camera pane steps aside so the train number being typed stays
        // in view above the keyboard.
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(b.root) { v, insets ->
            val bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime())
            val typing = insets.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, maxOf(ime.bottom, bars.bottom))
            b.cameraPane.isVisible = !typing
            insets
        }
        lang = AppLanguage.current(this)
        lines = Lines(lang, ResSource(this))
        setUpLanguageSwitch()
        adaptToFontScale()
        reader = MlKitReader()
        out = AccessibleOutput(this, lang) { showVoiceNotice(it) }
        camera = CameraSession(this, reader)
        camera.listener = CameraSession.FrameListener { frame, bmp ->
            val g = gen; val target = scan.target
            if (worker.isShutdown) bmp?.recycle() else worker.execute {
                val t0 = SystemClock.elapsedRealtime()
                val r = scan.evaluate(frame, target, bmp?.let { org.rowsaathi.ocr.grayOf(it) })
                val ms = SystemClock.elapsedRealtime() - t0
                runOnUiThread { lastDecideMs = ms; onFrame(frame, bmp, g, r) }
            }
        }

        b.trainInput.doAfterTextChanged { e ->
            val digits = e?.toString().orEmpty()
            val rb = lines.readback(digits)
            b.digitReadback.text = if (digits.isEmpty()) "" else rb.shown
            b.digitReadback.contentDescription = if (digits.isEmpty()) null else rb.spoken
            // Editing the target invalidates any scan or result immediately.
            if (scan.state !is State.Idle) { stopScan(); clearResult(); b.statusText.text = "" }
        }
        b.scanButton.setOnClickListener { if (scan.state is State.Scanning || scan.state is State.CheckingStrip) cancelScan() else startScan() }
        b.grantButton.setOnClickListener { askCamera.launch(Manifest.permission.CAMERA) }
        b.zoomButton.setOnClickListener {
            zoomed = !zoomed
            val r = camera.setZoom(if (zoomed) 2f else 1f)
            b.zoomButton.text = getString(if (zoomed) R.string.zoom_out else R.string.zoom_in)
            b.zoomButton.announceForAccessibility(getString(R.string.zoom_now, "%.1f".format(r)))
            // A zoom change moves every box: start the scan over rather than mixing frames.
            if (scan.state !is State.Idle && scan.state !is State.Read && scan.state !is State.Retry) startScan()
        }
        b.resultCard.setOnClickListener { b.resultCard.isVisible = false }
        b.repeatButton.setOnClickListener { (scan.state as? State.Read)?.let { out.say(b.statusText, spoken(it)) } }

        if (hasCamera()) startCamera() else askCamera.launch(Manifest.permission.CAMERA)
    }

    private fun hasCamera() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun startCamera() {
        zoomed = false; b.zoomButton.text = getString(R.string.zoom_in)  // a fresh binding starts at 1×
        b.permissionPanel.isVisible = false
        camera.start(this, b.previewView) { t -> b.statusText.text = getString(R.string.camera_unavailable, t.javaClass.simpleName) }
    }

    private fun startScan() {
        val target = b.trainInput.text?.toString().orEmpty()
        if (target.length != 5) { b.statusText.text = getString(R.string.need_five_digits); out.say(b.statusText, b.statusText.text.toString()); return }
        if (!hasCamera()) { askCamera.launch(Manifest.permission.CAMERA); return }
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(b.trainInput.windowToken, 0)
        clearResult()
        out.stop()
        tapNanos = SystemClock.elapsedRealtimeNanos()
        gen = scan.start(target, tapNanos)
        cues.reset()
        camera.wantBitmap = true
        camera.analysing = true
        main.removeCallbacks(ticker); main.post(ticker)
        render(scan.state)
    }

    private fun cancelScan() { stopScan(); clearResult(); b.statusText.text = getString(R.string.stopped) }

    private fun stopScan() {
        camera.analysing = false
        camera.wantBitmap = false
        scan.cancel()
        main.removeCallbacks(ticker)
        main.removeCallbacks(expire)
        out.stop()
        lastBitmap?.recycle(); lastBitmap = null
    }

    private fun clearResult() {
        b.stripImage.setImageDrawable(null); b.stripImage.isVisible = false
        stripBitmap?.recycle(); stripBitmap = null
        b.repeatButton.isVisible = false
        b.overlay.clear()
        b.resultCard.isVisible = false; b.resultStrip.setImageDrawable(null)
    }

    /** Shows the big answer card; [big] is the platform number, or "Scan again" for a refusal. */
    private fun showCard(label: String, big: String, sub: String, ok: Boolean, spokenText: String) {
        b.resultLabel.text = label
        b.resultBig.text = big
        b.resultBig.setTextColor(getColor(if (ok) R.color.mint else R.color.amber))
        b.resultSub.text = sub
        b.resultCard.contentDescription = spokenText
        b.resultCard.isVisible = true
        b.resultCard.accessibilityLiveRegion = android.view.View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE
    }

    private fun onFrame(frame: OcrFrame, bmp: Bitmap?, g: Int, r: org.rowsaathi.core.MatchResult) {
        if (g != gen || scan.state !is State.Scanning) { bmp?.recycle(); return }
        ocrTimes += frame.ocrMillis
        lastBitmap?.recycle(); lastBitmap = bmp
        val st = scan.onFrame(g, frame, r)
        // LED boards: the row is already verified; cut its picture for the answer card.
        (st as? State.Read)?.candidate?.ledBand?.let { band -> bmp?.let { stripBitmap = org.rowsaathi.ocr.StripImage.cut(it, band) } }
        // CueGate (core/) decides *when* to speak; the words come from the language layer.
        if (st is State.Scanning) cues.offer(st.lastReject, SystemClock.elapsedRealtimeNanos())?.let {
            lines.cue(st.lastReject)?.let { cue -> out.say(b.statusText, cue) }
        }
        val target = scan.target
        val cand = (st as? State.CheckingStrip)?.candidate
        b.overlay.show(frame.width, frame.height, frame.tokens.map {
            BoxOverlay.Item(it.box, it.text == target && (cand == null || it.box == cand.trainBox) || (cand != null && it.box == cand.pfBox))
        })
        if (st is State.CheckingStrip) runStrip(st, frame) else render(st)
        updateDebug(frame)
    }

    private fun runStrip(st: State.CheckingStrip, frame: OcrFrame) {
        camera.analysing = false
        render(st)
        val src = lastBitmap
        val myGen = gen
        if (src == null || src.width != frame.width || src.height != frame.height) { render(scan.onStripFailed(myGen)); return }
        val s = st.strip
        val crop = org.rowsaathi.ocr.StripImage.cut(src, s)
        lastBitmap = null; src.recycle() // the source frame is released as soon as the strip is copied
        val t0 = SystemClock.elapsedRealtime()
        lifecycleScope.launch {
            val result = runCatching { reader.read(crop) }
            lastStripMs = SystemClock.elapsedRealtime() - t0
            val now = SystemClock.elapsedRealtimeNanos()
            val next = result.fold({ scan.onStrip(myGen, it, now) }, { scan.onStripFailed(myGen) })
            if (myGen != gen || next !is State.Read) crop.recycle() else { stripBitmap = crop }
            if (myGen == gen) render(next)
        }
    }

    private fun spoken(r: State.Read) = lines.read(r.candidate.train, r.candidate.pf, "").spoken

    private fun setUpLanguageSwitch() {
        b.languageGroup.check(if (lang == Lang.HI) R.id.langHindi else R.id.langEnglish)
        b.languageGroup.addOnButtonCheckedListener { _, id, checked ->
            val picked = if (id == R.id.langHindi) Lang.HI else Lang.EN
            if (checked && picked != lang) AppLanguage.set(picked)
        }
    }

    /** Large system fonts: give the controls more of the screen and let them scroll; nothing is clipped. */
    private fun adaptToFontScale() {
        if (resources.configuration.fontScale < 1.3f) return
        (b.cameraPane.layoutParams as android.widget.LinearLayout.LayoutParams).weight = 0.34f
        (b.controlScroll.layoutParams as android.widget.LinearLayout.LayoutParams).weight = 0.66f
    }

    private fun showVoiceNotice(state: VoiceState) {
        val key = Lines.voiceNoticeKey(state, lang)
        b.voiceNotice.isVisible = key != null
        b.voiceNotice.text = key?.let { ResSource(this).get(it) }.orEmpty()
    }

    private fun render(st: State) {
        when (st) {
            State.Idle -> b.scanButton.setText(R.string.scan)
            is State.Scanning -> {
                b.scanButton.setText(R.string.stop)
                b.statusText.text = lines.scanning(st, scan.target).shown
            }
            is State.CheckingStrip -> b.statusText.text = lines.checking().shown
            is State.Read -> {
                stopAnalysisOnly()
                b.scanButton.setText(R.string.scan_again)
                val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
                b.statusText.text = lines.read(st.candidate.train, st.candidate.pf, time).shown
                b.stripImage.setImageBitmap(stripBitmap); b.stripImage.isVisible = stripBitmap != null
                b.stripImage.contentDescription = getString(R.string.strip_desc, st.candidate.train, st.candidate.pf)
                b.repeatButton.isVisible = true
                b.stripImage.isVisible = false
                b.resultStrip.setImageBitmap(stripBitmap); b.resultStrip.isVisible = stripBitmap != null
                showCard(getString(R.string.card_platform_label, st.candidate.train), st.candidate.pf,
                    getString(R.string.card_sub, time), true, spoken(st))
                out.pulseSuccess(b.statusText)
                out.say(b.statusText, spoken(st))
                main.removeCallbacks(expire); main.postDelayed(expire, 30_000)
                metric("read")
            }
            is State.Retry -> {
                stopAnalysisOnly()
                b.scanButton.setText(R.string.scan_again)
                val say = lines.retry(st.why, scan.target)
                b.statusText.text = say.shown
                showCard(say.shown, getString(R.string.card_refuse_big),
                    getString(R.string.card_refuse_sub), false, say.spoken)
                out.feel(b.statusText, if (st.why == RetryReason.TARGET_NOT_FOUND || st.why == RetryReason.FRAMING)
                    AccessibleOutput.Feel.NOT_VISIBLE else AccessibleOutput.Feel.UNCLEAR)
                out.say(b.statusText, say.spoken)
                metric("retry:${st.why}")
            }
        }
    }

    private fun stopAnalysisOnly() {
        camera.analysing = false; camera.wantBitmap = false
        main.removeCallbacks(ticker)
        lastBitmap?.recycle(); lastBitmap = null
    }

    private var lastOutcome = ""
    private fun metric(outcome: String) {
        val ms = (SystemClock.elapsedRealtimeNanos() - tapNanos) / 1_000_000
        lastOutcome = "$outcome tap→result ${ms} ms frames ${scan.framesSeen} matched ${scan.framesMatched} strip ${lastStripMs} ms decide ${lastDecideMs} ms"
        val pf = (scan.state as? State.Read)?.candidate?.let { " answer=${it.train}/${it.pf}" } ?: ""
        val why = (if (outcome.contains("STRIP_UNSAFE")) " why=${scan.lastStripWhy}" else "") +
            (if (scan.rejectCounts.isNotEmpty()) " rejects=" + scan.rejectCounts.entries.joinToString(",") { "${it.key}:${it.value}" } else "")
        android.util.Log.i("RowSaathiMetrics", lastOutcome + pf + why)
        if (outcome.startsWith("retry")) scan.lastRejectedFrame?.let { f ->
            android.util.Log.d("RowSaathiTokens", f.tokens.joinToString(" | ") { "${it.text}@${it.box.left.toInt()},${it.box.top.toInt()},${it.box.right.toInt()},${it.box.bottom.toInt()}" })
        }
        b.debugText.text = lastOutcome
    }

    private fun updateDebug(frame: OcrFrame) {
        val sorted = ocrTimes.sorted()
        b.debugText.text = "ocr ${frame.ocrMillis} ms  p50 ${sorted[sorted.size / 2]} ms  n=${sorted.size}  " +
            "accepted ${camera.acceptedFrames} dropped ${camera.droppedFrames}  ${frame.width}x${frame.height}\n$lastOutcome"
    }

    // Keep the screen awake while the app is in front: a user aiming at a board should not lose the
    // preview to the lock screen mid-scan. Released automatically when the activity leaves the screen.
    private val tilt by lazy {
        object : android.view.OrientationEventListener(this) {
            override fun onOrientationChanged(deg: Int) {
                if (deg == ORIENTATION_UNKNOWN) return
                camera.setDeviceRotation(when (deg) {
                    in 45 until 135 -> android.view.Surface.ROTATION_270
                    in 135 until 225 -> android.view.Surface.ROTATION_180
                    in 225 until 315 -> android.view.Surface.ROTATION_90
                    else -> android.view.Surface.ROTATION_0
                })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (tilt.canDetectOrientation()) tilt.enable()
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onPause() {
        tilt.disable()
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // Privacy: nothing about a scan outlives the foreground session.
        stopScan(); clearResult(); b.statusText.text = ""
    }

    override fun onDestroy() {
        camera.shutdown(); worker.shutdown(); reader.close(); out.shutdown()
        super.onDestroy()
    }
}
