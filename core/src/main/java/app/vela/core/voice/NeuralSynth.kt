package app.vela.core.voice

/**
 * The in-process Piper backend used for spoken navigation.
 *
 * Implemented in `:app` (PiperSynth, wrapping sherpa-onnx) because the native runtime cannot live
 * in the `:core` module. VoiceGuide holds this interface and the app wires in the singleton synth.
 * Calls may originate on the main thread; implementations must perform synthesis off-thread.
 */
interface NeuralSynth {
    /** True once the Persian model is loaded and can produce audio. */
    val ready: Boolean
    /** Language code of the loaded model. */
    val voiceLanguage: String? get() = null
    /** True only when this synth can speak the requested language. */
    fun voiceFor(lang: String): Boolean = false
    /** Begin loading the model off the main thread. */
    fun warmUp()
    /** Speak text; invoke onDone once audio finishes or is abandoned. */
    fun speak(text: String, interrupt: Boolean, onDone: () -> Unit)
    /** Prepare text ahead of time when supported. */
    fun prepare(text: String, onDone: () -> Unit = {}) { onDone() }
    /** Stop current and queued speech. */
    fun stop()
    /** Free native model and audio resources. */
    fun release()
}
