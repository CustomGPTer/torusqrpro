# Torus QR Pro 1.0.5

Copyright Jonathan Jackson. Privacy by design.

A local-first Kotlin Android application for scanning, inspecting and creating QR and supported linear/matrix barcode formats. The app has no INTERNET permission; decoding, inspection, generation and threat-list matching occur on-device.

## Build

Install JDK 17 or 21, the Android SDK platform 35 and Android Build Tools 34.0.0 or later. Set `ANDROID_HOME` or configure the SDK in Android Studio. Use the supplied Gradle wrapper.

For a signed release, put the supplied `torusqrpro-release.jks` beside `settings.gradle.kts` and export `TORUS_STORE_PASSWORD` and `TORUS_KEY_PASSWORD` using the values in the private handover. Run `./gradlew assembleRelease`. The output is `app/build/outputs/apk/release/app-release.apk`.

Run `./gradlew testReleaseUnitTest lintRelease` for the supplied local tests and Android lint. `./gradlew :app:releaseLibraries` prints the exact resolved runtime modules.

## Design and data

- Scan: CameraX and ZXing-C++, front/rear camera, torch where present, zoom, configurable region, rotation/inversion attempts, batch sessions, image imports and highlighted multi-code image results.
- Analyse: structured content, non-executing URL inspection, actual registrable domain, explainable risk findings, local domain lists, masked sensitive values, tracking parameter review, raw data and comparison. Browser actions always require explicit user input.
- Create: QR and supported barcode encoders, per-code round-trip verification, styling, PNG/SVG, printable PDF and batch PNG ZIP export.
- History: off by default, AES-256-GCM encrypted device-keystore-backed vault, optional biometric/device credential gate, retention and categorisation. Password-protected backups use PBKDF2-HMAC-SHA256 and AES-GCM.
- Settings: secure and incognito modes, themes, reduced motion, local statistics if explicitly enabled, scanner controls and privacy education.

The risk assessment is advisory. It never proves a destination is safe, cannot follow redirects or inspect current web content, and may give false positives or miss recent threats. Internationalised domains are flagged and displayed using their ASCII representation as well as readable Unicode where available. Imported image decoding is limited by image resolution, focus and damage to the encoded symbol.

## Offline intelligence maintenance

The release includes a fingerprint representation of the Public Suffix List snapshot dated 7 December 2026 and a signed active-domain snapshot from Phishing.Database. See the `app/src/main/assets` licence and notice files. Source data is not contacted while the app runs.

Use the upstream public suffix list from https://publicsuffix.org/list/public_suffix_list.dat. Obtain ICU4J 76.1 from Maven Central for the maintenance tools (Unicode/ICU license; not bundled in the installed app). Run `java -cp icu4j-76.1.jar tools/SuffixPack.java <downloaded-list> app/src/main/assets/public_suffix.tqps`. The converter keeps exact, wildcard and exception rules independent and uses UTS #46 non-transitional normalisation, matching the Android implementation's policy.

To prepare an updated threat import, use a properly licensed, curated domain-only file, the maintained snapshot date, and the original release keystore:

`java -cp icu4j-76.1.jar tools/ThreatPack.java <domain-list> YYYY-MM-DD "Source name and licence" torusqrpro-release.jks <output.tqdb> <positive-revision>`

The app validates the signature, snapshot date and revision before installing a newer update. Legacy signed TQDB1 data remains readable; newer TQDB2 packages provide an explicit revision. Distribute the signed data file through your own established release channel. Never publish or distribute the private signing key or its passwords. The application cannot download the update itself.

## Version 1.0.5

The brand lookalike check now also catches names spelled with look-alike characters: digits for letters (paypa1, g00gle, amaz0n, h5bc), "rn" for "m" and "vv" for "w". Official domains of the listed brands are still never flagged. New unit test DetectionQualityTest.lookAlikeCharacterBrandsAreFlagged covers both the caught and the ordinary cases.

## Version 1.0.4

Create › Location now shows a plain message ("Enter latitude and longitude as decimal numbers…") when a coordinate is missing or not a number, instead of Android's internal parser text such as "empty String". Counts now read correctly in the singular (1 saved code, 1 code found, 1 scan, 1 unique code). No permissions, data formats, package name or signing key have changed.

## Version 1.0.3 validation

The follow-up release adds process-scoped vault coordination and typed recovery, strict bounded backup records, durable merge accounting, actual-snapshot risk cache keys, session-bound imports, process-owned clipboard expiry, full geographic validation, international domain recognition, canonical EAN/UPC and extended Code 39 verification, UTF-8 PDF417 supplementary text, binary-code inspection, foreground camera gating, cancellable PDF rendering, and theme/accessibility improvements. Data Matrix supports international BMP text; supplementary Unicode characters are explicitly rejected with a QR/Aztec alternative. `RELEASE_VALIDATION.md` records each of the 36 audit items and the outstanding hardware acceptance procedures.

Run `./gradlew testReleaseUnitTest lintRelease assembleDebugAndroidTest`. Unit tests exercise import accounting, explicit retention, batch admission, byte identity, Unicode Data Matrix, Wi-Fi interoperability and controlled threat quality fixtures. Android instrumentation covers native formats (including an independent Micro QR fixture generated using Segno 1.6.6, which is not a runtime dependency), multiple/rotated/inverted codes, native IDN normalisation, rendered PDF cells, isolated encrypted-vault and backup round trips, manifest/data inspection and dock navigation. Run `./gradlew connectedDebugAndroidTest` on a dedicated test device or emulator; it is not a substitute for S23/S25 hardware acceptance. Biometrics, permission changes and camera focus/torch/rotation require explicit device testing. An interrupted protection transition is journalled in preferences; the app retains the stricter lock state until the authenticated migration is completed. A no-op replacement does not erase the existing vault. See `RELEASE_VALIDATION.md` for the acceptance checklist and audit coverage.

## Maintainer notes

Use the same application ID and release key for every update. Increase the version code monotonically. Keep the separate Torus Apps manifest filter in the launcher activity. The custom launch logo and vector icon are part of the source project.
