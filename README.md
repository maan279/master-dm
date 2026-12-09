# Master DM

A fast, free and open-source download manager for Android. One app, six download engines: **Hydra**, **aria2c**, **Wget2**, **Axel**, **lftp** and **curl**.
Paste a link, pick an engine, tap Start. Downloads keep running in the background.

No ads, no trackers, no accounts.

## Install

1. Open the [latest release](../../releases/latest) and download **MasterDM.apk**.
2. Open it from your Files app and tap **Install** (allow "install unknown apps" for the Files app if Android asks).
3. Android may say the app was "built for an older version of Android". That is expected (see *How it works*); tap OK / Install anyway.
4. Open **About** in the app: it should say **Official build**, and its fingerprint should match the one on the release page.

Requires Android 9 or newer, 64-bit ARM (arm64-v8a), which covers almost every phone from the last several years.

## Tips for the best speed

- More connections only help when the server limits the speed of each single connection. If the route to a far-away server is the slow part, any app will be about as fast.
- Some servers refuse download managers or block you for a while if you open many connections (you will see "403" or "the server stopped answering"). Try fewer connections or another engine.
- Some phones (especially Transsion, Xiaomi, Oppo/Realme, Vivo) freeze apps in the background. If a download stops when you leave the app, set Master DM's battery setting to **No restrictions** and allow **Auto-start**.

## What is in it

- **Six engines**, each with only the settings it really has (table below).
- **Wi-Fi + mobile data together.** The download runs as one engine process; a small proxy that lives only inside the app sends each connection out over Wi-Fi or mobile data, whichever has fewer open. With 16 connections chosen you get about 16 on each network. Optional cap on mobile data per download.
- **Engine auto-update.** GitHub rebuilds the engines every Monday. The app checks when it opens (about twice a day), downloads the new set, verifies its SHA-256, tests that each engine starts, and keeps the old set so **Roll back** works. Switch it off or run it by hand under Settings.
- **Modern look.** Material 3 with your wallpaper colours on Android 12+, rounded cards, a speed graph, bottom navigation.
- **Live progress.** Ring and bar with percent, size, speed, time left, time elapsed, and per-network speed when both networks are used.
- **Torrents and magnet links** through aria2 (it stops sharing as soon as the download finishes).
- **Open links in Master DM.** Tap a link to a big file (.apk, .zip, .iso, .mkv...) or a magnet link in your browser and choose Master DM, or use Share.
- **Queue and rules.** Choose how many downloads run at once; the rest wait. Optional "only on Wi-Fi" and "only while charging".
- **APK check after download.** For a downloaded .apk it shows the package name and who signed it, and warns if the signer differs from the app already installed.
- **Clear errors.** A failed download says in one sentence what went wrong. **Details** shows the engine's own output, and **⋮ → Report on GitHub** opens an issue with a ready report (links and logins hidden).
- **About page** (made by MaaNn) with licences, credits, and an "official build?" check.
- **Pause / Resume / Retry** on every download. Pause stops the engine; Resume and Retry continue the partial file.

## How it works

- The engines are bundled **inside the APK** (with the libraries and OpenSSL modules they need) and run as background processes. No Termux and no root needed on the phone.
- **Hydra** is compiled for Android during the GitHub build (cargo-ndk, from the `ja7ad/hydra` source).
- **aria2c, wget2, axel, lftp, curl** are the Android builds from the Termux package repository, plus the libraries they need.
- ADM is closed-source, so it cannot be an engine. The app has a "Send link to ADM" button that hands the link to ADM if it is installed.
- The app is deliberately built for Android API 28 (`targetSdk = 28`). Newer targets forbid running binaries from the app's own storage. Android may show a "built for an older version" notice on first launch; tap OK.
- Every official build is signed with the same private key, which is kept only in GitHub secrets (never in the project), so a new APK installs over the old one and keeps your list.

## Settings per engine

| | Hydra | aria2c | Wget2 | Axel | lftp | curl |
|---|---|---|---|---|---|---|
| Connections | Auto or 1-64 (`-x`) | 1-16 (`-x`) + Split 1-16 (`-s`) | 1-32 threads | 1-16 (`-n`) | 1-32 (`pget -n`) | one |
| Starting value | 16 | 16 / 16 | 16 | 16 | 16 | 1 |
| Engine-only options | Adaptive, Polite, Max redirects | Min split size, File allocation, Lowest speed | Chunk size, HTTP/2, TCP Fast Open | Max redirects | - | Max redirects |
| Resume | `-c` | `-c` | `-c` | automatic | `pget -c` | `-C -` |
| Retries | yes | yes (0 = unlimited) | yes | no | yes (0 = unlimited) | yes |
| Custom headers | yes | yes | yes | yes | no (user agent, referer, cookie only) | yes |
| Login | `-u` | `--http-user` | `--http-user` | in the link | in the link | `-u` |
| Progress shown | live | live | file-size based | live | file-size based | live % + file size |

Shared by all: speed limit, IPv4 only, user agent, referer, cookie, proxy, ignore certificate errors, timeout, checksum check, extra arguments, network choice.
"Max speed" resets the selected engine to its own fastest values and removes the speed limit.

## Wi-Fi + mobile data: what to expect

