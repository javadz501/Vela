package app.vela.core.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** The only selectable voice engine: Vela's in-process Piper backend. */
data class VoiceEngine(val packageName: String, val label: String)

@Singleton
class VoiceGuide @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    @Volatile private var speechRate = 1.0f
    @Volatile private var volume = 1.0f

    var neural: NeuralSynth? = null
    var langUnavailable: ((String) -> Unit)? = null

    @Volatile
    var working: Boolean? = null
        private set

    @Volatile
    var muted = false
        set(value) {
            field = value
            if (value) stop()
        }

    @Volatile var alertsOnly = false
    var onSpoken: ((String) -> Unit)? = null
    var onMuted: ((String) -> Unit)? = null
    var onPromptAlert: (() -> Unit)? = null
    @Volatile var roadNameLatin: Map<String, String> = emptyMap()
    @Volatile private var openerToken = 0

    fun setVolume(v: Float) { volume = v.coerceIn(0.2f, 3.0f) }
    fun setRate(rate: Float) { speechRate = rate.coerceIn(0.5f, 2.0f) }

    /** Initialize only Vela Piper. The engine id is retained for persisted-settings compatibility. */
    fun init(enginePackage: String? = null) {
        val synth = neural
        working = VelaPiper.isReady(context) && synth != null
        if (synth != null && VelaPiper.isReady(context)) synth.warmUp()
    }

    fun test() = speak(NavStringsRegistry.spoken().voiceTest(), interrupt = true, ignoreMute = true)
    fun reroutingChime() = chime(listOf(659.25 to 140, 440.0 to 190))
    fun fasterRouteChime() = chime(listOf(587.33 to 120, 880.0 to 200))
    fun placeTone(notes: List<Pair<Double, Int>>) = chime(notes)

    fun alertChime() {
        if (alertsOnly) chime(listOf(1046.5 to 110, 1046.5 to 110), ignoreMute = true)
    }

    private fun chime(notes: List<Pair<Double, Int>>, ignoreMute: Boolean = false) {
        if (muted && !ignoreMute) return
        Thread {
            runCatching {
                val sampleRate = 22050
                fun tone(hz: Double, millis: Int): ShortArray {
                    val count = sampleRate * millis / 1000
                    return ShortArray(count) { i ->
                        val fade = minOf(1.0, i / (sampleRate * 0.012), (count - 1 - i) / (sampleRate * 0.012))
                        (kotlin.math.sin(2.0 * Math.PI * hz * i / sampleRate) * 9500 * fade).toInt().toShort()
                    }
                }
                val gap = ShortArray(sampleRate * 30 / 1000)
                val pcm = notes.map { (hz, millis) -> tone(hz, millis) }.reduce { a, b -> a + gap + b }
                val track = android.media.AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        android.media.AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(500)
                track.release()
            }
        }.start()
    }

    private val audioManager: AudioManager? = context.getSystemService()
    private var focusRequest: AudioFocusRequest? = null
    private val focusLock = Any()
    private var activeUtterances = 0
    @Volatile private var focusHeld = false
    private val focusHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val abandonFocusRunnable = Runnable {
        synchronized(focusLock) { if (activeUtterances == 0) abandonFocus() }
    }
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            speechToken += 1
            neural?.stop()
            focusHandler.removeCallbacks(abandonFocusRunnable)
            synchronized(focusLock) {
                activeUtterances = 0
                abandonFocus()
            }
        }
    }

    private fun acquireFocus(): Boolean {
        focusHandler.removeCallbacks(abandonFocusRunnable)
        synchronized(focusLock) {
            activeUtterances += 1
            if (!focusHeld) {
                requestFocus()
                return true
            }
        }
        return false
    }

    private fun afterFocusLead(fresh: Boolean, action: () -> Unit) {
        if (fresh) focusHandler.postDelayed({ action() }, FOCUS_LEAD_MS) else action()
    }

    private fun releaseFocus() {
        synchronized(focusLock) {
            if (activeUtterances > 0) activeUtterances -= 1
            if (activeUtterances == 0) {
                focusHandler.removeCallbacks(abandonFocusRunnable)
                focusHandler.postDelayed(abandonFocusRunnable, FOCUS_HOLD_MS)
            }
        }
    }

    private fun releaseAllFocus() {
        focusHandler.removeCallbacks(abandonFocusRunnable)
        synchronized(focusLock) {
            activeUtterances = 0
            abandonFocus()
        }
    }

    @Volatile private var speechToken = 0

    fun speak(text: String, interrupt: Boolean = false, ignoreMute: Boolean = false) {
        if (muted && !ignoreMute) {
            runCatching { onMuted?.invoke(text) }
            return
        }
        val synth = neural
        if (synth == null || !VelaPiper.isReady(context)) {
            working = false
            langUnavailable?.invoke("fa")
            return
        }
        runCatching { if (android.util.Log.isLoggable("VelaSpeak", android.util.Log.DEBUG)) android.util.Log.d("VelaSpeak", text) }
        runCatching { onSpoken?.invoke(text) }
        runCatching { onPromptAlert?.invoke() }
        if (interrupt) speechToken += 1
        val token = speechToken
        val spoken = NavStringsRegistry.spoken().expandForSpeech(SpokenScript.forVoice(text, "fa", roadNameLatin))
        val fresh = acquireFocus()
        afterFocusLead(fresh) {
            if (token == speechToken) {
                working = true
                synth.speak(spoken, interrupt) { releaseFocus() }
            } else {
                releaseFocus()
            }
        }
    }

    fun prepare(text: String, onDone: () -> Unit = {}) {
        val synth = neural
        if (muted || synth == null || !VelaPiper.isReady(context)) {
            onDone()
            return
        }
        synth.prepare(NavStringsRegistry.spoken().expandForSpeech(SpokenScript.forVoice(text, "fa", roadNameLatin)), onDone)
    }

    /** Delay the opener briefly while local-script road names await their Latin-name lookup. */
    fun speakOpener(text: String) {
        val token = ++openerToken
        val deadline = SystemClock.elapsedRealtime() + OPENER_MAX_WAIT_MS
        fun attempt() {
            if (token != openerToken) return
            val covered = roadNameLatin.keys.any { it.isNotEmpty() && text.contains(it) }
            val ready = covered || !hasForeignRun(text) || SystemClock.elapsedRealtime() >= deadline
            if (ready) speak(text, interrupt = true) else focusHandler.postDelayed({ attempt() }, 200)
        }
        attempt()
    }

    private fun hasForeignRun(text: String): Boolean = text.any {
        Character.isLetter(it) && Character.UnicodeScript.of(it.code) != Character.UnicodeScript.LATIN
    }

    fun stop() {
        openerToken += 1
        speechToken += 1
        neural?.stop()
        releaseAllFocus()
    }

    fun shutdown() = stop()

    private fun requestFocus() {
        val manager = audioManager ?: return
        val request = focusRequest ?: run {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener(focusListener, focusHandler)
                .build()
                .also { focusRequest = it }
        }
        focusHeld = manager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_FAILED
    }

    private fun abandonFocus() {
        focusHeld = false
        val manager = audioManager ?: return
        focusRequest?.let { manager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    private companion object {
        const val FOCUS_HOLD_MS = 1500L
        const val FOCUS_LEAD_MS = 350L
        const val OPENER_MAX_WAIT_MS = 2500L
    }
}
