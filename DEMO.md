# Mandate demo · target 2:45

Use the verified debug APK and empty test wallet with ZEC enabled. From the repository root, preload the matching public examples.

```sh
adb push docs/mandate/fixtures/mandate-approved.json docs/mandate/fixtures/mandate-tampered.json docs/mandate/fixtures/mandate-invalid.json /sdcard/Download/
```

| Time | Exact action | English narration | Русская репетиция |
|---|---|---|---|
| 0:00–0:18 | Start on Settings → Mandates. | A treasury approves a workshop payment in a group chat. The treasurer needs to verify which amount and address were approved. Mandate brings that decision into Unstoppable Wallet. | Казначейство согласовало оплату воркшопа в чате. Казначею нужно сверить сумму и адрес. Mandate переносит решение в Unstoppable. |
| 0:18–0:55 | Show reviewer-a and reviewer-c signing outputs. In the wallet tap Import mandate → Choose mandate file → Downloads → mandate-approved.json. | Two distinct committee keys approved the same payment. The wallet verifies each signature and shows that the two-approval threshold is met. | Два отдельных ключа комитета подписали один платёж. Кошелёк проверил обе подписи и показал, что порог достигнут. |
| 0:55–1:30 | Tap Review payment. Point to 0.125 ZEC, recipient and memo, then scroll to Done. | Unstoppable checks the Zcash recipient and memo compatibility. Here are the exact approved details. Prepared — payment not sent. | Unstoppable проверяет адрес Zcash и поддержку memo. На экране точные одобренные параметры. Платёж подготовлен, средства не отправлены. |
| 1:30–2:10 | Tap Done → Mandates → Import mandate → Choose mandate file → Downloads → mandate-tampered.json. | I changed the amount after signing. The signatures no longer match, so Mandate rejects the document. | После подписания я изменил сумму. Подписи больше не совпадают, и Mandate отклоняет документ. |
| 2:10–2:45 | Tap Import another mandate → Choose mandate file → Downloads → mandate-invalid.json. | Both approvals on this file are genuine, but the recipient fails Zcash address validation. Mandate gives the treasurer a verified decision to review inside the wallet. | Обе подписи под этим документом валидны, но адрес не проходит проверку Zcash. Mandate помогает казначею сверить решение в самом кошельке. |

Record at a readable scale with voice and notifications hidden. Keep PIN, wallet recovery screens, file paths containing identity, and private key files outside the recording. Rehearse the picker once and time the recording. If needed, open Downloads from the picker menu. The [selected screenshots](docs/mandate/screenshots/) are available for the README or a fallback still.

## Regenerate for a locally provisioned committee

Use the following commands after `python3 tools/mandate.py init`. Remove `--yes` to review and confirm each approval interactively. The APK must have been built with the same committee. Published fixtures expire **2026-12-26 19:45:38 UTC**.

```sh
demo_dir=$(mktemp -d .mandate-demo/run.XXXXXX)
python3 tools/mandate.py create "$demo_dir/draft.json" \
  --purpose 'Fund the community workshop' --zatoshi 12500000 --memo 'Workshop materials'
python3 tools/mandate.py sign "$demo_dir/draft.json" "$demo_dir/one.json" --signer reviewer-a --yes
python3 tools/mandate.py sign "$demo_dir/one.json" "$demo_dir/approved.json" --signer reviewer-c --yes
python3 - "$demo_dir" <<'PY'
import json
from pathlib import Path
import sys
folder = Path(sys.argv[1])
document = json.loads((folder / "approved.json").read_text())
document["payload"]["amountZatoshi"] = 99000000
(folder / "tampered.json").write_text(json.dumps(document))
PY
python3 tools/mandate.py create "$demo_dir/invalid-draft.json" \
  --purpose 'Validate recipient rejection' --zatoshi 12500000 --recipient not-a-zcash-address
python3 tools/mandate.py sign "$demo_dir/invalid-draft.json" "$demo_dir/invalid-one.json" --signer reviewer-a --yes
python3 tools/mandate.py sign "$demo_dir/invalid-one.json" "$demo_dir/invalid-recipient.json" --signer reviewer-c --yes
adb push "$demo_dir/approved.json" "$demo_dir/tampered.json" "$demo_dir/invalid-recipient.json" /sdcard/Download/
```
