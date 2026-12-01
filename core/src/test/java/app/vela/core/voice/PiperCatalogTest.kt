package app.vela.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PiperCatalogTest {
    @Test fun `only the Persian Ganji Adabi model is exposed`() {
        assertEquals(listOf("fa_IR-ganji_adabi-medium"), PiperCatalog.ALL.map { it.id })
        assertEquals(1, PiperCatalog.ALL.size)
        assertEquals("fa", PiperCatalog.ALL.single().langCode)
        assertEquals("IR", PiperCatalog.ALL.single().region)
        assertEquals(1, PiperCatalog.ALL.single().numSpeakers)
    }

    @Test fun `byId only resolves the supported model`() {
        assertNotNull(PiperCatalog.byId("fa_IR-ganji_adabi-medium"))
        assertNull(PiperCatalog.byId("en_US-hfc_female-medium"))
        assertNull(PiperCatalog.byId("fr_FR-siwis-medium"))
    }

    @Test fun `download url matches the upstream sherpa asset`() {
        assertEquals(
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-fa_IR-ganji_adabi-medium.tar.bz2",
            PiperCatalog.downloadUrl(VelaPiper.DEFAULT_VOICE_ID),
        )
    }

    @Test fun `Persian is the only supported speech language`() {
        assertTrue(PiperCatalog.hasVoiceFor("fa"))
        assertEquals(false, PiperCatalog.hasVoiceFor("en"))
        assertEquals(listOf("fa"), PiperCatalog.languageCodes())
        assertEquals(VelaPiper.DEFAULT_VOICE_ID, PiperCatalog.defaultFor("en").id)
        assertEquals("فارسی", PiperCatalog.languageLabel("fa"))
    }

    @Test fun `default model is catalogued and recommended`() {
        val voice = PiperCatalog.byId(VelaPiper.DEFAULT_VOICE_ID)
        assertNotNull(voice)
        assertTrue(voice!!.recommended)
    }

    @Test fun `model metadata is valid`() {
        val voice = PiperCatalog.ALL.single()
        assertTrue(voice.sizeMb in 60..80)
        assertEquals(1, voice.numSpeakers)
        assertEquals(false, voice.multiSpeaker)
    }
}
