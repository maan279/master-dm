# Master DM - design notes

**Intent:** replace the command-line hassle of Hydra / aria2c / Wget2 / Axel on one phone with one app: paste link, pick engine and settings, download at maximum speed.

**Goals:** one screen to start a download; per-engine tweaks (connections, speed limit, folder, name, headers, cookies, login, proxy, checksum); background downloads; free to build.
**Non-goals:** Play Store release, torrent/video plugins, browser integration, ADM as an engine (closed source).
**Anti-goal:** an app that looks fine but cannot actually run the engines on the phone.

**Approaches considered**
1. Bundle all four engine binaries in the APK and run them as processes (chosen, my call): works on any phone, needs no Termux or root.
2. Drive the tools already installed in Termux: simpler, but needs Termux set up and cross-app execution that Android blocks without root.
3. Embed libhydra via JNI and re-implement the other three: much more work, and aria2/wget2/axel cannot be embedded that way.

**Calls made (open to change):** Kotlin + Jetpack Compose; targetSdk 28 so binaries may run from app storage; foreground service for background downloads; Hydra built in CI with cargo-ndk; other engines from Termux Android packages; APK built and published by GitHub Actions; app verifies checksums itself.

**Per-engine settings:** each engine has its own spec (ranges, defaults, supported options) in `Engines.spec/defaultsFor`; the UI shows only supported controls and Prefs stores each engine's settings separately.


## Round 3 additions (calls made)

- **New engines:** lftp (`pget`, parallel pieces) and curl (single stream, most compatible). Both come from the same Termux repo, so the build script and updater treat them like the others. Not added: engines with no verified Android binary or no command line.
- **Wi-Fi + data:** one engine process behind a per-download local proxy (127.0.0.1) that binds each upstream socket to the Wi-Fi or cellular `Network` and picks the one with fewer open connections. Chosen over two engine processes because two processes cannot safely write one file and range flags are not uniform across engines.
- **Updates:** GitHub Actions publishes `engines.zip` + `versions.json` to an `engines` release; the app compares the bundle id, checks SHA-256, swaps, self-tests, keeps a backup. Chosen over resolving Termux packages on the phone (much more code, more ways to break). Hydra has no Android release upstream, so it must come from this repo's build anyway.
- **Signing:** a fixed key in the repo so updates install over the previous app.
