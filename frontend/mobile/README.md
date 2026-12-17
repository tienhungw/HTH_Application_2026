# VataS Mobile

Expo / React Native application for Android. Folder layout: see "Project map" below.

## Requirements and setup

- Node.js 22 LTS and npm.
- Android Studio with an Android SDK/emulator, or an Android phone with USB debugging.
- EAS CLI for remote APK/AAB builds (`npm install --global eas-cli`) and an Expo account.
- Copy `.env.example` to `.env` and set each public build variable. `EXPO_PUBLIC_API_URL` is the API gateway origin (without `/api/v1`); `EXPO_PUBLIC_WS_URL` is the WebSocket origin; `EXPO_PUBLIC_MAP_STYLE_URL` is the Stadia style URL and API key; `EXPO_PUBLIC_GOOGLE_WEB_CLIENT_ID` is the Google OAuth web client ID; `EXPO_PUBLIC_FACEBOOK_APP_ID` and `EXPO_PUBLIC_FACEBOOK_CLIENT_TOKEN` come from Meta developer settings. These values are embedded in the client bundle; never put private server secrets here.

## Run and verify

```sh
npm ci
npx expo run:android
npm run gen:api
npm run lint
npm run typecheck
npm test
node scripts/check-i18n.mjs
node scripts/list-todo-api.mjs
```

`npx expo run:android` and the development EAS profile require a development build. Expo Go is not supported.

## Release builds

`eas.json` has `development` (internal APK), `preview` (internal APK), and `production` (AAB) profiles. Configure the `EXPO_PUBLIC_*` values in EAS environments; production `EXPO_PUBLIC_API_URL` and `EXPO_PUBLIC_WS_URL` must point to the deployed API and WebSocket gateway. Production URLs and OAuth credentials are intentionally not invented in this repository.

```sh
eas build --profile preview --platform android
eas build --profile production --platform android
```

After EAS creates the Android keystore, run `eas credentials --platform android` and download/view the keystore to obtain its SHA-1 certificate fingerprint. Add that fingerprint and the Android package name to the Google OAuth Android client in Google Cloud Console. For Facebook, create the Android platform entry with the same package and signing key hash; obtain the release key hash from the EAS keystore using the `keytool`/OpenSSL commands shown by Meta's Android setup guide. A local debug SHA-1 is not the EAS release SHA-1.

## Versioning and assets

`app-version.json` is the single source for the Expo version and Android `versionCode`. Increment both values intentionally for a store release. App, adaptive, and splash images live under `assets/images/`.

## Project map

- `src/app/`: Expo Router route entry files (keep them thin).
- `src/features/`: domain screens, API clients, hooks, and components.
- `src/components/ui/`: shared design system.
- `src/constants/`: theme, locale resources, and runtime config.
- `src/lib/`: API client, storage, uploads, and shared infrastructure.
- `src/stores/`: app-wide Zustand state.
- `src/types/api/`: generated OpenAPI types; regenerate with `npm run gen:api` and do not edit by hand.

## Remaining backend TODO(api)

Run `npm run list:todo-api` for current file and line references. The backend additions that would remove the current markers are:

- Club member rankings: a ranking endpoint with the member's real distance / time values and rank (the app currently labels deterministic mock distances).
- Notification types and payloads for run-date reminders, missed run dates, and approved club-event runs.
- Heart-rate warning threshold: a field on the health DTO or a dedicated read/write endpoint, with validation and per-user persistence.
- Run history metadata: `trackPreview` plus event and club names/IDs in the run summary response.
- Chat message metadata indicating that a message was automatically shared after a run date.
- Public friend profile aggregates: weekly distance, mutual friends, achievements, and recent runs.
- Run-date attendance linkage and terminal outcomes, so the app can distinguish “ran together” and “missed” and offer the correct cancel action.
- Search endpoints for keyword-filtered route highlights and system-wide events.

Onboarding push registration remains best-effort on the client when notification permission or the device token is unavailable. Do not treat local heart-rate threshold storage as server synchronization.
