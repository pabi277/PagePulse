package com.pabi277.pagepulse.audit.console

/**
 * Deterministic, allowlisted, offline command language for PagePulse's `>_`
 * terminal (AI Posture A: zero LLM, zero network, zero raw JS eval).
 *
 * Supports `&&` / `;` command chaining, PixelCopy screenshot modes
 * (`shot|screenshot|ss|snap [full|annotated|widths|el <sel>] [name]`),
 * waits (`wait <ms>`, `waitload`, `waitidle`), site crawling (`crawl [n]`,
 * `routes`, `sitemap`, `links`), deep inspection (`perf`, `contrast`,
 * `headings`, `images`, `forms`, `css <sel>`, `text <sel>`, `net`),
 * `assert <expr>`, built-in `macro <name>`, and Levenshtein typo hints.
 */
sealed interface ShotMode {
    data object Viewport : ShotMode
    data object Full : ShotMode
    data object Annotated : ShotMode
    data object Widths : ShotMode
    data class Element(val selector: String) : ShotMode
}

sealed interface ParsedCommand {
    data object Help : ParsedCommand
    data object Clear : ParsedCommand
    data object Info : ParsedCommand
    data object Reload : ParsedCommand
    data object Back : ParsedCommand
    data object Forward : ParsedCommand
    data object TapMenu : ParsedCommand
    data object Audit : ParsedCommand
    data object Diff : ParsedCommand
    data object Export : ParsedCommand
    data object OpenConsole : ParsedCommand
    data object ClearHighlights : ParsedCommand
    data object HighlightIssues : ParsedCommand
    data object ListShots : ParsedCommand
    data object WaitLoad : ParsedCommand
    data object WaitIdle : ParsedCommand
    data object Routes : ParsedCommand
    data object Sitemap : ParsedCommand
    data object Perf : ParsedCommand
    data object Net : ParsedCommand
    data object Contrast : ParsedCommand
    data object Headings : ParsedCommand
    data object Images : ParsedCommand
    data object Forms : ParsedCommand
    data object ListMacros : ParsedCommand
    data class Open(val url: String) : ParsedCommand
    data class Resize(val widthDp: Int) : ParsedCommand
    data class Desktop(val enabled: Boolean) : ParsedCommand
    data class Landscape(val enabled: Boolean) : ParsedCommand
    data class Fit(val enabled: Boolean) : ParsedCommand
    data class Scroll(val fraction: Double) : ParsedCommand
    data class Zoom(val percent: Int) : ParsedCommand
    data class Check(val group: String) : ParsedCommand
    data class HighlightSelector(val selector: String) : ParsedCommand
    data class Shot(val mode: ShotMode, val label: String?) : ParsedCommand
    data class WaitMs(val millis: Long) : ParsedCommand
    data class Crawl(val maxPages: Int) : ParsedCommand
    data class Links(val scope: String) : ParsedCommand
    data class CssInspect(val selector: String) : ParsedCommand
    data class TextOf(val selector: String) : ParsedCommand
    data class AssertExpr(val expr: String) : ParsedCommand
    data class Macro(val name: String) : ParsedCommand
    data class Flag(val note: String) : ParsedCommand
    data class Invalid(val reason: String) : ParsedCommand
}

data class ChainStep(
    val command: ParsedCommand,
    val raw: String,
    val requiresPrevOk: Boolean = false,
)

@Suppress("TooManyFunctions") // One small parser function per allowlisted DSL verb
object CommandRunner {

    private const val MIN_WIDTH = 280
    private const val MAX_WIDTH = 2560
    private const val MOBILE_DP = 360
    private const val TABLET_DP = 768
    private const val DESKTOP_DP = 1280
    private const val MIN_ZOOM = 100
    private const val MAX_ZOOM = 200
    const val MAX_BATCH_LINES = 50
    private const val PERCENT_SCALE = 100.0
    private const val MAX_FLAG_LEN = 140
    private const val MIN_WAIT_MS = 50L
    private const val MAX_WAIT_MS = 10_000L
    private const val DEFAULT_CRAWL = 8
    private const val MAX_CRAWL = 25
    private const val MAX_TYPO_DIST = 2
    private const val MAX_SUGGESTIONS = 6
    private const val MAX_SHOT_TOKENS = 3

