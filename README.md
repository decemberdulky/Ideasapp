# CAPTURE-RK (Personal Android App)

Voice-first, English-only personal Android app for capturing ideas, actions, to-dos, and thoughts and organizing them into **`Department → Project → Folder`** with **due dates, time horizons, local notifications, and an evolving Adaptive AI Brain**.

## Download Android APK (For Mobile)
Open the **[`apk/`](apk/)** folder and tap **[`CAPTURE-RK-v1.3.0.apk`](apk/CAPTURE-RK-v1.3.0.apk)** (**1.8 MB**) → **Download** → tap the downloaded file on your phone to install or update.

*(Updates cleanly right over previous `Ideasapp` installs with zero data loss — package ID stays `com.ideasapp` so your Departments, Projects, Folders, Notes, API key, and AI memory are preserved.)*

## Key Features
- **Strict Hierarchy:** `Department → Project → Folder` (every new Project auto-creates `Ideas`, `Actions`, `To-Dos`, and `Later`).
- **Continuous 60s Voice Capture:** Direct AAC/M4A upload to Google Gemini API (never cuts off on pauses), animated waveform visualizer, automatic cleanup when leaving the app.
- **Adaptive AI Brain:** Learns your projects, tone, vocabulary, and routing rules over time (`Investigate & Learn Now` + optional daily background study with battery/network constraints).
- **Due Date & Horizon Column (all categories):** Exact dates/times + `Today`, `Tomorrow`, `This Week`, `Next Week`, `This Month`, `Next Month`, `This Quarter`, `Next Quarter`, `After Next Quarter`, `No Date` + local notifications.
- **Security Hardened (OWASP MASVS v2):**
  - Zero third-party servers, zero tracking, zero ads — only `https://generativelanguage.googleapis.com`.
  - Strict HTTPS/TLS-only `network_security_config.xml`.
  - Isolated private `ReminderReceiver` (`exported="false"`) and system-only `BootReceiver`.
  - Encrypted Gemini API key via Android Keystore (`AES/GCM/NoPadding`).
  - Cloud auto-backup disabled (`allowBackup="false"`).
  - Passed `lintRelease` with **0 errors**.

## Build & Verify
```bash
gradle --no-daemon testDebugUnitTest lintRelease assembleRelease
```
