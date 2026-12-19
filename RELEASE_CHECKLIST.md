# Mandate publication gate

## Source and traceability

- This is a **sanitized source snapshot**, with a new Git history, of Unstoppable Wallet Android **0.53.4** at upstream commit `c1ba4d41c70471a0634e50d7a5a984570881bd28` plus the frozen Mandate implementation `1ca5b388d19aa4ac722131bfe7e3757324832c9c` and Phase 9 documentation `1a0ce592982e3853467d4d5e2437575cf4a95a24`. The original development repository and its complete local history remain private and unchanged.
- Upstream copyright, `LICENSE` (MIT), and `UPSTREAM.md` are retained. This snapshot omits the inherited provider credentials and upstream test keystore. It uses Android's ordinary debug signing for the debug APK.
- The public committee policy in `app/src/debug/assets/mandate-committee.txt` matches the signed JSON in `docs/mandate/fixtures/`. It contains public keys only. Fixtures expire **2026-12-26 19:45:38 UTC**; regenerate them with [DEMO.md](DEMO.md) if the deadline changes.

## Sanitized configuration

`app/build.gradle.kts` gives empty values to inherited bearer tokens, API keys, project IDs and credential-like private RPC configuration. No service credentials are bundled. Optional provider-backed functions such as social feeds, market/NFT data, WalletConnect, swaps and third-party chain RPCs may be unavailable. The Solana plugin is skipped when its required RPC credential is absent, preventing a startup crash. These removals do not claim full upstream wallet functionality. Zcash address validation and Mandate's read-only review use the existing SDK and require no added provider key. Do not put private provider keys into a distributable APK.

## Local verification

- Exact build: `./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug --console=plain` with JDK 17 and the Android SDK specified in [BUILD.md](BUILD.md). The selected test tasks contain **15 Mandate** and **89 Zcash** tests.
- Initial sanitized APK installed only after uninstalling the previous test-signed app on the **empty test emulator**; Android correctly rejected an in-place upgrade due to changed debug signing identity. Initial launch exposed Solana's dependence on a nonempty key. The optional plugin registration was then guarded. The guarded APK reached the intro in the previous session. A fresh offline run with `--rerun-tasks` executed all 424 tasks and passed 15 Mandate and 89 Zcash tests with zero failures, errors or skips. Android installed the final APK. The final native smoke test ran on the separate `mandate-release-test` AVD.
- Before commit, repeat a credential-value scan on intended Git files and APK; inspect source history, public docs, release assets, private key markers, and absolute local paths. Record the final binary SHA-256 only after the APK is finalized.

## Release package

Use `Mandate-0.53.4-sanitized-debug.apk` as a **debug** APK for an empty test wallet. Keep the APK out of Git history. The release should contain that APK, `SHA256SUMS`, matching public fixtures, selected screenshots and demo/build instructions. Previous Phase 9 APK and ZIP are **superseded and unsuitable for public distribution**.

## Publication checklist

**Go for the verified release candidate.** Remote publication requires explicit approval.

- [x] Replacement APK builds and all 104 selected tests pass.
- [x] Replacement APK installs, onboards, and opens Settings → Mandates on the empty emulator.
- [x] Valid 2-of-3 approval, 0.125 ZEC review, tampered amount rejection and invalid recipient rejection are observed.
- [x] “Prepared — payment not sent” and ordinary Send ZEC accessibility are observed; no transaction is sent.
- [x] Targeted scan found zero matches for 24 inherited values, the development machine path, and PEM key bodies in indexed source, candidate APK and ZIP. Package inputs are allowlisted. APK DEX contains three standalone PEM header strings without key bodies.
- [x] Repository-local identity uses Muhammedkarim Murat and the approved GitHub noreply address. Obtain the full submission hash with `git rev-parse HEAD`.
- [x] Local candidate package and checksum generated. APK SHA-256: `4d8362132cb61ca9860a6b97bba298bb8848581e1a33d28709cce4ddc8a28da3`.
- [ ] Two submission forms use the **same** repository, final full hash and Telegram demo video URL.

## Publication commands — execute only after explicit approval

From this local publication repository, with `gh` authenticated as `muratkareem`, first check whether the intended destination already exists. Do not overwrite an existing repository without reviewing it.

```sh
set -eu
repo=muratkareem/mandate
tag=v0.1.0-hackathon
commit=$(git rev-parse HEAD)
assets=../.android-toolchain/phase10-release
gh auth status
gh api user --jq .login
# Check separately: proceed only after confirming that the repository does not exist.
gh repo view "$repo" --json name,visibility,defaultBranchRef
```

After a confirmed 404, run in the same directory:

```sh
set -eu
repo=muratkareem/mandate
tag=v0.1.0-hackathon
commit=$(git rev-parse HEAD)
assets=../.android-toolchain/phase10-release
(cd "$assets" && shasum -a 256 -c SHA256SUMS)
gh repo create "$repo" --public --description 'Collective decisions. Verified execution. Private payments.'
git push "https://github.com/$repo.git" "$commit:refs/heads/main"
gh repo edit "$repo" --default-branch main --add-topic zcash,android,governance,unstoppable-wallet,hackathon
gh release create "$tag" --repo "$repo" --target "$commit" --title 'Mandate hackathon demo (debug APK)' --notes 'Review-only Android demo for an empty test wallet. No transaction is signed or sent.' --draft
gh release upload "$tag" --repo "$repo" "$assets/Mandate-0.53.4-sanitized-debug.apk" "$assets/SHA256SUMS" "$assets/Mandate-submission.zip"
gh release view "$tag" --repo "$repo" --json assets,isDraft,tagName
gh release edit "$tag" --repo "$repo" --draft=false --prerelease
test "$(git ls-remote "https://github.com/$repo.git" refs/heads/main | cut -f1)" = "$commit"
public_assets=$(mktemp -d)
curl -fLsS "https://github.com/$repo/releases/download/$tag/SHA256SUMS" -o "$public_assets/SHA256SUMS"
curl -fLsS "https://github.com/$repo/releases/download/$tag/Mandate-0.53.4-sanitized-debug.apk" -o "$public_assets/Mandate-0.53.4-sanitized-debug.apk"
(cd "$public_assets" && shasum -a 256 -c SHA256SUMS)
```

Then verify the README and release while signed out, post the ≤3-minute video to the event Telegram Submission topic, copy its public post URL and enter the same repo URL, full commit and video URL in both official forms. Keep both acknowledgements. [Event](https://buildz.cash/) · [Form](https://buildz.cash/submit). Deadline: **December 20, 2026 23:59 UTC+5**.

## Final runtime verification

The Android 36 Google APIs ARM64 AVD `mandate-release-test` ran as `emulator-5556`, with user 0 in `RUNNING_UNLOCKED`. The installed APK SHA-256 matched the packaged APK. A fresh empty Standard wallet completed onboarding and enabled ZEC.

Security Terms contains nine required consents. The initial viewport showed three. Selecting the remaining consents by scrolling made Next active and opened New Wallet.

- Settings → Mandates accepted two distinct approvals (`reviewer-a`, `reviewer-c`) for **0.125 ZEC**. The review displayed **Prepared — payment not sent**.
- The modified amount was rejected because the signature did not match.
- The signed fixture with an invalid recipient was rejected by Zcash address validation.
- The ordinary Send ZEC screen opened and displayed **Available: 0 ZEC**. No transaction was submitted.

[Final runtime screenshots](docs/mandate/screenshots/release/)
