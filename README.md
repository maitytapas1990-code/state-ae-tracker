# State AE Electrical Study Tracker (Native Android App)

Native Kotlin + Jetpack Compose + WorkManager Android application for the 24-week State AE Electrical study plan.

## Features
- Complete 24-week syllabus with checkboxes (PW VOD Lectures, PYQs, Weekend Targets) and weekly hour logging.
- Working JE Daily Micro-Blocks with automatic daily reset and streak tracking.
- **Native Background Fail Notifications:** Uses Android `WorkManager` every 12 hours to check missed deadlines and fire system notifications even when the app is closed.

## Option A: Get the APK in 3 Minutes Without Installing Android Studio (GitHub Cloud Build)
1. Create a free account on [github.com](https://github.com) and create a new repository (e.g., `state-ae-tracker`).
2. Extract this ZIP file and upload all files (including the `.github` folder) to the repository.
3. Click the **Actions** tab at the top of your repository.
4. Wait ~2–3 minutes for **Build Android APK** to turn green.
5. Click the completed run and download **StateAETracker-APK** (`app-debug.apk`).
6. Copy `app-debug.apk` to your Android phone and tap it to install.

## Option B: Build Locally in Android Studio
1. Extract this ZIP file.
2. Open **Android Studio** -> **Open** -> select the extracted folder.
3. Wait for Gradle Sync to finish.
4. Go to **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
5. Find your APK at `app/build/outputs/apk/debug/app-debug.apk`.
