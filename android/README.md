# Padino Android

Native Android app built with Kotlin and Jetpack Compose. The app is Persian-first, RTL, uses the Vazirmatn font and the PADINO tagline: «تماشا کن، پاداش بگیر!»

## Current implementation

- OTP login and account creation through the Padino API.
- Encrypted local storage for the API token using Android Keystore (AES-GCM).
- Retrofit + OkHttp API client; Authorization token is injected centrally and redacted from HTTP logs.
- Home dashboard with available, pending and reserved wallet balances.
- Rewarded-ad zone list and Tapsell Mediation SDK request/show flow.
- Daily mission list and claim submission.
- Bank account registration, verified-account selection and manual-review withdrawal requests.
- Profile, date-of-birth submission, KYC submission and guardian-consent submission.
- Persian number formatting, RTL layout, Vazirmatn font and responsive Compose components.
- Tapsell initialization is deferred until the signed-in profile is age-eligible (13+; verified guardian for minors) and an explicit privacy choice has been saved. Under-13 profiles never initialize the ad SDK.
- Privacy choice is applied to Tapsell after SDK initialization.

## Build requirements

- Android Studio with JDK 17 support.
- Android SDK Platform 37.2 (compile SDK); minimum supported Android version is API 24.
- Gradle 9.6.0 (included through the Gradle Wrapper).
- Android Gradle Plugin 9.5.3.
- Kotlin 2.4.10 / Compose Compiler plugin 2.4.10.
- Jetpack Compose BOM 2026.12.00.

## Local configuration

Add the following to your user-level Gradle properties file (recommended) or to a local, untracked Gradle properties file. Never commit production credentials.

```properties
padinoApiBaseUrl=https://padino-api.hazhanhasani4268.workers.dev/api/v1/
padinoTapsellAppKey=YOUR_TAPSELL_APP_ID
```

The Tapsell App ID is a publisher application identifier, not a private API secret. It must be obtained from the publisher dashboard. If it is not configured, the app still builds, but the SDK is not initialized and rewarded ads remain unavailable.

The current Cloudflare Worker exposes health only; its API proxy is intentionally disabled until the Django Backend is deployed, migrations are applied, and the same HMAC secret is configured on both sides. Do not treat a successful Android build as proof that the live API is ready.

## Build

From the repository root:

```bash
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows:

```bat
cd android
gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is generated at:

```
android/app/build/outputs/apk/debug/app-debug.apk
```

## Tapsell integration

The project uses the official Tapsell Mediation Android SDK and legacy adapter at version 1.4.0, matching the current official Android sample and integration guide. The SDK is manually initialized only when a publisher App ID is configured.

The app reads the rewarded Zone ID from the Backend. No sample/test Zone ID is hardcoded in the production app. Before enabling cash rewards, obtain written approval from Tapsell for the reward model and configure a server-verifiable completion/reconciliation process.

The SDK's `onRewarded` callback is sent to the Backend as client telemetry only. It never directly changes the wallet balance. Pending rewards must be independently verified and released by authorized staff after revenue reconciliation.

## Money and withdrawals

- API and database amounts are integer Rial.
- Toman is display-only and is converted to Rial before the request.
- A withdrawal requires a verified KYC profile and a verified bank account.
- Creating a withdrawal reserves available funds atomically.
- The finance team reviews the request manually.
- The app never claims that a withdrawal is paid until the Backend returns the Paid state after an actual bank transfer.

## Age and privacy safeguards

- Users under 13 cannot earn cash rewards.
- Users aged 13–17 require verified guardian consent to earn; withdrawal uses a verified guardian-owned bank account.
- Adults require verified KYC and their own verified bank account for withdrawal.
- Tapsell's published Android guidance treats app audiences as 13+; the app must not be marketed or declared as a child-directed app without explicit legal and network approval.
- The app does not store raw KYC or IBAN data in local preferences. The access token is encrypted using Android Keystore.
- Android backup is disabled so the encrypted token is not restored without its device-bound key.

## API

See [../docs/api-contract.md](../docs/api-contract.md).

## Official SDK references

- [Tapsell Mediation Android integration guide](https://docs.tapsell.ir/mediation/android)
- [Tapsell Mediation Android sample](https://github.com/tapsellorg/TapsellMediation-AndroidSample)
