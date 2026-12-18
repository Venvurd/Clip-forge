# ClipForge — Android video editor starter

ClipForge is an offline-first Android video-editor foundation inspired by the layout in the supplied reference screenshots. It uses its own name and branding.

## What is included

- Home page with **New project** and **Edit photo** actions.
- Local project list with name, duration, clip count and date.
- Project menu: rename, duplicate and delete.
- Android system media picker with Videos, Photos and All filters; multi-select up to 30 items.
- Dark editor with preview, export action, undo/redo, play/pause, timeline tracks and horizontal tool categories.
- Timeline clip selection, horizontal scrolling, vertical scrolling and two-finger zoom.
- On-device project persistence (SharedPreferences JSON).
- Media3-based MP4 export for ordered video/image sequences; image clips default to 5 seconds.
- AI/online tool tiles are intentionally disabled and have no action. The app manifest deliberately has no INTERNET permission.

## Offline actions in this starter

The current implementation wires up clip split, mute/volume, preview speed, delete, duplicate, replace, crop/aspect-ratio selection, brightness/contrast/saturation value storage, filter selection storage, manual text/caption entry, undo/redo and export.

**Important implementation boundary:** some controls are scaffolding rather than finished editing features. Speed, per-clip volume, opacity, colour adjustments, filters, crop/aspect ratio and text are not all applied to the exported MP4 yet. Audio/text rows are visual track placeholders. Extract audio, sound library, recording, transitions, keyframes, animation curves, masks, overlays as separate composited tracks, reverse, freeze-frame capture, stabilisation, drawing, stickers and template systems are not implemented in this first build. Any tool marked AI/online is deliberately inactive.

The export quality selector is currently a UI placeholder; the exporter uses Media3's device-default output settings. Exported videos are saved to `Movies/ClipForge`.

This is an initial foundation, not a complete CapCut replacement. Full parity requires a shared multi-track GPU preview/export renderer and additional editing modules.

## Build an APK with GitHub Actions

The repository includes `.github/workflows/build.yml`. On a push to `main` or `master`, a pull request targeting those branches, or a manual dispatch, GitHub Actions will run `:app:assembleDebug` and upload the APK as the artifact `clipforge-debug-apk`.

1. Create a new **empty** GitHub repository in your GitHub account (the connected GitHub integration available in the assistant session can edit existing repos, but cannot create a new repo).
2. Upload the contents of this folder to the repository root, including the hidden `.github` folder.
3. Open the repository's **Actions** tab and select the latest **Build Android APK** run.
4. After the run succeeds, open the run and download **clipforge-debug-apk** from **Artifacts**.
5. Extract the ZIP. The installable file is `app-debug.apk`.

## Open locally in Android Studio

Open this folder as an Android Studio project. Let Gradle sync, then run the `app` configuration on an Android device or emulator. The project uses JDK 17 for the Actions build. If building locally, install the matching Android SDK platform/build tools specified in `app/build.gradle.kts` and the workflow.

## Project structure

```text
.github/workflows/build.yml   GitHub Actions APK build
app/build.gradle.kts          Android app dependencies and SDK config
app/src/main/                 Kotlin + Jetpack Compose UI and editor logic
settings.gradle.kts           Gradle project setup
build.gradle.kts              Android Gradle Plugin and Compose compiler plugin
```

## Privacy / offline behavior

There is no `INTERNET` permission in the manifest and no cloud account or server dependency in the editor workflow. Selected media is accessed through Android's system Photo Picker. Project metadata is stored locally on the device.
