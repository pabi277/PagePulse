import React from 'react';
import {
  App, Page, Navbar, List, ListItem, ListInput, Button, Block, Chip,
  Preloader, Progressbar,
} from 'konsta/react';
import {
  Link2, Activity, ClipboardPaste, Share2, FileDown, Check, X,
  AlertTriangle, ChevronRight, Search, Bell, ShieldCheck, Sparkles,
} from 'lucide-react';

/* ------------------------------------------------------------------ */
/* Gallery chrome                                                       */
/* ------------------------------------------------------------------ */

function Phone({ label, note, dark, large, children }) {
  return (
    <div>
      <div className={`phone-frame ${large ? 'lgfont' : ''}`}>
        <App
          theme="material"
          dark={dark}
          className="h-full"
          style={{ height: '100%' }}
        >
          <div style={{ height: '100%', overflow: 'auto', background: dark ? 'var(--color-pp-night)' : undefined }}>
            {children}
          </div>
        </App>
      </div>
      <div className="phone-label">{label}</div>
      {note ? <div className="phone-note">{note}</div> : null}
    </div>
  );
}

const ScoreChip = ({ value }) => (
  <span
    className="ml-auto text-white text-[11px] font-bold px-2 py-0.5 rounded-full"
    style={{ background: 'var(--color-brand-primary)' }}
  >
    {value}
  </span>
);

const shots = ['360', '390', '430', '1280'];

/* ------------------------------------------------------------------ */
/* Screens                                                              */
/* ------------------------------------------------------------------ */

function HomeContent() {
  return (
    <Page>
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
          <Button large rounded={false} onClick={() => {}}>
            <Link2 size={18} className="mr-2" /> Audit page
          </Button>
        </div>
        <p className="text-xs mt-2" style={{ color: 'var(--color-pp-ink-2)' }}>
          Or share a link to PagePulse from your browser — one tap to audit.
        </p>
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-1 px-1" style={{ color: 'var(--color-pp-ink-2)' }}>
          Past audits
        </div>
        <List strong inset>
          <ListItem
            title="news.ycombinator.com"
            subtitle="Today · 14:02 · 4 widths · 12 findings"
            after={<ScoreChip value="78" />}
            chevron
            media={<Search size={20} className="text-black/50" />}
          />
          <ListItem
            title="example.com/pricing"
            subtitle="Today · 11:47 · 4 widths · 3 findings"
            after={<ScoreChip value="91" />}
            chevron
            media={<Search size={20} className="text-black/50" />}
          />
          <ListItem
            title="staging.internal.tools"
            subtitle="Yesterday · 21:15 · 4 widths · 27 findings"
            after={<span className="ml-auto text-white text-[11px] font-bold px-2 py-0.5 rounded-full" style={{ background: 'var(--color-pp-error)' }}>41</span>}
            chevron
            media={<Search size={20} className="text-black/50" />}
          />
        </List>
      </Block>
    </Page>
  );
}

function HomeLoading() {
  return (
    <Page>
      <Navbar title="PagePulse" />
      <Block strong inset>
        <ListInput label="Page URL" type="url" floatingLabel value="https://shop.example.in" readOnly />
        <div className="mt-3">
          <Button large rounded={false} outline>
            <Preloader size="w-4 h-4" className="mr-2" /> Auditing…
          </Button>
        </div>
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-2 px-1" style={{ color: 'var(--color-pp-ink-2)' }}>
          Loading page at 360 px
        </div>
        <div className="space-y-3">
          {[92, 76, 84].map((w, i) => (
            <div key={i} className="rounded-xl p-3" style={{ background: '#f1f5f9' }}>
              <div className="h-3 rounded mb-2" style={{ width: `${w}%`, background: '#e2e8f0' }} />
              <div className="h-3 rounded" style={{ width: `${w - 25}%`, background: '#e2e8f0' }} />
            </div>
          ))}
        </div>
        <div className="mt-4">
          <Progressbar progress={35} />
        </div>
      </Block>
    </Page>
  );
}

function HomeEmpty() {
  return (
    <Page>
      <Navbar title="PagePulse" />
      <Block strong inset>
        <ListInput label="Page URL" type="url" placeholder="https://example.com" floatingLabel value="" readOnly />
        <div className="mt-3">
          <Button large rounded={false}>Audit page</Button>
        </div>
      </Block>
      <div className="flex flex-col items-center justify-center px-8 pt-16 text-center">
        <div className="w-16 h-16 rounded-full flex items-center justify-center mb-4" style={{ background: 'color-mix(in srgb, var(--color-brand-primary) 14%, white)' }}>
          <Activity size={28} style={{ color: 'var(--color-brand-primary)' }} />
        </div>
        <div className="text-base font-semibold">No audits yet</div>
        <div className="text-sm mt-1" style={{ color: 'var(--color-pp-ink-2)' }}>
          Paste a URL above, or share any page to PagePulse from your browser. Everything stays on your phone.
        </div>
        <div className="mt-4">
          <Chip large><ClipboardPaste size={14} className="mr-1 inline" /> Clipboard empty</Chip>
        </div>
      </div>
    </Page>
  );
}

