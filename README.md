# Mandate

<img src="docs/mandate/brand/hero.png" alt="Mandate — verify Zcash treasury approvals inside Unstoppable Wallet" width="100%">

Community treasuries need to carry a grant decision from committee review into a wallet without changing the approved amount, recipient or memo. In **Unstoppable Wallet Android**, Mandate creates proposals, merges approvals from two of three trusted keys and prepares a ZEC payment from the signed terms.

**Team Anteiku** · Zcash Build Weekend 2026
Governance & Coordination · Unstoppable Open-Source Challenge

**[Download Android APK](https://github.com/muratkareem/mandate/releases/download/mandate-launcher-final-v3/Mandate-android-debug.apk)** · **[Demo files](https://github.com/muratkareem/mandate/releases/download/mandate-launcher-final-v3/Mandate-examples.zip)** · **[Quick start](#quick-start)**
[Architecture](#architecture) · [Security model](#security-model) · [Latest release](https://github.com/muratkareem/mandate/https://github.com/muratkareem/mandate/releases/tag/mandate-launcher-final-v3)

**2-of-3 committee approval** · **129 JVM and CLI checks passed**
Native Kotlin and Compose integration · SDK-backed shielded receiver checks · Independent Python/OpenSSL verifier

> **Mainnet demo.** Native proposal creation, approval, Zcash receiver validation and payment preparation. The zero-balance demo leaves the payment unsent. **Historical Testnet experiment.** Separate SDK wallets observed a 0.05 TAZ payment. The fresh viewing-key scan is blocked by missing viewing material. Exact output address evidence is insufficient and settlement correspondence remains partial. [Phase 13 evidence and limits](docs/mandate/PHASE13.md)

## The workshop grant

A committee may agree to a payment in chat, while the treasurer must key in the payout in a wallet. Mandate binds the amount, recipient, memo, purpose and expiry into one signed decision so the treasurer can catch discrepancies before opening Send.

[![Four screens from the released Android APK showing import, approval verification, payment review and the native ZEC draft](docs/mandate/brand/product-showcase.png)](docs/mandate/brand/product-showcase.png)

Full-size originals · [Import](docs/mandate/screenshots/final/dark-landing.png) · [Verification](docs/mandate/screenshots/final/dark-verified.png) · [Review](docs/mandate/screenshots/final/dark-prepared.png) · [Send draft](docs/mandate/screenshots/final/dark-draft.png) · [Light theme](docs/mandate/screenshots/final/light-verified.png)

## How it works

![Two committee keys sign exact ZEC terms. The wallet verifies the signatures and checks the recipient. The treasurer reviews the payment and can open an editable draft under ordinary wallet authority.](docs/mandate/brand/workflow.svg)

Approval belongs to the signed terms. The wallet owner controls the separate draft, confirmation and spending.

### Why Zcash

The active ZEC adapter and the pinned Zcash Android SDK fork inspect receiver capabilities. Mandate accepts compatible Orchard or Sapling receivers, subject to the wallet’s deposit rules, including within a Unified Address. It rejects transparent and TEX destinations even with an empty memo, and checks encrypted memo support up to 512 UTF-8 bytes. This makes the review useful for a potential shielded payment. Actual receiver selection depends on the wallet’s transaction proposal.

### Why Unstoppable Wallet

Anteiku added committee signing and verification tools, the Android review screens, shielded recipient checks and the handoff to Send. Unstoppable Wallet provides the existing self-custodial wallet, Zcash SDK integration, address checks, native Send and wallet authentication.

## Quick start

1. Download the [debug APK](https://github.com/muratkareem/mandate/releases/download/mandate-launcher-final-v3/Mandate-android-debug.apk), [SHA256SUMS](https://github.com/muratkareem/mandate/releases/download/mandate-launcher-final-v3/SHA256SUMS) and [demo ZIP](https://github.com/muratkareem/mandate/releases/download/mandate-launcher-final-v3/Mandate-examples.zip) to the same folder. Use a separate empty Android 9+ test device or compatible emulator with a system PIN. Android 36 ARM64 was verified.
2. With one test device connected and Android platform-tools installed, run the commands below. Open the app, complete onboarding and security terms if you agree, then create an empty Standard wallet. Enable ZEC and wait for its adapter to start.
3. Open **Settings → Mandates → Import mandate → Choose mandate file → Downloads → Mandate2026**. If Android Files has yet to index the folder, copy the extracted JSONs through Files.
4. Import `mandate-approved.json`. Expect **0.125 ZEC**, reviewer-a and reviewer-c verified, and reviewer-b unsigned. Open **Review payment** to see the full recipient, memo, expiry and **Prepared — payment not sent**.
5. Scroll to **Open editable ZEC draft**. Confirm the recipient screen with **Next**. The empty wallet shows **Insufficient balance**. Back returns to the verified review.
6. Import `mandate-tampered.json` for a signature failure. Try `mandate-invalid.json` for a Zcash recipient failure after two valid signatures.

```sh
shasum -a 256 -c SHA256SUMS
adb install -r Mandate-android-debug.apk
unzip Mandate-examples.zip
adb push Mandate2026 /sdcard/Download/
```

The public approval window ends **19 January 2027 at 10:46 UTC**. Use the [demo guide](DEMO.md) for all ten examples or [local provisioning](BUILD.md#verify-and-issue-documents) to run a separate committee after expiry.

## Architecture

```mermaid
flowchart TD
    APP["Android proposal and approval"] --> JSON["Signed JSON"]
    CLI["Python / OpenSSL signing tools"] --> JSON
    subgraph Mandate["Mandate authorization"]
        JSON --> VERIFY["Ed25519 verifier"]
        POLICY["Trusted committee policy"] --> VERIFY
        VERIFY --> SDK["Zcash SDK receiver validation"]
        SDK --> REVIEW["Payment review"]
        REVIEW --> PREP["Bound preparation and receipt"]
    end
    subgraph Wallet["Wallet spending authority"]
        DRAFT["Native editable Send draft"] --> CONFIRM["Ordinary wallet confirmation"]
    end
    REVIEW -->|"Explicit handoff after revalidation"| DRAFT
```

| Stage | What runs |
| --- | --- |
| Sign | [Python/OpenSSL tooling](tools/mandate.py) binds the decision to ordered, length-prefixed UTF-8 values and a domain separator. The CLI can verify endorsements independently. |
| Verify | The [Kotlin verifier](walletkit/src/main/java/io/horizontalsystems/walletkit/modules/mandate/MandateVerifier.kt) checks two distinct Ed25519 signatures against a separately trusted policy, plus schema, network, expiry, mode and integer zatoshis. |
| Validate and review | The [Zcash plugin](walletkit-chain-zcash/src/main/java/io/horizontalsystems/walletkit/chain/zcash/ZcashChainPlugin.kt) uses the SDK fork pinned at `c611f90700`. Compose displays the exact approved terms. |
| Hand off | An explicit user action rechecks freshness and the recipient before opening the existing address form and editable Send draft. The wallet owns confirmation and any subsequent signing or broadcast. |

## Security model

- The debug APK includes a public demo policy. Operators can explicitly review and trust a separate committee. Proposal imports have no authority to replace that policy. The reproduced quorum used two signing identities under one operator.
- Anyone holding the JSON can read the terms. Local signature checks authenticate approvals. Ordinary wallet network services still operate.
- Authorization and preparation are application-level. The wallet holder controls ordinary spending. The isolated Testnet replay guard depends on retained local session and PIN-level storage. The app has no shared budget enforcement.
- Mainnet preparation can return terms only or an unsigned SDK proposal. The historical Testnet execution record is separate. The public CLI checks receipt consistency and has no access to shielded chain observations.

[Full threat model and trust assumptions](docs/mandate/SECURITY.md)

## Verified release

| Check | Evidence |
| --- | --- |
| Automated tests | 34 Mandate JVM · 89 Zcash JVM · 6 Python CLI. Instrumentation compiled but was not run during this release session. |
| Android runtime | Clean onboarding, native proposal and signing, independent CLI co-signing, merge, receipt export and verification, four rejection cases, restart and Send |
| APK source | [`59146207aabb9a1e83f2b7e69b47c15517d4cfa3`](https://github.com/muratkareem/mandate/commit/59146207aabb9a1e83f2b7e69b47c15517d4cfa3) at `mandate-launcher-final-v3` |
| APK SHA-256 | `7b48ed07de3dd62cde3aa2164d69121bf97d418cadbe4761fd3ded0db6ee0997` |

**Use the APK source commit for both entries.** The verified tag identifies the version judges should review. The final launcher icon is included in the tagged APK source.

[Verification report](https://github.com/muratkareem/mandate/releases/download/mandate-launcher-final-v3/VERIFICATION.md) · [Stable fallback](https://github.com/muratkareem/mandate/releases/tag/hackathon-final-v1) · [Build](BUILD.md) · [Demo](DEMO.md) · [Submission](SUBMISSION.md) · [Brand assets](docs/mandate/brand)

## Team and provenance

**Anteiku**

- Muhammedkarim Murat · Team Lead and Software Engineer
- Nurzhas Temirbulat · Product Designer and QA Engineer

Mandate builds on [Unstoppable Wallet Android 0.53.4](https://github.com/horizontalsystems/unstoppable-wallet-android) by Horizontal Systems. The public history begins with a sanitized snapshot during Build Weekend. OpenAI Codex assisted substantially with implementation, design, tests, emulator automation, review and documentation.

[Upstream documentation](UPSTREAM.md) · [MIT license](LICENSE)
