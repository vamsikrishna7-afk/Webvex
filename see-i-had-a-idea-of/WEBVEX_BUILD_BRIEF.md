# Webvex — build brief

## Product

Webvex is a free, open-source, privacy-first Android anti-theft app inspired by CrookCatcher. It is intended only for devices owned or controlled by the user, with explicit consent for every camera, location, notification, accessibility, and device-administrator capability.

## Engineering goals

- Native Kotlin Android app.
- Broad compatibility with graceful feature detection from Android 6 (API 23) through current Android releases.
- No required Webvex account, analytics, ads, tracking, or mandatory company backend.
- Evidence is encrypted locally with Android Keystore before any optional export.
- Offline-first event queue using Room and WorkManager.
- User-controlled delivery adapters: Gmail, Telegram bot, Discord webhook, and Google Drive.
- Clear setup, permission explanations, audit timeline, deletion controls, and privacy policy.

## MVP scope

1. Secure onboarding and device ownership confirmation.
2. Configurable failed-unlock event trigger where supported by the device/Android version.
3. Front-camera photo, optional rear-camera photo, timestamp, and optional location.
4. Local encrypted evidence vault and event timeline.
5. Telegram delivery adapter first; other adapters behind the same interface.
6. WorkManager retry queue for offline delivery.
7. Biometric/PIN-protected settings.
8. Capability screen that explains unsupported features instead of pretending they work.

## Security baseline

- No secrets in source, logs, screenshots, or crash reports.
- Android Keystore-backed encryption for tokens and evidence keys.
- Least-privilege permissions; request permissions only when the related feature is enabled.
- Certificate pinning only when it can be maintained safely; otherwise use modern TLS and strict network security config.
- Input validation, rate limits, replay protection, and audit logging for any optional backend.
- Optional backend must store ciphertext only and be self-hostable with Docker.
- Never implement covert monitoring, credential collection, or protection for a device the user does not own.

## Delivery sequence

1. Create the Android project and build the capability/permission foundation.
2. Implement encrypted local events and a fake-event test harness.
3. Add camera/location capture behind explicit user settings.
4. Add Telegram delivery and offline retry.
5. Test on API 23, 26, 29,  Android 12, Android 13, Android 14, and Android 15+.
6. Add further integrations only after the MVP passes security and privacy review.

## Important platform constraint

Android does not provide one reliable public API for every lock-screen failed-attempt and shutdown behavior. Webvex must detect capabilities at runtime and provide safe fallbacks; identical behavior on every manufacturer and Android version is not guaranteed.