function HomeError() {
  return (
    <Page>
      <Navbar title="PagePulse" />
      <Block strong inset>
        <ListInput label="Page URL" type="url" floatingLabel value="not-a-url" readOnly />
        <div className="mt-3">
          <Button large rounded={false}>Audit page</Button>
        </div>
        <div className="mt-3 rounded-xl p-3 flex gap-2 items-start" style={{ background: '#fee2e2' }}>
          <AlertTriangle size={18} className="text-red-700 shrink-0 mt-0.5" />
          <div>
            <div className="text-sm font-semibold text-red-800">Couldn’t load the page</div>
            <div className="text-xs text-red-700 mt-0.5">
              “not-a-url” isn’t a valid address. Check the URL, or your connection, then try again.
            </div>
          </div>
        </div>
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-1 px-1" style={{ color: 'var(--color-pp-ink-2)' }}>
          Past audits
        </div>
        <List strong inset>
          <ListItem title="news.ycombinator.com" subtitle="Today · 14:02" after={<ScoreChip value="78" />} chevron />
        </List>
      </Block>
    </Page>
  );
}

function AuditProgress() {
  const steps = [
    { w: '360', state: 'done', note: 'captured · 9 checks' },
    { w: '390', state: 'done', note: 'captured · 7 checks' },
    { w: '430', state: 'active', note: 'rendering…' },
    { w: '1280', state: 'queued', note: 'queued' },
  ];
  return (
    <Page>
      <Navbar title="Auditing" subtitle="news.ycombinator.com" />
      <Block strong inset>
        {steps.map((s) => (
          <div key={s.w} className="flex items-center gap-3 py-2.5 border-b last:border-0" style={{ borderColor: '#e2e8f0' }}>
            <div className="w-8 h-8 rounded-full flex items-center justify-center text-[11px] font-bold"
              style={{
                background: s.state === 'done' ? 'var(--color-brand-primary)' : s.state === 'active' ? '#e2e8f0' : '#f1f5f9',
                color: s.state === 'done' ? '#fff' : '#64748b',
              }}>
              {s.state === 'done' ? <Check size={14} /> : s.w}
            </div>
            <div className="flex-1">
              <div className="text-sm font-medium">{s.w} px width</div>
              <div className="text-xs" style={{ color: 'var(--color-pp-ink-2)' }}>{s.note}</div>
            </div>
            {s.state === 'active' ? <Preloader size="w-4 h-4" /> : null}
          </div>
        ))}
        <div className="mt-3">
          <Progressbar progress={58} />
        </div>
        <div className="mt-1 text-xs flex justify-between" style={{ color: 'var(--color-pp-ink-2)' }}>
          <span>Walking page · measuring feel</span><span>~6 s left</span>
        </div>
        <div className="mt-3">
          <Button outline large rounded={false}><X size={16} className="mr-1" /> Cancel</Button>
        </div>
      </Block>
    </Page>
  );
}

function ReportScreen() {
  const dims = [
    ['Spacing & alignment', 8], ['Colour & tokens', 7], ['Typography', 8],
    ['Component consistency', 7], ['State finish', 6], ['Motion & feel', 7],
  ];
  const findings = [
    ['error', 'Horizontal overflow at 360 px — .hero-strip is 384 px wide'],
    ['error', 'Menu overlay has no exit animation (bare display:none)'],
    ['warn', 'transition: all 0.4s on .card — animates layout properties'],
    ['warn', '3 tap targets under 48 dp in the footer nav'],
    ['info', 'No prefers-reduced-motion block in styles.css'],
  ];
  return (
    <Page>
      <Navbar title="Report" subtitle="news.ycombinator.com" />
      <Block strong inset>
        <div className="flex items-center gap-5">
          <div className="score-ring" style={{ '--pct': 78 }}>
            <span className="text-center">
              <div className="text-3xl font-bold leading-none">78</div>
              <div className="text-[10px] uppercase tracking-wide" style={{ color: 'var(--color-pp-ink-2)' }}>Feel Score</div>
            </span>
          </div>
          <div className="flex-1 space-y-1.5">
            {dims.map(([name, v]) => (
              <div key={name}>
                <div className="flex justify-between text-[11px]"><span>{name}</span><span className="font-semibold">{v}/10</span></div>
                <div className="dimbar"><i style={{ width: `${v * 10}%` }} /></div>
              </div>
            ))}
          </div>
        </div>
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-1" style={{ color: 'var(--color-pp-ink-2)' }}>
          Screenshots · 4 widths
        </div>
        <div className="shots">
          {shots.map((w) => <div key={w} className="shot">{w}</div>)}
        </div>
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-1" style={{ color: 'var(--color-pp-ink-2)' }}>
          Findings · 12 total
        </div>
        <div className="space-y-2">
          {findings.map(([sev, text]) => (
            <div key={text} className="flex gap-2 items-start rounded-xl p-2.5" style={{ background: '#f8fafc', border: '1px solid #e2e8f0' }}>
              <span className={`sev sev-${sev} mt-0.5`}>{sev}</span>
              <span className="text-[13px] leading-snug">{text}</span>
            </div>
          ))}
        </div>
      </Block>
      <Block strong inset>
        <div className="grid grid-cols-2 gap-2">
          <Button large rounded={false}><Sparkles size={16} className="mr-1" /> Copy for AI</Button>
          <Button large rounded={false} outline><Share2 size={16} className="mr-1" /> Share</Button>
          <Button large rounded={false} outline><FileDown size={16} className="mr-1" /> ZIP bundle</Button>
          <Button large rounded={false} outline><Activity size={16} className="mr-1" /> Compare fix</Button>
        </div>
      </Block>
    </Page>
  );
}

