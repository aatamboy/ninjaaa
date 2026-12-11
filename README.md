# UssdNinja — Android project

This project supports **both** Android Studio local builds and GitHub Actions cloud builds.

## Important: upload the project contents, not the enclosing folder

The repository root must contain `settings.gradle.kts`, `build.gradle.kts`, `app/`, `gradle/`, `gradlew`, and `.github/`.
The workflow must be at exactly `.github/workflows/build.yml` from the repository root. If you upload the outer `UssdNinja` folder as one folder, GitHub may put the workflow at `UssdNinja/.github/...`, where Actions will not detect it.

## Option A — GitHub Actions cloud build

1. Extract this ZIP on your computer.
2. Open your GitHub repository and choose **Add file → Upload files**.
3. Open the extracted project folder and select **all items inside it** (including `.github`). Upload those items so `.github` and `settings.gradle.kts` appear directly in the repository root. Do not upload the enclosing folder as a nested directory.
4. Commit the upload.
5. Open **Actions**. The workflow **Build APK** should appear. It also runs automatically after a push; alternatively open it and choose **Run workflow**.
6. When the run completes with a green check, open the run and download **UssdNinja-debug-apk** under **Artifacts**.
7. Extract the downloaded artifact. It contains `app-debug.apk`.

If **Build APK** does not appear, return to the **Code** tab and verify that `.github/workflows/build.yml` is at the repository root, not inside another `UssdNinja/` directory.

## Option B — Android Studio local build

1. Extract this ZIP.
2. In Android Studio choose **File → Open**.
3. Select the extracted project folder — the folder that directly contains `settings.gradle.kts` and `app/`.
4. Set **Gradle JDK** to JDK 17 (Android Studio's bundled `jbr-17` is suitable).
5. Allow Gradle Sync to finish and install Android SDK Platform 35 / Build Tools if Android Studio requests them.
6. Choose **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
7. The debug APK is normally at `app/build/outputs/apk/debug/app-debug.apk`.

The project includes the Gradle 8.9 wrapper. A local build still needs internet access for the first download of Gradle, Android Gradle Plugin, Android SDK components, and Maven dependencies. If your network times out, use Option A; changing project settings cannot guarantee access to blocked or unreachable download hosts.

## Build configuration

- Android Gradle Plugin: 8.5.2
- Gradle wrapper: 8.9
- Kotlin: 2.0.20
- JDK: 17
- Compile SDK: 35
- Minimum SDK: 26
- Debug APK workflow artifact: `UssdNinja-debug-apk`

## Important testing note

A successful APK build only confirms that the project compiled. Test the app on a real phone with an active SIM before relying on USSD behavior. USSD dialogs and accessibility automation can vary by Android version, carrier, and phone manufacturer.
