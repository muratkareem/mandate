# Phase 13 · Governance and payment preparation

## Verified checkpoint

Android baseDebug build and instrumentation APK build passed on 20 December 2026. Automated results are 31 Mandate JVM tests, 89 Zcash JVM tests and 5 Python CLI tests, with zero failures. Translation validation covers 1,825 strings across all nine translated locales. The debug APK SHA-256 is `ddc319e5050f898ff2d69c81bfa2cb8f3d1960eb012f1fbde6c79b416df96248`.

On a fresh Android 36 ARM64 AVD, generated a device approval key, explicitly trusted a new 2-of-3 committee, created a 0.125 ZEC proposal with a committed memo, signed it on-device, exported it, verified its signature using Python/OpenSSL, added an independent second approval, merged it in Android, saved it, and verified the exported preparation receipt using the CLI. The unfunded Mainnet wallet correctly reported SDK proposal unavailable. [Runtime captures](screenshots/phase13) show this sequence. The final small follow-up prevents importing another committee key after the device already has a matching identity.

The isolated live SDK Testnet check passed on Android, observed height 4,765,918 and verified an Orchard receiver. The funded unsigned-proposal experiment reached a distinct Testnet wallet and verified a two-approval Testnet mandate. Two faucet requests, respecting the first Retry-After, returned HTTP 429 `global_cap`. The experiment was stopped before proposal generation. No funded proposal, settlement receipt, transaction submission or confirmation is claimed. Actual bound execution, duplicate-execution reconciliation and independently recovered on-chain payment correspondence remain pending. The existing editable Send draft remains a separate wallet action.

The stable release remains `hackathon-final-v1` at `234d2b6cf3a1aa92b187ea1c6df52b5090b4a95f`. Phase 13 starts from the presentation commit on main and uses a separate development branch.

## Integration decision

The resolved SDK artifacts are pinned to `c611f90700`. The installed SDK exposes `ZcashNetwork.Testnet`, network-specific synchronizer initialization, payment URI proposals, `Proposal.totalPaymentAmount()`, `totalFeeRequired()`, `transactionCount()` and `toByteArray()`. It also exposes transaction submission, transaction overview flows and account viewing-key import.

