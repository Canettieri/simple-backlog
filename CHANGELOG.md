# Changelog

Full historical notes in Brazilian Portuguese: [CHANGELOG.pt-BR.md](CHANGELOG.pt-BR.md).

## 0.3.1 - 2027-01-02
- Fix the Linux packaging smoke test to validate the version in the window title.
- Includes all changes from 0.3.0, listed below.

## 0.3.0 - 2027-01-02
- Optional personal OneDrive backups on Windows and experimental two-way Windows–Android synchronization. Changes are queued offline and retried automatically; conflicting field edits can be reviewed explicitly.
- Android companion (0.1.10-preview): browse offline, search IGDB and add games without the PC running, edit existing games, and synchronize when the PC is available. Drawer navigation, cover grid, light/dark themes, status indicators, and tabbed details.
- Add games with multiple compatible classifications and select multiple personal platforms.
- New Paused classification, compatible with Up next, Acquired, and Finished, but mutually exclusive with Playing and Abandoned.
- Separate Wishlist, excluded from the main library by default, with an optional display setting. Wishlist is exclusive; moving a wish into the backlog removes that classification.
- Eight library sort modes: newest, playing first, alphabetical, highest rated, most played, release year, recently completed, and oldest added.
- Unified Windows local-save and synchronization indicator, full version in the window title, and clearer offline and IGDB credential error messages.
- IGDB credentials can be imported from an encrypted backup on Android. A warning explains that regenerating a Client Secret invalidates the previous secret.
- English is now the primary repository language; Brazilian Portuguese documentation remains available.
- **Compatibility:** update both Windows and Android before adding wishlist entries. Android and synchronization remain experimental. Linux support is still under testing.

## 0.2.0 - 2026-12-31
- Optional light theme, secure optional IGDB credential backups, customizable shortcuts, status-based cover highlights, context menus, library ordering, and improved completion history, trash and backup flows.
- See the [full notes in Portuguese](CHANGELOG.pt-BR.md#020---31122026).

## Earlier releases
See the [complete historical changelog](CHANGELOG.pt-BR.md).
