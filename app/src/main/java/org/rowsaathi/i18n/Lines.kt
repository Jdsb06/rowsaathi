package org.rowsaathi.i18n

import org.rowsaathi.core.Reject
import org.rowsaathi.core.ScanController.RetryReason
import org.rowsaathi.core.ScanController.State

enum class Lang(val tag: String) {
    EN("en"), HI("hi");

    companion object {
        fun fromTag(tag: String?): Lang = if (tag?.lowercase()?.startsWith("hi") == true) HI else EN
    }
}

/** Looks a string up by resource name. Android reads res/values[-hi]; the unit tests read the same XML files. */
fun interface StringSource { fun get(name: String, vararg args: Any): String }

/** What the phone shows and what it says for one event. They differ only in how digits are written. */
data class Utterance(val shown: String, val spoken: String)

/**
 * Every sentence the user sees or hears outside the static layout, in one pure-Kotlin place so the
 * "no platform spoken before a verified read" rule can be unit tested without a device.
 *
 * The platform number can only enter a sentence through [read]; no other function takes it as input.
 */
class Lines(val lang: Lang, private val s: StringSource) {

    /** On-screen digits: "1 2 3 4 5". */
    fun shownDigits(d: String) = d.toCharArray().joinToString(" ")

    /** Spoken digits, one word each ("एक दो तीन" / "one two three"): does not depend on the engine's number rules. */
    fun spokenDigits(d: String) = d.toCharArray().joinToString(" ") { if (it in '0'..'9') s.get("digit_$it") else it.toString() }

    fun readback(digits: String): Utterance =
        Utterance(shownDigits(digits), s.get("train_readback", spokenDigits(digits)))

    /** The aiming cue for a rejected frame, or null if that rejection has no cue. Never contains a number. */
    fun cue(r: Reject?): String? = cueKey(r)?.let { s.get(it) }

    fun scanning(st: State.Scanning, target: String): Utterance {
        cue(st.lastReject)?.takeUnless { st.lastReject == Reject.TARGET_NOT_FOUND }?.let { return Utterance(it, it) }
        if (st.lastReject == Reject.TARGET_NOT_FOUND)
            return Utterance(s.get("looking_for", shownDigits(target)), s.get("looking_for", spokenDigits(target)))
        val t = s.get("reading_frames", st.votes)
        return Utterance(t, t)
    }

    fun checking(): Utterance = s.get("checking_row").let { Utterance(it, it) }

    fun retry(why: RetryReason, target: String): Utterance = when (why) {
        RetryReason.TARGET_NOT_FOUND ->
            Utterance(s.get("retry_not_visible", shownDigits(target)), s.get("retry_not_visible", spokenDigits(target)))
        RetryReason.TARGET_DUPLICATED -> plain("retry_duplicate")
        RetryReason.DISPLAY_CHANGED -> plain("retry_changed")
        RetryReason.FRAMING -> plain("retry_framing")
        else -> plain("retry_unclear")
    }

    /** The only sentence that carries a platform. [time] is shown on screen, never spoken. */
    fun read(train: String, pf: String, time: String): Utterance =
        Utterance(s.get("result", train, pf, time), s.get("spoken_result", spokenDigits(train), spokenDigits(pf)))

    /** What to say for a controller state; null when nothing should be said (Idle). */
    fun forState(st: State, target: String): Utterance? = when (st) {
        State.Idle -> null
        is State.Scanning -> scanning(st, target)
        is State.CheckingStrip -> checking()
        is State.Retry -> retry(st.why, target)
        is State.Read -> read(st.candidate.train, st.candidate.pf, "")
    }

    private fun plain(key: String) = s.get(key).let { Utterance(it, it) }

    companion object {
        /** Mirrors CueGate.cueFor (core/ is not edited): the same rejections have a cue, and only those. */
        fun cueKey(r: Reject?): String? = when (r) {
            Reject.NO_TEXT -> "cue_no_text"
            Reject.HEADERS_MISSING, Reject.HEADERS_MISALIGNED, Reject.HEADERS_DUPLICATED -> "cue_headings"
            Reject.SKEWED -> "cue_level"
            Reject.CLIPPED -> "cue_fit"
            Reject.ROWS_TOO_CLOSE, Reject.TOO_FEW_ROWS -> "cue_zoom_columns"
            Reject.TARGET_NOT_FOUND -> "cue_train_not_found"
            Reject.PF_MISSING -> "cue_pf_unreadable"
            Reject.PF_AMBIGUOUS, Reject.PF_OTHER_ROW -> "cue_rows_hard"
            else -> null
        }

        /** Spoken-voice state, mapped to the on-screen notice key; null when no notice is needed. */
        fun voiceNoticeKey(state: VoiceState, lang: Lang): String? = when (state) {
            VoiceState.STARTING, VoiceState.READY -> null
            VoiceState.NO_ENGINE -> "voice_no_engine"
            VoiceState.NO_VOICE -> if (lang == Lang.HI) "voice_missing_hi" else "voice_missing_en"
        }
    }
}

enum class VoiceState { STARTING, READY, NO_ENGINE, NO_VOICE }