function FixDiffScreen() {
  return (
    <Page>
      <Navbar title="Fix-Diff" subtitle="news.ycombinator.com" />
      <Block strong inset>
        <div className="flex items-stretch gap-3">
          <div className="flex-1 rounded-xl p-3 text-center" style={{ background: '#f1f5f9' }}>
            <div className="text-[10px] uppercase" style={{ color: 'var(--color-pp-ink-2)' }}>Before</div>
            <div className="text-2xl font-bold">62</div>
            <div className="text-[10px]" style={{ color: 'var(--color-pp-ink-2)' }}>Dec 19, 21:10</div>
          </div>
          <div className="flex items-center">
            <ChevronRight size={20} style={{ color: 'var(--color-brand-primary)' }} />
          </div>
          <div className="flex-1 rounded-xl p-3 text-center" style={{ background: 'color-mix(in srgb, var(--color-brand-primary) 12%, white)' }}>
            <div className="text-[10px] uppercase" style={{ color: 'var(--color-pp-ink-2)' }}>After</div>
            <div className="text-2xl font-bold" style={{ color: 'var(--color-brand-primary)' }}>78</div>
            <div className="text-[10px]" style={{ color: 'var(--color-pp-ink-2)' }}>Today, 14:02</div>
          </div>
        </div>
        <div className="mt-1 text-center text-xs font-semibold" style={{ color: 'var(--color-pp-ok)' }}>
          ▲ +16 — 5 fixed, 0 new, 7 unchanged
        </div>
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-1" style={{ color: 'var(--color-pp-ink-2)' }}>Changed findings</div>
        <div className="space-y-2">
          <div className="flex gap-2 items-start rounded-xl p-2.5" style={{ background: '#dcfce7', border: '1px solid #bbf7d0' }}>
            <Check size={14} className="text-green-700 mt-0.5 shrink-0" />
            <span className="text-[13px] text-green-900">Fixed — horizontal overflow at 360 px (.hero-strip)</span>
          </div>
          <div className="flex gap-2 items-start rounded-xl p-2.5" style={{ background: '#dcfce7', border: '1px solid #bbf7d0' }}>
            <Check size={14} className="text-green-700 mt-0.5 shrink-0" />
            <span className="text-[13px] text-green-900">Fixed — menu overlay now animates out (240 ms)</span>
          </div>
          <div className="flex gap-2 items-start rounded-xl p-2.5" style={{ background: '#fef3c7', border: '1px solid #fde68a' }}>
            <AlertTriangle size={14} className="text-amber-700 mt-0.5 shrink-0" />
            <span className="text-[13px] text-amber-900">Still open — 3 tap targets under 48 dp</span>
          </div>
        </div>
      </Block>
      <Block strong inset>
        <div className="text-[11px] font-bold uppercase tracking-wide mb-1" style={{ color: 'var(--color-pp-ink-2)' }}>Side by side · 360 px</div>
        <div className="grid grid-cols-2 gap-2">
          <div className="shot" style={{ aspectRatio: '9/14' }}>before</div>
          <div className="shot" style={{ aspectRatio: '9/14' }}>after</div>
        </div>
      </Block>
    </Page>
  );
}

