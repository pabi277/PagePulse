package com.pabi277.pagepulse.audit.console

import com.pabi277.pagepulse.audit.checks.DeepHealthReport
import com.pabi277.pagepulse.audit.checks.Finding
import com.pabi277.pagepulse.audit.checks.MotionReport
import com.pabi277.pagepulse.audit.checks.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(ParsedCommand.Check("deep"), CommandRunner.parse("check deep"))
        assertEquals(ParsedCommand.Check("all"), CommandRunner.parse("check"))
        assertTrue(CommandRunner.parse("check bogus") is ParsedCommand.Invalid)
    }

    @Test
    fun `parses full screenshot command family and aliases`() {
        assertEquals(ParsedCommand.Shot(ShotMode.Viewport, null), CommandRunner.parse("shot"))
        assertEquals(ParsedCommand.Shot(ShotMode.Viewport, "hero_480"), CommandRunner.parse("screenshot hero_480"))
        assertEquals(ParsedCommand.Shot(ShotMode.Full, "page1"), CommandRunner.parse("ss full page1"))
        assertEquals(ParsedCommand.Shot(ShotMode.Annotated, "a"), CommandRunner.parse("snap annotated a"))
        assertEquals(ParsedCommand.Shot(ShotMode.Widths, "all"), CommandRunner.parse("capture widths all"))
        assertEquals(ParsedCommand.Shot(ShotMode.Element(".hero"), "h"), CommandRunner.parse("shot el .hero h"))
        assertEquals(ParsedCommand.ListShots, CommandRunner.parse("shots"))
        assertTrue(CommandRunner.parse("shot ../evil") is ParsedCommand.Invalid)
        assertTrue(CommandRunner.parse("shot el '.x;alert(1)'") is ParsedCommand.Invalid)
    }

    @Test
    fun `parses chains waits crawl macros and suggests typos`() {
        val chain = CommandRunner.parseChain("resize 480 && waitload && shot annotated p480; perf")
        assertEquals(4, chain.size)
        assertEquals(ParsedCommand.Resize(480), chain[0])
        assertEquals(ParsedCommand.WaitLoad, chain[1])
        assertEquals(ParsedCommand.Shot(ShotMode.Annotated, "p480"), chain[2])
        assertEquals(ParsedCommand.Perf, chain[3])
        assertEquals(ParsedCommand.Crawl(12), CommandRunner.parse("crawl 12"))
        assertEquals(ParsedCommand.WaitMs(500L), CommandRunner.parse("wait 500ms"))
        assertEquals(ParsedCommand.Macro("mobile-sweep"), CommandRunner.parse("macro mobile-sweep"))
        val typo = CommandRunner.parse("screnshot") as ParsedCommand.Invalid
        assertTrue(typo.reason.contains("Did you mean"))
        assertTrue(CommandRunner.suggest("sh").contains("shot"))
    }

    @Test
    fun `blocks unsafe selectors and evaluates assertions`() {
        assertTrue(CommandRunner.parse("highlight '.x'); alert(1)") is ParsedCommand.Invalid)
        assertEquals(ParsedCommand.TapMenu, CommandRunner.parse("tap menu"))
        assertTrue(CommandRunner.parse("tap buy-now") is ParsedCommand.Invalid)
        assertTrue(CommandRunner.parse("eval alert(1)") is ParsedCommand.Invalid)

        val snap = CommandAssertions.Snapshot(
            findings = listOf(Finding("overflow-360", "spacing", Severity.ERROR, "Overflow", 360)),
            consoleErrors = 0,
            lastHttpStatus = 200,
            motion = MotionReport(fps = 52),
            deep = DeepHealthReport(h1Count = 1, missingAlt = 0, brokenImages = 0, lowContrastCount = 2),
        )
        assertFalse(CommandAssertions.evaluate("no-overflow", snap).first)
        assertTrue(CommandAssertions.evaluate("errors == 0", snap).first)
        assertTrue(CommandAssertions.evaluate("fps >= 45", snap).first)
        assertTrue(CommandAssertions.evaluate("status < 400", snap).first)
        assertTrue(CommandAssertions.evaluate("h1 == 1", snap).first)
        assertTrue(CommandAssertions.evaluate("alt", snap).first)
        assertFalse(CommandAssertions.evaluate("contrast", snap).first)
        val unknownStatusSnap = snap.copy(lastHttpStatus = null)
        assertFalse(CommandAssertions.evaluate("status < 400", unknownStatusSnap).first)
    }

    @Test
    fun `parses chain operators batch counts and token-level autocomplete`() {
        val steps = CommandRunner.parseChainSteps("resize 480 && shot annotated p480; assert errors == 0")
        assertEquals(3, steps.size)
        assertFalse(steps[0].requiresPrevOk)
        assertTrue(steps[1].requiresPrevOk)
        assertFalse(steps[2].requiresPrevOk)

        val script = "# comment\nresize 360 && shot full\n\nassert no-overflow\n"
        val batch = CommandRunner.parseBatchSteps(script)
        assertEquals(3, batch.size)
        assertEquals(3, CommandRunner.countBatchSteps(script))
        assertFalse(batch[0].requiresPrevOk)
        assertTrue(batch[1].requiresPrevOk)
        assertFalse(batch[2].requiresPrevOk)

        assertTrue(CommandRunner.suggestToken("resize 480 && sh").contains("shot"))
        assertEquals("resize 480 && shot ", CommandRunner.applySuggestion("resize 480 && sh", "shot"))
        assertTrue(CommandRunner.suggestToken("check o").contains("overflow"))
        assertEquals("check overflow", CommandRunner.applySuggestion("check o", "overflow"))
        assertEquals("crawl 8\nshot full", CommandRunner.applySuggestion("crawl 8\nshot f", "full"))
        assertTrue(CommandRunner.suggestToken("macro m").contains("mobile-sweep"))
        assertEquals("assert errors == 0", CommandRunner.applySuggestion("assert er", "errors == 0"))
    }
}
