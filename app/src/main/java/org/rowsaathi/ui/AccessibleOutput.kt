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

    fun pulseSuccess(view: View) {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)
    }

    fun pulseRefusal(view: View) {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun shutdown() { tts?.stop(); tts?.shutdown(); tts = null }

    companion object {
        fun spellDigits(s: String) = s.toCharArray().joinToString(" ")
    }
}
