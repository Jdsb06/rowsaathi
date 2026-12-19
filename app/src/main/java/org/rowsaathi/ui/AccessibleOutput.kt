package org.rowsaathi.ui

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityManager
import org.rowsaathi.i18n.Lang
import org.rowsaathi.i18n.VoiceState
import java.util.Locale

/**
 * Speech + haptics. Uses only an installed TTS voice that does not require the network; if TalkBack is
 * running, announces through it instead of speaking twice. Haptics respect the system setting.
 */
class AccessibleOutput(
    private val context: Context,
    private val lang: Lang = Lang.EN,
    /** Called on the main thread once the engine has said whether a usable offline voice exists. */
    private val onVoiceState: (VoiceState) -> Unit = {},
) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context, this)
    var speechReady = false
        private set
    var voiceState = VoiceState.STARTING
        private set

    override fun onInit(status: Int) {
        val t = tts ?: return
        voiceState = pickVoice(t, status)
        speechReady = voiceState == VoiceState.READY
        onVoiceState(voiceState)
    }

    /**
     * Picks an installed voice for [lang] that needs no network. There is no fallback to another
     * language: reading Hindi text with an English voice (or the reverse) is worse than silence.
     */
    private fun pickVoice(t: TextToSpeech, status: Int): VoiceState {
        if (status != TextToSpeech.SUCCESS) return VoiceState.NO_ENGINE
        val locale = if (lang == Lang.HI) Locale("hi", "IN") else Locale("en", "IN")
        var r = t.setLanguage(locale)
        if (r < 0 && lang == Lang.EN) r = t.setLanguage(Locale.US)
        if (r < 0) return VoiceState.NO_VOICE
        val local = t.voices.orEmpty().filter {
            !it.isNetworkConnectionRequired && it.locale.language == lang.tag &&
                !it.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
        val chosen = local.firstOrNull { it.locale.country == "IN" } ?: local.firstOrNull() ?: return VoiceState.NO_VOICE
        t.voice = chosen
        t.setSpeechRate(0.9f)
        return VoiceState.READY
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

}
