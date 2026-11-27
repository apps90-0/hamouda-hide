# HAMOUDA Hide — Android starter

A consent-based Android-to-Android pairing and text messaging starter. Both phones install the app. One phone creates a temporary six-digit code; the other submits it; the first phone explicitly approves the pending request before messaging is enabled.

## Branding
- App display name: **HAMOUDA Hide**
- Launcher icon: custom red/black HAMOUDA Hide hacker emblem
- Original logo artwork: [`assets/hamouda-hide-logo.png`](assets/hamouda-hide-logo.png)

## Included
- Native Android app source (Kotlin + Jetpack Compose)
- Android launcher icons, including adaptive icons for Android 8.0+
- Node.js API with bearer-token registration, expiring pairing codes, explicit owner approval, messaging, and pair revocation
- GitHub Actions workflow that builds a debug APK and publishes it as a downloadable workflow artifact

## Build the Android app locally
Requirements: Android Studio with Android Gradle Plugin 8.7.3 support and JDK 17.

1. Open this repository folder in Android Studio.
2. Allow Gradle sync to complete.
3. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

The repository includes a GitHub Actions workflow at `.github/workflows/android.yml`. Push to `main` or `master`, or run it manually from **Actions → Android APK → Run workflow**. Download `hamouda-hide-debug-apk` from the completed workflow run's **Artifacts** section.

## Run the API locally
Requires Node.js 18+.

```bash
cd server
npm install
npm start
```

The API listens on port 8080. The Android app intentionally requires an `https://` API URL. For local development, put the server behind a trusted HTTPS tunnel or reverse proxy and enter that HTTPS URL in the app. Do not enable cleartext traffic for a production build.

## Pair two phones
1. Deploy the API behind HTTPS.
2. Install the app on both Android phones and enter the same HTTPS API URL.
3. Tap **تسجيل هذا الهاتف** on each phone.
4. On phone A, tap **إنشاء كود ربط** and share the six-digit code with phone B.
5. On phone B, enter the code and tap **إرسال طلب الربط**.
6. On phone A, tap **تحديث الطلبات**, review the pending request, then tap **أوافق على ربط هذا الجهاز**.
7. Both phones can now send and refresh text messages.

## GitHub upload
Create an empty repository on GitHub, then run these commands from this project folder:

```bash
git init
git add .
git commit -m "Initial HAMOUDA Hide Android project"
git branch -M main
git remote add origin https://github.com/YOUR-USERNAME/YOUR-REPOSITORY.git
git push -u origin main
```

Replace the remote URL with your own GitHub repository URL. Never commit API secrets, signing keys, passwords, or production environment files.

## Important limitations before real-world use
- This is a starter/demo, not a production-ready secure messaging service.
- The included API stores state in memory; devices, pairings, and messages are lost when the server restarts. Add a persistent database before deployment.
- Deploy only behind HTTPS/TLS, add rate limiting, abuse controls, audit logging, token revocation/rotation, database encryption and backups, and stronger device identity verification.
- The approval screen shows a generic device label. A production version should show a user-chosen device name and a short verification phrase on both phones.
- Messages are protected in transit by HTTPS, but are **not end-to-end encrypted** in this starter. Do not use it for sensitive information until audited end-to-end encryption is implemented.
- The app provides manual refresh; push notifications and background sync are not included.
- The API should not be exposed directly to the public internet without production security controls.

## API endpoints
- `POST /v1/register` — register device and receive bearer token
- `POST /v1/pairing/create` — create a five-minute code
- `POST /v1/pairing/request` — request pairing using code
- `GET /v1/pairing/requests` — list incoming requests
- `POST /v1/pairing/accept` — explicit approval by code owner
- `POST /v1/messages` and `GET /v1/messages` — send/list messages after approval
- `POST /v1/pairing/revoke` — revoke the active pair
- `GET /health` — health check
