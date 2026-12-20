# Torus QR Pro security

This page explains how Torus QR Pro checks codes before you act on them, in plain terms, with pointers to the code so anyone can check it.

## No internet

Torus QR Pro has no internet permission, so it can't send anything anywhere, and the build checks this (`app/build.gradle.kts`). Links open in your own browser only after you review them.

## What it does

- Reads QR codes and barcodes on the phone with ZXing-C++ and ZXing.
- Checks web addresses against a bundled database of harmful domains (stored as fingerprints), the Public Suffix List and its own rules, and warns before you open them (`ThreatDatabase.kt`, `Analysis.kt`).
- Threat database updates are imported from a file and their signature is checked first.

## What it keeps

Scan history is optional. When it is on, it is encrypted with AES-256-GCM, with a key held in Android Keystore or, if you protect it, one stretched from your passphrase with PBKDF2-HMAC-SHA256 (310,000 rounds) (`Vault.kt`). An optional fingerprint lock guards the app, screens are hidden from screenshots, and Android backup is switched off.

## Permissions

Camera (scanning), vibration and fingerprint (optional). No adverts, trackers or analytics.

## Check the APK matches this code

Every release is checked automatically: the **Verify release** workflow builds Torus QR Pro from this source and compares every file inside the published APK with its own build. The only files allowed to differ are the signature files, which only the original signing key can make, and Android's start-up speed hints in `assets/dexopt/`, which the build tools write slightly differently on each machine. You can run the same check yourself with `.github/verify_apk.py`.

## Reporting a problem

If you find a security problem, please email **hello@torusapps.com** with "Torus QR Pro security" in the subject, rather than opening a public issue. Reports are read by the developer, and confirmed issues are fixed and credited (with your permission) on torusapps.com.
