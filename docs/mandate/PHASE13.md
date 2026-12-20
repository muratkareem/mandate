# Phase 13 · Governance and Testnet execution

## Verified checkpoint

Android baseDebug and instrumentation APK builds passed on 20 December 2026. Automated results are 31 Mandate JVM tests, 89 Zcash JVM tests and 6 Python CLI tests, with zero failures. Translation validation covers 1,825 strings across all nine translated locales.

On a fresh Android 36 ARM64 AVD, generated a device approval key, explicitly trusted a new 2-of-3 committee, created a 0.125 ZEC proposal with a committed memo, signed it on-device, exported it, verified its signature using Python/OpenSSL, added an independent second approval, merged it in Android, saved it, and verified the exported preparation receipt using the CLI. The unfunded Mainnet wallet correctly reported SDK proposal unavailable. [Runtime captures](screenshots/phase13) show this sequence. The final small follow-up prevents importing another committee key after the device already has a matching identity.

The isolated SDK Testnet check passed at height 4,765,918. A disposable sender wallet received 2 TAZ from the [Jack n Rose faucet](https://jacknrose.co.uk/faucet-taz), whose reported tip matched the SDK's active chain. Two independent approvals bound a 0.05 TAZ payment to a separately seeded recipient wallet. The SDK generated one unsigned transaction with a 25,000-zatoshi fee and submitted TXID `fd9dac43190128e0f38270ab519b3d1ce61c80fa0968645cc3e8dc110e1571ad`. After an interrupted run, a resumed SDK session recovered the same TXID at height 4,765,980. The recipient wallet independently saw exactly 5,000,000 zatoshi and the full signed memo; the sender wallet saw a confirmed outgoing transaction. Re-submission was skipped, and a second reservation was rejected. The live reconciliation test passed.

The earlier Fauzec claim reported confirmation at height 4,758,166 while the active SDK chain was above 4,765,000; it did not fund the wallet. Two Valar requests returned HTTP 429 `global_cap`. The public signed document, policy, preparation receipt and execution record are in [Testnet evidence](evidence/phase13-testnet). The execution JSON is local evidence: TXID and height require an independent chain source, while recipient amount and shielded memo require a viewing wallet. The Android test performed the viewing-wallet check. Mainnet Mandate remains a read-only preparation flow, separate from the ordinary editable Send draft.

The stable release remains `hackathon-final-v1` at `234d2b6cf3a1aa92b187ea1c6df52b5090b4a95f`. The Governance & Coordination release tags the tested APK source at `fbc4c319491687845e9da2d378ff8932ec3de1be`. Subsequent changes on main update the presentation and submission materials.

## Integration decision

The resolved SDK artifacts are pinned to `c611f90700`. The installed SDK exposes `ZcashNetwork.Testnet`, network-specific synchronizer initialization, payment proposals, `Proposal.totalPaymentAmount()`, `totalFeeRequired()`, `transactionCount()` and `toByteArray()`, submission and transaction overview flows. Reconciliation uses the [current Testnet lightwalletd endpoint](https://zakura.com/bonsai-testnet/) `testnet.fastz.cash:443`; the earlier Foundation endpoint repeatedly failed transaction enhancement after submission.

Unstoppable fixes Mainnet in ZcashAdapter (including restore, derivation and erase), ZcashAddressValidator, ZcashBirthdayProvider, ZcashEndpointPinger and endpoint configuration. Switching only an endpoint would give a mixed-network wallet. The live experiment uses separate Testnet SDK aliases, seeds and encrypted storage. The Mainnet adapter still supports read-only unsigned Mandate preparation.

### Zcash preparation delta

| Area | Existing ordinary Send | Mandate Phase 13 | Reason | Checklist |
| --- | --- | --- | --- | --- |
| Network/address | Active Mainnet wallet, SDK validator | Same network and validator; revalidate signed recipient and shielded capability | A mixed network or unsupported receiver must fail closed | ADDR-1 |
| Amount | Decimal amount, Send can adjust maximum for fees | Exactly the signed integer zatoshis; compare SDK proposal payment total | Fee is separate from the approved transfer | AMT-2 |
| Proposal | Existing ZIP 321 proposal builder | Same builder, one output with exact approved nonblank memo | Nonblank memo requires a shielded receiver; a blank memo on a mixed address is only prepared offline | ADDR-1, AMT-2 |
| Transaction state | Native confirmation and submission | Mainnet Mandate stays read-only; isolated Testnet reserves, submits and checks sender and recipient histories | An uncertain submit must block another payment; confirmation needs viewing evidence | TX-4, TX-5 |
| Account changes | Active wallet | Recheck the wallet and adapter before and after preparation | A proposal cannot silently switch funding accounts | TX-4 |

The chain registry, transaction history, normal Send, fees and synchronization retain their existing behavior. This feature does not add a chain or alter network configuration.

## Commitment format

A new schema-1 proposal uses a signed memo containing `mandate:v1:<salt-hex>:<commitment-hex>|<original-memo>`. Salt is 16 random bytes. Commitment is SHA-256 of the ASCII domain `unstoppable.mandate.commitment.v1`, NUL, salt, and the existing canonical length-prefixed signing bytes with the original memo. The final effective memo is then signed by the committee using the existing Ed25519 format. This avoids a circular hash and preserves verification of previously signed documents. The final UTF-8 memo must fit 512 bytes.

Preparation receipts contain the exact approved terms digest, commitment and preparation status. An SDK-generated receipt also contains the digest of the serialized unsigned proposal, payment total, transaction count and separate fee. The Testnet execution record links that digest to the recipient, exact amount, TXID and block. CLI verification checks local correspondence only. The instrumentation checks chain-derived sender and separate recipient viewing evidence before marking `confirmed`.

The execution guard writes `reserved` before calling `createProposedTransactions`, advances to `submitted` after one SDK success, and advances to `confirmed` only after both wallets match. A process stop or ambiguous result leaves the record locked. Recovery uses the saved TXID or searches the unique signed memo in sender history; if neither identifies a transaction, it keeps the reservation locked and never silently submits again. The guard is encrypted, outside backups and scoped to the current PIN level and disposable Testnet session. It prevents local replay; it cannot guarantee uniqueness across devices or wallet resets.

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
python3 tools/mandate.py --policy mandate-committee.txt --network testnet --at 1797773000 \
  verify-execution approved.json preparation.json execution.json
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

The first test initializes a disposable Testnet SDK alias and checks its network, shielded receiver and network height. It erases the alias afterward and never uses the active wallet.

For the funded experiment, select `MandateTestnetSdkTest#fundedUnsignedTestnetProposal` with `-e mandateFundedTestnet true`. It logs two disposable public Testnet addresses. Fund only the logged sender using free TAZ, independently approve a Testnet document for the logged recipient, then place the public policy and signed JSON in the matching alias files under the debug app's private no-backup directory. The test checks quorum and commitment, waits for shielded balance, and writes unsigned proposal evidence. Add `-e mandateSubmitTestnet true` only for an explicitly authorized disposable Testnet payment. It reserves before submission, records the TXID, waits for sender and recipient confirmations and matching recipient memo, then checks duplicate reservation. The encrypted disposable seeds remain on the test device for recovery. Pass `-e mandateFundedSession <session>` to resume; a submitted record skips proposal and send.

### Recheck the existing Testnet settlement

The historical Testnet run recorded 5,000,000 zatoshi (0.05 TAZ), TXID
`fd9dac43190128e0f38270ab519b3d1ce61c80fa0968645cc3e8dc110e1571ad` at
height `4765980`. The [public evidence bundle](evidence/phase13-testnet/)
contains approved terms and local receipts. The CLI checks their consistency.
The TXID and height in those files are claims from the historical run.

To reproduce the chain observation without a new payment, provision the
matching recipient UFVK privately on an isolated debug emulator with the
public approved document and trusted policy. Run
`MandateIndependentSettlementTest#verifyFromViewingKeyAndChain` with
`mandateIndependentVerify=true`, the existing candidate TXID and a scan birthday
before the transaction. See the [handoff](PHASE13_2_HANDOFF.md) for filenames.
Check the instrumentation exit result and the newly generated report together.

The schema 1 report records SDK observations from a fresh Testnet view-only
scan via lightwalletd. It records net received amount, recovered memo digest,
mined height, observed tip and depth. When available, SDK block time is tested
against the signed authorization window. The default address derived from the
UFVK binds the provisioned account to the signed recipient. The SDK cannot
identify the exact incoming output address through this API, so exact address
evidence is insufficient and settlement correspondence is partial.

Independent reverification status: **BLOCKED — missing viewing material**. The original recipient UFVK is unavailable. The historical evidence bundle can be checked offline. Exact output address remains `insufficient-evidence` and settlement correspondence remains `partial`.
