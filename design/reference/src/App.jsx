import React from 'react';
import {
  App, Page, Navbar, List, ListItem, ListInput, Button, Block,
  Preloader,
} from 'konsta/react';
import {
  Activity, Share2, FileDown, X, Calendar,
  ChevronRight, Bell, ShieldCheck, Sparkles, ArrowLeft,
} from 'lucide-react';

/* ------------------------------------------------------------------ */
/* Gallery chrome                                                      */
/* ------------------------------------------------------------------ */

function Phone({ label, badge, note, dark, large, children }) {
  return (
    <div>
      <div className={`phone-frame ${dark ? 'phone-dark' : ''} ${large ? 'lgfont' : ''}`}>
        <App
          theme="material"
          dark={dark}
          className="h-full"
          style={{ height: '100%' }}
        >
          <div
            style={{
              height: '100%',
              overflow: 'auto',
              background: dark ? 'var(--color-pp-night)' : 'var(--color-pp-bg-light)',
              color: dark ? 'var(--color-pp-ink-dark)' : 'var(--color-pp-ink)',
            }}
          >
            {children}
          </div>
        </App>
      </div>
      <div className="phone-label">
        {label}
        {badge ? <span className="badge-ext">{badge}</span> : null}
      </div>
      {note ? <div className="phone-note">{note}</div> : null}
    </div>
  );
}

/* Shipped ScoreChip uses primary teal + 8dp rounded rect (shapes.small).
   Semantic low/high colors (<60 error / ≥80 ok) are queued for follow-up. */
const ScoreChip = ({ value, dark }) => (
  <span
    className="text-[11px] font-bold px-2 py-0.5 rounded-[8px] tabular-nums"
    style={{
      background: dark ? 'var(--color-brand-primary-dark)' : 'var(--color-brand-primary)',
      color: dark ? '#003833' : '#fff',
    }}
  >
    {value}
  </span>
);

const RowTrailing = ({ value, delta, scheduled, hasReport, dark }) => {
  const muted = dark ? 'var(--color-pp-ink-dark-2)' : 'var(--color-pp-ink-2)';
  const accent = dark ? 'var(--color-brand-primary-dark)' : 'var(--color-brand-primary)';
  return (
    <span className="inline-flex items-center gap-1.5 shrink-0">
      {delta ? (
        <span
          className="text-[11px] font-semibold tabular-nums"
          style={{ color: delta.startsWith('-') ? 'var(--color-pp-error)' : accent }}
        >
          {delta}
        </span>
      ) : null}
      <ScoreChip value={value} dark={dark} />
      <Calendar size={16} style={{ color: scheduled ? accent : muted }} />
      {hasReport ? <Share2 size={15} style={{ color: muted }} /> : null}
      <ChevronRight size={16} style={{ color: muted }} />
    </span>
  );
};

const shots = ['360', '390', '430', '1280'];

/* ------------------------------------------------------------------ */
/* Screens (reconciled to shipped v0.1.0 + approved 2026-12-21)        */
/* ------------------------------------------------------------------ */

