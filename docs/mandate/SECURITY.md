# Mandate architecture and threat model

The first sections describe the original wallet review boundary. [Phase 13](PHASE13.md) adds explicitly trusted committees, device-generated approval keys, saved proposals and bound preparation. The isolated Testnet experiment is covered separately below.

## Trust anchors

The debug build trusts the [public policy](../../app/src/debug/assets/mandate-committee.txt). The demo committee ID is derived at provisioning from the first 24 hex characters of SHA-256 over the ordered raw public keys. The verifier trusts the bundled mapping itself. Compare the full keys out of band. Use unique policy IDs when rotating. The input has no authority to install a policy. The demonstration assumes an honest operator and distinct keys. Real deployments would require secure separate custody, authenticated distribution and revocation.

## From untrusted file to wallet

1. Android reads up to 16 KiB from the document picker. Strict schema 1 parsing rejects extra or duplicate fields, invalid encodings and non-integer monetary inputs. Each amount must be between 1 and 2,100,000,000,000,000 zatoshis inclusive. The time window is at most 30 days and excludes the expiration instant. A compromised device clock undermines freshness.
2. The Ed25519 message begins with ASCII `unstoppable.mandate.payment` and a zero byte. Each canonical value follows a four-byte big-endian byte length in [field order](../../tools/mandate.py). UTF-8 bytes and decimal integers bind the decision to the policy ID, purpose, amount, address, memo, network, validity, ID and mode. A second approval by the same key cannot satisfy quorum.
3. Android consults the active Mainnet ZEC adapter, address handler, validator, Rust receiver APIs and encrypted memo capability. The CLI verifies document integrity and governance only. A valid signature over an invalid address is intentional in the rejection example.
4. Review retains the signed values in memory. Opening a draft rechecks validity, active wallet and recipient. The UI checks navigation, lock and lifecycle before handing exact zatoshis as a decimal at scale eight to [SendRecipientPage](../../walletkit/src/main/java/io/horizontalsystems/walletkit/modules/send/v2/SendRecipientPage.kt). A whitespace-only nonempty memo disables the handoff because Send would drop it.
5. The ordinary recipient check precedes an editable Transfer. Direct navigation to confirmation would skip the wallet’s input checks and assume a proposal and fees that the review has never calculated. The wallet owns confirmation, authentication, transaction construction and broadcast. Approval applies only to the signed record. Edits, switching accounts, later expiry and multiple uses of a draft have no Mandate enforcement. The treasurer can spend outside this feature.

## Exposure and residual risks

Anyone with the document can read the decision. A compromised signer device, malicious file provider, screenshots, clipboard, backups and a compromised debug build are outside the protection of signatures. Do not enter real secrets in demo material. There is no global replay tracking, settlement proof, on-chain threshold spending or anonymity guarantee. Release checks for the Mainnet app ended at preparation or a zero-balance Send draft.

The existing wallet selects Mainnet in the adapter, address validation, birthday and endpoint configuration. Changing the server alone would create inconsistent network assumptions. The isolated Testnet SDK experiment has separate wallet state and is outside the ordinary Send flow. It cannot attest to eventual receiver selection, fees or transaction privacy.

## Phase 13 Testnet evidence boundary

The isolated SDK experiment keeps its execution ledger in encrypted no-backup
storage, scoped to the provisioned session and PIN level. The reservation is
written before the SDK submission call. An uncertain outcome retains the
reservation. Recovery requires the candidate to appear as confirmed outgoing
and confirmed incoming with the approved amount and full memo before the
recovered TXID advances the record. The guard relies on retained local state
and a single Android process. It does not coordinate installations or constrain
wallet spending elsewhere.

Public preparation and execution receipts can be checked for consistency
offline. A fresh recipient-UFVK scan requires separately provisioned private
viewing material and relies on the Android SDK and Testnet endpoint. The
exported report omits the viewing key and raw memo. Account correspondence is
partial because the SDK does not expose the exact incoming output address.
