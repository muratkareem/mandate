> Historical checkpoint. For the current release see the [final guide](../../README.md). The shared fixtures have since been refreshed.

# Mandate Phase 11 visual candidate

The Compose redesign uses midnight navy, warm gold for primary actions, mint for verified approvals, and red for rejected mandates. The light palette uses the same hierarchy. Shared controls use Manrope, compact surfaces, legible tabular amounts, and labeled bottom navigation. The contour artwork appears in the Mandates introduction. The verification bar reflects the verified signer count and the configured committee size.

## Build and fallback

- Candidate binary `Mandate-0.53.4-phase11-visual-debug.apk`
- Candidate SHA-256 `fd64d5ec72e38de1cd02cd9c0880cf6ecfabdcdbf34f3b6505b37e1e6b23e00e`
- Package `io.horizontalsystems.bankwallet.dev` with Android debug signing verified by `apksigner`
- Verified fallback source `63ec60739cd45ed82b5fa79a990c56d583671cbb`
- Verified fallback APK SHA-256 `4d8362132cb61ca9860a6b97bba298bb8848581e1a33d28709cce4ddc8a28da3`

The candidate APK and its `SHA256SUMS` are stored in the local candidate directory. Build with the local toolchain described in [BUILD.md](../../BUILD.md).

```sh
./gradlew --offline --rerun-tasks :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug --console=plain
```

Run `shasum -a 256 -c SHA256SUMS` in the directory containing the APK and its checksum.

The forced rebuild executed 424 Gradle tasks. All 15 Mandate and 89 Zcash tests passed, with zero failures, errors or skips. Translation validation passed for all nine upstream locales. The inherited-credential scan found zero matches in the intended Git tree and APK. Core text and status colors measured at least 5.31:1 on the canvas and primary surfaces in both themes.

## Runtime checks

The installed APK SHA-256 matched the candidate file. Cold launch, Markets, wallet, Settings and the Mandates flow passed in dark and light themes.

- The approved file showed verified approvals from `reviewer-a` and `reviewer-c`, the required threshold of two, and a proposed **0.125 ZEC**. Review displayed **Prepared — payment not sent**, the full recipient, Zcash Mainnet and the exact UTC expiry.
- The tampered amount produced the signature mismatch message. The invalid recipient produced the Zcash recipient rejection.
- Ordinary Send ZEC showed zero available balance. Receive displayed both address types and opened the shielded receiving screen. The run submitted zero transactions.
- Mandate verification remained readable and actionable at system font scale 1.30 with animator duration disabled.
- A temporary empty Android profile verified the device passcode requirement and all three onboarding slides. Security Terms kept Next blocked before consent and after eight selections. The ninth consent unlocked Next and the app opened the New Wallet type picker.

## Native screenshots

The comparison uses the same existing Android 36 ARM64 `mandate-release-test` AVD at 320 × 640. The before captures use the fallback APK and the after captures use the Phase 11 APK.

| Screen | Before | Phase 11 |
| --- | --- | --- |
| Wallet | [Before](screenshots/phase11/before-wallet.png) | [After](screenshots/phase11/after-wallet.png) |
| Settings | [Before](screenshots/phase11/before-settings.png) | [After](screenshots/phase11/after-settings.png) |
| Mandates | [Before](screenshots/phase11/before-mandates.png) | [After](screenshots/phase11/after-mandates.png) |
| Verification | [Before](screenshots/phase11/before-verified.png) | [After](screenshots/phase11/after-verified.png) |
| Payment review | [Before](screenshots/phase11/before-prepared.png) | [After](screenshots/phase11/after-prepared.png) |

[Light wallet](screenshots/phase11/light-wallet.png) · [Light verification](screenshots/phase11/light-verified.png) · [Light review](screenshots/phase11/light-prepared.png) · [Larger text](screenshots/phase11/large-verified.png)

[Onboarding](screenshots/phase11/after-onboarding.png) · [Security Terms before consent](screenshots/phase11/after-terms-initial.png) · [Security Terms after consent](screenshots/phase11/after-terms-ready.png)

[Markets](screenshots/phase11/after-markets.png) · [ZEC asset](screenshots/phase11/after-zec.png) · [Send ZEC](screenshots/phase11/after-send.png) · [ZEC receiving modes](screenshots/phase11/after-receive-types.png) · [Tampered amount](screenshots/phase11/after-rejected.png) · [Invalid recipient](screenshots/phase11/after-invalid.png)

The screenshots use an empty test wallet and the public signed fixtures. Shielded receiving was exercised with its address excluded from screenshot evidence. The checked-in approved fixture expires on December 26, 2026 at 19:45:38 UTC. The distributable build retains the optional-provider configuration documented in [BUILD.md](../../BUILD.md).

## Source

- [Theme and shared geometry](../../walletkit/src/main/java/io/horizontalsystems/walletkit/ui/compose/Theme.kt)
- [Typography](../../walletkit/src/main/java/io/horizontalsystems/walletkit/ui/compose/Typography.kt)
- [Mandates presentation](../../walletkit/src/main/java/io/horizontalsystems/walletkit/modules/mandate/MandatePresentation.kt)
- [Settings](../../walletkit/src/main/java/io/horizontalsystems/walletkit/modules/settings/main/MainSettingsScreen.kt)
- [App navigation](../../walletkit/src/main/java/io/horizontalsystems/walletkit/modules/main/MainPage.kt)