function HomeContent({ dark = false, showClipboard = false }) {
  const muted = dark ? 'var(--color-pp-ink-dark-2)' : 'var(--color-pp-ink-2)';
  const accent = dark ? 'var(--color-brand-primary-dark)' : 'var(--color-brand-primary)';
  return (
    <Page style={{ background: dark ? 'var(--color-pp-night)' : 'var(--color-pp-bg-light)' }}>
      <Navbar title="PagePulse" />
      <Block strong inset>
        <ListInput
          label="Page URL"
          type="url"
          placeholder="https://example.com"
          floatingLabel
          value=""
          readOnly
        />
        <div className="mt-3">
          <Button large onClick={() => {}}>Audit page</Button>
        </div>
        <button
          type="button"
          className="w-full text-center text-[13px] font-medium mt-2 py-1"
          style={{ color: accent, background: 'transparent', border: 0 }}
        >
          Manual watch — explore it yourself
        </button>
        {showClipboard ? (
          <div className="clip-banner mt-2">
            <div className="flex-1 min-w-0">
              <div className="text-[11px] font-semibold">URL in clipboard</div>
              <div className="text-[12px] truncate">https://clipboard.example.org/pricing</div>
            </div>
            <span className="text-[12px] font-bold px-2" style={{ color: '#00675f' }}>Use</span>
            <X size={16} />
          </div>
        ) : null}
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-1 px-1" style={{ color: muted }}>
          Past audits
        </div>
        <List strong inset>
          <ListItem
            title="news.ycombinator.com"
            subtitle="21 Dec, 07:40 · 12 findings"
            after={<RowTrailing value="78" delta="+16" scheduled hasReport dark={dark} />}
          />
          <ListItem
            title="example.com"
            subtitle="21 Dec, 06:40 · 3 findings"
            after={<RowTrailing value="91" hasReport dark={dark} />}
          />
          <ListItem
            title="news.ycombinator.com"
            subtitle="20 Dec, 07:40 · 9 findings"
            after={<RowTrailing value="62" dark={dark} />}
          />
        </List>
        <div className="text-[11px] mt-2 px-1" style={{ color: muted }}>
          Tap row to re-audit (Fix-Diff loop) · swipe left to delete · 48 dp icon targets.
        </div>
      </Block>
    </Page>
  );
}

function HomeLoading() {
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <Navbar title="PagePulse" />
      <Block strong inset>
        <ListInput label="Page URL" type="url" placeholder="https://example.com" floatingLabel value="" readOnly />
        <div className="mt-3">
          <Button large outline>Audit page</Button>
        </div>
      </Block>
      <div className="flex flex-col items-center justify-center pt-28 gap-3">
        <Preloader size="w-8 h-8" />
        <div className="text-xs" style={{ color: 'var(--color-pp-ink-2)' }}>
          Shipped state: centered CircularProgressIndicator while reading index.json
        </div>
      </div>
    </Page>
  );
}

function HomeEmpty() {
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <Navbar title="PagePulse" />
      <Block strong inset>
        <ListInput label="Page URL" type="url" placeholder="https://example.com" floatingLabel value="" readOnly />
        <div className="mt-3">
          <Button large>Audit page</Button>
        </div>
      </Block>
      <div className="flex flex-col items-center justify-center px-8 pt-24 text-center">
        <div className="text-base font-semibold">No audits yet</div>
        <div className="text-sm mt-1.5" style={{ color: 'var(--color-pp-ink-2)' }}>
          Paste a URL above, or share any page to PagePulse from your browser. Everything stays on your phone.
        </div>
      </div>
    </Page>
  );
}

function HomeError() {
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <Navbar title="PagePulse" />
      <Block strong inset>
        <ListInput label="Page URL" type="url" floatingLabel value="not-a-url" readOnly />
        <div className="text-[11px] mt-1 px-1" style={{ color: 'var(--color-pp-error)' }}>
          Enter a full address, e.g. example.com/page
        </div>
        <div className="mt-3">
          <Button large>Audit page</Button>
        </div>
      </Block>
      <div className="flex flex-col items-center justify-center px-8 pt-20 text-center gap-3">
        <div className="text-sm font-medium">Couldn’t read your audit history.</div>
        <Button onClick={() => {}}>Try again</Button>
        <div className="text-[11px]" style={{ color: 'var(--color-pp-ink-2)' }}>
          Bad URL uses inline supportingText; history read errors show this retry pane.
        </div>
      </div>
    </Page>
  );
}

