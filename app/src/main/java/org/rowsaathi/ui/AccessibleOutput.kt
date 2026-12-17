package org.rowsaathi.ui

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import java.util.Locale

/**
 * Speech + haptics. Uses only an installed TTS voice that does not require the network; if TalkBack is
 * running, announces through it instead of speaking twice. Haptics respect the system setting.
 */
class AccessibleOutput(private val context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context, this)
    var speechReady = false
        private set
    var speechStatus = "Voice starting…"
        private set

    override fun onInit(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS) { speechStatus = "No speech engine; results are shown as text."; return }
        val r = t.setLanguage(Locale("en", "IN")).let { if (it < 0) t.setLanguage(Locale.US) else it }
        if (r < 0) { speechStatus = "No English voice installed; results are shown as text."; return }
        val local = t.voices?.filter { !it.isNetworkConnectionRequired && it.locale.language == "en" }.orEmpty()
        val chosen = local.firstOrNull { it.locale.country == "IN" } ?: local.firstOrNull()
        if (chosen == null) { speechStatus = "No offline voice; results are shown as text."; return }
        t.voice = chosen
        t.setSpeechRate(0.9f)
        speechReady = true
        speechStatus = "Offline voice ready"
    }

    private fun talkBackOn(): Boolean =
        (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager).isTouchExplorationEnabled

    fun say(view: View, text: String) {
        if (talkBackOn()) { view.announceForAccessibility(text); return }
        if (speechReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "rowsaathi")
    }

    fun stop() { tts?.stop() }

    /**
     * Distinct vibration patterns so the outcome can be felt without sound or sight:
     * FOUND = two long pulses, UNCLEAR = three short pulses, NOT_VISIBLE = one short pulse.
     * Falls back to standard haptic feedback if the device has no vibrator.
     */
    enum class Feel(val pattern: LongArray) {
        FOUND(longArrayOf(0, 400, 200, 400)),
        UNCLEAR(longArrayOf(0, 120, 120, 120, 120, 120)),
        NOT_VISIBLE(longArrayOf(0, 150)),
    }

    private val vibrator: android.os.Vibrator? =
        if (Build.VERSION.SDK_INT >= 31) (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)?.defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator)

    fun feel(view: View, f: Feel) {
        val v = vibrator
        if (v != null && v.hasVibrator()) v.vibrate(android.os.VibrationEffect.createWaveform(f.pattern, -1))
        else view.performHapticFeedback(if (f == Feel.FOUND) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun pulseSuccess(view: View) = feel(view, Feel.FOUND)
    fun pulseRefusal(view: View) = feel(view, Feel.UNCLEAR)

    fun shutdown() { tts?.stop(); tts?.shutdown(); tts = null }

    companion object {
        fun spellDigits(s: String) = s.toCharArray().joinToString(" ")
    }
}
