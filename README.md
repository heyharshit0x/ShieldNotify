<div align="center">

# 🛡️ ShieldNotify

**Next-Gen Privacy & Security for Android**

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](https://opensource.org/licenses/MIT)
[![Platform](https://img.shields.io/badge/platform-Android-blue.svg)](https://developer.android.com)
[![API](https://img.shields.io/badge/API-26%2B-brightgreen.svg?style=flat)](https://android-arsenal.com/api?level=26)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.22-blue.svg?logo=kotlin)](http://kotlinlang.org)

ShieldNotify is an ultra-premium, privacy-first Android application designed to secure your most sensitive apps and intercept private notifications before prying eyes can see them. Built with cutting-edge Android APIs.

[Features](#-features) • [Screenshots](#-screenshots) • [Architecture](#-architecture) • [Getting Started](#-getting-started) • [Contributing](#-contributing)
</div>

---

## ✨ Features

*   **💬 Notification Shield:** Intercepts incoming notifications from protected apps (like WhatsApp, Telegram, or Instagram) and replaces sensitive text with a secure placeholder (e.g., *"1 new message"*). 
*   **🔒 Universal Biometric AppLock:** Utilizing the `UsageStatsManager` API, ShieldNotify actively monitors the foreground. If a protected app is launched, an impenetrable Biometric prompt (Fingerprint/Face Unlock) instantly blocks access.
*   **⚡ Instant Relock:** Apps automatically relock the moment the device screen turns off via `ACTION_SCREEN_OFF` receivers.
*   **🛡️ Anti-Uninstall Mechanism:** Integrates with Android Device Administrator privileges to make the app undeletable by unauthorized users.

## 📸 Screenshots

| Notification Shield | App | App Lock | 
| :---: | :---: | :---: |
| <img src="screenshots/notifications.jpg" width="313"/> | <img src="screenshots/app.png" width="250"/> | <img src="screenshots/applock.png" width="250"/> | 

## 🏗️ Architecture & Tech Stack

Designed by a senior engineer with scalability, performance, and modern Android development best practices in mind:

*   **UI Toolkit:** 100% Jetpack Compose 
*   **Language:** Kotlin
*   **Dependency Injection:** Hilt / Dagger
*   **Local Storage:** Room Database (with robust schema migrations) & DataStore
*   **Concurrency:** Kotlin Coroutines & Flows (Dispatcher-optimized foreground polling)
*   **Background Processing:** Foreground Services with persistent `NotificationListenerService`
*   **Security:** Android Biometric API (AndroidX) & DevicePolicyManager

## 🚀 Getting Started

### Prerequisites
*   Android Studio Iguana (or newer)
*   JDK 17
*   Android device running API Level 26 (Android 8.0) or higher

### Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/heyharshit0x/ShieldNotify.git
   ```
2. Open the project in Android Studio.
3. Sync Gradle and build the project.
4. Run on a physical device. *(Note: The Notification Listener and UsageStats APIs require a physical device for accurate testing and permission granting).*

### Building a signed APK

`./gradlew assembleRelease` signs the release build using `keystore.properties`
at the repo root (git-ignored):

```properties
storeFile=keystore/shieldnotify-release.jks
storePassword=...
keyAlias=shieldnotify
keyPassword=...
```

If that file is absent, the release build falls back to the debug key so it still
produces an installable APK. **An unsigned release APK will not install** — Android
rejects it with "App not installed as package appears to be invalid".

Verify a build before sharing it:

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

## 🤝 Contributing

We welcome contributions from the open-source community! Whether it's a new feature, a bug fix, or a UI enhancement, your help is appreciated.

Please read our [Contributing Guidelines](CONTRIBUTING.md) to get started. Don't forget to check our [Issue Tracker](https://github.com/heyharshit0x/ShieldNotify/issues) for "Good First Issues".

## 📜 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

---
<div align="center">
<b>Made with ❤️ by Harshit Gupta</b><br>
<a href="https://github.com/heyharshit0x">GitHub</a> • <a href="https://instagram.com/theharshit0x">Instagram</a>
</div>