function AuditProgress() {
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <Navbar
        title="Audit"
        left={<ArrowLeft size={18} className="ml-2" />}
      />
      <div className="px-4 py-2">
        <div className="text-xs font-semibold">https://news.ycombinator.com</div>
        <div className="text-sm mt-1.5">Done — Feel Score 74</div>
        <div className="flex gap-1.5 mt-2">
          {shots.map((w) => <span key={w} className="wchip wchip-done">{w}</span>)}
        </div>
        <div className="grid grid-cols-2 gap-2 mt-3">
          <Button outline large>Open report</Button>
          <Button large>Share report</Button>
        </div>
        <div className="mono-log mt-3 space-y-0.5">
          <div>+0s load — https://news.ycombinator.com</div>
          <div>+1s observe — no horizontal overflow</div>
          <div>+2s scroll · 0.25 — scrolled to 25%</div>
          <div style={{ color: 'var(--color-pp-error)' }}>+3s find-menu — no safe menu candidate !</div>
          <div>+4s capture · 1280dp — screenshot saved</div>
        </div>
      </div>
      <div className="web-area mt-3" style={{ height: 420 }}>
        Live AndroidView WebView (360–1280 dp)
      </div>
      <div className="px-4 py-2 text-[11px]" style={{ color: 'var(--color-pp-ink-2)' }}>
        Motion: 200 ms screen fade · 180 ms Open/Share reveal (Motion.kt). DONE stays open.
      </div>
    </Page>
  );
}

function ManualWatchScreen() {
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <Navbar
        title="Manual watch"
        left={<ArrowLeft size={18} className="ml-2" />}
        right={<span className="text-xs font-semibold mr-2" style={{ color: 'var(--color-brand-primary)' }}>Cancel</span>}
      />
      <div className="web-area" style={{ height: 676 }}>
        Interactive full-height WebView (watch-while-you-browse)
      </div>
      <div className="flex items-center justify-between gap-3 px-3 py-3 border-t" style={{ borderColor: '#cbd5e1', background: '#fff' }}>
        <span className="text-[12px] leading-snug" style={{ color: 'var(--color-pp-ink-2)' }}>
          Explore freely — taps and scrolls are recorded. No forms are touched.
        </span>
        <span
          className="px-4 py-2 rounded-full text-sm font-semibold text-white shrink-0"
          style={{ background: 'var(--color-brand-primary)' }}
        >
          Finish
        </span>
      </div>
    </Page>
  );
}

function ScheduleDialogScreen() {
  return (
    <div style={{ position: 'relative', height: '100%' }}>
      <HomeContent />
      <div className="scrim">
        <div className="dialog-card">
          <div className="text-xl font-semibold">Schedule re-audit?</div>
          <p className="text-sm mt-3 leading-relaxed" style={{ color: '#49454f' }}>
            PagePulse will re-audit example.com in 24 hours — same safe checks,
            entirely on your phone — and tell you whether the score improved.
            We ask for notification permission only so the result can reach you.
          </p>
          <div className="flex justify-end gap-4 mt-5 text-sm font-semibold" style={{ color: 'var(--color-brand-primary)' }}>
            <span>Not now</span>
            <span>Schedule</span>
          </div>
        </div>
      </div>
    </div>
  );
}

