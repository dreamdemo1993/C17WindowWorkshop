package com.c17.window.workshop.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolIconOverrideCodecTest {
    @Test
    fun roundTripsAliasesAndPayloads() {
        val overrides = linkedMapOf("capture" to "iVBORw0KGgo=", "微信扫一扫" to "AAAA")
        assertEquals(overrides, ToolIconOverrideCodec.decode(ToolIconOverrideCodec.encode(overrides)))
    }

    @Test
    fun ignoresMalformedAndOversizedLines() {
        val encoded = "no-separator\n\tempty\nalias\t\n" +
            "oversized\t" + "A".repeat(ToolIconOverrideCodec.MAX_ENCODED_LENGTH + 1)
        assertTrue(ToolIconOverrideCodec.decode(encoded).isEmpty())
    }

    @Test
    fun emptyInputDecodesToEmptyMap() {
        assertTrue(ToolIconOverrideCodec.decode(null).isEmpty())
        assertTrue(ToolIconOverrideCodec.decode("").isEmpty())
    }
}
