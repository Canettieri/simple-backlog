# Development guide

[Português do Brasil](DEVELOPMENT.pt-BR.md)

The desktop UI uses HTML, CSS and JavaScript (app/). The backend uses Node.js 24, SQLite and an authenticated loopback HTTP server (backend/). Windows uses a C# Windows Forms / WebView2 launcher; Linux uses Electron. The Android companion is under android/.

## Windows build

Install Node.js 24.15.0 x64, the .NET Framework, Microsoft WebView2 Runtime and download the official WebView2 SDK NuGet package version 1.0.2903.40 to the repository root. Run from the root:

```powershell
./packaging/build.ps1
```

Optional parameters: NodePath, Version, SdkPackage, OutputDirectory and SourceCommit. The script verifies checksums, compiles and self-tests the launcher, and produces a portable ZIP and SHA-256 in dist/. Personal libraries are never packaged.

## Linux build

Run `bash packaging/linux/build.sh` on an x86_64 Linux host with curl, jq, unzip, tar, Xvfb and desktop libraries. It produces an AppImage and TAR.GZ. See the automated Build Linux x64 workflow for dependency installation and validation.

## Android

See the [Android build and synchronization guide](../android/README.md). SDK 37, Android Studio and its bundled JDK are required.

## Tests

```sh
node --test tests/*.test.cjs
```

The UI fixtures under tests/ use mock services and fictional libraries. Do not use real credentials in tests.

## OneDrive and privacy

The Windows and Android apps use Microsoft's public-client device authorization flow and the delegated Microsoft Graph permission Files.ReadWrite.AppFolder with offline_access. The embedded application ID is public, not a secret. No custom server or Microsoft client secret is required. Tokens are stored separately and never enter backups. Windows uses DPAPI, Android uses Android Keystore. Optional encrypted IGDB credential archives use AES-256-GCM; library data and covers are not end-to-end encrypted.

Backups and synchronization are opt-in. Automatic backup and sync are separate settings. The phone queues additions and edits; the PC processes them when running. Conflicts require explicit review. Linux cloud support has not been validated.

## Release process

Update VERSION, both changelogs and the documentation. Run tests and build packages. Commit on main, then push a version tag such as v0.3.0. The release workflow validates Windows and Linux packages and publishes them with SHA-256 files. Tags ending in alpha, beta, rc or preview produce prereleases. Android remains experimental and is built separately.

Keep the repository free of personal libraries, credentials, key material, backups, generated binaries and local IDE settings.
