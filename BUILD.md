# Build the sanitized Mandate demo

Install JDK 17 and Android SDK Platform 37.0, Build Tools 36.0.0 and platform-tools. Set `JAVA_HOME` and `ANDROID_HOME` to those local installations. The wrapper supplies Gradle 9.6.0. The checked-in public committee policy matches the three signed demo JSONs; do not run `tools/mandate.py init` unless you also regenerate the fixtures.

```sh
./gradlew :walletkit:testDebugUnitTest --tests '*Mandate*' :walletkit-chain-zcash:testDebugUnitTest :app:assembleBaseDebug --console=plain
adb install app/build/outputs/apk/base/debug/app-base-debug.apk
adb shell am start -W -n io.horizontalsystems.bankwallet.dev/io.horizontalsystems.bankwallet.dev.MainLauncherAlias
```

Use a fresh Android emulator with a screen lock and an empty test wallet. If a prior `io.horizontalsystems.bankwallet.dev` debug package was signed with a different key, Android rejects an in-place update. On a test-only emulator, uninstall that package before installing this APK; this removes the emulator's wallet data. Do not do that on a device with funds or recovery material.

Optional third-party integrations have empty provider credentials. Some upstream market, swap, social, NFT, WalletConnect and third-party chain functions can be unavailable; no private provider keys should be put into a distributable APK. Mandate remains read-only and does not send payments.