Unstoppable fixes Mainnet in ZcashAdapter (including restore, derivation and erase), ZcashAddressValidator, ZcashBirthdayProvider, ZcashEndpointPinger and endpoint configuration. Switching only an endpoint would give a mixed-network wallet. The public [Zcash Foundation Testnet endpoint](https://github.com/ZcashFoundation/zinder) returned chain name `test` and height 4,765,897 through TLS `GetLightdInfo` on 20 December 2026. No funded isolated Testnet account was available. The existing adapter supports read-only unsigned preparation with an immutable signed payment. Actual execution requires independently verified Testnet storage, receiver selection, funding, explicit authentication and ambiguous submission handling.

### Zcash preparation delta

| Area | Existing ordinary Send | Mandate Phase 13 | Reason | Checklist |
| --- | --- | --- | --- | --- |
| Network/address | Active Mainnet wallet, SDK validator | Same network and validator; revalidate signed recipient and shielded capability | A mixed network or unsupported receiver must fail closed | ADDR-1 |
| Amount | Decimal amount, Send can adjust maximum for fees | Exactly the signed integer zatoshis; compare SDK proposal payment total | Fee is separate from the approved transfer | AMT-2 |
| Proposal | Existing ZIP 321 proposal builder | Same builder, one output with exact approved nonblank memo | Nonblank memo requires a shielded receiver; a blank memo on a mixed address is only prepared offline | ADDR-1, AMT-2 |
| Transaction state | Native confirmation and submission | Read-only proposal evidence, no signing or submission | A TXID or confirmed payment must come from actual network evidence | TX-4, TX-5 |
| Account changes | Active wallet | Recheck the wallet and adapter before and after preparation | A proposal cannot silently switch funding accounts | TX-4 |

The chain registry, transaction history, normal Send, fees and synchronization retain their existing behavior. This feature does not add a chain or alter network configuration.

## Commitment format

A new schema-1 proposal uses a signed memo containing `mandate:v1:<salt-hex>:<commitment-hex>|<original-memo>`. Salt is 16 random bytes. Commitment is SHA-256 of the ASCII domain `unstoppable.mandate.commitment.v1`, NUL, salt, and the existing canonical length-prefixed signing bytes with the original memo. The final effective memo is then signed by the committee using the existing Ed25519 format. This avoids a circular hash and preserves verification of previously signed documents. The final UTF-8 memo must fit 512 bytes.

Preparation receipts contain the exact approved terms digest, commitment and preparation status. An SDK-generated receipt also contains the digest of the serialized unsigned proposal, its payment total, transaction count and separately calculated fee. These are local preparation evidence. Independent CLI verification checks correspondence to the approved artifact, but requires chain-derived viewing evidence to verify actual settlement.

## Committee and local records

Three distinct Ed25519 public keys form an explicit 2-of-3 policy. A device can generate its own approval key and share its public key, or import a matching dedicated PKCS#8 key. Keys, explicit trust configuration and saved proposals use the wallet's authenticated Android Keystore-backed encryption and separate PIN-level storage outside backups. Key loss requires provisioning a new committee. Trust changes require an explicit review of all full public keys; imported proposals never change trust.

The local library rejects competing payloads with the same mandate ID, merges valid distinct approvals, and totals unexpired approved proposals. Payment status remains unknown. It supports 100 saved proposals per committee and PIN level; removing a saved copy leaves exported files available. Exported JSONs remain independently verifiable by the CLI.

## Reproduce Phase 13

1. Open Settings → Mandates → Committee. Each member generates a device approval key, then shares its public key with the other members. Review and explicitly trust the same three keys on each device. Export the public committee policy if using the CLI. The bundled demo committee remains selectable. A previously provisioned OpenSSL PKCS#8 approval key can also be imported explicitly; keep its original under separate custody.
2. Create a proposal with the full recipient, exact ZEC amount, validity, purpose and memo. A commitment is inserted before approval. Review the final terms, export the unsigned JSON, and collect copies signed by distinct members.
3. Import a partial proposal, approve with the local member key, merge signed copies, and export or save the proposal. Review payment is available when the required approvals verify.
4. Prepare approved payment. If the wallet has enough funds, the SDK can generate an unsigned proposal and calculate the network fee. Otherwise the app displays a prepared-terms result. Export the preparation receipt for independent verification.

```sh
python3 tools/mandate.py --policy mandate-committee.txt inspect proposal.json
python3 tools/mandate.py --policy mandate-committee.txt verify approved.json
python3 tools/mandate.py --policy mandate-committee.txt merge alice.json bob.json merged.json
python3 tools/mandate.py --policy mandate-committee.txt verify-preparation approved.json preparation.json
```

Opt-in live SDK test (requires an isolated debug Android device and network access):

```sh
./gradlew :app:assembleBaseDebug :app:assembleBaseDebugAndroidTest
adb install -r app/build/outputs/apk/base/debug/app-base-debug.apk
adb install -r app/build/outputs/apk/androidTest/base/debug/app-base-debug-androidTest.apk
adb shell am instrument -w -e mandateTestnet true \
  -e class io.horizontalsystems.bankwallet.MandateTestnetSdkTest \
  io.horizontalsystems.bankwallet.dev.test/androidx.test.runner.AndroidJUnitRunner
```

The test initializes a disposable Testnet SDK alias and checks its network, shielded receiver and network height. It erases the alias afterward. It never uses the active wallet or submits a transaction.

For the separate funded-proposal experiment, select `MandateTestnetSdkTest#fundedUnsignedTestnetProposal` with `-e mandateFundedTestnet true`. The instrumentation logs a session name and two public Testnet addresses. Fund only the logged funding address using free TAZ, create and independently approve a Testnet document with the CLI for the logged recipient, then pass the public policy and signed JSON to the matching alias files in the debug application's private no-backup directory. The test independently validates the full quorum and commitment, waits for available shielded balance, creates an unsigned SDK proposal and writes public preparation evidence. The isolated keys are protected by the device's encryption and retained on the test device so the faucet funds can be recovered. To resume without another faucet request, pass `-e mandateFundedSession <session>` with the same method and files.
