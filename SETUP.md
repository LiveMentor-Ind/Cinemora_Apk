# CineAI — AI Film Discovery Platform
### *AI Films. Real Creators. Your Cinema.*

CineAI is a production-grade Android application dedicated to discovering, streaming, and curating AI-generated short films and cinematic stories. Built entirely on **Jetpack Compose**, **Jetpack Media3 (ExoPlayer)**, and a **100% Firebase backend** (Authentication, Cloud Firestore, Cloud Storage, and Security Rules).

---

## 🏗 Architecture Overview

The app is built following Google's recommended Modern Android Architecture (Clean Architecture & MVI-style unidirectional data flow):

```
┌─────────────────────────────────────────────────────────────┐
│                       UI Layer (Jetpack Compose)            │
│  - CineApp: Scaffold, BottomBar Navigation, Back-stack      │
│  - Screens: Home, Discover, Film Details, Creator Studio,   │
│             Admin Moderation Dashboard, Activity, Profile,  │
│             Auth, Onboarding                                │
│  - Components: HeroFilmCard, CinematicFilmCard, Player,     │
│                ReportDialog, EmptyStateView                 │
├─────────────────────────────────────────────────────────────┤
│                     Domain & Player Engine                  │
│  - Jetpack Media3 (ExoPlayer) with custom playback overlay  │
│  - VideoResolver: Direct streaming from Google Drive links, │
│                   Firebase Storage, and external CDNs       │
│  - QualifiedViewManager: Anti-abuse watch validation        │
├─────────────────────────────────────────────────────────────┤
│                     Data & Repository Layer                 │
│  - AuthRepository: Firebase Auth + Demo Profile Switcher    │
│  - FilmRepository: Cloud Firestore live sync + Local Cache  │
│  - InteractionRepository: Likes, Comments, Follows, Reports │
│  - CineContainer: Lightweight singleton dependency injection│
├─────────────────────────────────────────────────────────────┤
│                     Backend & Security                      │
│  - Cloud Firestore: Relational collections & indexes        │
│  - Firebase Storage: Uploads with MIME & size restrictions  │
│  - firestore.rules: Strict RBAC & field validation          │
│  - storage.rules: Scoped paths for avatars, thumbs, videos  │
└─────────────────────────────────────────────────────────────┘
```

---

## 🚀 Quick Start (Immediate Demo & Development)

The application includes built-in offline-ready demo data and a **Development Mode** bypass that allows full testing of all features without connecting to Firebase cloud services:

1. Open the project in Android Studio or build from terminal:
   ```bash
   ./gradlew assembleDebug
   ```
   *The generated APK will be at `app/build/outputs/apk/debug/app-debug.apk`.*

2. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```

3. Install on connected device or emulator:
   ```bash
   ./gradlew installDebug
   ```

4. **Testing User Roles:**
   - **Viewer Experience:** Browse 9 curated carousels, filter by genre/duration/language, stream films in ExoPlayer, write comments, like, follow creators, and report content.
   - **Creator Studio:** From Profile screen, click **"Become a Creator"** or switch to *Demo Creator* to access Creator Studio, view analytics, calculate revenue share, and submit new AI films with required copyright declarations.
   - **Admin Moderation:** On the Login screen, click **"ADMIN TEST LOGIN (DEVELOPMENT ONLY — REMOVE/SECURE BEFORE PRODUCTION)"** to access the Admin Moderation Dashboard, review pending film submissions, approve or reject with custom feedback, upload films directly, and manage platform settings.

---

## ☁️ Complete Firebase Cloud Setup Guide

To connect CineAI to your live production Firebase project:

### Step 1: Create a Firebase Project
1. Navigate to the [Firebase Console](https://console.firebase.google.com/).
2. Click **Add project** and name it `cineai-production` (or your preferred name).
3. Disable or enable Google Analytics according to your preference and create the project.

### Step 2: Register Android Application
1. In Project Overview, click the **Android** icon to register an app.
2. Enter the Package Name:
   ```
   com.example.cineai
   ```
3. Set an App Nickname: `CineAI Android`.
4. Obtain your debug SHA-1 signing certificate fingerprint:
   ```bash
   ./gradlew signingReport
   ```
   Look for `SHA1` under `Variant: debugUnitTest / debug` and paste it into the Firebase Console.
5. Click **Register app**.
6. Download `google-services.json` and replace the existing file at:
   ```
   cineai-android/app/google-services.json
   ```

### Step 3: Enable Firebase Authentication
1. In Firebase Console, open **Build > Authentication** and click **Get started**.
2. Under **Sign-in method**, enable:
   - **Email/Password** (enable Email/Password; Email link optional).
   - **Google** (select your project support email and save).

### Step 4: Setup Cloud Firestore
1. Open **Build > Firestore Database** and click **Create database**.
2. Select your preferred Cloud location (e.g., `nam5 (us-central)` or `asia-south1`).
3. Choose **Start in production mode**.
4. Deploy the security rules located in `cineai-android/firestore.rules`:
   ```bash
   # Install Firebase CLI if not present
   npm install -g firebase-tools
   firebase login
   firebase init firestore # Select existing project
   firebase deploy --only firestore:rules
   ```

#### Firestore Collections Schema:
- **`users/{userId}`**: User profile, role (`VIEWER`, `CREATOR`, `ADMIN`), genres, avatar URL.
- **`films/{filmId}`**: Title, description, video URL, source type, AI tools used, status (`PENDING`, `APPROVED`, `REJECTED`), duration, likesCount, viewsCount.
- **`comments/{commentId}`**: Comments on films with moderation flags.
- **`likes/{userId_filmId}`**: User likes on films.
- **`follows/{followerId_creatorId}`**: Creator follow relationships.
- **`reports/{reportId}`**: Community reports for inappropriate content, copyright infringement, etc.
- **`notifications/{notifId}`**: Follower and submission status notifications.
- **`view_events/{viewEventId}`**: Anti-abuse validated viewing logs for analytics and revenue pool calculation.
- **`platform_settings/global_config`**: Thresholds (default 30s view, 50% watch requirement) and pool configurations.

### Step 5: Setup Firebase Storage
1. Open **Build > Storage** and click **Get started**.
2. Select Cloud Storage location and start in production mode.
3. Deploy the storage security rules located in `cineai-android/storage.rules`:
   ```bash
   firebase deploy --only storage
   ```

#### Storage Paths & Constraints:
- `/avatars/{userId}/*` — Max 5 MB, image MIME types only.
- `/thumbnails/{userId}/*` — Max 10 MB, image MIME types only.
- `/films/{userId}/*` — Max 500 MB, video MIME types only (`video/*`).

---

## 🎬 Video Player & Source Resolver

CineAI features a custom ExoPlayer overlay (`CineVideoPlayer.kt`) with cinematic glassmorphic controls and pluggable source handling:

### Supported Video Sources (`VideoSourceType`):
1. **`GOOGLE_DRIVE`**:
   - Creators can paste standard Google Drive share links (e.g., `https://drive.google.com/file/d/{FILE_ID}/view?usp=sharing`).
   - `VideoResolver.kt` automatically converts these into direct streamable endpoints (`https://drive.google.com/uc?export=download&id={FILE_ID}`).
2. **`FIREBASE`**:
   - Direct HTTPS download URLs generated by Firebase Storage.
3. **`EXTERNAL`**:
   - Any direct HTTP/HTTPS CDN URL streaming MP4, WebM, or HLS (.m3u8).
4. **`FUTURE_PROVIDER`**:
   - Extensible enum and resolver for specialized decentralized or commercial video streaming providers (e.g., Cloudflare Stream, Mux, Livepeer).

---

## 🛡 Server-Side Anti-Abuse & Qualified View System

To prevent view inflation, bot farms, and unfair creator payout distribution, CineAI enforces a **Qualified View** validation pipeline (`QualifiedViewManager.kt`):

1. **Creator Self-View Inflation Blocker:**
   - If `user.uid == film.creatorId`, the view is excluded from public view counts and creator revenue pool calculations.
2. **Watch Duration Threshold:**
   - Must watch for at least **30 seconds** (configurable in platform settings), OR
   - Must watch at least **50% of the total duration** for short films under 60 seconds.
3. **Rapid Repeat Refresh Cooldown:**
   - A 30-minute cooldown window prevents repeated views from the same user/device on the same film from counting multiple times.
4. **Creator Revenue Share Formula:**
   ```
   Creator Share = (Creator's Monthly Qualified Views / Total Platform Qualified Views) × Monthly Pool ($)
   ```

---

## 🔒 Production Hardening & Admin Security

The development build features a test admin bypass for instant local verification:

```
ADMIN TEST LOGIN (DEVELOPMENT ONLY — REMOVE/SECURE BEFORE PRODUCTION)
```

### Steps to Secure for Production:
1. **Remove Dev Admin Bypass:** In `AuthScreen.kt`, remove or flag the `Admin Dev Area` card with `if (BuildConfig.DEBUG)` or strip it before release builds.
2. **Firebase Custom Claims:**
   Set the `admin` claim on trusted administrator accounts using the Firebase Admin Node.js SDK:
   ```javascript
   const admin = require('firebase-admin');
   admin.auth().setCustomUserClaims(adminUid, { role: 'admin' });
   ```
3. **Firestore Security Verification:** Ensure `firestore.rules` checks `request.auth.token.role == 'admin'` for all privileged write operations on `/films` and `/platform_settings`.

---

## 📦 Tech Stack Summary

- **OS / Platform:** Android (Min SDK 24, Target SDK 36)
- **Language:** Kotlin 2.0+
- **UI Toolkit:** Jetpack Compose (Material3 Dark Cinematic Theme)
- **Media Engine:** Jetpack Media3 ExoPlayer 1.5.1
- **Async & Reactive:** Kotlin Coroutines & StateFlow
- **Image Loading:** Coil 2.7.0
- **Backend:** Firebase Authentication, Cloud Firestore, Firebase Storage
- **Security:** Strict Firebase Security Rules (RBAC, immutable fields, MIME & file size checks)
- **Testing:** JUnit 4 unit tests for video resolution and anti-abuse verification
