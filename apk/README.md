# Download & Install CAPTURE-RK v1.3.0 on Android

1. Tap **`CAPTURE-RK-v1.3.0.apk`** in this folder.
2. Tap **Download** (the download icon or **View raw** button on GitHub).
3. Open the downloaded file on your Android phone and tap **Install / Update**. *(Your existing Departments, Projects, Folders, Notes, API Key, and AI Memory are safely preserved!)*

### What's New in v1.3.0
- **Renamed to `CAPTURE-RK`** with a brand-new adaptive icon and upgraded Material 3 design.
- **Security Hardened (OWASP MASVS v2):**
  - Isolated private `ReminderReceiver` (`exported="false"`) from system-only `BootReceiver`.
  - Strict HTTPS/TLS-only `network_security_config.xml` (cleartext HTTP blocked).
  - Cloud auto-backup disabled (`allowBackup="false"`).
  - Explicit runtime `POST_NOTIFICATIONS` permission checks (`0` Android Lint errors).
  - Auto-stops & releases microphone on `onStop()` + stale audio cleanup + 200ms timer + battery/network WorkManager constraints + 2 MB audio cap.
- **UI Upgrade:** Glanceable 4-stat strip (`Open`, `Today`, `Overdue`, `AI Rules`), animated 5-bar live voice waveform visualizer, color-coded left accent bars on entry cards, obsidian-dark/porcelain-light theme, and a **Security & Privacy** status card in **Settings**.
