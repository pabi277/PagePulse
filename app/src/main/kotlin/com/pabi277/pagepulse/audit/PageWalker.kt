package com.pabi277.pagepulse.audit

/**
 * Pure walker planning + result interpretation (unit-testable, no Android).
 *
 * SAFETY (frozen decision, docs/DECISIONS.md): the walker never submits
 * forms, never types into inputs, never logs in or purchases. It scrolls,
 * observes layout, and taps only explicitly-safe chrome candidates
 * (menu/hamburger toggles outside forms) — with a goBack guard.
 */
object PageWalker {

    /** The deterministic script for one page (excluding load). */
    fun plan(): List<WalkStep> = listOf(
        WalkStep("observe", "initial"),
        WalkStep("scroll", "0.25"),
        WalkStep("scroll", "0.50"),
        WalkStep("scroll", "0.75"),
        WalkStep("scroll", "0"),
        WalkStep("find-menu"),
        WalkStep("tap-menu"),
        WalkStep("scroll", "0.25"),
        WalkStep("observe", "final"),
    )

    /** JS: locate a safe menu candidate (button/[role=button] with menu-ish
     *  accessible name, outside any form). Returns its path index or -1. */
    const val JS_FIND_MENU: String = """
        (function () {
          var forms = document.querySelectorAll('form');
          var els = document.querySelectorAll('button, [role=button], a[aria-haspopup]');
          for (var i = 0; i < els.length; i++) {
            var el = els[i];
            var name = ((el.getAttribute('aria-label') || '') + ' ' +
                        (el.textContent || '')).toLowerCase();
            if (!/menu|nav|drawer|hamburger|open/.test(name)) continue;
            var inForm = false;
            for (var f = 0; f < forms.length; f++) {
              if (forms[f].contains(el)) { inForm = true; break; }
            }
            if (inForm) continue;
            if (el.offsetParent === null) continue;
            el.setAttribute('data-pp-walker', String(i));
            return String(i);
          }
          return '-1';
        })();
    """

    /** JS: tap the marked candidate. */
    const val JS_TAP_MENU: String = """
        (function () {
          var el = document.querySelector('[data-pp-walker]');
          if (!el) return 'gone';
          el.click();
          return 'clicked';
        })();
    """

    /** JS: horizontal overflow check at current scroll position. */
    const val JS_OVERFLOW: String = """
        (function () {
          var d = document.documentElement;
          return JSON.stringify({
            overflow: d.scrollWidth > d.clientWidth + 1,
            scrollW: d.scrollWidth, clientW: d.clientWidth,
            pageH: d.scrollHeight
          });
        })();
    """

    /** JS: scroll the page to fraction f of scrollable height. */
    fun jsScrollTo(fraction: Double): String =
        "window.scrollTo(0, Math.round(document.documentElement.scrollHeight * $fraction));" +
            "'ok'"

    /** Interpret an overflow JSON payload into a transcript note. */
    fun overflowNote(payload: String?): String = when {
        payload.isNullOrBlank() -> "overflow check unavailable"
        payload.contains("\"overflow\":true") ->
            "horizontal overflow at current width"
        payload.contains("\"overflow\":false") -> "no horizontal overflow"
        else -> "overflow check unparseable"
    }

    /** Menu tap result → (entry note, pageProbablyChanged). */
    fun tapMenuResult(result: String?): Pair<String, Boolean> = when (result) {
        "clicked" -> "safe menu candidate tapped" to false // URL checked by engine
        "gone" -> "menu candidate vanished before tap" to false
        "-1" -> "no safe menu candidate found" to false
        else -> "menu tap failed" to false
    }

    /** Manual-mode scroll entry (throttled by the engine). */
    fun manualScrollEntry(elapsedMs: Long, scrollY: Int, maxScroll: Int): TranscriptEntry =
        TranscriptEntry(
            elapsedMs = elapsedMs,
            action = "manual-scroll",
            note = "y=$scrollY/$maxScroll",
            ok = true,
        )
}
