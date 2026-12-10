# Vase

*Don't worry about the vase — worry about it for one hour a day, then go do something.*

An Android app with two modes:

- **Doom mode**: a built-in browser with a 60-minute daily session. The hour runs continuously once started.
  When it ends, or when you press Stop, it locks until midnight and can't be restarted.
  Things saved for doom time show only their description until the session starts.
- **Action mode**: a count-up timer with a 60-minute daily goal (pause and resume freely, never locks),
  a streak counter, a list of action items, and long-term **plans** made of steps.

## Capturing things during the day

- **Screenshot → Share → Vase.** A small sheet appears: add a description, then tap **Doom** or **Action**.
  This works for links, text and images from any app too (Chrome, Substack, LinkedIn, X…).
- **Quick Settings tile**: pull down Quick Settings, tap the edit (pencil) button, and drag **Vase note** into your tiles.
- **App shortcut**: long-press the Vase icon → **Quick note**.

Items can be edited (description, note, link) or moved between Doom and Action from their ⋮ menu, e.g. an event announcement you found while doom-reading.

## Reminders and "before doom" tasks

- When adding an Action item (the + button), you can tick **Must be done before doom time** and pick a **reminder** time.
  Existing Action items get the same options from their ⋮ menu.
- At the reminder time you get a notification (Android 13+ asks for notification permission the first time).
- While any "before doom" task is unchecked, the Doom tab shows it under **Clear these first**, and the start button stays locked.
- Reminders survive reboots. If Android doesn't allow exact alarms, a reminder may arrive a few minutes late.
  For exact timing: Settings → Apps → Vase → Alarms & reminders → allow.

## Building

### Option A: Android Studio
1. Open this folder in Android Studio (File → Open).
2. Let it sync. If it offers to upgrade the Android Gradle Plugin or Kotlin, accepting is fine.
3. Plug in your phone with USB debugging enabled and press Run. For everyday use, build the
   **release** variant (Build → Select Build Variant → release): debug builds of Compose apps are
   much slower. Install `app/build/outputs/apk/release/app-release.apk`.

### Option B: GitHub Actions (no Android Studio needed)
1. Push this folder to a GitHub repository (private is fine).
2. The **Build APK** workflow runs automatically. Open the run in the Actions tab and download
   the `vase-apk` artifact.
3. Unzip it, copy `app-release.apk` to your phone and open it. Allow "install unknown apps" when asked.

### Option C: command line
With the Android SDK installed and `ANDROID_HOME` set: `./gradlew assembleRelease`.
The release APK is signed with your local debug key, so it installs directly. Android only installs
an update over an existing copy when both are signed with the same key; GitHub Actions makes a new
debug key on every run, so an APK from there can't update one built elsewhere (uninstall first,
which deletes saved items).

## Notes and limits

- The lock only applies to this app. To make it stricter, set a Digital Wellbeing timer on Chrome and other browsers.
- Leaving the app doesn't pause the doom hour. Switching from the Doom tab to Action closes the open page,
  but the timer keeps going.
- Everything is stored locally (`files/vase.json`, plus copied screenshots in `files/images/`). Nothing is uploaded.
- Quick links in the doom browser are set in `QUICK_LINKS` at the top of `ui/DoomScreen.kt`.
- Built against AGP 8.9.1, Kotlin 2.1.20, Compose BOM 2025.04.00, compileSdk 35, minSdk 26 (Android 8.0+).
