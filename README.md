<div align="center">
  <img src="app/assets/app-icon.png" alt="Simple Backlog logo" width="100">
  <h1>Simple Backlog</h1>
  <p>Your games. Your history. On your computer.</p>
  <p><strong>Windows x64 · Linux x64 (testing) · Android (preview)</strong> · Portable · Version 0.3.1 · <a href="LICENSE">GPL v3.0</a></p>
  <p><a href="https://github.com/Canettieri/simple-backlog/releases"><strong>Download Simple Backlog</strong></a> · <a href="README.pt-BR.md">Português do Brasil</a> · <a href="CHANGELOG.md">Changelog</a></p>
</div>

Simple Backlog is an app for organizing the games you have finished, are playing, or plan to play. Track your progress, browse your collection, and revisit your gaming history in a cover-focused interface.

No Simple Backlog account is required. Your library stays on your computer without mandatory cloud synchronization. Game discovery uses [IGDB](https://www.igdb.com/) with your own API credentials.

![Simple Backlog library in dark mode](docs/library-preview.jpg)

*Demonstration interface with fictional games and cover art.*

## Features

- Browse game covers, search IGDB, and filter by platform, genre, status, and rating.
- Track finished, playing, paused, next-to-play, acquired, and abandoned games; combine statuses where appropriate.
- Confirm or change the date when marking a game as completed, record repeat completions, played platforms, playtime, favorites, and 100% completion.
- Rate games from 0 to 10 and write automatically saved personal notes, tips, or reviews.
- Track DLC and expansion progress within the main game.
- Randomly pick a game from your next-to-play list.
- View personal library statistics.
- Back up and restore your data, or recover deleted games from the trash.
- Customize keyboard shortcuts in Settings: Ctrl+Z to add games, Ctrl+X to search, Ctrl+C to open settings, and Ctrl+V to toggle filters by default. These combinations retain their normal function in text fields.
- Use the interface in Brazilian Portuguese or English. Game metadata is displayed as provided by the source.

Simple Backlog is not a game launcher or store. It does not install or run games or import other services' libraries.

- Keep a separate wishlist, optionally visible in the main library. Move a wish into your backlog when you acquire it.
- Sort by newest or oldest additions, playing first, title (A–Z), rating, playtime, release year, or most recent completion.
- Record multiple personal platforms for each game.
- Optional OneDrive backups and experimental Windows–Android synchronization, with no Simple Backlog server.

## Download and run

### Windows

1. Open [Releases](https://github.com/Canettieri/simple-backlog/releases).
2. Download the Windows x64 ZIP package.
3. Extract the entire archive to a folder of your choice.
4. Run **Simple Backlog.exe**.

Node.js is bundled. The app uses Microsoft WebView2 Runtime in its own window. If the component is missing, the app offers to open the [official Microsoft website](https://developer.microsoft.com/microsoft-edge/webview2/) to install it. No component is installed automatically. The app is not digitally signed yet. Each release includes a `.sha256` file to verify the ZIP's integrity.

### Linux x64 (testing)

For a release supporting Linux, download the AppImage, make it executable (`chmod +x SimpleBacklog-*-linux-x64.AppImage`), and run it. Alternatively, extract the entire TAR.GZ and launch `./AppRun` from the extracted folder. Electron includes its rendering engine and Node.js; WebView2 is not needed. Some distributions may require desktop libraries or FUSE.

On NixOS, run `nix-shell -p appimage-run` followed by `appimage-run ./SimpleBacklog-<version>-linux-x64.AppImage` (replace `<version>` with the downloaded version). See the [NixOS documentation](https://wiki.nixos.org/wiki/AppImage).

The Linux library is stored in `$XDG_DATA_HOME/Simple Backlog` or `~/.local/share/Simple Backlog`. IGDB credentials use the desktop keyring if available, otherwise remain in memory for the current session. Simple Backlog backups work across both systems and exclude credentials by default. Optional credential inclusion is password-protected; without a secure keyring, the backup key is retained only for the current session.

### Android (preview)

The experimental Android companion requires Android 8.0 or later. Browse your library offline, search IGDB directly on your phone, and queue additions and edits for synchronization through your personal OneDrive. Connect the same Microsoft account on both devices and configure the same IGDB credentials. The PC processes and publishes queued changes when it is running. See the [Android build guide](android/README.md); test APKs are distributed separately when available. The mobile interface currently uses Brazilian Portuguese.

### Configure game search

1. Sign in to the [Twitch Developer Console](https://dev.twitch.tv/console/apps) with two-factor authentication enabled.
2. Register an application with a name of your choice, set the OAuth Redirect URL to `http://localhost`, and select **Confidential** as the client type.
3. Copy the **Client ID** and generate a **Client Secret**.
4. In Simple Backlog, go to **Settings → IGDB → Configure**.
5. Enter the credentials and choose the option to test and save them.
6. Search for a game (at least three characters), select a result, and assign a status.

Your credentials are protected locally by Windows. Use the same IGDB credentials on both devices: generating a new Client Secret for the same application invalidates the previous secret. Never share your Client Secret in issues, logs, messages, or screenshots. No shared API key or central service is required.

See the [IGDB API documentation](https://api-docs.igdb.com/) and [Twitch authentication documentation](https://dev.twitch.tv/docs/authentication/getting-tokens-oauth/).

To try the interface without configuring IGDB, run the included `Abrir ambiente de teste.cmd` file. It uses a separate fictional demo library.

## Local data and backups

OneDrive is optional on Windows. Connect your personal Microsoft account in Settings and enable cloud backups or experimental synchronization if you want to use them. Your library remains available locally; cloud files are not end-to-end encrypted. The optional IGDB credential archive is password-protected. Update both PC and Android before adding wishlist entries.

Your library, ratings, notes, history, and cached covers are stored locally in `%LOCALAPPDATA%\Simple Backlog\`. Existing games can be viewed offline; online access is required for searches, new games, and metadata updates.

Move your library to another computer by exporting and restoring a `.slbbackup` file through **Settings → Data and backups**. Automatic daily backups run when data has changed, with configurable retention and destination. Restoration creates a safety backup before replacing the current library.

IGDB credentials are excluded by default. In Settings → Data and backups, you can opt in separately for manual and automatic backups, using a password of at least 12 characters. Restore credentials on another computer with that password, or restore only the library. Lost passwords cannot be recovered. Only the credentials are encrypted; library data and covers are not, so keep backups in a trusted location.

## Development and project status

The app uses HTML, CSS, JavaScript, Node.js 24, SQLite, C#/.NET Framework, Windows Forms, and WebView2. See the [development guide (Portuguese)](docs/DEVELOPMENT.md) and [changelog](CHANGELOG.md).

Simple Backlog has reached public version 0.3.1. Dark and light themes are available in Settings. Broader Windows and offline testing is still needed. The IGDB integration depends on API availability and provider terms, and the individual-credentials model still needs validation for general distribution. Third-party game metadata and covers belong to their respective owners. Simple Backlog is not affiliated with IGDB, Twitch, or Microsoft.

Report bugs and suggestions through [GitHub Issues](https://github.com/Canettieri/simple-backlog/issues). Include the app version and reproduction steps, but never credentials, personal library data, or backups.
## License

The original Simple Backlog code is available under the [GNU General Public License v3.0 (GPL-3.0-only)](LICENSE), without warranty. You may use, study, modify, and redistribute the code under its terms. Distributed derivatives must comply with the GPL, including providing corresponding source.

[NOTICE.md](NOTICE.md) provides a narrowly scoped additional permission under GPLv3 section 7 for linking and distribution with the official WebView2 SDK libraries under their own license. All other code remains under the GPLv3.

The Simple Backlog name and logo identify the original project and are not licensed for branding modified versions. See [NOTICE.md](NOTICE.md) for copyright, project identity, and third-party license notices. These notices do not restrict the freedoms granted to the code under the GPL.

Future portable packages include the license, notices, and a reference to their corresponding source.