    val ALLOWED_CHECKS: Set<String> =
        setOf("overflow", "tap", "motion", "3d", "css", "a11y", "text", "fps", "deep", "all")

    val QUICK_CHIPS: List<String> = listOf(
        "help",
        "shot",
        "shot full",
        "shot annotated",
        "shots",
        "crawl 8",
        "perf",
        "links broken",
        "images",
        "headings",
        "contrast",
        "check 3d",
        "resize 480",
        "resize 1280",
        "macro mobile-sweep",
        "assert errors == 0",
    )

    private val SAFE_SELECTOR = Regex("^[a-zA-Z0-9._#:\\-\\s>\\[\\]=*+~^$|]+$")
    private val SAFE_LABEL = Regex("^[a-zA-Z0-9_\\-]{1,28}$")
    private val CHAIN_SEP_REGEX = Regex("&&|;")
    private val SEGMENT_SEP_REGEX = Regex("&&|;|\\n")
    private val ARG_COMPLETIONS: Map<String, List<String>> = mapOf(
        "check" to ALLOWED_CHECKS.sorted(),
        "shot" to listOf("full", "annotated", "widths", "viewport", "el"),
        "screenshot" to listOf("full", "annotated", "widths", "viewport", "el"),
        "ss" to listOf("full", "annotated", "widths", "viewport", "el"),
        "snap" to listOf("full", "annotated", "widths", "viewport", "el"),
        "capture" to listOf("full", "annotated", "widths", "viewport", "el"),
        "resize" to listOf("360", "480", "768", "1280", "1440", "1920", "mobile", "tablet", "desktop"),
        "w" to listOf("360", "480", "768", "1280", "1440", "1920", "mobile", "tablet", "desktop"),
        "width" to listOf("360", "480", "768", "1280", "1440", "1920", "mobile", "tablet", "desktop"),
        "desktop" to listOf("on", "off"),
        "landscape" to listOf("on", "off"),
        "fit" to listOf("on", "off"),
        "links" to listOf("all", "internal", "external", "broken"),
        "highlight" to listOf("issues", "clear"),
        "hl" to listOf("issues", "clear"),
        "scroll" to listOf("top", "25%", "50%", "75%", "bottom"),
        "zoom" to listOf("100", "125", "150", "200"),
        "macro" to CommandAssertions.MACROS.keys.sorted(),
        "assert" to listOf(
            "no-overflow",
            "errors == 0",
            "h1 == 1",
            "alt",
            "contrast",
            "fps >= 45",
            "status < 400",
        ),
    )

    private val simpleCommands: Map<String, ParsedCommand> = mapOf(
        "help" to ParsedCommand.Help,
        "?" to ParsedCommand.Help,
        "clear" to ParsedCommand.Clear,
        "cls" to ParsedCommand.Clear,
        "info" to ParsedCommand.Info,
        "status" to ParsedCommand.Info,
        "reload" to ParsedCommand.Reload,
        "refresh" to ParsedCommand.Reload,
        "back" to ParsedCommand.Back,
        "forward" to ParsedCommand.Forward,
        "audit" to ParsedCommand.Audit,
        "diff" to ParsedCommand.Diff,
        "export" to ParsedCommand.Export,
        "copy" to ParsedCommand.Export,
        "console" to ParsedCommand.OpenConsole,
        "logs" to ParsedCommand.OpenConsole,
        "shots" to ParsedCommand.ListShots,
        "gallery" to ParsedCommand.ListShots,
        "waitload" to ParsedCommand.WaitLoad,
        "waitidle" to ParsedCommand.WaitIdle,
        "routes" to ParsedCommand.Routes,
        "sitemap" to ParsedCommand.Sitemap,
        "perf" to ParsedCommand.Perf,
        "cwv" to ParsedCommand.Perf,
        "net" to ParsedCommand.Net,
        "errors" to ParsedCommand.Net,
        "contrast" to ParsedCommand.Contrast,
        "headings" to ParsedCommand.Headings,
        "images" to ParsedCommand.Images,
        "imgs" to ParsedCommand.Images,
        "forms" to ParsedCommand.Forms,
        "macros" to ParsedCommand.ListMacros,
    )

