package app.vela.core.voice

import android.content.Context
import java.io.File

/** Piper VITS model resolver for the single supported Persian navigation voice. */
object VelaPiper {
    const val ENGINE_ID = "vela.piper"
    const val LABEL = "Vela · Ganji Adabi"
    const val DEFAULT_VOICE_ID = "fa_IR-ganji_adabi-medium"
    const val LEGACY_ID = "en_US-libritts_r-medium"
    const val PREF_MODEL = "voice_model"
    private const val PREFS = "vela_settings"

    fun rootDir(context: Context): File = File(context.filesDir, "piper")
    fun modelDirFor(context: Context, id: String): File = File(rootDir(context), id)
    fun onnxName(id: String): String = "$id.onnx"

    fun isVoiceReady(context: Context, id: String): Boolean {
        if (id != DEFAULT_VOICE_ID) return false
        val dir = modelDirFor(context, DEFAULT_VOICE_ID)
        return File(dir, onnxName(DEFAULT_VOICE_ID)).isFile &&
            File(dir, "tokens.txt").isFile &&
            File(dir, "espeak-ng-data").isDirectory
    }

    fun installedVoiceIds(context: Context): List<String> =
        if (isVoiceReady(context, DEFAULT_VOICE_ID)) listOf(DEFAULT_VOICE_ID) else emptyList()

    fun selectedVoicePref(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PREF_MODEL, null)

    fun setSelectedVoiceId(context: Context, id: String) {
        if (id == DEFAULT_VOICE_ID) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(PREF_MODEL, id).apply()
        }
    }

    fun clearSelectedVoice(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(PREF_MODEL).apply()
    }

    fun effectiveVoiceId(context: Context): String? =
        DEFAULT_VOICE_ID.takeIf { isVoiceReady(context, it) }

    fun selectedVoiceId(context: Context): String? = effectiveVoiceId(context)

    fun resolved(context: Context): Resolved? {
        val id = effectiveVoiceId(context) ?: return null
        val dir = modelDirFor(context, id)
        return Resolved(id, File(dir, onnxName(id)).path, File(dir, "tokens.txt").path, File(dir, "espeak-ng-data").path)
    }

    data class Resolved(val voiceId: String, val model: String, val tokens: String, val dataDir: String)

    fun isReady(context: Context): Boolean = isVoiceReady(context, DEFAULT_VOICE_ID)
    fun speakerKey(id: String): String = "voice_speaker_$id"
}
