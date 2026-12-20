# Reproduce Mandate

The base debug variant targets the pinned Unstoppable 0.53.4 project. Use JDK 17, Android SDK Platform 37.0, Build Tools 36.0.0 and platform-tools. Set JAVA_HOME and ANDROID_HOME and put Java and adb on PATH. Accept SDK licenses before building. Gradle 9.6.0 and Maven dependencies need network access on a fresh machine. The released APK is the quickest route for [judges](README.md).

```sh
./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug --console=plain
adb install -r app/build/outputs/apk/base/debug/app-base-debug.apk
adb shell am start -W -n io.horizontalsystems.bankwallet.dev/.MainLauncherAlias
```

Use a separate empty test device if a debug package with another signing key is installed. A local debug build can differ in signature and bytes. Optional provider credentials are empty, limiting some market, swap, social, NFT and other services.

## Verify and issue documents

Run from the checkout with Python 3.10+ and OpenSSL 3+ on PATH. The default verification policy is the [public debug asset](app/src/debug/assets/mandate-committee.txt). Verification uses OpenSSL Ed25519, strict fields, distinct signers, amounts and the actual system clock. Only Android checks recipient compatibility with Zcash.

```sh
python3 -B -m unittest tools.test_mandate
python3 tools/mandate.py verify docs/mandate/fixtures/mandate-approved.json
python3 tools/mandate.py init
python3 tools/mandate.py --local create .mandate-demo/draft.json --purpose 'Fund the community workshop' --zatoshi 12500000 --memo 'Workshop materials' --hours 720
python3 tools/mandate.py --local sign .mandate-demo/draft.json .mandate-demo/one.json --signer reviewer-a
python3 tools/mandate.py --local sign .mandate-demo/one.json .mandate-demo/two.json --signer reviewer-c
python3 tools/mandate.py --local verify .mandate-demo/two.json
```

Review each prompt before typing **yes**. The default example expires on 19 January 2027 at 10:46 UTC. After that, start at init in a fresh checkout. Init creates three private demo keys and a public policy in the ignored .mandate-demo directory. It refuses to replace an existing setup. Use fresh file names for further runs. The local policy has a different ID and the published APK will reject it.

For an isolated local APK, use a disposable checkout, after the tests above. Overlay only the public asset for the baseDebug variant. Never commit this local overlay or distribute your keys.

```sh
mkdir -p app/src/baseDebug/assets
cp -n .mandate-demo/mandate-committee.txt app/src/baseDebug/assets/mandate-committee.txt
./gradlew :app:assembleBaseDebug
unzip -p app/build/outputs/apk/base/debug/app-base-debug.apk assets/mandate-committee.txt | cmp - .mandate-demo/mandate-committee.txt
adb install -r app/build/outputs/apk/base/debug/app-base-debug.apk
adb push .mandate-demo/two.json /sdcard/Download/
```

Check the policy ID and public keys out of band before trusting a build. Rotate via a fresh isolated checkout, new policy, new signatures and a separately verified build. Retain old records under the old policy. A JSON document cannot install new trusted keys. This local demo models one operator holding three keys. Independent human custody needs separate provisioning.
