# Master DM

One Android app that wraps six download engines: **Hydra**, **aria2c**, **Wget2**, **Axel**, **lftp** and **curl**.
Paste a link, pick an engine, set connections / speed limit / folder / file name / network, tap Start.
Downloads keep running in the background (foreground service + notification).

Everything is free: GitHub account, GitHub Actions build minutes, GitHub release hosting.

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
- **About page** (Built by MaaNn) with licences, credits, and an "official build?" check.
- **Pause / Resume / Retry** on every download. Pause stops the engine; Resume and Retry continue the partial file.

## How it works

- The engines are bundled **inside the APK** and run as background processes. No Termux and no root needed on the phone.
- **Hydra** is compiled for Android during the GitHub build (cargo-ndk, from the `ja7ad/hydra` source).
- **aria2c, wget2, axel, lftp, curl** are the Android builds from the Termux package repository, plus the libraries they need.
- ADM is closed-source, so it cannot be an engine. The app has a "Send link to ADM" button that hands the link to ADM if it is installed.
- The app is deliberately built for Android API 28 (`targetSdk = 28`). Newer targets forbid running binaries from the app's own storage. Android may show a "built for an older version" notice on first launch; tap OK.
- Every build is signed with the same key (included in the project), so a new APK installs over the old one and keeps your list.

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

## Start to finish (all on your phone, in Termux)

### 0. One-time tools (skip what you already have)
```bash
pkg update -y && pkg upgrade -y
pkg install -y git gh unzip zip curl openjdk-17 openssl-tool coreutils python
termux-setup-storage                      # tap Allow
```
Optional, to let Claude Code check and fix the Kotlin code on the phone before you push (you said you already have Claude Code and the Android SDK; to re-check, see "Developing on the phone" at the end).


### 1. Get the project onto the phone
Download `master-dm.zip` from the chat, then in Termux:

```bash
termux-setup-storage                      # once; tap Allow
pkg update -y && pkg install -y git gh unzip
cd ~
unzip ~/storage/downloads/master-dm.zip   # use the real file name/location if different
cd master-dm
```

### 2. Put it on GitHub
```bash
gh auth login        # GitHub.com -> HTTPS -> "Login with a web browser" -> enter the code shown
git config --global user.name  "YourName"
git config --global user.email "you@example.com"
curl -fsSL -o LICENSE https://www.gnu.org/licenses/gpl-3.0.txt     # the GPL-3.0 licence text
git init -b main
git add -A
git commit -m "Master DM"
gh repo create master-dm --public --source=. --push
```
Use `--private` instead while you are only testing. Pushing starts a build, but **it will stop with "Signing secrets are missing"** until you do step 3. That is expected.

### 3. Create your two private keys (once)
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

### 4. Wait for the build, then install
First time takes roughly 20-40 minutes (Hydra compiles from Rust).
```bash
gh run watch          # pick the run; it exits when the build finishes
gh release download latest -p MasterDM.apk -D ~/storage/downloads --clobber
```
Open your Files app -> Download -> `MasterDM.apk` -> Install (allow "install unknown apps" for the Files app if asked).
In the app, **About** should say **Official build**.

### 5. First launch
Allow the Storage permission. The first start shows "Preparing engines..." for a few seconds.
Then: paste link -> choose engine -> (optional) folder / name / connections / speed limit -> **Start download**.
**Max speed** sets the engine's fastest values and no speed limit. "More options" shows headers, cookies, login, proxy, checksum, and the exact command that will run.
You can also share a link from your browser to Master DM.

### 6. Engine updates (nothing to do)
The build also publishes the engines as a release named `engines`. The app reads it by itself.
- Public repo: nothing to do. Private repo: open **Settings** in the app and paste a GitHub token (GitHub -> Settings -> Developer settings -> Fine-grained tokens -> this repo only, permission "Contents: Read-only"). The token is stored encrypted on the phone. The repo name is already filled in.
- The app installs an engine update only if its signature matches your engine-update key, so nobody else can push engines to your users.
- A new APK (new app features) only comes from you re-running the build: `gh workflow run build.yml`, then step 4 again.

### 7. If something fails, send me the evidence
- Build failed:
  ```bash
  gh run view --log-failed | tail -80
  ```
  Paste that output.
- App problem: in the **Downloads** tab tap **Log** on the download and send me the text (it contains the exact command and the engine's output).

## Security in short
- Private keys live only in GitHub secrets and your offline backup; the app and repo hold public parts only.
- Every release shows the signing fingerprint; the app's About tab shows the installed copy's. A different fingerprint means it is not your build.
- Engine updates need a valid signature from your key, a matching SHA-256, and a start-up test; the old set is kept for Roll back.
- Passwords and cookies are hidden in logs; saved download list and the GitHub token are encrypted on the phone; the Wi-Fi + data proxy only accepts the engine that started it (random password per download).
- Nothing inside an app can stop someone modifying their own copy. Such a copy has a different fingerprint, shows "Unofficial build", cannot update over yours and cannot receive your engine updates. See SECURITY.md.

## Honest limits
- This project was written without being able to compile or run it (the build environment had no Android SDK). Expect to fix a few things on the first build; the logs above tell us exactly what.
- Most likely trouble spots: Hydra's Android build, and the Termux binaries running outside Termux (certificates / DNS). The app handles certificates by passing the bundled CA file.
- Wget2 and lftp progress is approximate (the app watches the file size). lftp prints no progress when it is not on a terminal.
- Wi-Fi + mobile data goes through a local proxy. Hydra's and lftp's proxy handling for https is untested here; if one of them fails in that mode, use aria2c, curl or Wget2 for it and send me the log.
- The engine updater cannot be tested until the first build has published the `engines` release.
- Hydra's CLI is GPL-3.0; the app is GPL-3.0 and the source is public, as the licence requires. See NOTICE.md.


## Developing on the phone (optional)
Everything below is only needed if you want to compile or change the app yourself. The normal path (steps 1-6) builds the APK on GitHub.

1. Claude Code in Termux: `curl -fsSL https://raw.githubusercontent.com/ferrumclaudepilgrim/claude-code-android/main/install.sh -o install.sh && bash install.sh`, then `cd ~/master-dm && claude` and log in.
2. Android SDK: `pkg install -y gradle aapt aapt2`, then run the setup script from https://github.com/illegalvoid/termux-build-apps (installs the SDK, accepts licences, sets `ANDROID_HOME`), then `source ~/.bashrc`.
3. Make Gradle use Termux's own aapt2: `echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> ~/.gradle/gradle.properties`.
4. Compile check (needs no engine files): `cd ~/master-dm && gradle :app:compileDebugKotlin`. Paste any errors into Claude Code and let it fix them, then `git commit -am "fix" && git push`.

## Everyday use of the repo
- Change code -> `git commit -am "..." && git push` -> GitHub builds a new signed APK (about 5-10 minutes after the first time) -> `gh release download latest -p MasterDM.apk -D ~/storage/downloads --clobber` -> install over the old one (your list is kept because the signing key is the same).
- Engines refresh by themselves every Monday and the app updates them. Run `gh workflow run build.yml` to rebuild right now.