function ReportScreen() {
  const dims = [
    ['spacing', 8.0], ['colour', 7.0], ['typography', 8.0],
    ['consistency', 7.0], ['state', 6.0], ['motion', 7.0],
  ];
  const findings = [
    ['error', 'Horizontal overflow at 360 px — .hero-strip is 384 px wide'],
    ['error', 'Menu overlay has no exit animation (bare display:none)'],
    ['warn', 'transition: all 0.4s on .card — animates layout properties'],
    ['warn', '3 tap targets under 48 dp in the footer nav'],
    ['info', 'No prefers-reduced-motion block in styles.css'],
  ];
  return (
    <Page style={{ background: 'var(--color-pp-night)', color: 'var(--color-pp-ink-dark)' }}>
      <div className="p-4 space-y-3">
        <div>
          <div className="text-xs font-bold tracking-wider" style={{ color: 'var(--color-brand-primary)' }}>PagePulse</div>
          <div className="text-xl font-bold mt-0.5">Audit report</div>
          <div className="text-xs" style={{ color: 'var(--color-pp-ink-dark-2)' }}>news.ycombinator.com · external report.html</div>
        </div>
        <div className="rounded-[14px] p-4 border" style={{ background: 'var(--color-pp-night-2)', borderColor: '#1e2a3f' }}>
          <div className="flex items-center gap-4">
            <div className="score-ring" style={{ '--pct': 74 }}>
              <span className="text-center">
                <div className="text-3xl font-bold leading-none tabular-nums">74</div>
                <div className="text-[10px] uppercase tracking-wide" style={{ color: 'var(--color-pp-ink-dark-2)' }}>Feel Score</div>
              </span>
            </div>
            <div className="flex-1 space-y-1.5">
              {dims.map(([name, v]) => (
                <div key={name}>
                  <div className="flex justify-between text-[11px]"><span>{name}</span><span className="font-semibold tabular-nums">{v.toFixed(1)}</span></div>
                  <div className="dimbar"><i style={{ width: `${v * 10}%` }} /></div>
                </div>
              ))}
            </div>
          </div>
        </div>
        <div className="rounded-[14px] p-3 border" style={{ background: 'var(--color-pp-night-2)', borderColor: '#1e2a3f' }}>
          <div className="text-[11px] font-bold uppercase tracking-wide mb-1.5" style={{ color: 'var(--color-pp-ink-dark-2)' }}>
            Screenshots · 4 widths (w*.png)
          </div>
          <div className="shots">
            {shots.map((w) => <div key={w} className="shot">{w}</div>)}
          </div>
        </div>
        <div className="rounded-[14px] p-3 border space-y-2" style={{ background: 'var(--color-pp-night-2)', borderColor: '#1e2a3f' }}>
          <div className="text-[11px] font-bold uppercase tracking-wide" style={{ color: 'var(--color-pp-ink-dark-2)' }}>
            Findings · grouped by severity
          </div>
          {findings.map(([sev, text]) => (
            <div key={text} className="flex gap-2 items-start text-[12px] leading-snug border-b pb-1.5 last:border-0" style={{ borderColor: '#1e2a3f' }}>
              <span className={`sev sev-${sev} mt-0.5`}>{sev}</span>
              <span>{text}</span>
            </div>
          ))}
        </div>
        <div className="rounded-[14px] p-3 border" style={{ background: 'var(--color-pp-night-2)', borderColor: '#1e2a3f' }}>
          <div className="inline-flex items-center gap-1.5 px-4 py-2 rounded-[12px] text-xs font-bold" style={{ background: 'var(--color-brand-primary)', color: '#04211f' }}>
            <Sparkles size={14} /> Copy summary for AI
          </div>
          <div className="text-[11px] mt-1.5" style={{ color: 'var(--color-pp-ink-dark-2)' }}>
            150 ms press feedback (transform, filter) · bundled with findings.json + score-card.png in report.zip.
          </div>
        </div>
      </div>
    </Page>
  );
}

function FixDiffScreen() {
  return (
    <Page style={{ background: 'var(--color-pp-night)', color: 'var(--color-pp-ink-dark)' }}>
      <div className="p-4 space-y-3">
        <div>
          <div className="text-xs font-bold tracking-wider" style={{ color: 'var(--color-brand-primary)' }}>report.html · Fix-Diff card</div>
          <div className="text-xl font-bold mt-0.5">62 → 78 (+16)</div>
          <div className="text-xs" style={{ color: 'var(--color-pp-ink-dark-2)' }}>news.ycombinator.com · compared vs prior audit of same URL</div>
        </div>
        <div className="rounded-[14px] p-4 border space-y-2" style={{ background: 'var(--color-pp-night-2)', borderColor: '#1e2a3f' }}>
          <div className="flex gap-3 text-sm font-semibold">
            <span style={{ color: 'var(--color-pp-ok)' }}>+0 new</span>
            <span style={{ color: 'var(--color-pp-error)' }}>−5 fixed</span>
            <span style={{ color: 'var(--color-pp-ink-dark-2)' }}>7 unchanged</span>
          </div>
          <div className="space-y-1.5 text-[12px] pt-1">
            <div className="border-b pb-1" style={{ borderColor: '#1e2a3f', color: 'var(--color-pp-ok)' }}>
              − layout-overflow-360
            </div>
            <div className="border-b pb-1" style={{ borderColor: '#1e2a3f', color: 'var(--color-pp-ok)' }}>
              − motion-menu-exit
            </div>
            <div style={{ color: 'var(--color-pp-ink-dark-2)' }}>
              Side-by-side before/after screenshot view is not in v0.1.0 HTML — deferred to backlog.
            </div>
          </div>
        </div>
      </div>
    </Page>
  );
}

