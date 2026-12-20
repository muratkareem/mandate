# Mandate · 2:55 demo

Use the [release APK and examples](https://github.com/muratkareem/mandate/releases/tag/hackathon-governance-v2). Record on the verified Android emulator or follow the [clean-device quick start](README.md#quick-start). Enable ZEC in an empty Standard wallet. Do a dry run with the demo documents before recording.

## Prepare the files and screens

- **Mainnet demo.** Use `Mandate2026/mandate-approved.json` and `mandate-tampered.json` under the bundled demo committee. The approved fixture is 0.125 ZEC and expires on 19 January 2027 at 10:46 UTC.
- **Native signing sequence.** For the reproduced Android/CLI quorum, the dedicated emulator has the device approval key and the explicitly trusted policy from `NativeQuorum/native-quorum-policy.txt`. Reimport `native-quorum-draft.json`, approve as reviewer-a, then merge `native-quorum-reviewer-b.json`. For the tamper segment, import `native-quorum-tampered.json` under the same policy. These short-lived examples expire 24 hours from creation. After expiry, recreate the demonstration using the [Phase 13 provisioning steps](docs/mandate/PHASE13.md#reproduce-phase-13). On another device you can import the public policy and replay the merged example within its validity window. An exported public policy does not transfer signing authority.
- **Testnet evidence.** Open `TestnetEvidence/execution.json` beside the release verification report. Highlight TXID, height and amount. The source is the historical isolated SDK run. The public files contain no viewing material.
- **CLI.** From the repository, run the command below with paths adjusted to the extracted bundle. Open its output beside the Android preparation receipt.

```sh
python3 tools/mandate.py --policy NativeQuorum/native-quorum-policy.txt \
  verify-preparation NativeQuorum/native-quorum-android.json NativeQuorum/native-quorum-preparation.json
```

## Screen sequence and English voice-over

| Time | Screen action | Voice-over |
| --- | --- | --- |
| 0:00–0:15 | Open **Settings → Mandates**. | “A community can approve a grant in chat, but the treasurer still has to enter the payment in a wallet. Mandate carries the exact committee decision into Unstoppable Wallet.” |
| 0:15–0:40 | Tap **New proposal**. Show the purpose, amount, public shielded recipient and validity. Create the proposal. Cut to the preloaded signing draft. | “We create a grant for a specific recipient and amount. The purpose, recipient, exact zatoshis, validity window and memo are bound to the decision. The committee can review those same terms before approving.” |
| 0:40–1:10 | Open the signing draft. Tap **Approve as reviewer-a**. Show one approval. Tap **Merge approvals from file**, select the CLI co-signature, then show **2 of 3 verified**. | “Reviewer A signs using a key generated in Android. Reviewer B signs the same draft separately in the command-line tool. One operator controls these two demo identities. The wallet merges their approvals and verifies two distinct signatures against an explicitly trusted committee.” |
| 1:10–1:35 | Import the tampered fixture matching the active policy. Show **Mandate rejected**. Reopen the approved copy. | “Here we changed the signed amount. The wallet refuses the altered document. The proposal cannot install its own trusted committee. The same verification works on the exported decision in the desktop tool.” |
| 1:35–2:00 | Tap **Review payment → Prepare approved payment → Export preparation receipt**. Show the CLI output. | “The native Zcash integration checks the receiver and prepares the approved terms. The empty Mainnet wallet records prepared terms. The Python verifier checks the receipt against the signed decision. No Mainnet payment is sent.” |
| 2:00–2:25 | Cut to historical Testnet receipts. Highlight **0.05 TAZ**, **4765980** and the TXID. | “In a separate historical Testnet run, sender and recipient SDK wallets observed this payment. A fresh scan is blocked because the original recipient viewing material is unavailable. The exact incoming output address has insufficient evidence, so settlement correspondence remains partial.” |
| 2:25–2:40 | Show the signed JSON and Security section. | “Approval is an application-level control. The wallet owner retains spending authority. Exported terms are readable, and the isolated replay guard depends on retained local state.” |
| 2:40–2:55 | Show the public GitHub release and README. | “Mandate makes grant approval reviewable inside the wallet. The open-source repository includes the verified Android APK, checksums, demo files and reproduction instructions.” |

## Telegram post

**Mandate · Anteiku**
Muhammedkarim Murat and Nurzhas Temirbulat
Governance & Coordination · Unstoppable Open-Source Challenge

Create a ZEC grant inside Unstoppable Wallet, merge two committee approvals and verify the exact terms before preparing payment. The demo shows a tamper rejection, an exported preparation receipt and the separate historical Testnet evidence.

Video: [attach the recording or insert the published video URL]
GitHub: https://github.com/muratkareem/mandate
APK and evidence: https://github.com/muratkareem/mandate/releases/tag/hackathon-governance-v2
