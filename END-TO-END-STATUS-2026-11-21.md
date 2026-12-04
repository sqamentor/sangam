# Sangam: पूरी स्थिति एक जगह (2026-11-21, लगभग 03:40 UTC)

लिखने वाला: Sangam integrator (session local_a6ce8b46). स्रोत: `WAIVER-AND-PARKED-REGISTER.md` की हर row (83 lines दोबारा पढ़ीं), joint ledger, GO-LIVE-RESUME, lane reports और CI runs.

## Owner का आदेश (Sangam chat, 2026-11-21)
सिर्फ security-level की चीज़ें waive रह सकती हैं; बाकी हर waived या parked चीज़ आज develop और complete हो। पूरी process end to end चाहिए, कुछ छूटे नहीं।

## 1. Process अब तक, क्रम से
1. 2026-11-19: demo.ifms.dev पर Sangam images लगीं (अभी live: `demo-0c3ef79140fa`, source `bac3d46b`), production mode, tenant `GOI.FIN`. Deploy सिर्फ IFMS करता है।
2. Live step 2c (seats, postings) दो बार fail हुआ। Root cause: loader हर run में वही Idempotency-Key भेजता था और server पुराना 409 जवाब दोहराता था। Fix: key हर run में नई (branch `fix/demo-loader-api`).
3. Browser से sign-in बंद मिला (E-22): Cloudflare Access दो sign-in calls रोकता है। Owner ने IFMS chat में two-path bypass approve किया; 01:39 UTC तक लागू नहीं दिखा।
4. Sign-in fail होने पर UI कुछ नहीं दिखाता था (E-23): fix हो गया।
5. Authorization defect (E-24): कोई भी signed-in व्यक्ति header में seat का नाम भेजकर उस seat का काम कर सकता था। Fix हो गया; live image में अभी defect है, इसलिए नई image तक `/sangam/` सिर्फ owner के लिए।
6. Officers को UI में seat नहीं मिलती थी (E-30): fix हो गया।
7. Tenant के लिए कोई workflow pack deploy नहीं था (E-25): दो settings lines और server restart से 149 packs deploy होते हैं; tested।
8. Owner का निर्णय "Add bill journey" (E-26): sandbox tenant bill journey के बाहरी checks का जवाब simulator data से देगा; exact list owner को image से पहले दिखानी है। Lane चल रही है।
9. Owner का निर्णय (IFMS chat): 2c और 3a अगली image के साथ, एक ही host visit में, पहले database copy।
10. सारे fixes एक branch पर हैं: `int/next-demo-image` (worktree `D:\sgw\next-image`), अब tip `42439c36` = demo source + loader + seat + sign-in + packs + integration branch (dot-tenant fix सहित)। `2c07f047` तक CI green है (H2 6045 tests, PostgreSQL 85, 0 failures); `42439c36` का CI चल रहा है, नतीजा अभी नहीं।

## 2. Waivers: कौन-सी security की हैं (रह सकती हैं) और कौन-सी नहीं
| Row | क्या | Security? | स्थिति / आज क्या |
|---|---|---|---|
| W-1 | Upload की गई files के लिए malware scanner नहीं | हाँ | Waiver रहता है। बंद करने के लिए host पर ClamAV image download चाहिए: owner की हाँ चाहिए |
| W-3 | Dependency scan बिना NVD key | हाँ | Waiver रहता है जब तक owner key store नहीं करते (`/shared/security/nvd-api-key`); फिर मैं scan दोबारा चलाकर बंद करूँगा |
| W-4 | Key separation के लिए एक बार का bootstrap start | हाँ | हो चुका, एक ही start के लिए था |
| W-2 | GL export IFMS से जुड़ा नहीं | नहीं | Sangam की तरफ़ बन चुका; IFMS का GL endpoint नहीं है। आज Sangam अकेले पूरा नहीं कर सकता: IFMS को बताया, IFMS की तरफ़ का काम |
| W-5 | GOI.FIN के लिए sandbox payment और payee | नहीं | असली PFMS / verified-payee system चाहिए, जो demo host पर नहीं है। Owner ने आज इसे bill journey के लिए बढ़ाने का निर्णय दिया। यह टकराव owner को बताया है (नीचे प्रश्न 1) |

