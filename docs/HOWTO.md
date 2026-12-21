# PagePulse — one-page how-to

**PageSpeed tells you how fast. PagePulse tells you how it feels — and
whether your fix worked.**

## Install

1. Get `app-progress-apk` (or `signed-android-release`) from the latest
   green CI run of `pabi277/PagePulse` → open the artifact → download the
   APK → install on the phone (allow "unknown sources" when asked).

## Run an audit (≈30 s)

1. Open PagePulse → paste a URL (or **Share → PagePulse** from your
   browser; a copied link shows a one-tap banner).
2. Tap **Audit page** — the scripted walker loads the page, scrolls,
   taps one safe menu, then captures at 360/390/430/1280 px and runs the
   checks (layout, motion, a11y, hygiene, transport, 200% text).
3. **Done — Feel Score N/100** appears with dim breakdown; findings are
   saved to `findings.json`.
4. Tap **Open report** (browser) or **Share report** (ZIP: report.html +
   screenshots + score card + JSON). Use **Copy summary for AI** inside
   the report to paste everything into your AI chat.

## Prove the fix (Fix-Diff loop)

1. Fix the site → tap the same history row (re-audits the same URL).
2. The new report shows **Fix-Diff**: `62 → 78 (+16)`, `+new / −fixed /
   unchanged`; the history row shows the `+16` trend chip.

## Schedule a re-audit

1. Tap the **calendar icon** on a history row → confirm the dialog →
   notification permission is requested with the reason shown.
2. In 24 h (device online) the app re-audits headlessly and notifies
   **"Feel score improved 62 → 78"**. Tap the calendar again to cancel.

## Manual watch

**Manual watch — explore it yourself**: browse freely; taps and scrolls
are recorded, forms are never touched; **Finish** runs the checks from
where you stopped.

---

## Device pass (~15 min, Galaxy A35) — owner checklist

- [ ] Fresh install → cold start: `adb shell am start -W -n com.pabi277.pagepulse/.MainActivity` → `TotalTime` **≤ 2000 ms**
- [ ] Audit `https://example.com` end-to-end → DONE score + report opens
- [ ] Share → PagePulse from Chrome → URL prefills → audit runs
- [ ] Copy a URL → banner → one-tap audit
- [ ] Share report → ZIP lands in Drive/Gmail attach flow
- [ ] Copy summary for AI → pastes into a chat cleanly
- [ ] Schedule re-audit → airplane mode → notification appears when back online (≤24 h window; or temporarily set delay for the test)
- [ ] Airplane-mode core flow: history, report open, dark mode, 200% font all work offline
- [ ] TalkBack pass: read score, run actions, row buttons announce
- [ ] No ads/billing anywhere (n/a by design)

**Stop before submit** — submission is the owner's click, never the agent's.
