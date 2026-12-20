package com.example.sahaya

import com.example.sahaya.data.NicknamesCodec
import org.junit.Assert.assertEquals
import org.junit.Test

class NicknamesCodecTest {

    @Test
    fun roundTripsCommaSeparatedNicknames() {
        val json = NicknamesCodec.fromCommaSeparated("Amma, Mom,  Amma , Maa")
        assertEquals("[\"Amma\",\"Mom\",\"Maa\"]", json)
        assertEquals(listOf("Amma", "Mom", "Maa"), NicknamesCodec.decode(json))
        assertEquals("Amma, Mom, Maa", NicknamesCodec.toCommaSeparated(json))
    }

    @Test
    fun handlesEscapedCharacters() {
        val json = NicknamesCodec.encode(listOf("Dr. \"A\"", "Path\\One"))
        assertEquals(listOf("Dr. \"A\"", "Path\\One"), NicknamesCodec.decode(json))
    }

    @Test
    fun handlesEmptyOrInvalidJson() {
        assertEquals("[]", NicknamesCodec.fromCommaSeparated(" , , "))
        assertEquals(emptyList<String>(), NicknamesCodec.decode("not-json"))
    }
}
