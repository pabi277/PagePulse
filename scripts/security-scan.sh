#!/usr/bin/env bash
# PagePulse — per-phase CI security scan (AppFlow quality gate).
# Lightweight, deterministic, zero-dependency. The full pre-launch review
# (knowledge/pre-launch-security-audit.md) happens in the release phase;
# this script only catches the embarrassing class on every push:
# committed secrets, debuggable/cleartext manifests, real ad IDs.
# License: MIT (same as the app).
set -uo pipefail
fail=0

note() { echo "::error::$1"; fail=1; }

# 1) Secret material in tracked text files (-I skips binaries like the wrapper jar)
scan() { # $1 = extended-regex, $2 = label
  local out
  out=$(git grep -nIE "$1" -- . 2>/dev/null || true)
  if [ -n "$out" ]; then
    note "$2"
    echo "$out"
  fi
}
scan 'AKIA[0-9A-Z]{16}'                      'AWS access key ID committed'
scan '-----BEGIN (RSA |EC |DSA |OPENSSH |PGP )?PRIVATE KEY' 'Private key material committed'
scan 'ghp_[A-Za-z0-9]{36}'                   'GitHub personal access token committed'
scan 'github_pat_[A-Za-z0-9_]{82}'           'GitHub fine-grained token committed'
scan 'AIza[0-9A-Za-z_\-]{35}'                'Google API key committed'

# 2) Real-looking AdMob IDs (the official TEST id 3940256099942544 is allowed)
adm=$(grep -rnE 'ca-app-pub-[0-9]{16}' app/src scripts .github 2>/dev/null || true)
adm=$(printf '%s\n' "$adm" | grep -v '3940256099942544' || true)
if [ -n "${adm// }" ]; then
  note 'Real-looking AdMob ad unit/publisher ID in tree (test IDs only until owner GATE)'
  printf '%s\n' "$adm"
fi

# 3) Manifest hardening
if grep -rn 'android:debuggable="true"' app/src/main >/dev/null 2>&1; then
  note 'android:debuggable="true" present in main manifest'
fi
if grep -rn 'usesCleartextTraffic="true"' app/src/main >/dev/null 2>&1; then
  note 'cleartext traffic enabled in main manifest'
fi
# Backup must stay off: audit history is local-only (docs/PRIVACY.md).
if grep -rn 'android:allowBackup="true"' app/src/main >/dev/null 2>&1; then
  note 'android:allowBackup="true" — audit history would leave the device'
fi
# Providers/services/receivers must never be exported (launcher activity
# and the SEND share-target are activities by design).
if grep -rn -A4 '<provider' app/src/main | grep -q 'android:exported="true"'; then
  note 'exported provider in main manifest'
fi

if [ "$fail" -ne 0 ]; then
  echo "security-scan: FAILED"
  exit 1
fi
echo "security-scan: OK (no secrets, manifest hardened, no real ad IDs)"