function WalkerScreen() {
  const steps = [
    ['14:02:03', 'Opened page at 360 px', 'ok', 'loaded in 1.2 s'],
    ['14:02:05', 'Scrolled to 40%', 'ok', 'no layout jumps'],
    ['14:02:07', 'Tapped ☰ menu', 'ok', 'opened in 210 ms'],
    ['14:02:09', 'Closed menu', 'warn', 'no exit animation — vanished'],
    ['14:02:11', 'Opened cookie overlay', 'ok', 'scrim + slide-in'],
    ['14:02:13', 'Dismissed overlay', 'warn', 'body scroll not released'],
    ['14:02:15', 'Re-ran at 200% text', 'error', '3 elements truncated'],
  ];
  return (
    <Page>
      <Navbar title="Walkthrough" subtitle="agent session · 7 steps" />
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
          Safe probes only — no forms, no purchases, no logins.
        </div>
      </Block>
    </Page>
  );
}

function NotificationScreen() {
  return (
    <Page>
      <div className="notif">
        <div className="flex items-center gap-2 text-[11px] uppercase tracking-wide opacity-70">
          <Bell size={12} /> PagePulse · now
        </div>
        <div className="text-sm font-semibold mt-1">Feel score improved 62 → 78 ✓</div>
        <div className="text-xs opacity-80 mt-0.5">
          news.ycombinator.com — your fix closed 5 findings,0 new. Tap to see the Fix-Diff.
        </div>
      </div>
      <HomeContent />
    </Page>
  );
}

function AboutScreen() {
  return (
    <Page>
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
          <ListItem title="Privacy" subtitle="No accounts, no analytics — audits stay on your phone" chevron media={<ShieldCheck size={18} className="text-black/50" />} />
          <ListItem title="Open-source licences" subtitle="MIT app · third-party notices" chevron media={<FileDown size={18} className="text-black/50" />} />
          <ListItem title="How scoring works" subtitle="Six dimensions, motion-gate included" chevron media={<Sparkles size={18} className="text-black/50" />} />
        </List>
      </Block>
      <div className="text-center text-[11px] px-8" style={{ color: 'var(--color-pp-ink-2)' }}>
        Page loads the page you ask for. Nothing else leaves this device.
      </div>
    </Page>
  );
}

/* ------------------------------------------------------------------ */
/* Gallery                                                              */
/* ------------------------------------------------------------------ */

export default function Gallery() {
  return (
    <div>
      <div className="gallery-header">
        <div className="text-[11px] font-bold uppercase tracking-widest" style={{ color: 'var(--color-brand-primary)' }}>
          PagePulse · UI reference · draft v0.1
        </div>
        <h1 className="text-2xl font-bold m-0 mt-1">Agent-generated design — pending owner approval</h1>
        <p className="text-sm m-0 mt-1" style={{ color: '#475569' }}>
          Phone-shaped states (390×844). Tokens below are candidates for freeze in
          <code className="mx-1">docs/UI-REFERENCE.md</code> — approve, correct, or reject in chat.
          Seed <b>#00A99D</b> · Roboto · 4/8 spacing · calm-but-alive motion personality (agent default, reversible).
        </p>
      </div>
      <div className="gallery-grid">
        <div>
          <Phone label="1 · Home — content" note="URL field, Audit, history with score chips"><HomeContent /></Phone>
        </div>
        <div>
          <Phone label="2 · Home — loading" note="Skeletons + per-width progress"><HomeLoading /></Phone>
        </div>
        <div>
          <Phone label="3 · Home — empty" note="First-run state + clipboard hint"><HomeEmpty /></Phone>
        </div>
        <div>
          <Phone label="4 · Home — error" note="Inline error, history stays usable"><HomeError /></Phone>
        </div>
        <div>
          <Phone label="5 · Home — dark" note="Dark scheme from same seed" dark><HomeContent /></Phone>
        </div>
        <div>
          <Phone label="6 · Home — large font (200%)" note="System font scale survival" large><HomeContent /></Phone>
        </div>
        <div>
          <Phone label="7 · Audit in progress" note="Four widths, cancel, time estimate"><AuditProgress /></Phone>
        </div>
        <div>
          <Phone label="8 · Report" note="Feel Score dial, 6 dimensions, shots, actions"><ReportScreen /></Phone>
        </div>
        <div>
          <Phone label="9 · Fix-Diff" note="Before → after, changed findings, side-by-side"><FixDiffScreen /></Phone>
        </div>
        <div>
          <Phone label="10 · Walker transcript" note="Mika-style step log (STUDY, clean-room)"><WalkerScreen /></Phone>
        </div>
        <div>
          <Phone label="11 · Notification" note="Scheduled re-audit result"><NotificationScreen /></Phone>
        </div>
        <div>
          <Phone label="12 · About" note="Privacy, licences, scoring"><AboutScreen /></Phone>
        </div>
      </div>
    </div>
  );
}
