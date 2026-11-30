package com.example.auto_home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CommandParserTest {

    @Test
    fun testExamplePhrases() {
        // "hey turn on the lights" -> channel 1 on
        assertEquals(
            ParsedCommand.SetChannel(ch = 1, on = true),
            CommandParser.parse("hey turn on the lights")
        )

        // "lights on" -> channel 1 on
        assertEquals(
            ParsedCommand.SetChannel(ch = 1, on = true),
            CommandParser.parse("lights on")
        )

        // "fan on" -> channel 3 on
        assertEquals(
            ParsedCommand.SetChannel(ch = 3, on = true),
            CommandParser.parse("fan on")
        )

        // "can you please switch off the fan" -> channel 3 off
        assertEquals(
            ParsedCommand.SetChannel(ch = 3, on = false),
            CommandParser.parse("can you please switch off the fan")
        )

        // "check status" -> status
        assertEquals(
            ParsedCommand.Status,
            CommandParser.parse("check status")
        )

        // "mains off" -> all off
        assertEquals(
            ParsedCommand.AllOff,
            CommandParser.parse("mains off")
        )

        // "turn everything off" -> all off
        assertEquals(
            ParsedCommand.AllOff,
            CommandParser.parse("turn everything off")
        )
    }

    @Test
    fun testTurnOffContainsOnTrap() {
        // "turn off the light" -> channel 1 off (must NOT turn on because of 'on' in 'turn off' or 'on' substring)
        assertEquals(
            ParsedCommand.SetChannel(ch = 1, on = false),
            CommandParser.parse("turn off the light")
        )

        // "switch off light 1" -> channel 1 off
        assertEquals(
            ParsedCommand.SetChannel(ch = 1, on = false),
            CommandParser.parse("switch off light")
        )
    }

    @Test
    fun testFuzzyMatching() {
        // "fen on" -> fuzzy match "fan" (distance 1) -> channel 3 on
        assertEquals(
            ParsedCommand.SetChannel(ch = 3, on = true),
            CommandParser.parse("fen on")
        )

        // "pleg off" -> fuzzy match "plug" (distance 1) -> channel 4 off
        assertEquals(
            ParsedCommand.SetChannel(ch = 4, on = false),
            CommandParser.parse("pleg off")
        )

        // "batti chalu" -> channel 1 on
        assertEquals(
            ParsedCommand.SetChannel(ch = 1, on = true),
            CommandParser.parse("batti chalu")
        )

        // "pankha bandh" -> channel 3 off
        assertEquals(
            ParsedCommand.SetChannel(ch = 3, on = false),
            CommandParser.parse("pankha bandh")
        )
    }

    @Test
    fun testMultiWordDeviceSynonyms() {
        // "second light on" -> channel 2 on
        assertEquals(
            ParsedCommand.SetChannel(ch = 2, on = true),
            CommandParser.parse("second light on")
        )

        // "night lamp off" -> channel 2 off
        assertEquals(
            ParsedCommand.SetChannel(ch = 2, on = false),
            CommandParser.parse("night lamp off")
        )

        // "switch board on" -> channel 4 on
        assertEquals(
            ParsedCommand.SetChannel(ch = 4, on = true),
            CommandParser.parse("switch board on")
        )
    }

    @Test
    fun testInvalidInputReturnsNull() {
        assertNull(CommandParser.parse(null))
        assertNull(CommandParser.parse(""))
        assertNull(CommandParser.parse("random unknown text"))
    }
}
