package com.pabi277.pagepulse.audit.console

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandRunnerTest {

    @Test
    fun `parses resize presets and custom bounds`() {
        assertEquals(ParsedCommand.Resize(480), CommandRunner.parse("resize 480"))
        assertEquals(ParsedCommand.Resize(1280), CommandRunner.parse("resize desktop"))
        assertEquals(ParsedCommand.Resize(768), CommandRunner.parse("w 768dp"))
        assertEquals(ParsedCommand.Resize(360), CommandRunner.parse("width mobile"))
        assertTrue(CommandRunner.parse("resize 100") is ParsedCommand.Invalid)
        assertTrue(CommandRunner.parse("resize 9999") is ParsedCommand.Invalid)
    }

    @Test
    fun `parses toggles scroll zoom and checks`() {
        assertEquals(ParsedCommand.Desktop(true), CommandRunner.parse("desktop on"))
        assertEquals(ParsedCommand.Landscape(false), CommandRunner.parse("landscape off"))
        assertEquals(ParsedCommand.Fit(true), CommandRunner.parse("fit 1"))
        assertEquals(ParsedCommand.Scroll(0.5), CommandRunner.parse("scroll 50%"))
        assertEquals(ParsedCommand.Scroll(1.0), CommandRunner.parse("scroll bottom"))
        assertEquals(ParsedCommand.Zoom(200), CommandRunner.parse("zoom 250"))
        assertEquals(ParsedCommand.Check("3d"), CommandRunner.parse("check 3d"))
        assertEquals(ParsedCommand.Check("css"), CommandRunner.parse("check css"))
        assertEquals(ParsedCommand.Check("fps"), CommandRunner.parse("check fps"))
        assertEquals(ParsedCommand.Check("all"), CommandRunner.parse("check"))
        assertTrue(CommandRunner.parse("check bogus") is ParsedCommand.Invalid)
    }

    @Test
    fun `blocks unsafe selectors and non-menu taps`() {
        assertEquals(ParsedCommand.HighlightIssues, CommandRunner.parse("highlight issues"))
        assertEquals(ParsedCommand.ClearHighlights, CommandRunner.parse("hl clear"))
        assertEquals(ParsedCommand.HighlightSelector(".hero > h1"), CommandRunner.parse("highlight .hero > h1"))
        assertTrue(CommandRunner.parse("highlight '.x'); alert(1)") is ParsedCommand.Invalid)
        assertEquals(ParsedCommand.TapMenu, CommandRunner.parse("tap menu"))
        assertTrue(CommandRunner.parse("tap buy-now") is ParsedCommand.Invalid)
        assertTrue(CommandRunner.parse("eval alert(1)") is ParsedCommand.Invalid)
    }

    @Test
    fun `parses shot labels notes and batch scripts`() {
        assertEquals(ParsedCommand.Shot("hero_480"), CommandRunner.parse("shot hero_480"))
        assertEquals(ParsedCommand.Shot(null), CommandRunner.parse("shot"))
        assertTrue(CommandRunner.parse("shot ../evil") is ParsedCommand.Invalid)
        assertEquals(ParsedCommand.Flag("menu jumps"), CommandRunner.parse("flag menu jumps"))

        val batch = CommandRunner.parseBatch(
            """
            # AI-generated script
            resize 480
            // check layout
            check overflow
            shot check480
            """.trimIndent(),
        )
        assertEquals(3, batch.size)
        assertEquals(ParsedCommand.Resize(480), batch[0])
        assertEquals(ParsedCommand.Check("overflow"), batch[1])
        assertEquals(ParsedCommand.Shot("check480"), batch[2])
    }

    @Test
    fun `help text lists key commands`() {
        val text = CommandRunner.helpText()
        assertTrue(text.contains("resize"))
        assertTrue(text.contains("check <overflow|tap|motion|3d|css"))
        assertTrue(text.contains("highlight"))
    }
}
