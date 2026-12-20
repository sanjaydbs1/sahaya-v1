package com.example.sahaya

import com.example.sahaya.ui.confirm.CallPromptBuilder
import com.example.sahaya.ui.confirm.PromptLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CallPromptBuilderTest {

    @Test
    fun buildsEnglishPromptAndEmergencyVariant() {
        assertEquals("Call Amma?", CallPromptBuilder.buildCallPrompt("Amma", PromptLanguage.EN))
        assertEquals(
            "Emergency call to Appa?",
            CallPromptBuilder.buildCallPrompt("Appa", PromptLanguage.EN, isEmergency = true)
        )
    }

    @Test
    fun buildsKannadaPrompt() {
        val prompt = CallPromptBuilder.buildCallPrompt("ಅಮ್ಮ", PromptLanguage.KN)
        assertTrue(prompt.contains("ಅಮ್ಮ"))
        assertTrue(prompt.endsWith("?"))
    }

    @Test
    fun buildsHindiPrompt() {
        val prompt = CallPromptBuilder.buildCallPrompt("माँ", PromptLanguage.HI)
        assertTrue(prompt.contains("माँ"))
        assertTrue(prompt.endsWith("?"))
    }

    @Test
    fun fromCode_fallsBackToEnglish() {
        assertEquals(PromptLanguage.EN, PromptLanguage.fromCode("unknown"))
        assertEquals(PromptLanguage.KN, PromptLanguage.fromCode("kn"))
        assertEquals(PromptLanguage.HI, PromptLanguage.fromCode("HI"))
    }
}
