# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Mandacaru QR is an Android QR reader that tells the person what a code does before anything happens. It blocks login and device-link codes, runs offline link checks, and keeps history on the phone only. Users can opt in to a check on the Mandacaru server ("Checar no Mandacaru").

## Commands

All builds need JDK 17. If Gradle complains that `JAVA_HOME` is invalid, point it at a JDK 17 install for the command, for example `JAVA_HOME=/opt/homebrew/opt/openjdk@17 ./gradlew …`.

```bash
./gradlew :core:test                                                   # all core tests (pure Kotlin, JUnit 5 via kotlin("test"))
./gradlew :core:test --tests 'com.mandacaru.qrscanner.core.ClassifierTest'    # one class; append .methodName for one test
./gradlew :app:testDebugUnitTest                                       # app unit tests (JUnit 4)
./gradlew :app:assembleDebug                                           # debug APK
./gradlew :app:assembleRelease                                         # release APK (unsigned unless RELEASE_KEYSTORE is set)
```

`settings.gradle.kts` includes `:app` only when an Android SDK is found (`ANDROID_HOME`, `ANDROID_SDK_ROOT` or `sdk.dir` in `local.properties`). On a machine with only a JDK, `:app` tasks fail with "project not found". On those machines the app is built and tested only in CI (`.github/workflows/ci.yml` runs all four tasks above). No linter or formatter is configured.

## Architecture

There are two modules, and logic is deliberately pushed into `:core` so it can be tested without the Android SDK.

- `core/`: pure Kotlin/JVM with kotlinx-serialization and coroutines. It holds classification, link checks, action choice, history storage and the whole Mandacaru gate client.
- `app/`: Jetpack Compose UI, Google Code Scanner (ML Kit through Play services, so there is no camera permission), Credential Manager sign-in and Play Integrity. It provides the platform pieces to `:core` through interfaces.

### Local pipeline (core)

`ScanResult.of(raw)` → `Classifier.classify` → `QrContent` (sealed) → `LinkChecks` for links → the primary and secondary `Action`s.

Safety invariants that span several files:
- `AccountLinkRules` runs **first** in `Classifier`, so a login or device-link code (Telegram, Signal, WhatsApp, Discord) can never be classified as a harmless type. The rules also look inside `intent:` wrappers and read web addresses the way a browser does (`WebAddress`).
- `QrContent.AccountLink` keeps **no copy of the scanned text**. Its only action is `CLOSE`. `HistoryEntry` stores `content = null` for it, and `HistoryStore.updateCheck` refuses to put a Mandacaru check on anything but a link.
- A Pix code is read on the phone by `PixCode`, which never throws; a payload it cannot read stays `QrContent.Pix` with `code = null`. Every Pix field was written by whoever made the code and anyone can compute a valid CRC, so a valid CRC is never shown as a check that passed. The screen always sends the person to the bank app.
- The UI never uses green, the cactus included: green lives only in the launcher icon and the home illustration, because a green button or card could suggest something is safe.
- History never stores Wi-Fi passwords. `HistoryEntry.summary` keeps only the SSID.
- Any warning (a finding, `OtherApp`, or a warning verdict from Mandacaru) demotes `OPEN_LINK` from primary to secondary. Nothing is ever called "safe": `nothingSuspicious` means only that the quick checks found nothing.
- `HistoryStore` is a JSON file (`history.json`, max 200 entries) written through a temp file and renamed. It decodes with `ignoreUnknownKeys`, and new fields must be optional or have defaults so old files still load.

### Mandacaru check (core/mandacaru + app/mandacaru)

`QrClient` talks to the gate's `/qr` API (`POST /qr/scans`, `GET /qr/scans/{id}`, `GET|DELETE /qr/me`) over the `Transport` interface. Production uses `UrlConnectionTransport`; tests use `FakeTransport`. The gate contract is `docs/api-v1.md` in the separate Mandacaru repo.
- The `User-Agent` must start with `MandacaruQRScanner/`, or the gate refuses every request.
- A 401 gets one renewed token and one retry, through `IdTokenSource` (implemented by `app/.../GoogleSignIn.kt`). The integrity token (`IntegrityTokenSource`, `PlayIntegrity.kt`) is optional and bound to the SHA-256 of the same `url` string sent in the body (`RequestHash`).
- Every HTTP failure maps to the closed `Refusal` type. Each refusal has its own pt-BR sentence.

`CheckCoordinator` owns the follow-up loop and is the subtlest code in the repo:
- It runs on a single thread (the ViewModel's `viewModelScope`). Calls on the wire run in `NonCancellable`; cancelling only cuts the waits between them.
- A link is sent at most once per entry, because a second send can use up a one-time link.
- Each check records the Google account that sent it. A check from another account stays pending until that account signs in again.
- `deleteAccount()` sets a `deleting` guard, cancels the follow-ups and **waits for in-flight calls** before calling `DELETE /qr/me`, because a late authenticated request would recreate the account at the gate.

The whole feature is off unless the build gets `MANDACARU_WEB_CLIENT_ID`; without it there is no button and no account screen (`MandacaruConfig.enabled`). The build reads its settings from Gradle properties or environment variables into `BuildConfig` (see the README table). Nothing leaves the phone without a tap.

### App shape

There is one `MainActivity` and no navigation library. `MainViewModel` holds `screen: Screen`, a sealed type (`Home`, `Result`, `SavedCheck`, `History`, `Account`), and `MainActivity` switches on it. `ui/ResultText.kt` maps every core enum (`ContentKind`, `LinkFinding`, `Action`, `Refusal`, verdicts…) to a string resource. `ResultTextTest` parses the real `strings.xml` to check those mappings, so a new enum value needs both a mapping and a string.

## Conventions

- Code, identifiers and comments are in English. UI strings (`strings.xml`), the README and the plans in `docs/` are in Brazilian Portuguese.
- `docs/plans/` holds the plans each feature was built from. Code comments and reviews refer to their IDs (R = requirement, KTD = key technical decision, AE = acceptance example, U = implementation unit). Read the relevant plan before changing the behavior it governs.

## Releases and on-device testing

- Pushing an annotated `v*` tag runs `.github/workflows/release.yml`. The tag must equal `versionName` in `app/build.gradle.kts` (bump `versionCode` too). The workflow signs the APK with repository secrets and refuses to publish unsigned.
- Google sign-in works only in an APK signed with the registered release key, so the CI debug APK cannot test the Mandacaru check. To try a branch on a phone, run `gh workflow run release.yml --ref <branch>`; it attaches a signed APK to the run without publishing a release.
