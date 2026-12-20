# Torus QR Pro 1.0.3 — quality acceptance

Developer: Jonathan Jackson. Privacy by design.

## Version 1.0.3 — second follow-up audit closure map

The 36 recommendations from the 1.0.2 audit are implemented or covered by the following explicit regression/physical acceptance criteria. No unexecuted hardware test is described as passed.

| # | Release response |
|---:|---|
| 1 | Process-wide repository owns the vault, shared mutex and durable revision across Activity recreation. |
| 2 | Typed recovery states distinguish transient errors from invalid keys and damaged data; replacement allowed only after explicit verified recovery. |
| 3 | Nested exceptions classified consistently; maintenance-write errors are not labelled as corruption. |
| 4 | Journalled protection changes display pending state and authenticated retry; stricter gating retained. |
| 5 | One retention decision for committed merge; separate expiry, capacity, duplicate and excluded accounting. |
| 6 | Bounded pre-read and per-record serialization limits; no complete unbounded JSON array construction. |
| 7 | Erasure reports records removed separately from incomplete key cleanup. |
| 8 | Strict UTF-8, record schema, timestamp, raw hex and identifier validation; malformed or duplicate records rejected, preserving prior vault. |
| 9 | Report cache keys include actual immutable snapshot and explicit custom-list revision. |
| 10 | Threat and backup imports coordinated in model scope, bound to original session, not transient screen composition. |
| 11 | Immutable photo-request token includes session and private-mode generation; stale selections canceled. |
| 12 | Process-owned clipboard marker/expiry with foreground retry; platform limitations remain. |
| 13 | Geographic decimal-coordinate/altitude/reference-system/uncertainty validation, including malformed and tiny coordinates. |
| 14 | Scheme-less internationalised domains analysed with advisory warnings. |
| 15 | Generic ITF distinguished from ITF-14 product identification. |
| 16 | PDF417 supplementary UTF-8 byte encoding and explicit Data Matrix supplementary-character limitation; QR/Aztec alternative. |
| 17 | Canonical checked EAN-13/UPC-A equivalence including computed check digit and leading zero. |
| 18 | Basic/extended Code 39 verification uses matching reader mode and rejects mismatched content. |
| 19 | Validated and encoded email recipient independently of subject/body; plus-address fidelity. |
| 20 | Decimal coordinates plus optional coordinate-bound Android map label; clear location semantics. |
| 21 | QR error-correction controls appear only for QR; other formats use format-defined correction. |
| 22 | Cancellation checkpoints during PDF page construction and rendered-page verification. |
| 23 | Seekable verification file is unlinked before writing content, and descriptor cleanup is scoped. |
| 24 | Superseded CameraX control operations ignored; latest request determines displayed failure. |
| 25 | Live preview geometry included in camera binding keys. |
| 26 | Foreground/session-bound camera callback and torch disabled at full batch. |
| 27 | Identity-based bitmap ownership and stale/canceled-result cleanup. |
| 28 | Photo re-analysis keeps previously seen identities; only genuinely newly decoded results count. |
| 29 | Controlled character-range copying through the owned clipboard, unavailable when external actions are disabled. |
| 30 | Native binary/mixed/unknown encoding distinguished from decoded text; exact hex available, no embedded actions. |
| 31 | Bright Torus accent retained on the dark splash in Light theme. |
| 32 | Theme-aware finder modules and private indicator colour. |
| 33 | Explicit maximum 29-minute authenticated session and matching option. |
| 34 | Stable history snapshot and virtualized bounded list. |
| 35 | Two-second branded animation followed by distinct secure loading state if initialization runs longer. |
| 36 | Expanded JVM and Android regression suites plus the physical S23/S25 acceptance checklist below. Actual Samsung hardware not available in the build environment. |

## Version 1.0.2 — previous audit closure map

The following implementation/test coverage corresponds to the 1.0.1 quality audit. Hardware-dependent items require a real device and are explicitly not represented as executed hardware tests.