function WalkerScreen() {
  const steps = [
    ['14:02:03', 'Opened page at 360 px', 'ok', 'loaded in 1.2 s'],
    ['14:02:05', 'Scrolled to 40%', 'ok', 'no layout jumps'],
    ['14:02:07', 'Tapped menu trigger', 'ok', 'opened in 210 ms'],
    ['14:02:09', 'Closed menu', 'warn', 'no exit animation — vanished'],
    ['14:02:11', 'Opened cookie overlay', 'ok', 'scrim + slide-in'],
    ['14:02:13', 'Dismissed overlay', 'warn', 'body scroll not released'],
    ['14:02:15', 'Re-ran at 200% text', 'error', '3 elements truncated'],
  ];
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <Navbar title="Walkthrough" subtitle="clean-room Mika STUDY pattern" />
      <Block strong inset>
        <div className="space-y-2">
          {steps.map(([t, action, state, note]) => (
            <div key={t} className="step-card">
              <div className="flex-1">
                <div className="flex items-center gap-2">
                  <span className="text-[13px] font-medium">{action}</span>
                  <span className={`sev sev-${state === 'ok' ? 'ok' : state}`}>{state === 'ok' ? 'pass' : state}</span>
                </div>
                <div className="text-[12px] mt-0.5" style={{ color: 'var(--color-pp-ink-2)' }}>{note}</div>
              </div>
              <div className="step-time">{t}</div>
            </div>
          ))}
        </div>
        <div className="mt-3 text-xs" style={{ color: 'var(--color-pp-ink-2)' }}>
          Safe probes only — no forms, no purchases, no logins. Shipped app renders these as compact monospace lines.
        </div>
      </Block>
    </Page>
  );
}

function NotificationScreen() {
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <div className="notif">
        <div className="flex items-center gap-2 text-[11px] uppercase tracking-wide opacity-70">
          <Bell size={12} /> PagePulse · now
        </div>
        <div className="text-sm font-semibold mt-1">Feel score improved 62 → 78 (+16) for news.ycombinator.com</div>
        <div className="text-xs opacity-80 mt-0.5">
          Your fix closed 5 findings, 0 new. Tap to open PagePulse and review the Fix-Diff.
        </div>
      </div>
      <HomeContent />
    </Page>
  );
}

function AboutScreen() {
  return (
    <Page style={{ background: 'var(--color-pp-bg-light)' }}>
      <Navbar title="About" />
      <Block strong inset>
        <div className="flex items-center gap-3 pb-2">
          <div className="w-12 h-12 rounded-xl flex items-center justify-center" style={{ background: 'var(--color-brand-primary)' }}>
            <Activity size={24} className="text-white" />
          </div>
          <div>
            <div className="font-semibold">PagePulse</div>
            <div className="text-xs" style={{ color: 'var(--color-pp-ink-2)' }}>v0.1.0 · offline website checker</div>
          </div>
        </div>
        <List strong inset>
          <ListItem title="Privacy" subtitle="No accounts, no analytics — audits stay on your phone" chevron media={<ShieldCheck size={18} style={{ color: 'var(--color-pp-ink-2)' }} />} />
          <ListItem title="Open-source licences" subtitle="MIT app · third-party notices" chevron media={<FileDown size={18} style={{ color: 'var(--color-pp-ink-2)' }} />} />
          <ListItem title="How scoring works" subtitle="Six dimensions, motion-gate included" chevron media={<Sparkles size={18} style={{ color: 'var(--color-pp-ink-2)' }} />} />
        </List>
      </Block>
      <div className="text-center text-[11px] px-8" style={{ color: 'var(--color-pp-ink-2)' }}>
        Deferred to backlog (not in-app in v0.1.0; docs live in docs/PRIVACY.md, LICENSE, and docs/HOWTO.md).
      </div>
    </Page>
  );
}

