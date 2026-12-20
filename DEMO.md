# Record Mandate in 2 minutes 35 seconds

Use the [final Android demo APK](https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/Mandate-0.53.4-hackathon-final-debug.apk) and [matching examples](https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/Mandate-examples.zip). Follow the [quick start](README.md#quick-start) on an empty wallet with ZEC enabled. The existing mandate-release-test emulator has a dedicated **Downloads → Mandate2026** folder. Use the JSONs in that folder. Older files in the parent folder belong to earlier releases.

Before recording, unlock normally, hide notifications and open Settings → Mandates. Keep the PIN, recovery flow, other files and account details out of frame. Record only the Android display. Use the same video for both entries.

| Time | Action and narration |
| --- | --- |
| 0:00–0:15 | Start on Mandates. “Our committee approved a workshop grant. How can the treasurer check the exact recipient and amount inside the wallet?” |
| 0:15–0:42 | Import mandate → Choose mandate file → Mandate2026 → mandate-approved.json. “Two different committee keys signed the same terms. The wallet checks them locally against its own policy. The third key has no signature.” |
| 0:42–1:10 | Review payment. Show 0.125 ZEC, recipient, Workshop materials, expiry, then scroll. “This is the exact decision. The wallet checked the Zcash receiver and memo capability. Anyone with the file can read it.” |
| 1:10–1:38 | Open editable ZEC draft → Enter Address → Next. Show the matching amount and memo. “This is Unstoppable’s regular Send form. Approval stays with the original mandate. This empty test wallet cannot spend. No payment was sent.” |
| 1:38–2:02 | Back twice, then Done and reopen Mandates. Import mandate-tampered.json. “The amount was changed after signing. The signatures fail.” |
| 2:02–2:25 | Import another mandate → mandate-invalid.json. “Both signatures are genuine here. The wallet independently rejects the Zcash recipient.” |
| 2:25–2:35 | “Mandate lets a treasurer catch both errors before funds move. The wallet holder still controls spending.” |

## Fixture guide

All names use the prefix `mandate-` and suffix `.json`. The positive window ends **2027-01-19 10:46 UTC**. The clock and policy checks remain active. The [local toolkit](BUILD.md) creates a separate committee for later demonstrations.

| File stem | Expected result during the demo window |
| --- | --- |
| approved | Two verified keys, 0.125 ZEC, Orchard-only Unified Address, populated memo |
| mixed | Orchard, Sapling and transparent receivers in one Unified Address, empty memo |
| tampered | Amount changed to 0.99 ZEC after signing, signature mismatch |
| invalid | Two approvals over invalid recipient text, wallet rejects recipient |
| insufficient | One approval, threshold failure |
| expired | Signed window already closed |
| network | Signed testnet label conflicts with Mainnet policy |
| transparent, tex | Valid public address vectors, empty memo, shielded capability required |
| sapling | Standalone Sapling example subject to the active wallet’s deposit rules. The release test wallet rejected this recipient. |

The Orchard and mixed addresses come from the upstream ZcashNu8BridgeTest. Transparent and TEX use [ZIP 320 vectors](https://github.com/zcash/zcash-test-vectors/blob/master/test-vectors/json/zip_0320.json). The Sapling example encodes the first public [Sapling component vector](https://github.com/zcash/zcash-test-vectors/blob/master/test-vectors/json/sapling_key_components.json).

## Backup route

If the picker opens Recents, select Downloads from its menu. If the adapter is unavailable, return to Balance and check that ZEC is enabled. Reopen the folder after indexing. If a take fails, record the working steps in separate clips. Use the [actual release captures](docs/mandate/screenshots/final) as clearly labelled stills. Keep the video under three minutes. Put the Telegram post URL into both forms.

## Phase 13 walkthrough for a runtime-validated candidate

- **0:00–0:55** — In Android Mandates, create a grant with exact ZEC terms. Show the trusted 2-of-3 policy and export the proposal for review.
- **0:55–1:45** — Show two provisioned approval identities, merge the signed copies, and open the approved terms. Disclose if one operator controls both identities.
- **1:45–2:20** — Prepare the payment in Android and verify the exported preparation receipt with the CLI. Leave the Mainnet workflow at preparation.
- **2:20–2:55** — Show the separate historical Testnet evidence and its TXID. Explain the scope of recipient viewing-key verification and the exact-address limitation. Use the historical evidence label unless the independent verifier has been rerun.
