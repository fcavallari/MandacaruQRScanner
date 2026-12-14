# Survivors — run 7c3e9a1f
1. Pix "quem vai receber" decoded on phone (A; readback option; saved payees) — axis 1
2. Verdict screen: one action, one prohibition, "não consegui ver" never green, screenshot as answer, profile by source (D+E+F+G) — axis 3
3. Porta do app in front of Mandacaru: per-install auth, rate limit, short-TTL verdict cache (M+N, X2) — axis 4
4. Login/device-link QR barrier + local one-liners for other payloads + instant local checks (B+C) — axis 1
5. Open what was seen, re-check at open (J + X1, Q folded) — axis 2
6. Share target: links and images from WhatsApp/email/gallery (R) — axis 5
7. Don't detonate single-use/personal links (O) — axis 4
Rejected: H (latency premise refuted: 6 profiles already parallel; capacity point folded into 3), I, K, L, P, Q (into 5), S, T, U, X3; C/E/F/G merged.
Verifier corrections: challenge metadata only in site path (engine.py:1070-1086), not in URL-probe results (api/main.py:198-215); compare_profiles=false honored (engine.py:391) but latency ~same (engine.py:381-383).
