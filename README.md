# Mandate

**Verify a committee’s decision before spending ZEC in Unstoppable Wallet.**

Team Anteiku · Muhammedkarim Murat and Nurzhas Temirbulat · Zcash Build Weekend 2026
Governance & Coordination · Unstoppable Wallet Open-Source Challenge

A grant committee agreed to pay 0.125 ZEC for a workshop. How does the treasurer know the amount, recipient and memo still match the agreement? Mandate checks the signed decision on Android, shows who approved it and checks whether the active Zcash wallet supports the recipient. The treasurer can then open an editable draft in the wallet’s standard Send flow.

<img src="docs/mandate/screenshots/final/dark-landing.png" width="230" alt="Import a signed mandate"> <img src="docs/mandate/screenshots/final/dark-verified.png" width="230" alt="Two committee signatures verified"> <img src="docs/mandate/screenshots/final/dark-draft.png" width="230" alt="Separate ZEC draft with zero available balance">

[Download debug APK](https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/Mandate-0.53.4-hackathon-final-debug.apk) · [SHA256SUMS](https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/SHA256SUMS) · [Demo files](https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/Mandate-examples.zip) · [Release](https://github.com/muratkareem/mandate/releases/tag/hackathon-final-v1)

## Quick start

1. Use a separate Android 9+ device or compatible emulator with a system PIN. We tested Android 36 ARM64. Download the three files above to one directory. With platform-tools and one test device connected, run the commands below.
2. Open Unstoppable, complete onboarding, read and accept all nine security terms if you agree, then create an empty Standard wallet. Enable ZEC and wait for its adapter to start. Keep the wallet empty.
3. Open **Settings → Mandates → Import mandate → Choose mandate file → Downloads → Mandate2026**. If the folder is empty, refresh Android Files or copy the extracted JSONs with the Files app.
4. Open **mandate-approved.json**. Expect reviewer-a and reviewer-c verified, reviewer-b unsigned, 0.125 ZEC and “Fund the community workshop”. Tap **Review payment**. Read the full recipient, memo and expiry. “Prepared — payment not sent” describes this review.
5. Scroll to **Open editable ZEC draft**. Check the address and tap **Next**. The empty wallet shows insufficient balance. Back out. The draft carries no approval status. Any edits require a fresh committee decision to count as approved.
6. Import **mandate-tampered.json** for a signature mismatch. Try **mandate-invalid.json** for a Zcash recipient failure after two valid signatures. See the [complete fixture guide](DEMO.md).

```sh
shasum -a 256 -c SHA256SUMS
adb install -r Mandate-0.53.4-hackathon-final-debug.apk
unzip Mandate-examples.zip
adb push Mandate2026 /sdcard/Download/
```

APK SHA-256 `3a43980cae4bcb9ae768123cbaa01a8f5426a74fb7667429a5ccd8b0b482dd31`

The public approval window ends **19 January 2027 at 10:46 UTC**. Expiry is enforced. For a new committee or later demonstration, follow [local provisioning and build instructions](BUILD.md).

## How it works

```text
Committee CLI → signed JSON → Android verifier ← pinned committee asset
                                    ↓
                       Zcash adapter and receiver checks
                                    ↓
                       immutable payment review
                                    ↓ explicit action and fresh checks
                       wallet recipient form → editable Send draft
                                    ↓ separate wallet authorization
                       ordinary wallet spending boundary
```

[Python and OpenSSL](tools/mandate.py) and the [Kotlin verifier](walletkit/src/main/java/io/horizontalsystems/walletkit/modules/mandate/MandateVerifier.kt) use the same ordered length-prefixed UTF-8 fields and domain separator. Two distinct trusted Ed25519 keys must sign the exact payload. The wallet checks policy, network, review mode, time, integer zatoshis and input bounds before opening review.

The [Zcash plugin](walletkit-chain-zcash/src/main/java/io/horizontalsystems/walletkit/chain/zcash/ZcashChainPlugin.kt) uses the wallet’s pinned Zodl Android SDK fork at `c611f90700`. Rust receiver inspection checks for Sapling or Orchard capability, including within Unified Addresses. Active wallet and network rules still apply, including restrictions on Sapling deposits. Transparent and TEX recipients fail even with an empty memo. The limit is 512 UTF-8 bytes. Only a transaction proposal could establish actual receiver selection.

## Trust and privacy

- Trust the APK, embedded public keys, local clock, signing operators and device integrity. The three demonstration keys are controlled by one operator. Signer IDs represent keys. A compromised quorum can approve malicious details.
- Anyone with the JSON can read the decision, recipient, amount, identifiers, signatures and memo. Protect files, screenshots and backups. Use public examples only. Review happens locally. The wallet’s normal sync and network services still operate.
- A mandate authenticates intent. It cannot restrict the wallet key holder, prevent repeated review or enforce single spending. The draft uses Mainnet validation. It does not inherit the committee’s approval, expiry or any spending restriction. Compare details again. No signing or broadcast occurs during the demonstration.
- The release is debug-signed. Production custody, on-chain threshold enforcement, private distribution, a replay ledger and integrated Testnet execution remain outside this prototype. See [architecture and threat model](docs/mandate/SECURITY.md).

## Verification

19 Mandate JVM tests, 89 Zcash JVM tests and 3 Python tests passed. The tests include cross-language vectors. The release was exercised on the existing test emulator. [Commands and runtime evidence](RELEASE_CHECKLIST.md) · [Build](BUILD.md) · [Demo](DEMO.md) · [Submission](SUBMISSION.md)

## Team and provenance

| Anteiku member | Role recorded in the previous project release |
| --- | --- |
| Muhammedkarim Murat | Team Lead & Software Engineer |
| Nurzhas Temirbulat | Product Designer & QA Engineer |

The pre-existing foundation is [Unstoppable Wallet Android 0.53.4](https://github.com/horizontalsystems/unstoppable-wallet-android) by Horizontal Systems. We reused its self-custodial wallet, chain integration, address checks, Send screens, authentication and Compose components. [Upstream documentation](UPSTREAM.md) · [MIT license](LICENSE)

Anteiku’s contribution includes the governance document format, signing tool, local verification, committee display, review and ZEC draft handoff. The public history begins with a sanitized snapshot during Build Weekend. Earlier development timing cannot be fully reconstructed from that snapshot. The final iteration adds receiver enforcement, independent CLI verification, refreshed examples and the draft bridge. OpenAI Codex assisted substantially with implementation, design iteration, tests, emulator automation, review and documentation.
