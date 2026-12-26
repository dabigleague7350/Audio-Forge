package com.biasnil.audioforge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {

    @Test
    fun ownTagsMapToThemselves() {
        for (tag in AppLanguage.TAGS) assertEquals(tag, AppLanguage.supportedTag(tag))
    }

    @Test
    fun regionalTagsMapToTheLanguage() {
        assertEquals("fr", AppLanguage.supportedTag("fr-FR"))
        assertEquals("fr", AppLanguage.supportedTag("fr-CA"))
        assertEquals("en", AppLanguage.supportedTag("en-GB"))
    }

    @Test
    fun chineseRegionsPickTheScript() {
        assertEquals("zh-Hant", AppLanguage.supportedTag("zh-TW"))
        assertEquals("zh-Hant", AppLanguage.supportedTag("zh-HK"))
        assertEquals("zh-Hant", AppLanguage.supportedTag("zh-MO"))
        assertEquals("zh-Hant", AppLanguage.supportedTag("zh-Hant-TW"))
        assertEquals("zh-Hans", AppLanguage.supportedTag("zh-CN"))
        assertEquals("zh-Hans", AppLanguage.supportedTag("zh-SG"))
        assertEquals("zh-Hans", AppLanguage.supportedTag("zh"))
    }

    @Test
    fun theRoundNineLanguagesAreSupported() {
        // Round 9 added Arabic, Russian, Spanish, Portuguese, German and Italian; a region falls back to
        // the language itself, so a phone set to pt-BR gets the Portuguese strings.
        assertEquals("ar", AppLanguage.supportedTag("ar-EG"))
        assertEquals("ru", AppLanguage.supportedTag("ru-RU"))
        assertEquals("es", AppLanguage.supportedTag("es-419"))
        assertEquals("pt", AppLanguage.supportedTag("pt-BR"))
        assertEquals("de", AppLanguage.supportedTag("de-DE"))
        assertEquals("it", AppLanguage.supportedTag("it-CH"))
    }

    @Test
    fun otherLanguagesAreUnsupported() {
        // Bahasa Melayu was removed with its strings: it is no longer a language the app offers.
        assertNull(AppLanguage.supportedTag("ms-MY"))
        assertNull(AppLanguage.supportedTag("ja"))
        assertNull(AppLanguage.supportedTag("ko-KR"))
    }

    @Test
    fun namesAreInTheirOwnLanguage() {
        assertEquals("Français", AppLanguage.nativeName("fr"))
        assertEquals("繁體中文", AppLanguage.nativeName("zh-Hant"))
    }
}
