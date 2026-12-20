# Mandate · Competition submissions

Use this full APK source commit for both entries. Record the published video URL after upload. Fill in the actual Luma registration emails, contact details and published Telegram/video URL in the form.

## A · Governance & Coordination

| Field | Submission copy |
| --- | --- |
| Project title | Mandate — Private Grant Authorization |
| Short description | Authorize a community grant with two of three trusted committee keys and verify the exact Zcash payment terms locally. |
| Repository | https://github.com/muratkareem/mandate |
| Release | https://github.com/muratkareem/mandate/releases/tag/mandate-launcher-final-v3 |
| Full submission commit SHA | `59146207aabb9a1e83f2b7e69b47c15517d4cfa3` |
| APK SHA-256 | `7b48ed07de3dd62cde3aa2164d69121bf97d418cadbe4761fd3ded0db6ee0997` |
| Team | Anteiku · Muhammedkarim Murat and Nurzhas Temirbulat |
| APK SHA-256 | `7b48ed07de3dd62cde3aa2164d69121bf97d418cadbe4761fd3ded0db6ee0997` |
| Registration and demo | [Luma emails] · [Contact details] · [Published Telegram/video URL] |

**Problem.** Community grant decisions often live in chat. A treasurer must translate a conversational agreement into a payment and later establish what members actually approved.

**Solution and full description.** Mandate turns a grant into a proposal containing the amount, recipient, purpose, memo and expiry. Members review the same terms and add their approvals. Android merges distinct signatures and verifies a 2-of-3 quorum against a separately trusted committee. The resulting decision can be saved, exported and used to prepare the exact approved ZEC payment. A preparation receipt lets reviewers match the result to the approved document offline.

**Innovation and use of Zcash.** A salted commitment in the signed shielded memo binds the payment terms to the preparation workflow. A separate historical Testnet run recorded 0.05 TAZ observed by sender and recipient SDK wallets at height 4765980. The native Mainnet demo ends at payment preparation.

**Security, privacy and technical implementation.** Kotlin and Compose provide native committee and proposal screens. Ed25519 signatures cover canonical terms, with Python/OpenSSL as a separate verifier. The Zcash SDK validates receiver capabilities. Android uses encrypted storage for local keys and proposals.

**Known limitations.** The demonstrated Android and CLI signers were controlled by one operator. Exported terms are readable. The wallet owner retains spending authority, and the app has no shared budget enforcement. Independent Testnet reverification is blocked by missing viewing material. Exact incoming output address evidence is insufficient and settlement correspondence is partial.

## B · Unstoppable Open-Source Challenge

| Field | Submission copy |
| --- | --- |
| Project title | Mandate — Native Committee Approvals in Unstoppable Wallet |
| Short description | Add proposal creation, committee approval and checked Zcash payment preparation to the existing Android wallet. |
| Repository | https://github.com/muratkareem/mandate |
| Release | https://github.com/muratkareem/mandate/releases/tag/mandate-launcher-final-v3 |
| Full submission commit SHA | `59146207aabb9a1e83f2b7e69b47c15517d4cfa3` |
| APK SHA-256 | `7b48ed07de3dd62cde3aa2164d69121bf97d418cadbe4761fd3ded0db6ee0997` |
| Team | Anteiku · Muhammedkarim Murat and Nurzhas Temirbulat |
| APK SHA-256 | `7b48ed07de3dd62cde3aa2164d69121bf97d418cadbe4761fd3ded0db6ee0997` |
| Registration and demo | [Luma emails] · [Contact details] · [Published Telegram/video URL] |

**Problem.** The wallet's Send flow has no record of which committee approved an allocation or which payment terms they reviewed.

**Solution and full description.** Mandate adds a Kotlin and Compose workflow under Settings for creating a proposal, provisioning committee keys, signing, merging approvals, reviewing quorum and saving decisions. After validation, it binds preparation to the signed terms and exports a receipt. An explicit action can also open the existing editable ZEC draft.

**Innovation and use of Zcash.** The integration reuses Unstoppable Wallet's ZEC adapter and SDK receiver inspection to check shielded capability before preparation. The original wallet owns authentication, normal Send and spending. The isolated Testnet SDK experiment exercised the same signed payment format and a durable local execution reservation.

**Security, privacy and technical implementation.** Proposals cannot change trusted committee configuration. Android verifies exact integer amounts, expiry, distinct signatures and the memo commitment. CLI tooling checks independently exported terms and receipts. The native screens and adapter integration build on Horizontal Systems' Unstoppable Wallet Android 0.53.4.

**Known limitations.** The package is a debug build. An editable Send draft remains under ordinary wallet authority. The demo used a zero-balance Mainnet wallet. The historical Testnet experiment is separate and its fresh recipient-viewing-key verification remains blocked. No upstream merge is claimed.

[Demo script and Telegram copy](DEMO.md) · [APK and artifacts](https://github.com/muratkareem/mandate/releases/tag/mandate-launcher-final-v3)
