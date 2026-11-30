# Cinemora — Native Android Application Source Code

[![Platform](https://img.shields.io/badge/Platform-Android-green.svg)](https://android.com)
[![Language](https://img.shields.io/badge/Language-Kotlin-purple.svg)](https://kotlinlang.org)
[![UI Toolkit](https://img.shields.io/badge/UI-Jetpack%20Compose-blue.svg)](https://developer.android.com/jetpack/compose)
[![Backend](https://img.shields.io/badge/Backend-Firebase-orange.svg)](https://firebase.google.com)

**Cinemora** is a high-performance Android cinema streaming platform engineered for independent filmmakers, AI animators, and movie lovers worldwide.

---

## 🌟 Key Highlights

- **Pure Jetpack Compose UI**: 100% declarative UI with velvet midnight theme, fluid animations, and custom typography.
- **Hardware DRM & Anti-Piracy**: Implements `FLAG_SECURE` to block unauthorized screen recording, screenshots, and HDMI mirroring during movie playback.
- **Decentralized Streaming Engine**: Streams high-bitrate productions directly from Google Drive links, Firebase Storage, and external CDNs via Jetpack Media3 (ExoPlayer).
- **In-App Direct Sponsor Pre-Roll Engine**: Dynamic rotational sponsor pre-roll videos loaded from Cloud Firestore (`platform_settings/ad_config`) with live skip countdowns.
- **Creator Studio & Analytics**: In-app filmmaker telemetry tracking real-time views, watch duration, community score, and verified festival badges.
- **Legal & Safety Compliance**: 5-tier age rating (`U`, `U/A 7+`, `U/A 13+`, `U/A 16+`, `A`), automated age-gating, parental consent verification, and in-app reporting.

---

## 🛠 Tech Stack & Architecture

- **Language**: Kotlin 2.0+
- **Architecture**: Modern Android Architecture (Clean Architecture / MVI with `StateFlow` and unidirectional data flow)
- **UI**: Jetpack Compose (Material3 + Custom Cinemora Design System)
- **Media Player**: Jetpack Media3 ExoPlayer with custom landscape theater controls
- **Backend & Database**: Firebase Authentication, Cloud Firestore (797 lines of granular security rules), Cloud Storage
- **Image Loading**: Coil 2.6
- **Build System**: Gradle Version Catalogs (`libs.versions.toml`)

---

## 🚀 Getting Started on Any Laptop

### Prerequisites
- **Android Studio** (Ladybug / Koala / Hedgehog or newer)
- **JDK 17** or **JDK 21**
- **Android SDK** (API 26+ / Target API 35)

### How to Clone and Run
```bash
# 1. Clone the repository
git clone https://github.com/LiveMentor-Ind/Cinemora_Apk.git

# 2. Open the project in Android Studio
# Open Android Studio -> File -> Open -> Select the cloned Cinemora_Apk folder

# 3. Build debug APK directly from terminal:
./gradlew assembleDebug
```
The compiled APK will be output at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## 📂 Project Structure

```
Cinemora/
├── app/
│   ├── google-services.json          # Firebase production configuration
│   ├── proguard-rules.pro            # R8 minification & obfuscation rules
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml   # Permissions & application declaration
│       │   ├── assets/               # Local config assets
│       │   ├── java/com/example/cineai/
│       │   │   ├── CineApplication.kt
│       │   │   ├── MainActivity.kt
│       │   │   ├── Navigation.kt
│       │   │   ├── ads/              # Direct Sponsor Pre-Roll Ad Engine
│       │   │   ├── data/             # Models, Repositories & Firestore Sync
│       │   │   ├── player/           # ExoPlayer & Cinema Theater Engine
│       │   │   ├── theme/            # Color, Typography & Design System
│       │   │   ├── ui/               # Compose Screens (Home, Studio, Player, Admin)
│       │   │   └── util/             # Security, Legal Documents, Notifications
│       │   └── res/                  # Icons, Drawables, Mipmaps, Strings, Themes
│       └── test/                     # Unit and integration test suites
├── firestore.rules                   # Enterprise Cloud Firestore security rules
├── storage.rules                     # Cloud Storage security rules
├── build.gradle.kts                  # Root Gradle build script
└── settings.gradle.kts               # Module settings & dependency repositories
```

---

## 📄 License & Intellectual Property
Copyright © 2026 Cinemora. All rights reserved.
Founders: **Tusharavind Sonti** & **P Shashank**