/* ------------------------------------------------------------------ */
/* Gallery                                                             */
/* ------------------------------------------------------------------ */

export default function Gallery() {
  return (
    <div>
      <div className="gallery-header">
        <div className="flex items-center gap-2">
          <span className="text-[11px] font-bold uppercase tracking-widest" style={{ color: 'var(--color-brand-primary)' }}>
            PagePulse · UI reference · v1.0 (reconciled)
          </span>
          <span className="badge-frozen">Approved &amp; frozen · 2026-12-21</span>
        </div>
        <h1 className="text-2xl font-bold m-0 mt-1.5">Reconciled reference — matches shipped v0.1.0</h1>
        <p className="text-sm m-0 mt-1" style={{ color: '#475569' }}>
          15 phone-shaped states (390×844). Tokens frozen in <code className="mx-1">docs/UI-REFERENCE.md</code>
          — any later design change is a GATE. Seed <b>#00A99D</b> (dark <b>#00D3C3</b>) · Roboto · M3 defaults ·
          Material Icons Core · calm-but-alive motion (<b>200 / 180 / 150 ms</b>).
        </p>
      </div>
      <div className="gallery-grid">
        <Phone label="1 · Home — content" note="Manual watch link, ScoreDelta +16, schedule & share icons, always-teal ScoreChip"><HomeContent /></Phone>
        <Phone label="2 · Home — clipboard banner" note="Shipped ClipboardBanner (primaryContainer #7FF0E6) with Use & dismiss"><HomeContent showClipboard /></Phone>
        <Phone label="3 · Home — loading" note="Centered CircularProgressIndicator while reading index.json"><HomeLoading /></Phone>
        <Phone label="4 · Home — empty" note="Text-only empty state (clipboard shows independently when populated)"><HomeEmpty /></Phone>
        <Phone label="5 · Home — error" note="Inline supportingText for bad URL; retry pane for history read error"><HomeError /></Phone>
        <Phone label="6 · Home — dark" note="Dark scheme (#0B1220 / #111A2A / #00D3C3) — icon contrast fixed" dark><HomeContent dark /></Phone>
        <Phone label="7 · Home — large font (200%)" note="System font scale; trailing-action truncation fix queued for app follow-up" large><HomeContent /></Phone>
        <Phone label="8 · Audit run + DONE" note="4 width chips, mono transcript, WebView; DONE reveals Open/Share (180 ms)"><AuditProgress /></Phone>
        <Phone label="9 · Manual watch" note="Watch-while-you-browse full-height WebView + Finish button"><ManualWatchScreen /></Phone>
        <Phone label="10 · Schedule re-audit dialog" note="Shipped AlertDialog justifying POST_NOTIFICATIONS for 24 h re-audit"><ScheduleDialogScreen /></Phone>
        <Phone label="11 · Walker transcript" note="Clean-room Mika STUDY concept; app renders compact mono lines"><WalkerScreen /></Phone>
        <Phone label="12 · Notification" note="ScoreDelta.message copy (typo fixed); system stat_notify_sync icon"><NotificationScreen /></Phone>
        <Phone label="13 · Report" badge="external HTML" note="Frozen v1: dark self-contained report.html + score-card.png + report.zip"><ReportScreen /></Phone>
        <Phone label="14 · Fix-Diff" badge="external HTML" note="Frozen v1: inside report.html; side-by-side shots deferred to backlog"><FixDiffScreen /></Phone>
        <Phone label="15 · About" badge="backlog" note="Not shipped in-app in v0.1.0; docs exist in repo"><AboutScreen /></Phone>
      </div>
    </div>
  );
}
