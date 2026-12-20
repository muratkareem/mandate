# Mandate · hackathon-final-v1

Team Anteiku · Muhammedkarim Murat and Nurzhas Temirbulat · Zcash Build Weekend 2026

Android 0.53.4 baseDebug, Android 36 ARM64 on the existing mandate-release-test emulator. APK v2 signature verified. Installed bytes matched SHA-256 `3a43980cae4bcb9ae768123cbaa01a8f5426a74fb7667429a5ccd8b0b482dd31`. This is a debug build for a public demo.

## Local release checks

| Suite | Tests | Passed | Failed or errored | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Mandate JVM | 19 | 19 | 0 | 0 |
| Zcash JVM | 89 | 89 | 0 | 0 |
| Python CLI | 3 | 3 | 0 | 0 |

```sh
./gradlew --offline --rerun-tasks :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug --console=plain
python3 -B -m unittest tools.test_mandate
python3 .github/scripts/check_translations.py
git diff --check 90ec55e HEAD
```

All 424 Gradle tasks executed successfully with a populated cache. Translation validation passed for 1,771 strings across nine locales. Mandate demo copy remains English. Tests use a fixed instant inside the signed examples’ original window. Runtime and CLI verification use current time. The CLI suite provisions a temporary committee and checks separation from the bundled policy. These are local results. No CI or physical-device results are claimed.

## Runtime evidence

- [Landing](docs/mandate/screenshots/final/dark-landing.png) → [two verified members](docs/mandate/screenshots/final/dark-verified.png) → [0.125 ZEC review](docs/mandate/screenshots/final/dark-prepared.png) → [draft disclosure](docs/mandate/screenshots/final/dark-action.png) → [full recipient](docs/mandate/screenshots/final/dark-recipient.png) → [editable draft](docs/mandate/screenshots/final/dark-draft.png). Exact recipient checked before Next. The amount and memo appeared in Send. Back returned through the address screen to review.
- A mixed Unified Address with Orchard and an empty memo passed. The active adapter rejected a standalone Sapling vector. The observed UI reports a generic recipient rejection. It does not identify which SDK rule caused it.
- Changed amount, independently signed invalid address, insufficient approvals, expired window, wrong network, transparent and TEX examples all rejected. [All 20 captures](docs/mandate/screenshots/final) include light mode and enlarged text at 130%.
- Ordinary ZEC Send and shielded Receive opened. The test stopped at an unfunded draft. No transaction signing, broadcast, PIN bypass or wallet reset. The prior [Phase 11.1 evidence](docs/mandate/PHASE11_1_DESIGN_RELEASE.md) covers the existing onboarding gate.
- Device checks used a configured emulator and toolchain. The lock-during-validation guard was reviewed in code. A race with real device locking, a funded flow and full screen-reader coverage remain untested.

## Reproduction

Follow [Quick start](README.md#quick-start), the [fixture guide](DEMO.md) and [build instructions](BUILD.md). Use the [release page](https://github.com/muratkareem/mandate/releases/tag/hackathon-final-v1) for the exact source commit, assets and checksums. See [trust assumptions](docs/mandate/SECURITY.md) before interpreting the results.

## Phase 13 candidate gate

Record app and instrumentation build outcomes separately. For a claimed
independent Testnet verification, capture the successful opt-in instrumentation
result and fresh SDK report from the existing TXID. Keep missing viewing
material and partial address correspondence visible. Keep the stable release
and tag available until the candidate passes the native runtime walkthrough.