    private val argParsers: Map<String, (String) -> ParsedCommand> = mapOf(
        "open" to ::parseOpen,
        "resize" to ::parseResize,
        "w" to ::parseResize,
        "width" to ::parseResize,
        "desktop" to { parseToggle("desktop", it) { on -> ParsedCommand.Desktop(on) } },
        "landscape" to { parseToggle("landscape", it) { on -> ParsedCommand.Landscape(on) } },
        "fit" to { parseToggle("fit", it) { on -> ParsedCommand.Fit(on) } },
        "scroll" to ::parseScroll,
        "zoom" to ::parseZoom,
        "check" to ::parseCheck,
        "highlight" to ::parseHighlight,
        "hl" to ::parseHighlight,
        "tap" to ::parseTap,
        "shot" to ::parseShot,
        "screenshot" to ::parseShot,
        "ss" to ::parseShot,
        "snap" to ::parseShot,
        "capture" to ::parseShot,
        "wait" to ::parseWait,
        "crawl" to ::parseCrawl,
        "links" to ::parseLinks,
        "css" to ::parseCss,
        "dom" to ::parseCss,
        "text" to ::parseText,
        "assert" to ::parseAssert,
        "macro" to ::parseMacro,
        "flag" to ::parseFlag,
        "note" to ::parseFlag,
    )

    val ALL_VERBS: List<String> = (simpleCommands.keys + argParsers.keys).distinct().sorted()

    /** Parse one command string into a single [ParsedCommand]. */
    fun parse(raw: String): ParsedCommand {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ParsedCommand.Invalid("Type a command or try: help")
        val parts = trimmed.split(Regex("\\s+"), limit = 2)
        val verb = parts[0].lowercase()
        val arg = parts.getOrNull(1)?.trim().orEmpty()
        return simpleCommands[verb]
            ?: argParsers[verb]?.invoke(arg)
            ?: unknownVerb(verb)
    }

    /** Parse chained commands separated by `&&` (short-circuit) or `;` (always). */
    fun parseChainSteps(raw: String): List<ChainStep> {
        val steps = mutableListOf<ChainStep>()
        var cursor = 0
        var requiresPrevOk = false
        for (match in CHAIN_SEP_REGEX.findAll(raw)) {
            val part = raw.substring(cursor, match.range.first).trim()
            if (part.isNotEmpty()) {
                steps += ChainStep(command = parse(part), raw = part, requiresPrevOk = requiresPrevOk)
            }
            requiresPrevOk = match.value == "&&"
            cursor = match.range.last + 1
        }
        val tail = raw.substring(cursor).trim()
        if (tail.isNotEmpty()) {
            steps += ChainStep(command = parse(tail), raw = tail, requiresPrevOk = requiresPrevOk)
        }
        return steps.take(MAX_BATCH_LINES)
    }

    /** Parse chained commands separated by `&&` or `;`. */
    fun parseChain(raw: String): List<ParsedCommand> = parseChainSteps(raw).map { it.command }

    /** Parse a multi-line script into chained steps (comments/blanks ignored). */
    fun parseBatchSteps(block: String): List<ChainStep> = parseAllBatchSteps(block).take(MAX_BATCH_LINES)