| Audit item | Version 1.0.2 response |
|---|---|
| 1 | Encrypted state invalidation and reload before serialised mutations if session, lock or private state changes. |
| 2 | Persist migration journal before ciphertext migration; preserve stricter protection on interruption; resume after authentication. |
| 3 | Require nonempty retained replacement and keep existing vault on no-op. |
| 4–5 | Deterministic import/save accounting and tests for additions, duplicates, excluded items, expiry/capacity. |
| 6–8 | Central expiry-aware external/history authorization, foreground/session masking, conservative structured-field hiding and secure background windows. |
| 9–10 | Single active picker/export request, stated incomplete-file behaviour on provider failure, bounded exports and finally-based byte cleanup. |
| 11–12 | Distinct authentication/key/storage errors and non-destructive recovery guidance. Android security credential removal requires a verified backup and explicit user recovery. |
| 13–14 | Printable ASCII WPA/WEP checking and hexadecimal keys; compact Data Matrix ECI encoding and exact international round-trip tests. |
| 15–19 | Capacity-aware batch admission and pause, active session camera gating, real preview viewport, display-rotation tracking, camera-control failure feedback. |
| 20–21 | Single-flight image decode, stale-result disposal, explicit private-mode policy (local photo inspection and manual batch values; no document imports/exports). |
| 22–24 | Avoid unnecessary vault rewrite; explicit retention policy and encrypted record/byte capacity indicators. |
| 25 | Canonical byte identities and format-aware record identity. |
| 26–27 | Bounded, cancellable ZIP and rendered-cell PDF verification before handing files to document provider. Physical printer output remains device/printer-dependent. |
| 28–30 | Clock-specific threat-data message, Android and JVM IDN checks, deterministic controlled benign/list-match corpus. These are not measurements of universal real-world phishing detection. |
| 31–32 | Revised report cache with privacy clearing and bounded capacity, rate-limited reusable feedback tone and lifecycle cleanup. |
| 33–35 | Expanded instrumented native-format, Micro QR, multicode, rotated, inverted image tests; manual camera/image checklist below. |
| 36 | Retention/accounting unit tests and Android vault/backup tests; manual authentication and recovery checklist below. |
| 37–38 | Adaptive scaled dock and compact splash, no decorative scanner animation in reduced-motion mode; manual TalkBack/device/performance checklist below. |
| 39 | Release credential certificate/identity/manifest build guard and signed package verification requirements. |
| 40 | Stable dependency versions retained; resolve exact runtime modules, run lint and review dependency maintenance advisories before upgrades. |

## Automated release gate

1. Use JDK 17+ and Android SDK 35. Supply the original key and passwords privately. Run `./gradlew assembleRelease testReleaseUnitTest lintRelease assembleDebugAndroidTest`.
2. Verify the release signature and certificate hash with `apksigner verify --verbose --print-certs`, and 16 KB ZIP alignment with `zipalign -c -P 16 -v 4`.
3. Inspect the compiled manifest: package `uk.jj.torusqrpro`, versionName 1.0.3, versionCode 4, minSdk 30, targetSdk 35, separate Torus filter, no INTERNET, no automatic backup. Confirm all four ABIs.
4. Verify source and ZIP hashes, signed data assets and original key fingerprint. Retain the five-file private release hand-back.
5. On a dedicated Android device run `./gradlew connectedDebugAndroidTest`. The test APK includes the native-format fixtures, PDF and vault checks. Do not equate compilation with executed instrumentation.

## Manual Galaxy S23/S25 qualification (each device separately)

Record device model, Android/One UI version, display size/scale, test date, pass/fail, and any issue. Use ordinary benign data and owner-created test symbols. Keep test scans local. Test installation over 1.0.2 using the same key before testing a clean install.

| Area | Acceptance criteria |
|---|---|
| Camera and focus | Rear/front, permission deny/grant/revoke, touch focus, zoom, torch supported/unsupported, resume and tab switching. No stale result changes tabs. |
| Orientation / crop | Portrait, 90/180/270 degree rotations, landscape and tablet; displayed reticle matches the actual decode region. |
| Accuracy | Known benign QR/Micro QR, Data Matrix, Aztec, PDF417, all listed linear formats; exact text/raw bytes and correct format. Try inverted, angled, moderately worn and dimly lit samples; report recovery limits accurately. |
| Images | Gallery and screenshot import, large JPEG/PNG, EXIF orientation, rotated and contrast-adjusted multi-code photographs; correct highlights and selection; rapid taps do not queue unbounded decoding. |
| Batch | Collect 500 distinct codes, verify one feedback per admitted result, pause at cap, clear/resume, verify exact local count. |
| Generate | Unicode QR/Data Matrix/Aztec/PDF417, WPA/WEP validity, vCard, email, photo, location and batch CSV; verify PNG, SVG, A4 rendered PDF, ZIP; physically scan representative printouts. |
| File operations | Cancel picker, rotate, return to background, select another tab, provider failure, duplicate request; only the original authorized request is completed and failures are clearly reported. |
| Privacy | Incognito clears scan state when backgrounded; history disabled by default; no automatic browser, email, payment, download or network action; clipboard auto-clear where OS permits; secure screen while sensitive or backgrounded. |
| Vault | Enable, retain, extend/reduce retention, duplicate import/merge, expired backup replacement rejection, successful recovery, favorite/category persistence, erase, export/import, password rejection; use separate test data. |
| Authentication | History-only and whole-app protection, device PIN/biometric, timeout, app restart/background, interruption during protection transition; validate recovery with a known backup before resetting data. |
| Visual | Cold start splash and branding, dock flush to bottom usable edge, no overlap with status/gesture bars, compact landscape splash, 200% font scale, TalkBack, keyboard and reduced motion. |
| Performance | Continuous scan 10 minutes, batch 500, history 5,000, export large batches, repeated photo import; monitor frame smoothness, memory, temperature and battery. |

No website or release listing is created by the project. Offline assessment is advisory; it does not prove a site safe or inspect live content.