## 3. Security के अलावा हर चीज़: आज किस lane में
| Rows | काम | Lane / स्थिति |
|---|---|---|
| E-19, E-21 | Loader fix, organisation नाम "OneIFMS" | हो गया, branch में |
| E-23 | Sign-in error दिखाना | हो गया, branch में |
| E-24, E-30 | Seat authorization, officers की seats | हो गया, branch में |
| E-25 | Packs deploy | हो गया, branch में |
| E-15 | Tenant id में dot | हो गया, अब next-image branch में merged (CI चल रहा है) |
| E-26, BA-0001 | Bill journey के checks sandbox से | Lane SANDBOX-BILL चल रही है |
| E-29, E-31, E-32 | Seat के बचे points (leave over REST, delegation, Teams tab, refusal code, audit) | Lane SEAT-LEFTOVERS शुरू |
| E-33 | Bootstrap tenant को packs अपने-आप, pack selection, बचे points | Lane PACKS-BOOTSTRAP शुरू |
| P-1..P-5, E-2, E-3 | CSRF के तीन निर्णय, kubeconform, phpunit, दो tests | Lane PARKED-DECISIONS शुरू |
| E-27, E-20, L-3, L-2, L-7 | Loader के points, runbook, UI walkthrough | Lane LOADER-WALKTHROUGH शुरू |
| E-1 | 2 CodeQL "sentry-access-token" alerts (security) | Integrator आज देखेगा (read-only) |

## 4. जो आज Sangam lanes से पूरा नहीं हो सकता, और क्यों
| Row | क्या | कारण |
|---|---|---|
| L-8 | CAA, GRO, PIO-1 seats पर कोई व्यक्ति नहीं | व्यक्ति IFMS data से आते हैं; IFMS के पास नहीं हैं |
| L-5 | Demo पर platform administrator नहीं | Identity provider में platform issuer चाहिए: owner / IFMS का निर्णय |
| L-6 | कोई payment rail या IFMS connector नहीं | हर connector URL के लिए owner की नई हाँ; असली systems demo host पर नहीं |
| E-22 | Browser sign-in | Owner का Cloudflare change |
| E-28 | Idempotency का नियम (code और document अलग) | Owner का निर्णय चाहिए (प्रश्न 2) |
| P-6, P-7, P-8 | IFMS के 6 निर्णय, DPDP counsel के 11 points, 0.1.0 के बाद का roadmap | Owner / counsel |
| P-9 | UI: English default, theme choice, icons, UX4G | Design session का Phase 3 owner ने अभी approve नहीं किया; UX4G का licence नहीं मिला |
| E-4, E-11, E-14, E-16 | syft/cosign, Maven Central BOMs, Playwright browsers step | CI infrastructure; कुछ में download चाहिए: आज नहीं शुरू किया, अगला क़दम |
| E-10 | DPDP document diff | Counsel के जवाब पर निर्भर |
| E-12 | Owner machine का Git Bash टूटा | Owner machine पर reinstall (download) |
| Main push, tag v0.1.0 | GitHub main अभी `71646cc7`; कोई v0.1.0 tag नहीं | Owner-signed push gate |

## 5. Owner से प्रश्न (एक-एक करके पूछे जाएँगे)
1. W-5: sandbox payment functional waiver है, security नहीं। असली PFMS के बिना इसे हटाया तो bill journey payment पर रुकेगी। रखें या हटाएँ?
2. E-28: idempotency का नियम।
3. E-33(a): bootstrap tenant को packs कैसे मिलें (lane पहले specification देखेगी)।
4. Sandbox की exact connector list (lane report के बाद)।
5. "Sandbox" badge और `SANGAM_ENV_LABEL: demo` के दिखने वाले शब्द।

## 6. क्या verify नहीं हुआ
- Demo host और बनी हुई live image पर कुछ भी नहीं चलाया; सब CI में H2 और PostgreSQL पर।
- Oracle, SQL Server, MySQL पर नए fixes नहीं चले।
- असली browser में sign-in नहीं देखा।
- `42439c36` का CI नतीजा अभी नहीं आया; चार नई lanes उसी पर बनी हैं।
- "आज पूरा" की गारंटी नहीं दे सकता: हर lane का नतीजा cross-check के बाद ही "done" लिखा जाएगा।
- Numerical confidence: verification results are available. Numerical confidence remains unverified.

## 7. Resume
Lane briefs: `sangam-handoff\lanes\2026-11-21T0300_SANDBOX-BILL-E-26.md` और चार `2026-11-21T0330_*.md`. Worktrees: `D:\sgw\sandbox-bill`, `seat-left`, `packs-boot`, `parked-dec`, `loader-walk`, `next-image`. कोई lane रुके तो उसकी brief से दोबारा शुरू करें; committed काम दोबारा नहीं।
