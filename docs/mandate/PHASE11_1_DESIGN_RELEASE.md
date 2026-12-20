> Historical checkpoint. For the current release see the [final guide](../../README.md). The shared fixtures have since been refreshed.

# Mandate Phase 11.1 · Quiet Authority

Anteiku · Local Android demo candidate based on Unstoppable Wallet 0.53.4. The wallet checks signed demo mandates and prepares a payment for review. No Zcash payment was sent. The committee policy does not enforce spending on chain.

## Visual design

A single contour drawn in Compose identifies Mandates in Settings and on the import landing screen. Its smaller check-mark impressions represent verified committee members. The roster uses the policy's actual member IDs and the verifier's signer list. A neutral dash means a signature is absent. Verification and review share the amount, purpose and committee layout. Review retains selectable identifiers, the memo, network, expiration and explicit unsent status.

The first layout study placed the amount beside the mark. The alternative arranged the signers in columns, leaving too little width for identifiers. The final layout uses rows. On-device review led to stronger contour lines, one shared wallet action row, larger percentage controls, a revised identifier size and smaller vertical gaps for large text.

## Build and provenance

- Local branch `codex/mandate-design-excellence` based on `d7127b6edec5e1a40aac4f8ae0dc45a3051fd65a`
- Debug APK `Mandate-0.53.4-phase11.1-design-excellence-debug.apk`
- SHA-256 `4b4c7a8f7f9b322266344568f1126f915dbd57a330fed369eeb89f49d53836ba`
- Fallback [Phase 11](PHASE11_VISUAL_RELEASE.md) at tag `phase11-visual`, commit `c6dbf06a96b4eec2fe272da24deeff33c1a7ca82`
- Fallback SHA-256 `fd64d5ec72e38de1cd02cd9c0880cf6ecfabdcdbf34f3b6505b37e1e6b23e00e`

See [build prerequisites and optional providers](../../BUILD.md). With the dependencies cached, the verification commands were

```sh
./gradlew --offline --rerun-tasks :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug --console=plain
python3 .github/scripts/check_translations.py
```

Gradle executed 424 tasks. All 15 Mandate and 89 Zcash tests passed with zero errors, failures or skips. The translation check covered 1,771 strings across nine locales. The demo Mandate copy remains English. APK Signature Scheme v2 verification passed. The installed package matched the APK SHA-256. The source index and unpacked APK had no matches for 24 known inherited values, the local home path or the checked private-key patterns. The scope of this check is limited to those patterns.

## Device checks

On the existing Android 36 `mandate-release-test` AVD, the app cold-started and opened Markets, Balance, Settings and Mandates. The standard Send ZEC form showed a zero available balance. The Receive flow offered Shielded and Transparent. Selecting Shielded opened Receive ZEC. The wallet's receive address is excluded from the evidence. The recipient shown in payment review belongs to the public fixture.

| Input | Observed result |
| --- | --- |
| [Approved](fixtures/mandate-approved.json) | 0.125 ZEC for the community workshop. Two verified signatures from reviewer-a and reviewer-c, threshold two, reviewer-b unsigned. Review displayed “Prepared — payment not sent”. |
| [Tampered amount](fixtures/mandate-tampered.json) | Rejected for signature mismatch. |
| [Invalid address](fixtures/mandate-invalid.json) | Rejected because the wallet cannot pay the recipient. |

The approved fixture expires **26 December 2026 at 19:45:38 UTC**. Use a freshly signed, in-date demo fixture after expiration. No clock or policy changes were applied.

Contrast from palette values for principal text, secondary text, accent, approval and error on canvas and surface was at least 6.06 to 1 in light mode and 7.33 to 1 in dark mode. Primary button text measured 10.14 to 1. The checks cover sampled screens and colors. Full TalkBack, all locales, physical devices and production signing remain outside this run.

