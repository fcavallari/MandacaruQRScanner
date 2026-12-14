# Grounding summary — Mandacaru QR Scanner (Android)

## Constraints (directive — ideas that violate these are out)
- User request (Portuguese): "Eu quero escrever um leitor de QR code que envia o site lido para o mandacaru scanner para verificar se o site é seguro ou não. Esse QR code scanner será um app android."
- Subject: a NEW Android app (empty project folder /Users/fioa8c/PERSONAL/MandacaruQRScanner). It reads QR codes and, instead of opening the link, sends the URL to the user's own Mandacaru scanner and shows whether the site is safe before opening. Mandacaru is the backend; the app is the subject. Do not replace the subject (e.g., "just use VirusTotal instead").
- Assistant's stated default stack (not yet approved by user): Kotlin + Jetpack Compose, CameraX + ML Kit on-device decoding.

## Topic context (background)
Mandacaru = the user's own outside-in web malware scanner (repo /Users/fioa8c/WORK/MandacaruScanner/pnakotic; internal pitch p2-draft-mandacaru-secops.md). FastAPI + Celery + Playwright/Chrome + Postgres + Redis, one DigitalOcean droplet (4 vCPU/8 GB), single maintainer, a proof of concept the author wants SecOps (Automattic) to adopt. Its main focus lately is WooCommerce card skimmers, but it has a "URL probe" mode built for malvertising/ClickFix — the mode this app would use.

### URL probe flow (what the app would call)
- `POST /scan` {url, profile, compare_profiles=true} → 201 + task_id. No-scheme URL becomes https. 400 for non-public host (SSRF guard), 422 for non-http(s) scheme or unknown profile, 503 if queue down. Only `^https?://` accepted.
- Poll `GET /tasks/{id}/status` (queued|running|completed|failed), then `GET /tasks/{id}/results`. Artifacts (screenshots) via `GET /tasks/{id}/artifacts/{path}`.
- Loads the URL in 6 browser profiles in parallel: default (desktop), mobile-ios, mobile-android, search-clicker (from Google), facebook-android (FB in-app WebView), googlebot. Compares where each landed (cloaking).
- Records: every redirect hop (HTTP 3xx, meta refresh, JS location), popups (blocked, recorded), a click on empty space (click hijack / popunder), page behaviours (clipboard writes — ClickFix shell commands are decisive; forced downloads — executables decisive; fullscreen/keyboard lock/beforeunload/pushState flood = tech-support-scam lock), brand-impersonating credential forms, throwaway hosting/TLD, obfuscation, YARA (private Jetpack rules), full-page screenshot.
- Per-load caps: 30 s navigation, 3 s settle, 1.5 s click settle, 20 s YARA. No end-to-end URL-probe duration stated; likely tens of seconds.
- Result: final_url, malicious_score 0–1 (hand-tuned heuristics, not a model), decisive list, findings, hops, variants per profile, cloaking, yara, artifacts. No verdict string: the dashboard maps score ≥0.75 Malicious, ≥0.4 Suspicious, >0 Watch, 0 Benign (frontend/src/lib/format.ts:137-143).

### Stated constraints / weaknesses
- API has no authentication ("Don't expose it publicly as-is"); the droplet sits behind one shared password (per the P2). CORS `*`. No rate limit, no per-site cap.
- One droplet; scan capacity small. 30-day retention, then 410.
- All profiles leave from one datacenter IP: catches UA/viewport/referrer cloaking, not IP/geo cloaking. Bot checks (Cloudflare, WP Cloud) blocked 202 surveys. "Clean is not proof."
- Author's own pain points: triage time, noisy Suspicious, needs scale-out workers, known scanner identity, auth, scheduling.

### Opportunity hooks
- Mobile and facebook-android profiles exist already — a QR code is scanned on a phone, often from inside a social/chat app.
- Cloaking comparison can show "this link behaves differently on a phone than on a desktop".
- Screenshot = "see the page without visiting it".
- Gap: QR payloads that aren't http(s) (Pix/BR Code, WIFI:, tel:, smsto:, mailto:, vCard, intent://, crypto, Telegram/WhatsApp login links) have no scan path — the app must classify them locally.
- Privacy: every scanned URL goes to the backend (and is kept 30 days).

