package com.tableguard.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeechNumberParserTest {

    @Test
    fun `parses raw single and multi digit numbers`() {
        assertEquals(3, SpeechNumberParser.parseLastNumber("3"))
        assertEquals(21, SpeechNumberParser.parseLastNumber("21"))
        assertEquals(64, SpeechNumberParser.parseLastNumber("64"))
        assertEquals(72, SpeechNumberParser.parseLastNumber("72."))
        assertEquals(90, SpeechNumberParser.parseLastNumber("90!"))
    }

    @Test
    fun `parses spoken words and compound numbers up to 90`() {
        assertEquals(12, SpeechNumberParser.parseLastNumber("twelve"))
        assertEquals(18, SpeechNumberParser.parseLastNumber("eighteen"))
        assertEquals(21, SpeechNumberParser.parseLastNumber("twenty one"))
        assertEquals(36, SpeechNumberParser.parseLastNumber("thirty-six"))
        assertEquals(42, SpeechNumberParser.parseLastNumber("forty two"))
        assertEquals(48, SpeechNumberParser.parseLastNumber("fourty eight"))
        assertEquals(63, SpeechNumberParser.parseLastNumber("sixtythree"))
        assertEquals(81, SpeechNumberParser.parseLastNumber("eighty one"))
        assertEquals(90, SpeechNumberParser.parseLastNumber("ninety"))
    }

    @Test
    fun `normalizes common English and Indian-English STT homophones`() {
        assertEquals(1, SpeechNumberParser.parseLastNumber("won"))
        assertEquals(2, SpeechNumberParser.parseLastNumber("to"))
        assertEquals(2, SpeechNumberParser.parseLastNumber("too"))
        assertEquals(3, SpeechNumberParser.parseLastNumber("tree"))
        assertEquals(3, SpeechNumberParser.parseLastNumber("free"))
        assertEquals(4, SpeechNumberParser.parseLastNumber("for"))
        assertEquals(4, SpeechNumberParser.parseLastNumber("fore"))
        assertEquals(6, SpeechNumberParser.parseLastNumber("sex"))
        assertEquals(6, SpeechNumberParser.parseLastNumber("sicks"))
        assertEquals(8, SpeechNumberParser.parseLastNumber("ate"))
        assertEquals(9, SpeechNumberParser.parseLastNumber("nin"))
        assertEquals(24, SpeechNumberParser.parseLastNumber("twenty for"))
        assertEquals(48, SpeechNumberParser.parseLastNumber("forty ate"))
    }

    @Test
    fun `extracts last valid number from noisy spoken phrases`() {
        assertEquals(24, SpeechNumberParser.parseLastNumber("uh twenty four"))
        assertEquals(21, SpeechNumberParser.parseLastNumber("seven times three is twenty one"))
        assertEquals(36, SpeechNumberParser.parseLastNumber("no wait 36"))
        assertEquals(21, SpeechNumberParser.parseLastNumber("20 21"))
        assertEquals(56, SpeechNumberParser.parseLastNumber("fifty 6"))
    }

    @Test
    fun `returns null for blank or non-numeric noise`() {
        assertNull(SpeechNumberParser.parseLastNumber(""))
        assertNull(SpeechNumberParser.parseLastNumber("   "))
        assertNull(SpeechNumberParser.parseLastNumber("hello world"))
        assertNull(SpeechNumberParser.parseLastNumber("um err hmm"))
        assertNull(SpeechNumberParser.parseLastNumber("...?!"))
    }
}
