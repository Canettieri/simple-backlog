# Simple Backlog for Android

Experimental companion, version 0.1.10-preview, written in Kotlin and Jetpack Compose. Android 8.0 or later. [Português do Brasil](README.pt-BR.md)

- Browse and import local or OneDrive backups, with offline access to games and cached covers.
- Search IGDB directly on the phone and queue new games and personal edits even when the PC is switched off. Internet access is necessary for IGDB searches.
- Synchronize through the same personal Microsoft account as the Windows app. The PC applies queued edits and publishes the updated library when running.
- Resolve conflicting edits by field. Pending changes are stored locally and automatically retried after reconnecting.
- Organize games using multiple compatible classifications, multiple platforms, a separate wishlist, sorting, favorites, notes, playtime, ratings, completion history and expansions.
- Microsoft refresh tokens and IGDB credentials are protected by Android Keystore. IGDB credentials may also be imported from a password-protected backup.
- The current mobile interface is in Brazilian Portuguese. The APK is experimental and is not a production-signed Play Store distribution.

## Build

Open the `android` folder in Android Studio with Android SDK 37 and the bundled JDK. Select **Build > Generate App Bundles or APKs > Generate APKs**. Or run:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

The debug APK normally appears at `app/build/outputs/apk/debug/app-debug.apk`. The local build directory can be overridden in the ignored `local.properties` file. Never commit local SDK paths, keystores or credentials.
