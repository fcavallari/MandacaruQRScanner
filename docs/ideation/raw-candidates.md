# Raw candidates (merged, deduped) — run 7c3e9a1f

Frames: P=pain, I=inversion, L=leverage, A=analogy, B=assumption/constraint.
Raw total ~46 → 21 deduped + 3 combinations.

A. Pix/BR Code decoded on phone: "who gets paid" card, CRC16, key-type mismatch, saved payees per place; readback variant (user names payee first). [L7, I1, P5, B1, A1] axis 1
B. Login/device-link QR interceptor (Telegram/WhatsApp/Signal), default Cancel; + local one-liners for WIFI/tel/sms/intent/crypto. [I2, P4, B2, A2] axis 1
C. Instant local layer (<100 ms): shorteners, punycode, IP host, throwaway TLDs, APK links; decides whether backend scan is worth it. [I6 tier0, B9] axis 2
D. "Couldn't check" first-class, never green; server-decided verdict vocabulary for URL probe (engine.py:1077 already sets challenge). [L2, P2, B3] axis 3
E. Decision-first verdict screen: one action, one sentence as a prohibition (hazard label), phone-victim reweighting; findings behind "Por quê?". [I5, A4, P3] axis 3
F. Screenshot as the answer: view without visiting; Open secondary. [B4] axis 3
G. Profile chosen by source (camera→mobile-android, FB share→facebook-android) + paired screenshots for cloaking. [B8, A5] axis 3
H. Fast first answer (compare_profiles=false, mobile-android) then six-profile upgrade; progressive status / first decisive ends wait. [L5, P1, B14] axis 2
I. Scan-ahead: fire POST /scan when a stable URL is in viewfinder. [I3] axis 2
J. Re-verify on open: open final_url, phone re-resolves redirect chain (no render) and compares to mobile-android variant (positive pay). [I4, B5, A3] axis 2
K. Printed QR history on device: same sticker, destination changed. [B6] axis 2
L. Quarantine inbox: scan now, decide later, WorkManager, offline. [B13] axis 2
M. Gateway/broker in front of Mandacaru: per-install tokens, Play Integrity, rate limit, only URL probe, queue ETA. [L1, P6, B11] axis 4
N. Shared verdict cache keyed by normalized URL, short TTL, hash-prefix lookup; hotspot rescans. [L4, I6 tier1, B10] axis 4
O. Single-use/private link guard (tokens, reset links, boleto ids): don't detonate blindly. [P7] axis 4
P. App as sensor / feedback loop: opt-in sightings + "was this right?" labels to tune scorer. [L3, I7, B7] axis 4
Q. Opted-in phones as carrier-IP probes for geo/IP cloaking. [B12] axis 4 (overlaps J)
R. Inputs beyond camera: share target text/image/PDF, "Open with", gallery. [L6, I8, P8, B15] axis 5
S. Family mode vs analyst mode + dashboard deep link for HEs. [B16, L6] axis 5
T. Canary credentials on phishing forms (dye pack), reusing checkout-run machinery. [A6] axis 4
U. Human second read for the Suspicious band (author / SecOps on-call). [A7] axis 5

Combinations:
X1. Verdict pipeline "no balcão": C (instant) → H (fast first answer) → J (re-verify at open).
X2. "Porta do app": M + N as one gateway (auth + cache + ETA) — the precondition to leave the author's phone.
X3. Sticker memory: A saved payees + K history = known physical codes per place.