## External context (web research, this run)
- Existing "safe QR" apps are reputation-lookup based (Kaspersky QR Scanner via KSN — unknown URLs show no warning; Norton Snap safe/untested/warning; small apps that just display URL or use Safe Browsing; SafeOpen opens in an isolated browser). Enterprise: Cortex XDR iOS "scan QR before opening". None do server-side multi-profile detonation. Closest backend analog: urlscan.io (screenshots, mobile emulation, residential IPs, Live Browsing; admits some sites only analyzable from a real Android phone) — no consumer app.
- Google: Safe Browsing warns on click; Lens historically doesn't show full URL before tap; Oct 2026 on-device Gemini Nano link checks for new domains; Android 17 Live Threat Detection. Nothing QR-specific.
- Attack trends: Cloudflare Turnstile/CAPTCHA gates in front of quishing pages to keep crawlers out (Unit 42, Check Point); SpecterOps (May 2026) page waited for mouse movement and Windows UA. → "gated / didn't reach payload" should be its own state, not safe.
- Dynamic QR / shorteners (qrco.de, me-qr.com, qrs.ly) +55% then +44% YoY; destinations change after printing, links die in days → a verdict is valid only at scan time; re-check on open.
- Non-URL payloads: ~3% of QR codes are app deep links, 44.7% Telegram; 97% of Telegram QRs are login links, ~1 in 5 pages hosting one malicious; WhatsApp/Signal device-link QRs = account takeover. Payment deep links with prefilled recipients. 1,457 distinct APKs pushed via QR (forced-download detection matters). MEDUSA (USENIX Sec 2023): crafted QRs trigger hidden in-app functions.
- Brazil: Procon-SP (Sep 2026) malware swapping Pix QR + copia-e-cola on real checkouts; Pix QR in fake boletos (instant settlement); fake stickers on parking meters, fairs, restaurants; 1,041 TJ-SP fake-boleto decisions Jun 2025–Aug 2026. Official advice is manual ("check recipient name/CPF/CNPJ in bank app"). No app found that decodes BR Code (EMV: merchant name, city, Pix key, amount, CRC16) locally and flags mismatches. Dynamic Pix QR carries a URL (could go to Mandacaru).
- Volume: Kaspersky QR phishing emails 46,969 (Aug 2025) → 249,723 (Nov 2025), mostly inside PDFs; Unit 42 >11,000 malicious QR detections/day; quishing +146% Q1 2026; 68% target mobile. QR pushes users from protected PCs to unprotected phones.
- Regulators (FTC, FBI) still advise "inspect the URL" — impossible on shortened links.
- Technical: ML Kit Google Code Scanner (Play services) needs no camera permission, Google-supplied UI, returns only decoded value; full ML Kit Barcode needs CameraX + permission. Intent filters ACTION_SEND text/plain and "Open with" for http(s) let users check links from WhatsApp/email too.
- Analogies: remote browser isolation (user sees rendering, never live page); email detonation sandboxes re-scan at click time; Pix bank-app recipient confirmation ("see who gets paid before confirming").

## Past learnings
None (no repo / solutions store for this project).

## Topic axes
1. **O que o QR carrega** — reading and classifying the payload: http(s) URL vs Pix/BR Code, Wi-Fi, tel/sms, deep links, login-link QRs, crypto; what's done locally before any network call.
2. **A espera e o momento da checagem** — the scan→verdict→open flow over time: latency of tens of seconds, progressive results, background checks, re-check at open, verdict freshness.
3. **O veredicto na tela** — how safety is shown and the open/don't-open decision: screenshot, findings in plain Portuguese, gated/couldn't-check states, cloaking phone-vs-desktop, what "safe" means.
4. **A ligação com o Mandacaru** — app↔backend relationship: auth, abuse, capacity on one droplet, privacy of scanned URLs, what flows back into Mandacaru (data, new detections), self-hosted vs shared.
5. **De onde vêm os links** — inputs beyond the live camera: share target / "open with" from WhatsApp/email, QR in screenshots/images/PDFs, links in SMS; who the user is (the author, HEs, family, the public).
