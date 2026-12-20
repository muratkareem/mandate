# Mandate implementation plan

## Phase 13 checkpoint

- [x] Preserve main and `hackathon-final-v1`; implement in `codex/mandate-phase13`.
- [x] Native proposals, device approval keys, explicit 2-of-3 policy provisioning, approval merge and export.
- [x] Encrypted proposal library separated by PIN level, with exact approved grant totals.
- [x] Versioned salted memo commitment, independent Kotlin/Python vectors and preparation receipt verification.
- [x] Immutable preparation using the existing SDK with exact amount correspondence and separate fee.
- [x] 31 Mandate JVM, 89 Zcash JVM and 5 CLI tests pass; Android APK builds.
- [x] Fresh Android runtime round trip and isolated live Testnet SDK check.
- [ ] Funded unsigned Testnet proposal. Faucet returned HTTP 429 `global_cap` twice.
- [ ] Bound transaction execution, replay reconciliation and independently verified settlement.

See [Phase 13 evidence and limitations](docs/mandate/PHASE13.md). The stable release links continue to target the verified fallback.

Goal: create and independently sign a mandate, verify it in Unstoppable, and review immutable Zcash payment parameters.

The Phase 6 brief supplies the requirements. MANDATE_SPEC.md was absent at implementation start. Scope is one locally provisioned 2-of-3 committee and one ZEC Mainnet review-only payment.

- [x] Core and CLI. Strict JSON, deterministic Ed25519 payload, local debug policy, independent test keys, valid/tampered round trip. Run `./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*'`.
- [x] Native review. Settings → Mandates → Import → Verification → Payment review. Use the Zcash plugin's actual validator and memo support. Review owns no send service, signing key, proposal or broadcast capability.
- [x] Release gate. Run `./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*' :app:assembleBaseDebug`. Install APK on unstoppable36 and exercise valid, tampered and invalid-recipient documents. Inspect screenshots.
- [x] Document setup, trust, demo, attribution and limitations. Commit verified slices locally.

## Verification report

- The debug APK built with exit 0 using `./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*' :app:assembleBaseDebug --console=plain`. The final APK is `app/build/outputs/apk/base/debug/app-base-debug.apk`, SHA-256 `1b72a31de5ba5e70c9d9bad149742c44c02467c0be230e6eb76802aef202bb0c`.
- Mandate unit tests: 12 passed. Upstream Zcash regression tests: 89 passed via `./gradlew :walletkit-chain-zcash:testDebugUnitTest`. Test XML is under each module's `build/test-results/testDebugUnitTest/`.
- On `unstoppable36`, ADB confirmed install success and cold launch into MainActivity. The two OpenSSL Ed25519 approvals verified in the Android UI. Review rendered 0.125 ZEC, the exact Orchard address and shielded memo, and “Prepared — payment not sent”. Done returned to Settings. The modified amount failed signature verification. A separately re-signed invalid recipient failed Zcash address validation.
- Markets, Balance and ordinary Send ZEC still opened on the same empty wallet. APK inspection found the public policy asset and no demo key files. Screenshots and build logs are in the local verification evidence.
- Review takes an immutable payload and only a recipient validation callback. The signed broadcast-mode test stops before this callback. No send service, proposal or broadcaster is in the Mandate path.
- The attached Phase 6 brief served as specification because `MANDATE_SPEC.md` was absent. The review-only path uses a dedicated screen because regular Prefill can reach the executable send flow. Testnet and full release signing were outside the verified demo scope.

## Phase 7 release gate

- [x] Audited the Phase 6 implementation and recorded P0/P1/P2 findings and the subjective scoring in [AUDIT.md](AUDIT.md).
- [x] Hardened trusted key validation, Unicode input and SDK recipient checks. Added three negative tests.
- [x] Final debug APK built with SHA-256 `a2dbe8c1df1a9707d088d068f73e13c419328f199d33a70a25dbf7b359eb9e75`. Re-ran both test tasks with `--rerun`. Mandate 15/15 and Zcash 89/89 passed.
- [x] Regenerated the public demo documents with two separate approval keys and verified the final light-theme APK on `unstoppable36`. The original Send ZEC still opened with zero balance.
- [x] Exercised the same three outcomes in dark theme. Captured and reviewed 14 screenshots across both themes. Archived screenshots and public demo documents alongside the test logs.
