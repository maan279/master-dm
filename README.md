<div align="center">

<img src="docs/logo.svg" width="120" alt="Master DM logo">

# Master DM

**A fast, free and open-source download manager for Android.**<br>
Six powerful download engines in one calm, modern app.

[![Latest release](https://img.shields.io/github/v/release/maan279/master-dm?style=for-the-badge&label=release&color=4F5BD5)](https://github.com/maan279/master-dm/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/maan279/master-dm/total?style=for-the-badge&color=9A3FA8)](https://github.com/maan279/master-dm/releases)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-2E7D32?style=for-the-badge)](LICENSE)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#-install)

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-757575?style=flat-square&logo=materialdesign&logoColor=white)
![Rust](https://img.shields.io/badge/Rust%20(Hydra)-000000?style=flat-square&logo=rust&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/built%20with-GitHub%20Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)
![No ads](https://img.shields.io/badge/ads-none-success?style=flat-square)
![No trackers](https://img.shields.io/badge/trackers-none-success?style=flat-square)

### [⬇️ Download the latest APK](https://github.com/maan279/master-dm/releases/latest) &nbsp;·&nbsp; [🌐 Website](https://maan279.github.io/master-dm/)

<br>

<img src="docs/screenshots/1-home.png" width="200" alt="Home: paste a link and pick an engine">&nbsp;
<img src="docs/screenshots/2-engine-settings.png" width="200" alt="Engine settings: connections and pieces">&nbsp;
<img src="docs/screenshots/3-settings.png" width="200" alt="Settings: the six engines and download rules">&nbsp;
<img src="docs/screenshots/4-about.png" width="200" alt="About page">

<sub><b>Home</b> · <b>Engine settings</b> · <b>Settings</b> · <b>About</b></sub>

</div>

---

## 📑 Contents

- [Why Master DM](#-why-master-dm)
- [Features](#-features)
- [Install](#-install)
- [Quick start](#-quick-start)
- [The six engines](#-the-six-engines)
- [Wi‑Fi + mobile data together](#-wifi--mobile-data-together)
- [Help & FAQ](#-help--faq)
- [Report a problem](#-report-a-problem)
- [Privacy & security](#-privacy--security)
- [How it works](#-how-it-works)
- [Tech stack](#-tech-stack)
- [Build it yourself](#-build-it-yourself)
- [Credits & licence](#-credits--licence)

---

## 💡 Why Master DM

Browsers download big files over a single connection and give up easily. Master DM hands your link to a real download engine (the same tools power users run on Linux) that splits the file into pieces, pulls them in parallel, retries when the network hiccups, and resumes where it stopped.

You get the power of **Hydra, aria2, Wget2, Axel, lftp and curl** without a terminal, without root and without Termux: paste a link, tap **Start**, and get on with your day.

## ✨ Features

| | |
|---|---|
| 🚀 **Six engines** | Hydra, aria2c, Wget2, Axel, lftp and curl, each with only the settings it really has. |
| ⚡ **Many connections** | Up to 16-64 parallel connections per file, depending on the engine. A **Max speed** button sets the fastest values. |
| 📶 **Wi‑Fi + mobile data** | Use both networks for one download, with an optional mobile data cap. |
| ⏯️ **Pause, resume, retry** | Pause stops the engine; Resume and Retry continue the partial file. |
| 🧲 **Torrents & magnets** | Through aria2. Sharing stops as soon as your download is complete. |
| 📊 **Live progress** | Ring and bar, size, speed, time left, elapsed, a speed graph, and per-network speed. |
| 🗂️ **Queue & rules** | Choose how many run at once. Optional *only on Wi‑Fi* and *only while charging*. |
| 🔗 **Open from anywhere** | Share a link from your browser, or tap a link to an `.apk`, `.zip`, `.iso`, `.mkv`, magnet... and pick Master DM. |
| ✅ **Checksums & APK check** | Verify an MD5, SHA-1 or SHA-256 checksum after download. A downloaded `.apk` shows who signed it. |
| 🩺 **Clear errors** | A failed download says in one sentence what went wrong, with a one-tap report. |
| 🔄 **Engine auto-update** | Fresh, signed engines every week, with **Roll back** if you need it. |
| 🎨 **Modern look** | Material 3, your wallpaper colours on Android 12+, light and dark. |

## 📥 Install

1. Open the **[latest release](https://github.com/maan279/master-dm/releases/latest)** and download **`MasterDM.apk`**.
2. Open it from your **Files** app → **Install**. If Android asks, allow *Install unknown apps* for the Files app.
3. Android may warn that the app was *built for an older version of Android*. That is expected ([why?](#why-does-android-say-the-app-is-built-for-an-older-version)). Tap **Install anyway**.
4. Open the **About** tab: it should say **✓ Official build**.

> **Requirements:** Android 9 or newer on a 64-bit ARM phone (`arm64-v8a`), which covers almost every phone from the last several years.

**Updating:** install the new APK over the old one. Your downloads list and settings are kept.

## 🏁 Quick start

1. **Paste a link** on the Home tab (or share it to Master DM from your browser).
2. **Pick an engine.** Not sure? Start with **Hydra** or **aria2c**.
3. Optional: folder, file name, connections, speed limit, network.
4. Tap **Start download** and watch it in the **Downloads** tab.

**More options** has retries, timeouts, headers, cookies, login, proxy, checksum, extra engine arguments, and shows the exact command that will run.

## 🧰 The six engines

| Engine | Best for |
|---|---|
| **Hydra** | Fast all-rounder written in Rust. Adaptive mode tunes the connection count for you. |
| **aria2c** | The classic. Many pieces at once, HTTP/FTP, **torrents and magnet links**. |
| **Wget2** | Threaded successor of GNU Wget, HTTP/2 support. |
| **Axel** | Small and light; simple multi-connection downloads. |
| **lftp** | Sophisticated FTP and HTTP transfers with parallel `pget`. |
| **curl** | One connection, maximum compatibility. Use it when a site refuses the others. |

<details>
<summary><b>Show every setting per engine</b></summary>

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

</details>

## 📶 Wi‑Fi + mobile data together

- Choose **Network -> Wi-Fi + Mobile data** on the Home tab. Connections are counted per network.
- aria2c refuses more than 16 connections in total, so it uses about 8 + 8. The other engines go higher.
- It only helps when the server gives full speed to more than one connection from different addresses. Some sites tie a link to one IP address and will reject the second network; use Wi-Fi only for those.
- It uses your mobile data allowance. Use the "stop using mobile data after (MB)" box if you want a limit.
- If one network drops, its connections fail and the other network carries on.

## ❓ Help & FAQ

<details>
<summary><b>Why isn't it faster than my browser?</b></summary>

More connections only help when the **server** limits the speed of each single connection. If your line or the route to a far-away server is the slow part, every app tops out at about the same speed. Try a large file from a fast, nearby server to see the difference, or use **Wi‑Fi + mobile data** to add a second line.
</details>

<details>
<summary><b>A download says "The server refused this download (403)"</b></summary>

The site rejected the request: the link may have expired, may need you to be logged in, or the site blocks download apps. Get a fresh link from the page, add the cookie or login under **More options**, or try **curl**.
</details>

<details>
<summary><b>"The server stopped answering"</b></summary>

Check your connection first. Some servers slow down or temporarily block visitors who open many connections. Wait a little, lower the connection count, or switch engine.
</details>

<details>
<summary><b>The download stops when I leave the app</b></summary>

Some phones (Transsion/Infinix/Tecno, Xiaomi, Oppo/Realme, Vivo and others) freeze apps in the background. Open the phone's settings for Master DM and set **Battery → No restrictions**, and allow **Auto-start** if your phone has it. Master DM keeps a notification while downloading so Android knows it is busy.
</details>

<details>
<summary><b>Which engine should I use?</b></summary>

**Hydra** or **aria2c** for most files, **aria2c** for torrents and magnets, **curl** when a site refuses everything else, **lftp** for FTP. Engines really do behave differently, so if one struggles, try another.
</details>

<details>
<summary id="why-does-android-say-the-app-is-built-for-an-older-version"><b>Why does Android say the app is built for an older version?</b></summary>

Master DM runs real download programs inside the app. Android only allows apps that target Android 9 (API 28) to start programs from their own storage, so the app deliberately targets it. Everything else works on current Android versions. This is also why Master DM is distributed here and not on the Play Store.
</details>

<details>
<summary><b>Do I need root or Termux?</b></summary>

No. The engines and everything they need are inside the APK.
</details>

<details>
<summary><b>How do I know my copy is genuine?</b></summary>

Open **About**. **✓ Official build** means the APK is signed with the official key. You can also compare the signing fingerprint shown there with the one on the release page. A modified copy shows *Unofficial build*, cannot update over the official app, and cannot receive engine updates.
</details>

<details>
<summary><b>Known limits</b></summary>

- Only 64-bit ARM phones are supported.
- Wget2 and lftp progress is approximate (the app watches the file grow).
- In Wi‑Fi + mobile data mode, Hydra's and lftp's https handling through the proxy is less tested; if one fails in that mode, use aria2c, curl or Wget2 for that download.
</details>

<details>
<summary><b>Where are my files?</b></summary>

In the folder you chose (by default your **Download** folder). **⋮ → Copy path** on a download copies its exact location.
</details>

## 🐞 Report a problem

In **Downloads**, tap **⋮** on the failed download → **Report on GitHub**. The issue is filled in for you with the app and Android version, the engine, the error and the engine's last lines. Links keep only the website name, and the file name, logins and cookies are hidden. Add a sentence about what you did and submit.

Ideas and other problems are welcome too: **[open an issue](https://github.com/maan279/master-dm/issues/new)**.

## 🔒 Privacy & security

- **No ads, no analytics, no accounts, no tracking.** The app talks only to the sites you download from and, for engine updates, to GitHub.
- **Official builds are signed** with a private key that exists only in GitHub's encrypted secrets and an offline backup. The app and this repository contain only the public parts.
- **Every release lists the signing fingerprint**, and the About tab shows the fingerprint of the copy on your phone. If they differ, it is not an official build.
- **Engine updates are signed too.** The app installs one only with a valid official signature, a matching SHA-256 and a passing start-up test, and keeps the previous set for Roll back.
- **Your data stays private.** Passwords and cookies are hidden in logs and reports, the saved download list is encrypted on the phone, the app has no GitHub login or token, and the Wi‑Fi + data proxy only accepts the engine that started it (random password per download).
- A modified copy has a different fingerprint, shows *Unofficial build*, cannot update over the official app and cannot receive official engine updates. See [SECURITY.md](SECURITY.md).

## ⚙️ How it works

```mermaid
flowchart LR
    U([You paste a link]) --> A[Master DM app<br/>Kotlin + Jetpack Compose]
    A -->|starts| E[Download engine<br/>Hydra · aria2c · Wget2 · Axel · lftp · curl]
    E -->|many parallel connections| N{Network}
    E -. Wi-Fi + data mode .-> P[Local balancing proxy]
    P --> W[Wi-Fi]
    P --> M[Mobile data]
    N --> S[(Server)]
    W --> S
    M --> S
    E -->|writes| F[(Your download folder)]
    G[GitHub Actions<br/>weekly build] -->|signed engine bundle| A
```

- The engines are bundled **inside the APK**, together with the libraries and OpenSSL modules they need, and run as background processes.
- **Hydra** is compiled for Android from the [upstream Rust source](https://github.com/ja7ad/hydra) during every build. **aria2c, Wget2, Axel, lftp and curl** are the Android builds from the [Termux package repository](https://github.com/termux/termux-packages).
- The app reads each engine's output to show live progress, and turns engine errors into a plain sentence.
- **Wi‑Fi + mobile data** runs one engine process; a small proxy inside the app sends each connection over whichever network has fewer open.
- **Engine updates:** GitHub rebuilds the engines every Monday. The app downloads the bundle, accepts it only if it carries the official signature, checks its SHA-256, tests that every engine starts, and keeps the previous set for **Roll back**.
- The app targets Android API 28 on purpose (see the [FAQ](#why-does-android-say-the-app-is-built-for-an-older-version)).

## 🛠️ Tech stack

| Part | Built with |
|---|---|
| App | **Kotlin**, **Jetpack Compose**, **Material 3**, Kotlin coroutines |
| Engines | **Rust** (Hydra, cross-compiled with `cargo-ndk`), **C/C++** (aria2, Wget2, Axel, lftp, curl via Termux) |
| Build & release | **Gradle**, **GitHub Actions**, **Python** (engine packaging), **Bash** (key setup) |
| Security | APK signing with a private key held only in GitHub secrets, ECDSA-signed engine bundles (SHA-256), Android Keystore encryption |

## 🏗️ Build it yourself

Everything builds on GitHub Actions for free. You can do all of it from a phone in Termux.

```bash
pkg update -y && pkg upgrade -y
pkg install -y git gh unzip zip curl openjdk-17 openssl-tool coreutils python
termux-setup-storage                      # tap Allow
```

#### 1. Make your own copy of the repository
```bash
gh auth login        # GitHub.com -> HTTPS -> "Login with a web browser" -> enter the code shown
gh repo clone maan279/master-dm && cd master-dm
rm -rf .git && git init -b main && git add -A && git commit -m "Master DM"
gh repo create master-dm --public --source=. --push
```
Pushing starts a build, but **it will stop with "Signing secrets are missing"** until you do step 2. That is expected. Your build gets its own signing key, so it cannot install over the official app (uninstall that first) and the official app's engine updates will not apply to it.

#### 2. Create your two private keys (once)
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

#### 3. Wait for the build, then install
First time takes roughly 20-40 minutes (Hydra compiles from Rust).
```bash
gh run watch          # pick the run; it exits when the build finishes
gh release download latest -p MasterDM.apk -D ~/storage/downloads --clobber
```
Open your Files app -> Download -> `MasterDM.apk` -> Install (allow "install unknown apps" for the Files app if asked).
In the app, **About** should say **Official build**.

#### 4. First launch
Allow the Storage permission. The first start shows "Preparing engines..." for a few seconds.
Then: paste link -> choose engine -> (optional) folder / name / connections / speed limit -> **Start download**.
**Max speed** sets the engine's fastest values and no speed limit. "More options" shows headers, cookies, login, proxy, checksum, and the exact command that will run.
You can also share a link from your browser to Master DM.

#### 5. Engine updates (nothing to do)
The build also publishes the engines as a release named `engines`. The app reads it by itself.
- Nothing to do. The app always uses the repository it was built from (set at build time), so keep that repository **public**. There is no repo or token box in the app.
- The app installs an engine update only if its signature matches your engine-update key, so nobody else can push engines to your users.
- A new APK (new app features) only comes from you re-running the build: `gh workflow run build.yml`, then step 4 again.

#### Compile check on the phone (optional)
1. Android SDK: `pkg install -y gradle aapt aapt2`, then install the SDK (for example with https://github.com/illegalvoid/termux-build-apps), accept the licences and set `ANDROID_HOME`.
2. Make Gradle use Termux's own aapt2: `echo "android.aapt2FromMavenOverride=$PREFIX/bin/aapt2" >> ~/.gradle/gradle.properties`.
3. `cd ~/master-dm && gradle :app:compileDebugKotlin`

#### If the build fails
```bash
gh run view --log-failed | tail -80
```

## 🙏 Credits & licence

Master DM is made with ♥ by **[MaaNn](https://github.com/maan279)** and released under the **[GPL-3.0](LICENSE)** licence.

All credit for the engines goes to their authors: [Hydra](https://github.com/ja7ad/hydra), [aria2](https://github.com/aria2/aria2), [Wget2](https://gitlab.com/gnuwget/wget2), [Axel](https://github.com/axel-download-accelerator/axel), [lftp](https://github.com/lavv17/lftp) and [curl](https://github.com/curl/curl). Android builds of the C engines come from [Termux](https://github.com/termux/termux-packages). See [NOTICE.md](NOTICE.md) for licences.

<div align="center">

If Master DM saves you time, a ⭐ on this repository helps other people find it.

</div>
