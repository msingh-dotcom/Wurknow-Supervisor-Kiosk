# WurkNow Kiosk (Android tablet) — starter project

Starter code for the WurkNow Timekeeping kiosk: one shared Android tablet per facility where employees punch with a 4-digit PIN, and punches are stored on the tablet when the internet is down.

> **Status: unbuilt starter.** This code was written without access to Gradle or the Android/Maven repositories, so it has never been compiled or run. Expect a short round of compile fixes in Android Studio. The API endpoints are proposals from the requirements doc and must be confirmed with the backend team.

## Getting an APK

**Android Studio:** open this folder, let Gradle sync, then *Build › Build App Bundle(s) / APK(s) › Build APK(s)*. The file lands in `app/build/outputs/apk/debug/app-debug.apk`.

**GitHub (no Android Studio needed):** push this folder to a GitHub repository. The workflow in `.github/workflows/build-apk.yml` builds the debug APK on every push; open the run under the repo's **Actions** tab and download `wurknow-kiosk-debug-apk`. If the build fails, the log shows the compile errors to fix.

Install on a tablet with `adb install app-debug.apk`, or copy the file over and open it (allow installs from unknown sources). The debug APK runs the demo with sample data.

## Flow

1. **Supervisor signs in** (needs a connection once).
2. **Supervisor chooses the facility.** The tablet downloads that facility's employees (PIN hashes only), departments, positions, clients, supervisors and work orders.
3. **Punch In & Out** is the kiosk's home screen. Nobody is signed in there.
4. Employee taps **Punch In / Meal Start / Meal End / Transfer / Punch Out** → enters their **PIN**.
5. **Confirm card** shows department, position, client, supervisor and work order (pre-filled from the last punch); any one can be changed. Long lists have search; work order also accepts a typed number.
6. **Saved** → after 5 seconds (or Done) the screen returns to Punch In & Out for the next person.

If the button doesn't fit the employee's status (for example Punch Out when not punched in), the tablet explains and returns to the buttons. Wrong PINs: 5 tries, then a 60-second lock. A punch left half-way is cancelled after 60 seconds of no taps.

## Offline storage and sync

- Every punch is written first to an **encrypted Room database** (SQLCipher; key kept in Keystore-backed `EncryptedSharedPreferences`).
- Each punch gets a **UUID on the tablet**; the server uses it to ignore duplicates, so uploads can safely be retried.
- **WorkManager** uploads waiting punches oldest-first in batches of 100: right after each punch (when online), and every 15 minutes, with exponential backoff from 30 s.
- Rejected punches are marked **Needs review** and are never deleted. Synced punches are purged after 7 days.
- Each punch stores tablet UTC time, time zone and device uptime so the server can correct a wrong tablet clock.
- The header pill shows Online/Offline and how many punches are waiting; tapping it (only when nobody is mid-punch) opens **Sync status**.

## Kiosk lock

`startLockTask()` pins the app while in kiosk mode. For a full lock, enrol the tablets with your MDM as dedicated devices, or for testing:

```
adb shell dpm set-device-owner com.wurknow.kiosk/.AdminReceiver
```

(An `AdminReceiver` device-admin class is **not** included yet — add one if you use device-owner mode.) Exiting kiosk mode needs the supervisor's password, checked offline against a salted hash saved at sign-in.

## Running the demo

`USE_FAKE_API = true` in debug builds uses `FakeKioskApi` with sample data, no server needed:

- Sign in with any email and a non-empty password, pick **ABC Riverside Plant**.
- PINs: Ryan Tim **1234**, Grace Kim **2222**, Kevin Osei **3333**, Ana Morales **4444**.
- On Sync status, turn **Demo: online** off to try offline punching, then back on and tap **Try sync now**.

Release builds use the real API at `API_BASE_URL` in `app/build.gradle.kts`.

## Things to decide or finish

- Confirm endpoints, payloads and the PIN hashing scheme with the backend (PBKDF2-HMAC-SHA256, 60,000 iterations, facility-wide salt; PINs must be unique per facility).
- A shift left open from a previous day currently counts as "working" — agree the rule with payroll.
- Refresh the facility snapshot periodically while online (new hires, terminations).
- Replace the stand-in WurkNow vector logo with the official asset; app icon.
- Add the device-admin receiver, crash reporting, and tests (repository sync logic first).

## Project layout

```
app/src/main/java/com/wurknow/kiosk/
  KioskApp.kt, MainActivity.kt
  data/        SessionStore, KioskRepository
  data/db/     Room entities, DAOs, encrypted database
  data/net/    Retrofit API, DTOs, FakeKioskApi
  security/    PinHasher
  sync/        SyncWorker, ConnectivityObserver
  ui/          KioskViewModel, theme, screens (Supervisor, Punch, PinPad, Sync)
```

Requirements: Android 10+ (minSdk 29), 10-inch landscape tablet, Android Studio Ladybug or newer, JDK 17.
