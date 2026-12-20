<p align="center"><img src="screens/torusqrpro-icon.svg" width="96" height="96" alt="Torus QR Pro icon"></p>

<h1 align="center">Torus QR Pro</h1>

<p align="center"><b>A private QR and barcode scanner that checks links first.</b><br>A free Android app. No adverts, no tracking, no internet access.</p>

<p align="center"><a href="https://torusapps.com/torusqrpro/"><b>Download Torus QR Pro APK</b></a> &nbsp;·&nbsp; <a href="https://torusapps.com/apps/">All Torus apps</a> &nbsp;·&nbsp; <a href="https://torusapps.com/torusqrpro/privacy/">Privacy policy</a></p>

<p align="center"><img src="screens/torusqrpro-1.webp" width="220" alt="Torus QR Pro screen 1"> <img src="screens/torusqrpro-2.webp" width="220" alt="Torus QR Pro screen 2"> <img src="screens/torusqrpro-3.webp" width="220" alt="Torus QR Pro screen 3"></p>

## Open source

Torus QR Pro is free and open source under the [GNU GPL version 3](LICENSE), with the additional terms in [NOTICE](NOTICE). Anyone can read the code, check what it does and build it themselves.

- **Source code:** the [`TorusQRPro/`](TorusQRPro/) folder.
- **How it is secured:** [SECURITY.md](SECURITY.md) explains what it protects against and how.
- **Every release is checked:** the [Verify release](../../actions/workflows/verify.yml) workflow builds Torus QR Pro from this code and confirms the published APK matches it file for file (apart from its signature).
- **Forks are welcome,** but they must keep the credit "Based on Torus QR Pro by Jonathan Jackson – torusapps.com" in their About screen, use their own name and icon, and stay under GPL-3.0.
- **Questions and ideas:** [Torus Apps community](https://github.com/CustomGPTer/torus-community/discussions).

### Build it yourself

JDK 21 and the Android SDK:

```
cd TorusQRPro
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleRelease
python3 ../.github/verify_apk.py TorusQRPro.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

Without the signing files the build is left unsigned. The last line compares your build with an APK downloaded from torusapps.com or the Releases page.

## About Torus QR Pro

Torus QR Pro scans QR codes and barcodes with your camera or from photos, then shows you the real website a link goes to and warns you about lookalike, shortened, unencrypted and download links before anything opens. It also makes verified QR codes and barcodes, and it has no internet permission at all.

### Scanning

- **Camera or photo:** Rear or front camera with torch, zoom and tap to focus, or import a photo or screenshot.
- **Every common format:** QR, Micro QR, Data Matrix, Aztec, PDF417, EAN, UPC, Code 128, Code 39, ITF and more.
- **Several codes at once:** A photo with more than one code shows each one, highlighted, for you to pick.
- **Batch mode:** Scan up to 500 codes in a row, search them and export them as a CSV file.

### Link checking

- **The real website:** The domain a link actually goes to is shown in large letters, along with the full address.
- **Scam warnings:** Lookalike brand names, including ones spelled with numbers such as paypa1, shortened links, unencrypted links, numeric addresses and file downloads are all flagged.
- **Offline threat list:** Nearly 400,000 known phishing websites are checked on your phone, with nothing sent anywhere.
- **Tracking removed:** Campaign and tracking codes in a link can be stripped off before you open it.

### Private by default

- **Hidden details:** Wi-Fi passwords, contacts, payment requests and login setup codes are hidden until you reveal them.
- **Nothing opens by itself:** Every link needs your confirmation, and high-risk ones need a second one.
- **Private session:** Scan without anything being kept: no history, clipboard or exports.
- **Clipboard clearing:** What you copy from the app is cleared again after a time you choose, where Android allows it.

### Creating codes

- **Many kinds:** Websites, Wi-Fi, contacts, email, phone numbers, locations, text and 13 barcode formats.
- **Checked before saving:** Each code is read back on your phone to prove it scans correctly.
- **Ready to print:** Save as a high-resolution PNG, SVG, a printable PDF sheet or a ZIP of up to 100 codes.
- **Your colours:** Choose colours and error correction, with a contrast check so it still scans.

### History and backups

- **Encrypted history:** Off until you turn it on, then kept encrypted on your phone with a key held by Android.
- **Fingerprint or screen lock:** Optionally protect the history, or the whole app, and have it lock itself.
- **Encrypted backups:** Export your history protected by a passphrase and bring it back later.
- **You choose how long:** Keep records for a day, a week, a month, a year or for ever.

### Make it yours

- **Themes:** Obsidian and teal, graphite and amber, midnight and silver, or light.
- **One-handed scanner:** A smaller viewfinder with the buttons closer to your thumb.
- **Comfort:** Reduced motion, sound or vibration on a scan, and large text support.
- **Learn as you go:** A guide to QR scams and to the barcode formats is built in.

## Download the Torus QR Pro APK

- **Official download:** [torusapps.com/torusqrpro](https://torusapps.com/torusqrpro/), with the app's screens, release notes and privacy X-ray.
- **From GitHub:** the APK is attached to each release on the [Releases page](https://github.com/CustomGPTer/torusqrpro/releases).
- **Needs:** Android 11 or later. **Works on:** phones, tablets, foldables.
- **Updates:** the free [Torus Apps](https://torusapps.com/torusapps/) app installs every Torus app and keeps them up to date.

## Privacy

| Adverts | Trackers | Internet access |
| :---: | :---: | :---: |
| None | None | No |

Full details: [privacy policy](https://torusapps.com/torusqrpro/privacy/) and [terms of use](https://torusapps.com/torusqrpro/terms/).

---

Torus QR Pro is developed by Jonathan Jackson and is one of the free Android apps at [Torus Apps](https://torusapps.com/), all with no adverts and no tracking. Questions: [hello@torusapps.com](mailto:hello@torusapps.com).

If it's useful to you, you can [buy me a coffee](https://torusapps.com/coffee?from=github). Even one helps, and nothing is ever locked.