    /** Total executable command count in a script before [MAX_BATCH_LINES] capping. */
    fun countBatchSteps(block: String): Int = parseAllBatchSteps(block).size

    /** Parse a multi-line script (comments/blanks ignored, chains expanded). */
    fun parseBatch(block: String): List<ParsedCommand> = parseBatchSteps(block).map { it.command }

    /** Prefix autocomplete suggestions for the Terminal input field. */
    fun suggest(prefix: String): List<String> {
        val q = prefix.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return (ALL_VERBS + QUICK_CHIPS).distinct().filter { it.startsWith(q) }.take(MAX_SUGGESTIONS)
    }

    /** Token-aware autocomplete for chained (`&&` / `;`) and multi-line inputs. */
    fun suggestToken(input: String): List<String> {
        val ctx = activeTokenContext(input) ?: return emptyList()
        return if (ctx.verb == null) {
            (ALL_VERBS + QUICK_CHIPS).distinct()
                .filter { it.startsWith(ctx.partial) }
                .take(MAX_SUGGESTIONS)
        } else {
            val options = ARG_COMPLETIONS[ctx.verb] ?: return emptyList()
            options.filter { it.lowercase().startsWith(ctx.partial) }.take(MAX_SUGGESTIONS)
        }
    }

    /** Replace only the active token/segment when picking an autocomplete suggestion. */
    fun applySuggestion(input: String, chosen: String): String {
        val ctx = activeTokenContext(input) ?: return input
        val suffix = if (ctx.verb == null) {
            if (chosen.contains(' ')) chosen else "$chosen "
        } else if (chosen == "el") {
            "el "
        } else {
            chosen
        }
        return input.substring(0, ctx.replaceStart) + suffix
    }

    private data class TokenContext(val verb: String?, val partial: String, val replaceStart: Int)

    private fun activeTokenContext(input: String): TokenContext? {
        val sepEnd = SEGMENT_SEP_REGEX.findAll(input).lastOrNull()?.let { it.range.last + 1 } ?: 0
        val rawSeg = input.substring(sepEnd)
        val leadWs = rawSeg.takeWhile { it.isWhitespace() }.length
        val segStart = sepEnd + leadWs
        val seg = input.substring(segStart)
        if (seg.isEmpty()) return null
        val wsIdx = seg.indexOfFirst { it.isWhitespace() }
        if (wsIdx < 0) return TokenContext(verb = null, partial = seg.lowercase(), replaceStart = segStart)
        val verb = seg.substring(0, wsIdx).lowercase()
        val afterVerbWs = seg.substring(wsIdx).takeWhile { it.isWhitespace() }.length
        val argStart = segStart + wsIdx + afterVerbWs
        val argRaw = input.substring(argStart)
        if (verb != "assert" && argRaw.any { it.isWhitespace() }) return null
        return TokenContext(verb = verb, partial = argRaw.lowercase(), replaceStart = argStart)
    }

