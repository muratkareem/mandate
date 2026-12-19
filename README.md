# Mandate

**Committee approvals and review-only Zcash payments.**

A community treasury can agree to pay for a workshop in a group chat. When the treasurer opens the wallet, they still need to know whether the recipient, amount and memo match that decision. Mandate brings the signed decision into Unstoppable Wallet as a reviewable Zcash payment.

The intended workflow ends with a private Zcash payment. This MVP stops at validated preparation and displays **Prepared — payment not sent**.

<img src="docs/mandate/screenshots/phase11/after-verified.png" alt="Two committee approvals verified in Unstoppable" width="245"> <img src="docs/mandate/screenshots/phase11/after-prepared.png" alt="Zcash payment review with exact amount and review-only status" width="245"> <img src="docs/mandate/screenshots/phase11/after-rejected.png" alt="Mandate rejected after its signed amount was changed" width="245">

**Category:** Governance & Coordination
**Challenge:** Unstoppable Wallet
**Team:** Anteiku — Muhammedkarim Murat (Team Lead & Software Engineer); Nurzhas Temirbulat (Product Designer & QA Engineer).

## From approval to payment review

1. Create a JSON mandate and use two distinct Ed25519 approval keys to sign the same payment details.
2. Import it under **Settings → Mandates**. The app checks both signatures against the three public keys provisioned in the build.
3. Inspect the exact amount, network, recipient and memo. Edits to the signed payload invalidate approvals.

Mandate uses Unstoppable's Zcash plugin to validate the recipient against the active ZEC wallet and check encrypted memo compatibility. The reviewed Orchard address comes from a public upstream fixture. The demo creates no transaction and performs no on-chain memo encryption. Verification takes place on the device. Anyone given the JSON can read its contents.

## Install the demo APK

Download the **debug APK** and `SHA256SUMS` from the [Phase 11 release](https://github.com/muratkareem/mandate-public/releases/tag/phase11-visual). The [public demo fixtures](docs/mandate/fixtures/) are checked into this repository. [Build and verification evidence](docs/mandate/PHASE11_VISUAL_RELEASE.md).

```sh
shasum -a 256 -c SHA256SUMS
adb devices -l
adb install -r Mandate-0.53.4-phase11-visual-debug.apk
adb shell am start -W -n io.horizontalsystems.bankwallet.dev/io.horizontalsystems.bankwallet.dev.MainLauncherAlias
```

Use an ARM64 emulator or ARM device, ideally Android 16 (API 36), with a test screen lock. Complete intro and **New Wallet → Standard → Create** on a fresh profile. Enable ZEC in Coin Manager. Keep the wallet empty and let the app create its own test wallet. The debug APK uses an Android debug signing key; it is intended only for empty test wallets.

Open **Settings → Mandates → Import mandate → Choose mandate file → Downloads**. The checked-in public JSON fixtures match the distributed APK and expire **2026-12-26 19:45:38 UTC**. The [three-minute demo](DEMO.md) includes transfer commands and recovery steps.

## Build from source

Use JDK 17, Android SDK Platform 37.0, Build Tools 36.0.0, platform-tools, Python 3.10+ and OpenSSL with Ed25519 support. Set `JAVA_HOME` and `ANDROID_HOME` to their install locations. Add the JDK and Android platform-tools to `PATH`. Install Android SDK packages with `sdkmanager` and accept the required SDK licenses.

```sh
sdkmanager 'platforms;android-37.0' 'build-tools;36.0.0' platform-tools
./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug
adb install -r app/build/outputs/apk/base/debug/app-base-debug.apk
```

The wrapper selects Gradle 9.6.0. The project pins AGP 9.4.1 and Zcash SDK `c611f90700`. The checked-in public committee matches the demo fixtures, so build it as is. To create your own demo committee, run `python3 tools/mandate.py init` before building and regenerate the fixtures with [DEMO.md](DEMO.md). Keep the generated private keys in ignored local files.

## Architecture and trust

Kotlin and Compose provide the native flow. A local Python/OpenSSL tool creates approvals. The app uses Bouncy Castle for Ed25519 verification, with all payment fields covered by a domain-separated, length-framed payload. A read-only screen receives immutable validated payment details and has no signing or broadcast capability.

The threshold is a governance policy inside Mandate. A wallet key holder can spend outside the feature. Repeated review is allowed within the approval window. There is no execution or replay ledger. The current application uses Mainnet validation. Testnet execution and production committee key custody are future work.

The frozen implementation is `1ca5b388d19aa4ac722131bfe7e3757324832c9c`. The sanitized build passed 15 Mandate and 89 Zcash tests. The final APK passed the runtime checks on Android 36 ARM64, including both rejection cases and access to ordinary Send ZEC. See [audit evidence](AUDIT.md) and [Phase 11 release verification](docs/mandate/PHASE11_VISUAL_RELEASE.md).

## Attribution

Mandate adds local committee approval tooling, native verification and read-only review to **Unstoppable Wallet Android 0.53.4** by Horizontal Systems. The wallet, Zcash SDK integration and native components were reused. [Upstream README](UPSTREAM.md) · [MIT license](LICENSE) · [Upstream repository](https://github.com/horizontalsystems/unstoppable-wallet-android)

## Sanitized publication

This repository is a clean source snapshot, not the complete upstream Git history. It derives from Unstoppable Wallet Android 0.53.4 (`c1ba4d41c70471a0634e50d7a5a984570881bd28`) and Mandate implementation `1ca5b388d19aa4ac722131bfe7e3757324832c9c`. The upstream source and license notices are preserved. Inherited third-party API credentials and the upstream test keystore were removed. Optional social, market, NFT, swap, analytics and third-party chain services may be unavailable without separately provisioned credentials. The Mandate demo needs none of these services. Do not put private provider credentials into a distributable APK.
