package app.vela.core.voice

enum class VoiceQuality { LOW, MEDIUM, HIGH }
enum class VoiceGender { FEMALE, MALE, NEUTRAL, MULTI }

data class PiperVoice(
    val id: String,
    val displayName: String,
    val gender: VoiceGender,
    val quality: VoiceQuality,
    val sizeMb: Int,
    val numSpeakers: Int,
    val note: String? = null,
    val recommended: Boolean = false,
    val novelty: Boolean = false,
) {
    val sizeBytes: Long get() = sizeMb * 1_000_000L
    val multiSpeaker: Boolean get() = numSpeakers > 1
    val langCode: String get() = id.substringBefore('_')
    val region: String get() = id.substringBefore('-').substringAfter('_', "")
}

/** The sole supported navigation voice: upstream Piper Persian (Iran), Ganji Adabi medium. */
object PiperCatalog {
    private const val BASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/"

    fun downloadUrl(id: String): String = "${BASE}vits-piper-$id.tar.bz2"
    fun languageLabel(langCode: String): String = if (langCode == "fa") "فارسی" else langCode.uppercase()
    fun defaultFor(langCode: String): PiperVoice = ALL.single()

    val ALL: List<PiperVoice> = listOf(
        PiperVoice(
            id = "fa_IR-ganji_adabi-medium",
            displayName = "Ganji Adabi",
            gender = VoiceGender.NEUTRAL,
            quality = VoiceQuality.MEDIUM,
            sizeMb = 67,
            numSpeakers = 1,
            note = "صدای فارسی روشن",
            recommended = true,
        ),
    )

    fun byId(id: String): PiperVoice? = ALL.firstOrNull { it.id == id }
    fun hasVoiceFor(langCode: String): Boolean = langCode == "fa"
    fun languageCodes(): List<String> = listOf("fa")
}
