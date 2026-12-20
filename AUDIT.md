> Historical checkpoint. For the current release see the [final guide](README.md). The shared fixtures have since been refreshed.

# Mandate submission audit

## Baseline and scope

Audited clean `codex/mandate-mvp` at `e67fce4` against Unstoppable Wallet Android 0.53.4 (`c1ba4d4`). The Phase 6 brief served as the requirements baseline because `MANDATE_SPEC.md` was unavailable. Starting debug APK SHA-256 was `1b72a31de5ba5e70c9d9bad149742c44c02467c0be230e6eb76802aef202bb0c`. This review covers the Mandate diff, the upstream address and memo boundaries it calls, and the native demo journey.

## Findings

| Priority | Finding | Disposition |
|---|---|---|
| P0 | No submission-blocking issue identified in the review-only path. | Approval verification and exact ZEC parameter review cover the mandatory demo. The review carries no spend capability. |
| P1 | Policy checked key length and distinct encodings. Invalid points in a locally provisioned policy should fail before document verification. | Use the installed Bouncy Castle public-key validator and cover an invalid policy in tests. |
| P1 | Static address recognition could precede the active adapter being ready. Memo checks used only presence of a support result. | Require the active ZEC adapter. Require the plugin to report encrypted memo support and enforce its byte limit. |
| P1 | Supplementary Unicode format characters were outside the UTF-16 character check. A non-progressing stream read could spin. | Validate Unicode code points and stop on zero-byte stream progress. |
| P1 | Light-theme snapshots showed low contrast on amber buttons and gray detail labels. The reviewed amount blended into supporting fields. | Use the existing high-contrast secondary buttons and clarify the amount hierarchy. |
| P1 | The demo handoff needs public fixtures matching the policy in the shipped APK. | Provide three matching public JSON documents with the local submission artifacts, and document their expiry and regeneration. |
| P2 | Testnet execution, persistent history, production key custody and localization. | Outside this submission scope. |

## Security and requirements

- Scheme 1 signs all twelve fields using the fixed domain and length-framed UTF-8. The native verifier uses Ed25519Signer. Import rejects unknown, duplicate and oversized fields, noncanonical base64url signatures, unsupported versions and execution modes, invalid timestamps and out-of-range integer zatoshi. Time checks use the device clock.
- The build trusts three locally provisioned public keys. Two distinct authorized keys must verify. Closing and reopening a document revalidates the same immutable signed parameters. The approvals do not live on-chain and the committee does not control the wallet's spending keys.
- The app compares the signed network against the upstream Mainnet configuration and validates recipients through the registered Zcash SDK plugin. It checks encrypted-memo compatibility when a memo is present. No transaction, fee estimate, confirmation or on-chain memo encryption is produced by Mandate review.
- A still-valid signed document can be reviewed multiple times. There is no execution receipt, spent marker, nonce ledger or deduplication. With the signing and broadcast paths absent, repeated review cannot cause a duplicate payment.
- All demonstration keys are generated on one host and stored outside the tracked source and APK. Testnet execution, release signing and production key custody fall outside the verified demo.

## Judge perspective

Subjective readiness estimate, scored against the provided weights. These are internal estimates.

| Criterion | Estimate | Evidence |
|---|---:|---|
| Functionality | 26/30 | Native review and genuine approvals. Execution is outside this MVP. |
| Use of Zcash | 19/25 | Mainnet-network and real SDK address and memo checks. No transaction or chain state change. |
| Usefulness and creativity | 17/20 | Treasury approval presented inside the wallet with failed verification explained. |
| Privacy and security | 13/15 | Offline approval checks and isolated review. Demo key custody and local-clock assumptions remain. |
| Code and documentation | 9/10 | Verified build, negative tests, reproducible demo and preserved upstream attribution. |
| **Total** | **84/100** | Highest demo leverage is showing the valid and changed documents consecutively. |

## Final verification

- `./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug --console=plain` exited 0. A separate run with `--rerun` executed both test tasks, with **15 Mandate and 89 Zcash tests passed** and zero failures, errors or skips.
- Final debug APK `app/build/outputs/apk/base/debug/app-base-debug.apk`, SHA-256 `a2dbe8c1df1a9707d088d068f73e13c419328f199d33a70a25dbf7b359eb9e75`. ADB returned install success and cold starts into MainActivity. The archive contains the public policy asset. No demo PEMs were found in the APK.
- On `unstoppable36` (320×640, API 36, ARM64), both native themes accepted the fresh 2-of-3 approval, showed **Prepared — payment not sent** and preserved the exact 0.125 ZEC, Orchard recipient and memo. Both themes rejected the modified amount by signature and the independently approved invalid recipient by Zcash address validation. On light theme the native Markets, Balance and ordinary Send ZEC regression passed.
- Inspected seven captures per theme, including the scrolled review and both rejection states. The app retains native 56 dp primary action targets and scrolls long payment details. The pattern #1 palette change in the AI-slop review replaced low-contrast light-theme amber actions with native inverse controls. Labels and the amount hierarchy improved scanability. The loading state was reviewed in source. The live file imports resolved too quickly for a stable loading capture.
- The signed broadcast-mode test rejected the document before wallet validation. A source check found no proposal creation, signing or broadcast call in Mandate. No transactions were initiated on either network.
- The local evidence archive contains 14 screenshots. Selected captures and the three matching public JSON files are under `docs/mandate/`. The approval window ends at **2026-12-26 19:45:38 UTC**.
