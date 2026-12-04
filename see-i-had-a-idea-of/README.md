# Webvex

Privacy-first, open-source Android device-protection app.

## Compatibility target

Webvex targets Android 6 (API 23) through current Android releases. Features that Android or a device manufacturer restricts are capability-detected and presented with a fallback rather than assumed to work everywhere.

## Principles

- No Webvex-owned server required for the core app.
- Evidence is local and encrypted by default.
- Alerts and cloud backup are explicit opt-in features.
- No hidden monitoring, analytics, or advertising.

## Current status

Initial Android shell only. Next milestones: encrypted local event store, capability/permission setup, user-triggered capture test, offline WorkManager queue, and user-owned alert channels.
