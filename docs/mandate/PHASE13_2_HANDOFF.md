# Phase 13.2–13.3 handoff

Branch: `codex/mandate-governance-excellence`, based on Phase 13 commit `9f2b8c3`.
The public `hackathon-final-v1` tag remains unchanged.

## Verified before this branch

- Native proposal creation, exact zatoshi terms, export/import, independent Ed25519 approvals, merge, quorum and committed shielded memo are implemented. See `PHASE13.md` and its screenshots.
- An isolated Testnet payment of 0.05 TAZ was submitted and independently received by a separate recipient wallet. TXID `fd9dac43190128e0f38270ab519b3d1ce61c80fa0968645cc3e8dc110e1571ad`, block 4,765,980. Public signed terms and local receipts are in `evidence/phase13-testnet`.
- The local encrypted execution ledger reserved before submission, survived a process stop, and blocked a second submission. Mainnet Mandate remains read-only. No production funds or new transactions were used in Phase 13.2.

## Work started here

- Added an opt-in viewing-key export for the disposable Testnet sender and recipient. Keys stay in the test app's private no-backup directory; neither key is committed.
- Added `MandateIndependentSettlementTest`: a fresh SDK wallet imports only the recipient UFVK, scans Testnet from an earlier height, verifies committee signatures and the memo commitment, then compares the confirmed TXID, amount and recovered memo. It writes machine-readable JSON and a concise log line without the UFVK.
- The first live run reached all payment checks, then failed because the Zcash SDK rejects `getRecipients()` on incoming transactions. That call was removed. Exact output address is now correctly marked `insufficient-evidence`; the receiving account is verified. **Rerun the test and inspect its JSON before claiming the new verifier passed.**

## Next steps

1. Build and install `app-base-debug.apk` and `app-base-debug-androidTest.apk` on an isolated Android Testnet emulator. The test device used here is disposable and is not available on another computer.
2. For a new disposable Testnet account, run the funded test with `mandateExportTestnetViewingKey=true` after a confirmed payment. Provision signed JSON, trusted public policy, recipient UFVK, candidate TXID and birthday to the private no-backup directory. Never put a viewing or spending key in the repository.
3. Run `MandateIndependentSettlementTest#verifyFromViewingKeyAndChain` with `mandateIndependentVerify=true`. Check whether it writes `*-independent-verification.json` and reports recipient-account evidence. The current implementation uses the official Android Zcash SDK, not a standalone desktop verifier.
4. If exact output correspondence is required, import the **disposable sender UFVK** into a second fresh view-only wallet and query the outgoing transaction's recipients. SDK `getRecipients()` works only for sent transactions. Keep sender UFVK optional because it discloses more wallet history. Without it, report partial settlement verification.
5. Add historical expiry-at-confirmation checks, negative tests, a reproducible CLI wrapper or independent desktop verifier, then optionally display imported verifier scope in the existing Quiet Authority UI. Do not label a self-reported JSON or TXID as full shielded settlement proof.
6. Run relevant JVM, Python and Android regressions, update `PHASE13.md`, and commit on this branch. Do not publish a new release without release gates.

The previously verified Phase 13 Testnet payment evidence remains valid even if the new viewing-key verifier needs further work.

## Finalization verification scope

**BLOCKED — missing viewing material.** The previous isolated device and its
`<session>-recipient.ufvk` were unavailable in the finalization workspace.
Public `approved.json` and `policy.txt` must be provisioned as
`<session>-approved.json` and `<session>-policy.txt` in no-backup storage.
Pass `mandateExpectedTxid` explicitly or provision `<session>-execution.json`.
The optional sender UFVK is unnecessary for the recipient-account check.
No replacement payment is required. Read the fresh report only after a
successful instrumentation run.
