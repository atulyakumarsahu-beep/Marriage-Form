# Vivah Register — Panchayat Samiti Marriage Registration & Certificate App

An offline-first Android application built with Kotlin, Jetpack Compose, Material Design 3, Room Database, CameraX, and native OOXML/PDF document generation for **Panchayat Samiti Office, Dunguripali** (Hindu Marriage Act, 1955 & Orissa Hindu Marriage Registration Rules, 1960).

## Key Features

- **Exact `95.docx` Master Template Engine**: Preserves the outer double-line border, government emblem, office headers, two-column Groom/Bride layout with vertical divider, center passport photo box, exact declaration wording, Registrar's designation, and non-highlighted fixed fields.
- **15 Editable Yellow-Highlighted Fields + Bride Declaration Name**: Only designated template fields are editable; fixed Bride block fields remain untouched.
- **Automatic Age Calculation**: Computes completed years on the Date of Marriage (`Period.between(dob, marriageDate)`), handles leap years, prevents future dates of birth, and locks calculated ages against manual tampering.
- **Passport-Size Photograph Workflow**: Select via zero-permission Android Photo Picker or capture via CameraX, interactively pan/zoom-crop to 35:45 passport proportions, and embed directly into `.docx` and `.pdf` certificates.
- **Word (.docx) & Single-Page PDF Generation**: Generates editable `.docx` files (e.g., `Marriage_Certificate_95_2026.docx`) directly from `app/src/main/assets/95.docx`, then renders the completed `.docx` XML & media directly onto a single-page A4 PDF (`Marriage_Certificate_95_2026.pdf`).
- **Offline Room Database + Backup & Restore**: Stores all registrations locally with live search, duplicate copy generation, direct Android `PrintManager` printing, and portable `.zip` backup/restore.

## Build & Run Locally

1. Open the project in **Android Studio** (Ladybug or newer) with JDK 17+.
2. Sync Gradle and run on an Android device/emulator (API 24+).
3. Build debug APK from CLI:
   ```bash
   gradle assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
4. Run unit and Robolectric verification tests:
   ```bash
   gradle :app:testDebugUnitTest
   ```