The 320 × 640 checks covered both themes and 130% text in light mode. The primary actions on landing and verification remained visible. Review scrolls through the full address, approval details and Done. Long wallet names truncate in the app bar at 130%. A temporary 400 × 860 override on the same emulator confirmed the wider layout. It leaves more open space above the bottom actions.

An ephemeral Android user on the same AVD exercised the system PIN gate. The initial Android launch wait timed out while the passcode requirement was displayed. After setting and entering a temporary system PIN, a cold start succeeded and all three onboarding slides opened. Security Terms showed the scroll hint and blocked Next at zero and eight consents. Nine selections enabled Next and opened [wallet type selection](screenshots/phase11.1/dark-wallet-types.png). The test stopped before creating a wallet and returned to the original user.

## Native comparisons

The screen pairs use an empty test wallet and public fixtures at 320 × 640. Prices and sync status reflect live app state at capture time.

| Screen | Phase 11 | Phase 11.1 |
| --- | --- | --- |
| Mandates | [Before](screenshots/phase11/after-mandates.png) | [After](screenshots/phase11.1/dark-mandates.png) |
| Verification and committee | [Before](screenshots/phase11/after-verified.png) | [After](screenshots/phase11.1/dark-verified.png) |
| Payment review | [Before](screenshots/phase11/after-prepared.png) | [After](screenshots/phase11.1/dark-prepared.png) |
| Changed amount | [Before](screenshots/phase11/after-rejected.png) | [After](screenshots/phase11.1/dark-rejected.png) |
| Invalid recipient | [Before](screenshots/phase11/after-invalid.png) | [After](screenshots/phase11.1/dark-invalid.png) |
| Wallet | [Before](screenshots/phase11/after-wallet.png) | [After](screenshots/phase11.1/dark-wallet.png) |
| Settings | [Before](screenshots/phase11/after-settings.png) | [After](screenshots/phase11.1/dark-settings.png) |
| ZEC asset | [Before](screenshots/phase11/after-zec.png) | [After](screenshots/phase11.1/dark-zec.png) |
| Send ZEC | [Before](screenshots/phase11/after-send.png) | [After](screenshots/phase11.1/dark-send.png) |
| Receive options | [Before](screenshots/phase11/after-receive-types.png) | [After](screenshots/phase11.1/dark-receive-types.png) |
| Markets | [Before](screenshots/phase11/after-markets.png) | [After](screenshots/phase11.1/dark-markets.png) |
| Security terms | [Before](screenshots/phase11/after-terms-initial.png) | [After](screenshots/phase11.1/dark-terms-initial.png) |
| All nine selected | [Before](screenshots/phase11/after-terms-ready.png) | [After](screenshots/phase11.1/dark-terms-ready.png) |

[Import](screenshots/phase11.1/dark-import.png) · [Payment review continued](screenshots/phase11.1/dark-prepared-details.png) · [Onboarding](screenshots/phase11.1/dark-onboarding-1.png) · [Empty wallet](screenshots/phase11.1/dark-wallet-empty.png)

**Light theme** · [Wallet](screenshots/phase11.1/light-wallet.png) · [Settings](screenshots/phase11.1/light-settings.png) · [Landing](screenshots/phase11.1/light-landing.png) · [Verification](screenshots/phase11.1/light-verified.png) · [Review](screenshots/phase11.1/light-prepared.png)

**130% text** · [Wallet](screenshots/phase11.1/large-wallet.png) · [Settings](screenshots/phase11.1/large-settings.png) · [Landing](screenshots/phase11.1/large-landing.png) · [Verification](screenshots/phase11.1/large-verified.png) · [Review](screenshots/phase11.1/large-prepared.png) · [End of review](screenshots/phase11.1/large-review-end.png) · [Send](screenshots/phase11.1/large-send.png)

**400 × 860** · [Landing](screenshots/phase11.1/wide-landing.png) · [Verification](screenshots/phase11.1/wide-verified.png)