- Choose **Network -> Wi-Fi + Mobile data** on the Home tab. Connections are counted per network.
- aria2c refuses more than 16 connections in total, so it uses about 8 + 8. The other engines go higher.
- It only helps when the server gives full speed to more than one connection from different addresses. Some sites tie a link to one IP address and will reject the second network; use Wi-Fi only for those.
- It uses your mobile data allowance. Use the "stop using mobile data after (MB)" box if you want a limit.
- If one network drops, its connections fail and the other network carries on.

## Report a problem

In the **Downloads** tab, open **⋮** on the failed download and tap **Report on GitHub**. The report is filled in for you: app and Android version, engine, the error and the engine's last lines. Links keep only the website name, the file name is hidden, and logins and cookies are removed. Add a sentence about what you did and submit.
You can also open an issue directly: [new issue](../../issues/new).

## Security in short
- Private keys live only in GitHub secrets and your offline backup; the app and repo hold public parts only.
- Every release shows the signing fingerprint; the app's About tab shows the installed copy's. A different fingerprint means it is not your build.
- Engine updates need a valid signature from your key, a matching SHA-256, and a start-up test; the old set is kept for Roll back.
- Passwords and cookies are hidden in logs; saved download list and the GitHub token are encrypted on the phone; the Wi-Fi + data proxy only accepts the engine that started it (random password per download).
- Nothing inside an app can stop someone modifying their own copy. Such a copy has a different fingerprint, shows "Unofficial build", cannot update over yours and cannot receive your engine updates. See SECURITY.md.

## Honest limits

- Wget2 and lftp progress is approximate (the app watches the file size). lftp prints no progress when it is not on a terminal.
- Wi-Fi + mobile data goes through a local proxy. Hydra's and lftp's proxy handling for https is less tested; if one fails in that mode, use aria2c, curl or Wget2 for that download.
- Only 64-bit ARM phones are supported.
- Hydra's CLI is GPL-3.0; the app is GPL-3.0 and the source is public, as the licence requires. See NOTICE.md.

## Build it yourself

Everything builds on GitHub Actions for free. You can do all of it from a phone in Termux.

```bash
pkg update -y && pkg upgrade -y
pkg install -y git gh unzip zip curl openjdk-17 openssl-tool coreutils python
termux-setup-storage                      # tap Allow
```

### 1. Make your own copy of the repository
```bash
gh auth login        # GitHub.com -> HTTPS -> "Login with a web browser" -> enter the code shown
gh repo clone maan279/master-dm && cd master-dm
rm -rf .git && git init -b main && git add -A && git commit -m "Master DM"
gh repo create master-dm --public --source=. --push
```
Pushing starts a build, but **it will stop with "Signing secrets are missing"** until you do step 2. That is expected. Your build gets its own signing key, so it cannot install over the official app (uninstall that first) and the official app's engine updates will not apply to it.

### 2. Create your two private keys (once)
```bash
pkg install -y openjdk-17 openssl-tool coreutils
bash scripts/make_keys.sh
```
This creates the APK signing key and the engine-update key, stores them **only** as GitHub secrets, and writes just the public parts into the project. It prints your official fingerprint and a backup folder `~/masterdm-keys-backup`.
**Copy that folder somewhere safe now** (cloud drive, another device). If you lose it nobody can update old installs; if it leaks, someone could sign fakes as you. Never put it in the repo.
Then publish the public parts, which starts the real build:
```bash
git add -A && git commit -m "Add public keys" && git push
```

### 3. Wait for the build, then install
First time takes roughly 20-40 minutes (Hydra compiles from Rust).
```bash
gh run watch          # pick the run; it exits when the build finishes
gh release download latest -p MasterDM.apk -D ~/storage/downloads --clobber
```
Open your Files app -> Download -> `MasterDM.apk` -> Install (allow "install unknown apps" for the Files app if asked).
In the app, **About** should say **Official build**.

### 4. First launch
Allow the Storage permission. The first start shows "Preparing engines..." for a few seconds.
Then: paste link -> choose engine -> (optional) folder / name / connections / speed limit -> **Start download**.
**Max speed** sets the engine's fastest values and no speed limit. "More options" shows headers, cookies, login, proxy, checksum, and the exact command that will run.
You can also share a link from your browser to Master DM.

### 5. Engine updates (nothing to do)
The build also publishes the engines as a release named `engines`. The app reads it by itself.
- Public repo: nothing to do. Private repo: open **Settings** in the app and paste a GitHub token (GitHub -> Settings -> Developer settings -> Fine-grained tokens -> this repo only, permission "Contents: Read-only"). The token is stored encrypted on the phone. The repo name is already filled in.
- The app installs an engine update only if its signature matches your engine-update key, so nobody else can push engines to your users.
- A new APK (new app features) only comes from you re-running the build: `gh workflow run build.yml`, then step 4 again.

### Compile check on the phone (optional)
1. Android SDK: `pkg install -y gradle aapt aapt2`, then install the SDK (for example with https://github.com/illegalvoid/termux-build-apps), accept the licences and set `ANDROID_HOME`.
2. Make Gradle use Termux's own aapt2: `echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> ~/.gradle/gradle.properties`.
3. `cd ~/master-dm && gradle :app:compileDebugKotlin`

### If the build fails
```bash
gh run view --log-failed | tail -80
```

## Licence

GPL-3.0. Made with ♥ by MaaNn. All credit for the engines goes to their authors; see NOTICE.md.
