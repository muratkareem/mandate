# Mandate · submission copy

**Project:** Mandate
**Team:** Anteiku — Muhammedkarim Murat (Team Lead & Software Engineer); Nurzhas Temirbulat (Product Designer & QA Engineer)
**Category:** Governance & Coordination
**Sponsor challenge:** Unstoppable Wallet
**One line:** Verify collective treasury approvals and review the exact Zcash payment inside Unstoppable Wallet.

## Short description

Mandate gives community treasurers a way to compare a proposed Zcash payment with a committee's signed decision. Import a mandate, verify two of three approvals, and review the amount, recipient and memo in the wallet. Editing the signed amount or supplying an invalid recipient blocks review.

## Detailed description

Community treasuries often approve spending in chat or a proposal system, while a different person manually enters the payment in a wallet. Mandate gives that person a signed record of what was approved. The local approval tool binds the network, amount in zatoshi, recipient, memo, purpose and expiry into the signed request. Unstoppable verifies the threshold using its provisioned Ed25519 public keys, applies its Zcash address and encrypted-memo compatibility checks, and presents the validated payment parameters in a native review.

The innovation is putting independently verifiable committee approval at the wallet's payment-review boundary. It supports **Governance & Coordination** through an explicit spending decision and the **Unstoppable Wallet** challenge through a native contribution to the existing Android wallet. It uses the pinned Zcash SDK integration and an Orchard receiver fixture to exercise real recipient validation.

Approval keys are separate from wallet spending keys. Verification runs locally, and the JSON stays readable to recipients of the file. The submitted review creates, signs and broadcasts no transaction. Governance is implemented at the application layer. A spending-key holder can still spend outside Mandate. The MVP has no Testnet execution, durable replay ledger or production committee custody.

**Technical stack:** Kotlin, Jetpack Compose, Unstoppable Wallet Android 0.53.4, Zcash SDK `c611f90700`, Bouncy Castle Ed25519, Python and OpenSSL.
**Verified:** 15 Mandate tests, 89 Zcash regression tests, ARM64 debug APK, valid threshold, tampered amount rejection, invalid address rejection and review-only status. Both themes were exercised in Phase 7.

## Submission fields

- GitHub URL: https://github.com/muratkareem/mandate (intended; not yet published)
- Telegram demo video post: [TELEGRAM_DEMO_POST_URL]
- Full submission commit: `git rev-parse HEAD` in the approved publication checkout
- APK download: [RELEASE_APK_URL — pending publication]

Use the final full hash from the sanitized publication repository for both entries. Its URL remains unverified until publication.

## Telegram announcement draft

Mandate brings signed treasury approvals into Unstoppable Wallet. The demo verifies two of three approvals, rejects a changed amount and an invalid recipient, and shows the exact Zcash payment with the status **Prepared — payment not sent**. Built for Governance & Coordination and the Unstoppable Wallet challenge. https://github.com/muratkareem/mandate (intended; not yet published)

## 30-second pitch

When a community approves a payment in chat, the treasurer still needs to enter the same amount and address in a wallet. Mandate brings that approval into Unstoppable. Two committee members sign the same payment details. The wallet verifies the signatures, checks the Zcash recipient and shows exactly what was approved. Change the amount and the mandate is rejected. Our MVP gives the treasurer a verified payment review, with funds untouched.

## Two form drafts · held for authorization

**Governance & Coordination.** A community treasurer imports a signed spending decision and checks that two committee members approved the same recipient, amount and memo. A change after signing blocks review.

**Unstoppable Wallet.** The native Settings → Mandates flow uses the wallet’s existing Zcash validation to prepare a review of the signed payment. The review ends at “Prepared — payment not sent”.

| Field | Governance & Coordination | Unstoppable Wallet |
|---|---|---|
| Track | Governance & Coordination | Unstoppable Wallet |
| Project GitHub | https://github.com/muratkareem/mandate (intended; not yet published) | https://github.com/muratkareem/mandate (intended; not yet published) |
| Full commit | `git rev-parse HEAD` in the approved publication checkout | `git rev-parse HEAD` in the approved publication checkout |
| Demo | [TELEGRAM_DEMO_POST_URL] | [TELEGRAM_DEMO_POST_URL] |

The team must enter registered Luma emails, a Kazakhstan +7 contact number and organization/university privately in the official form. Add teammates’ Luma emails where applicable. Record and post the demo only after the publication gate, then use the same Telegram post URL and full commit hash in both forms. Do not put registration details in this repository. [Rules](https://buildz.cash/) · [Form](https://buildz.cash/submit)

## Recording on macOS · target 2:45

1. Open the existing ARM64 emulator in a visible window. If it is running headless, close that emulator instance cleanly and relaunch the same `unstoppable36` AVD without `-no-window`, preserving its data. Use the installed verified APK and empty wallet with ZEC enabled. Push the three paired public files using [DEMO.md](DEMO.md). Open Settings → Mandates and rehearse locating Downloads.
2. Press **Shift–Command–5**, select **Record Selected Portion**, frame only the emulator, then choose your microphone under **Options**. Enable Do Not Disturb and record a quick sound/readability check.
3. **0:00–0:18:** “A treasury approves a workshop payment in chat. Mandate lets the treasurer verify exactly what the committee approved inside Unstoppable.” **0:18–0:55:** Import the approved file. “Two distinct committee keys signed this payment, and the wallet verifies both.” **0:55–1:30:** Open Review payment and show the 0.125 ZEC amount, network, recipient and memo. “The recipient and memo compatibility passed Zcash validation. Prepared — payment not sent.”
4. **1:30–2:10:** Tap Done and import the tampered file. “I changed the amount after signing. The signature check rejects it.” **2:10–2:45:** Tap Import another mandate and open the invalid file. “These signatures are valid, and the Zcash validator still rejects this recipient.”
5. Stop recording from the menu bar. Trim dead air in QuickTime Player and save the MOV, or export at 1080p if the recording has that resolution. Play it once end to end. Check 2:30–2:50 duration, audible English narration, readable status and error states, and absence of PINs, recovery screens, key files or personal information. After explicit approval and clearance, post the video in the official Telegram Submission topic, copy the post link, and verify it opens for reviewers. [Apple recording guide](https://support.apple.com/en-us/102618) · [Official form](https://buildz.cash/submit)

Final runtime verification passed on Android 36 ARM64. The release APK showed two valid approvals, the 0.125 ZEC review, both rejection cases and ordinary Send ZEC with zero balance. See the [release evidence](RELEASE_CHECKLIST.md#final-runtime-verification).
