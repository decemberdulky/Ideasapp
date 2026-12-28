# Ideasapp (Personal Android App)

Voice-first, English-only personal Android app for capturing ideas, actions, to-dos, and thoughts and organizing them into **`Department → Project → Folder`** with **due dates, time horizons, and local notifications**.

Works **100% offline with zero API key required**. An optional **Gemini API** (BYO key, encrypted locally with Android Keystore) can be enabled in Settings when you want AI fallback sorting or multi-thought splitting.

## Download Android APK (For Mobile)
Open the **[`apk/`](apk/)** folder and tap **[`Ideasapp-v1.1.0.apk`](apk/Ideasapp-v1.1.0.apk)** (**1.8 MB**) → **Download** → tap the downloaded file on your phone to install or update.

## Key Features
- **Hierarchy:** `Department → Project → Folder`
  - Every new Project automatically creates 4 default label-folders: **`Ideas`**, **`Actions`**, **`To-Dos`**, **`Later`** (plus custom folders).
- **English Voice Capture:** Built-in Android `SpeechRecognizer` configured for English (`en-IN` default, switchable to `en-US` / `en-GB`), with offline preference and quick text fallback.
- **Due Date & Horizon Column (all categories):** Exact date/time plus relative buckets:
  - `Today`, `Tomorrow`, `This Week`, `Next Week`, `This Month`, `Next Month`, `This Quarter`, `Next Quarter`, `After Next Quarter`, and `No Date`.
- **Local Due-Date Notifications:** AlarmManager scheduling with reboot persistence, **Mark Done** and **Snooze +1d** notification actions, plus optional Daily Morning Digest.
- **Self-improving Offline Classifier:** Learns keywords whenever you confirm or move items.
- **Optional Gemini API:** Enter your own key in Settings (`gemini-3.5-flash-lite` default or `gemini-3.8-flash`). Stored encrypted on device via Android Keystore (excluded from cloud backup).
- **Local JSON Backup:** Export & import all Departments, Projects, Folders, and Entries.

## Build & Run
Requirements: JDK 17/21 and Android SDK (`compileSdk = 35`, `minSdk = 26`).

```bash
# Run unit tests
gradle testDebugUnitTest

# Build installable APK
gradle assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

## Install on Your Android Phone
1. Copy `app-debug.apk` to your phone and tap it to install (allow *Install unknown apps* if prompted), or run `adb install app/build/outputs/apk/debug/app-debug.apk`.
2. Grant **Microphone** (for voice capture) and **Notifications** (for due-date reminders).
3. *(Optional)* To use Gemini AI sorting, open **Settings → Optional Gemini API**, paste your key, turn off **Offline-Only Mode**, and tap **Test**.