    private fun parseAllBatchSteps(block: String): List<ChainStep> = block
        .lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("//") }
        .flatMap { parseChainSteps(it).asSequence() }
        .toList()

    fun helpText(): String = buildString {
        appendLine("PagePulse Terminal (safe, offline, chain with &&):")
        appendLine("  shot|ss [full|annotated|widths|el <sel>] [name]")
        appendLine("  shots (list + save/share) · wait <ms> · waitload")
        appendLine("  crawl [n] · routes · sitemap · links [internal|external|broken]")
        appendLine("  resize <w|mobile|tablet|desktop> · desktop|landscape|fit on|off")
        appendLine("  open <url> · reload · back · scroll <0-100> · zoom <100-200>")
        appendLine("  check <overflow|tap|motion|3d|css|a11y|text|fps|deep|all>")
        appendLine("  perf · net · contrast · headings · images · forms")
        appendLine("  css <sel> · text <sel> · highlight <sel|issues|clear>")
        appendLine("  assert <no-overflow|errors == 0|fps >= N|status < 400|h1 == 1|alt>")
        appendLine("  macro <name> · macros · flag <note> · diff · export · audit")
    }.trimEnd()

    private fun unknownVerb(verb: String): ParsedCommand {
        val close = ALL_VERBS.minByOrNull { levenshtein(verb, it) }
        val hint = if (close != null && levenshtein(verb, close) <= MAX_TYPO_DIST) {
            " Did you mean \"$close\"?"
        } else {
            " Try: help"
        }
        return ParsedCommand.Invalid("Unknown command \"$verb\".$hint")
    }

    private fun parseOpen(arg: String): ParsedCommand =
        if (arg.isBlank()) ParsedCommand.Invalid("Usage: open <url>") else ParsedCommand.Open(arg)

    private fun parseResize(arg: String): ParsedCommand {
        val value = when (arg.lowercase()) {
            "mobile", "phone" -> MOBILE_DP
            "tablet" -> TABLET_DP
            "desktop", "pc" -> DESKTOP_DP
            else -> arg.removeSuffix("px").removeSuffix("dp").toIntOrNull()
        } ?: return ParsedCommand.Invalid("Usage: resize <360|480|768|1280|1440|1920>")
        return if (value in MIN_WIDTH..MAX_WIDTH) {
            ParsedCommand.Resize(value)
        } else {
            ParsedCommand.Invalid("Width must be between $MIN_WIDTH and $MAX_WIDTH dp")
        }
    }

    private fun parseToggle(name: String, arg: String, make: (Boolean) -> ParsedCommand): ParsedCommand =
        when (arg.lowercase()) {
            "on", "true", "1", "yes" -> make(true)
            "off", "false", "0", "no" -> make(false)
            else -> ParsedCommand.Invalid("Usage: $name on|off")
        }

    private fun parseScroll(arg: String): ParsedCommand {
        val frac = when (arg.lowercase()) {
            "top", "start" -> 0.0
            "bottom", "end" -> 1.0
            else -> arg.removeSuffix("%").toDoubleOrNull()?.div(PERCENT_SCALE)
        } ?: return ParsedCommand.Invalid("Usage: scroll <0-100|top|bottom>")
        return ParsedCommand.Scroll(frac.coerceIn(0.0, 1.0))
    }

    private fun parseZoom(arg: String): ParsedCommand {
        val pct = arg.removeSuffix("%").toIntOrNull() ?: return ParsedCommand.Invalid("Usage: zoom <100-200>")
        return ParsedCommand.Zoom(pct.coerceIn(MIN_ZOOM, MAX_ZOOM))
    }

    private fun parseCheck(arg: String): ParsedCommand {
        val group = arg.lowercase().ifBlank { "all" }
        return if (group in ALLOWED_CHECKS) {
            ParsedCommand.Check(group)
        } else {
            ParsedCommand.Invalid("Unknown check \"$group\". Try: ${ALLOWED_CHECKS.joinToString(", ")}")
        }
    }

    private fun parseHighlight(arg: String): ParsedCommand = when (arg.lowercase()) {
        "", "issues" -> ParsedCommand.HighlightIssues
        "clear", "off", "none" -> ParsedCommand.ClearHighlights
        else -> if (SAFE_SELECTOR.matches(arg)) {
            ParsedCommand.HighlightSelector(arg)
        } else {
            ParsedCommand.Invalid("Invalid selector characters (quotes/semicolons blocked)")
        }
    }

    private fun parseTap(arg: String): ParsedCommand =
        if (arg.lowercase() == "menu" || arg.isBlank()) {
            ParsedCommand.TapMenu
        } else {
            ParsedCommand.Invalid("Safe mode only allows: tap menu")
        }

    private fun parseShot(arg: String): ParsedCommand {
        if (arg.isBlank()) return ParsedCommand.Shot(ShotMode.Viewport, null)
        val tokens = arg.split(Regex("\\s+"), limit = MAX_SHOT_TOKENS)
        val head = tokens[0].lowercase()
        return when (head) {
            "full", "page" -> validShot(ShotMode.Full, tokens.getOrNull(1))
            "annotated", "boxes", "issues" -> validShot(ShotMode.Annotated, tokens.getOrNull(1))
            "widths", "all" -> validShot(ShotMode.Widths, tokens.getOrNull(1))
            "viewport", "view" -> validShot(ShotMode.Viewport, tokens.getOrNull(1))
            "el", "element" -> {
                val sel = tokens.getOrNull(1)
                if (sel.isNullOrBlank() || !SAFE_SELECTOR.matches(sel)) {
                    ParsedCommand.Invalid("Usage: shot el <css-selector> [name]")
                } else {
                    validShot(ShotMode.Element(sel), tokens.getOrNull(2))
                }
            }
            else -> validShot(ShotMode.Viewport, tokens[0])
        }
    }

    private fun validShot(mode: ShotMode, label: String?): ParsedCommand =
        if (label == null || SAFE_LABEL.matches(label)) {
            ParsedCommand.Shot(mode, label)
        } else {
            ParsedCommand.Invalid("Shot label must be 1..28 letters/digits/_/-")
        }

    private fun parseWait(arg: String): ParsedCommand {
        val ms = arg.removeSuffix("ms").toLongOrNull()
            ?: return ParsedCommand.Invalid("Usage: wait <50..10000>")
        return ParsedCommand.WaitMs(ms.coerceIn(MIN_WAIT_MS, MAX_WAIT_MS))
    }

    private fun parseCrawl(arg: String): ParsedCommand {
        if (arg.isBlank()) return ParsedCommand.Crawl(DEFAULT_CRAWL)
        val n = arg.toIntOrNull() ?: return ParsedCommand.Invalid("Usage: crawl <1..$MAX_CRAWL>")
        return ParsedCommand.Crawl(n.coerceIn(1, MAX_CRAWL))
    }

    private fun parseLinks(arg: String): ParsedCommand {
        val s = arg.lowercase().ifBlank { "all" }
        return if (s in setOf("all", "internal", "external", "broken")) {
            ParsedCommand.Links(s)
        } else {
            ParsedCommand.Invalid("Usage: links [all|internal|external|broken]")
        }
    }

    private fun parseCss(arg: String): ParsedCommand =
        if (arg.isNotBlank() && SAFE_SELECTOR.matches(arg)) {
            ParsedCommand.CssInspect(arg)
        } else {
            ParsedCommand.Invalid("Usage: css <safe-selector>")
        }

    private fun parseText(arg: String): ParsedCommand =
        if (arg.isNotBlank() && SAFE_SELECTOR.matches(arg)) {
            ParsedCommand.TextOf(arg)
        } else {
            ParsedCommand.Invalid("Usage: text <safe-selector>")
        }

    private fun parseAssert(arg: String): ParsedCommand =
        if (arg.isBlank()) ParsedCommand.Invalid("Usage: assert <expr>") else ParsedCommand.AssertExpr(arg)

    private fun parseMacro(arg: String): ParsedCommand {
        val name = arg.lowercase().trim()
        return if (name in CommandAssertions.MACROS) {
            ParsedCommand.Macro(name)
        } else {
            ParsedCommand.Invalid("Unknown macro. Available: ${CommandAssertions.MACROS.keys.joinToString(", ")}")
        }
    }

    private fun parseFlag(arg: String): ParsedCommand =
        if (arg.isBlank()) {
            ParsedCommand.Invalid("Usage: flag <issue description>")
        } else {
            ParsedCommand.Flag(arg.take(MAX_FLAG_LEN))
        }

    private fun levenshtein(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = tmp
            }
        }
        return dp[b.length]
    }
}
