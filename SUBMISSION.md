# Mandate · Zcash Build Weekend 2026

Team Anteiku · Muhammedkarim Murat and Nurzhas Temirbulat · Zcash Build Weekend 2026

Use [the submission form](https://buildz.cash/submit) twice, once per entry. The form requests contact data, category, repository, full SHA and Telegram link. The longer descriptions below are supporting copy. Use the same video, SHA and repository in both forms.

| Shared field | Value |
| --- | --- |
| Project title | Mandate |
| Team / organization | Anteiku |
| Submitter | Muhammedkarim Murat |
| Teammate | Nurzhas Temirbulat |
| Registration emails | [Both Luma emails] |
| Contact number | [Submitter’s Kazakhstan +7 phone] |
| Project demo | [Telegram Submission post URL starting with https://t.me/zcashkz/595/] |
| Project GitHub | https://github.com/muratkareem/mandate |
| Exact commit | Copy the full SHA from the [release notes](https://github.com/muratkareem/mandate/releases/tag/hackathon-final-v1) |
| Release | https://github.com/muratkareem/mandate/releases/tag/hackathon-final-v1 |
| Android debug APK | https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/Mandate-0.53.4-hackathon-final-debug.apk |
| Checksums | https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/SHA256SUMS |
| Examples | https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/Mandate-examples.zip |
| Evidence | https://github.com/muratkareem/mandate/blob/hackathon-final-v1/RELEASE_CHECKLIST.md |

## Entry 1 · Governance & Coordination

**Mandate — From a committee decision to a ZEC draft**

**One line.** A treasurer can check that two committee keys approved exactly the ZEC payment details in front of them.

**Short description.** Community treasuries often authorize spending in chat. Mandate brings that decision into a self-custodial wallet, detects altered instructions and checks the intended recipient before the treasurer opens a draft.

**Detailed description.** For a 0.125 ZEC workshop grant, two reviewers sign the purpose, destination, amount, memo and validity window. A treasurer imports the decision, sees who signed and reviews the exact terms. Changing the signed amount breaks verification. Even two valid signatures cannot make an invalid recipient pass the wallet’s address check. The treasurer can open an editable ZEC draft with a separate confirmation process.

**Architecture and contribution.** Anteiku built the signed schema, Python/OpenSSL tooling, Android quorum verifier, committee display and review-to-draft bridge. The pinned policy is independent of the imported JSON. Verification runs locally. File recipients can read the details. This demo models three keys under one operator, permits repeated review and leaves custody and spending with the wallet holder.

## Entry 2 · Unstoppable Open-Source Challenge

**Mandate — Native treasury approvals in Unstoppable Wallet**

**One line.** Mandate adds signed committee review and a checked ZEC draft handoff to Unstoppable Wallet Android.

**Short description.** A Kotlin and Compose contribution lets users verify governance approvals in Settings, validate Zcash recipient capabilities and open the existing Send workflow with the approved values.

**Detailed description.** The wallet checks a signed file against a bundled trust policy. It uses the active ZEC adapter and SDK receiver inspection to require a supported shielded receiver, including when the memo is empty. The wallet rejects tampering and incompatible recipients separately. After an explicit action it rechecks the window and recipient, then opens the normal address screen with the original amount and memo.

**Architecture and contribution.** Anteiku added the verifier, local signing and verification tooling, Compose screens, receiver checks and transfer boundary to Horizontal Systems’ Unstoppable Wallet 0.53.4. The wallet retains authentication and confirmation. JSON is readable, drafts are editable and carry no approval guarantee. The demo reaches a zero-balance Mainnet draft. It does not demonstrate transaction execution or production custody.

**Evidence for both entries.** 19 Mandate JVM tests, 89 Zcash JVM tests and 3 CLI tests passed. Android verification used the released debug build with public examples on an existing emulator.

## Telegram submission

Mandate | Verify a treasury decision before spending ZEC

Team Anteiku — Muhammedkarim Murat and Nurzhas Temirbulat
Governance & Coordination + Unstoppable Open-Source Challenge

Our Android demo takes a signed 0.125 ZEC workshop grant from committee review to an editable draft in Unstoppable Wallet. See how the wallet catches an altered amount and rejects a separately signed invalid recipient. The demo ends at an empty wallet’s Send screen. No funds moved.

GitHub https://github.com/muratkareem/mandate
APK https://github.com/muratkareem/mandate/releases/download/hackathon-final-v1/Mandate-0.53.4-hackathon-final-debug.apk
Release and demo files https://github.com/muratkareem/mandate/releases/tag/hackathon-final-v1

## Phase 13 track descriptions

- **Governance & Coordination — Private Grant Authorization & Verifiable Accountability.** Show distinct committee approvals, signed ZEC allocation terms and a preparation receipt. Present the isolated historical Testnet payment with its evidence provenance.
- **Unstoppable Open-Source Challenge — Native Committee Authorization & Zcash Payment Preparation.** Show the native Mandate workflow inside the Android wallet. The separate Testnet experiment uses an isolated SDK wallet.

Use the stable release links until a Phase 13 candidate passes the release gate.
