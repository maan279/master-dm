<div align="center">

<img src="docs/logo.svg" width="120" alt="Master DM logo">

# Master DM

### The free, open-source download manager & video downloader for Android

**Six download engines · YouTube, Instagram, TikTok & 1,000+ sites · whole Instagram profiles in one ZIP · torrents · no ads**

[![Latest release](https://img.shields.io/github/v/release/maan279/master-dm?style=for-the-badge&label=release&color=4F5BD5)](https://github.com/maan279/master-dm/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/maan279/master-dm/total?style=for-the-badge&color=9A3FA8)](https://github.com/maan279/master-dm/releases)
[![Stars](https://img.shields.io/github/stars/maan279/master-dm?style=for-the-badge&color=E3A21A)](https://github.com/maan279/master-dm/stargazers)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-2E7D32?style=for-the-badge)](LICENSE)
[![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#-install)

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-757575?style=flat-square&logo=materialdesign&logoColor=white)
![Rust](https://img.shields.io/badge/Rust%20(Hydra)-000000?style=flat-square&logo=rust&logoColor=white)
![Python](https://img.shields.io/badge/Python%20(yt--dlp%20·%20gallery--dl)-3776AB?style=flat-square&logo=python&logoColor=white)
![FFmpeg](https://img.shields.io/badge/FFmpeg-007808?style=flat-square&logo=ffmpeg&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/built%20with-GitHub%20Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white)
![No ads](https://img.shields.io/badge/ads-none-success?style=flat-square)
![No trackers](https://img.shields.io/badge/trackers-none-success?style=flat-square)

## [⬇️ Download Master DM 3.0 (APK)](https://github.com/maan279/master-dm/releases/latest)

[🌐 Website](https://maan279.github.io/master-dm/) &nbsp;·&nbsp; [📖 Help & FAQ](#-help--faq) &nbsp;·&nbsp; [🐞 Report a problem](https://github.com/maan279/master-dm/issues/new)

<br>

<img src="docs/screenshots/1-home.png" width="230" alt="Master DM home: social video and photo, website video finder, big file, torrent">&nbsp;
<img src="docs/screenshots/2-social.png" width="230" alt="Social video and photo downloader: YouTube, Instagram, TikTok, best quality, audio only, photos">&nbsp;
<img src="docs/screenshots/3-big-file.png" width="230" alt="Big file download with six engines: Hydra, aria2c, Wget2, Axel, lftp, curl">

<sub><b>What do you want to download?</b> &nbsp;·&nbsp; <b>Videos from 1,000+ sites</b> &nbsp;·&nbsp; <b>Six download engines</b></sub>

<img src="docs/screenshots/4-galaxy.png" width="230" alt="Galaxy theme with twinkling stars">&nbsp;
<img src="docs/screenshots/5-themes.png" width="230" alt="Seven themes: Material You, Light, Dark, Pure black, Glass, Galaxy, Supernova">&nbsp;
<img src="docs/screenshots/6-about.png" width="230" alt="About Master DM: 6 engines, 0 ads, 0 trackers">

<sub><b>Galaxy theme</b> &nbsp;·&nbsp; <b>Seven themes</b> &nbsp;·&nbsp; <b>No ads, no trackers</b></sub>

</div>

---

> **One app instead of five.** Master DM is a download accelerator (like ADM, 1DM or IDM), a video downloader (like Seal, YTDLnis or Snaptube), an Instagram profile downloader and a torrent client, all in one free, open-source app with **no ads, no trackers and no account**.

## 📑 Contents

- [What's new in 3.0](#-whats-new-in-30)
- [Features](#-features)
- [Install](#-install)
- [Quick start](#-quick-start)
- [Videos, photos & whole profiles](#-videos-photos--whole-profiles)
- [Find videos on any website](#-find-videos-on-any-website)
- [The six engines](#-the-six-engines)
- [Wi‑Fi + mobile data together](#-wifi--mobile-data-together)
- [Help & FAQ](#-help--faq)
- [Report a problem](#-report-a-problem)
- [Privacy & security](#-privacy--security)
- [How it works](#-how-it-works)
- [Tech stack](#-tech-stack)
- [Looking for an alternative to…](#-looking-for-an-alternative-to)
- [Credits & licence](#-credits--licence)

---

## 🆕 What's new in 3.0

- 🪄 **One box for any link**: paste anything on Home and Master DM opens the right screen; every screen then shows only the options that fit (real qualities with sizes, photo grid, profile choices).
- 🧲 **Torrent screen** for magnet links and .torrent files.
- 🎬 **Video & audio downloads from 1,000+ sites**: YouTube, Instagram, TikTok, Facebook, X (Twitter), Reddit, Vimeo and many more, up to **4K**, as MP4 or MP3, without watermarks where the site offers a clean file.
- 👤 **Whole Instagram profiles**: posts *and* reels in the highest quality, packed into **one ZIP**, or pick single posts from a **thumbnail preview grid**.
- 🔍 **Website video finder**: open any page, press play, and Master DM lists the videos it finds, even when there is no download button.
- ⚡ **aria2c boost for videos**: 16 connections per file, with FFmpeg joining video and audio.
- 🗓️ **Schedule downloads** for later (for example at night), and they still start after a restart.
- 🔎 **Search & history** for everything you downloaded.
- 🧩 **Home-screen widget** with live speed and *Paste & download*.
- 🎨 **Seven themes**: Material You, Light, Dark, Pure black, Glass, Galaxy and Supernova.

## ✨ Features

| | |
|---|---|
| 🚀 **Six engines** | Hydra, aria2c, Wget2, Axel, lftp and curl, each with only the settings it really has. |
| ⚡ **Many connections** | Up to 16-64 parallel connections per file. A **Max speed** button sets the fastest values. |
| 🎬 **Video downloader** | YouTube, Instagram, TikTok, Facebook, X, Reddit, Vimeo, Twitch, SoundCloud and 1,000+ sites via **yt-dlp**. Best quality, 4K, MP4, MP3/M4A, subtitles, playlists. |
| 👤 **Profile downloader** | Every photo, video and reel of an Instagram profile (and galleries from Pinterest, Imgur, Flickr, Tumblr...) via **gallery-dl**, optionally as one ZIP. |
| 🖼️ **Preview & pick** | See a profile's posts as thumbnails and download only the ones you choose. |
| 🔍 **Video finder** | Finds videos playing on any web page, like a browser extension. |
| 🔐 **Optional logins** | Log in on the site's own page for private or login-only content. Master DM never sees your password, and the session stays on your phone. |
| 📶 **Wi‑Fi + mobile data** | Use both networks for one download, with an optional mobile data cap. |
| ⏯️ **Pause, resume, retry** | Pause stops the engine; Resume and Retry continue the partial file. |
| 🧲 **Torrents & magnets** | Through aria2. Sharing stops as soon as your download is complete. |
| 🗓️ **Scheduler** | Start any download at a chosen time. |
| 🔎 **Search & history** | Find any download by name, site or link; finished downloads stay searchable. |
| 🧩 **Widget** | Active downloads and speed on your home screen, plus *Paste & download*. |
| 🔗 **Open from anywhere** | Share a link, select a link in any app's text menu, or use Firefox's external download manager option. |
| ✅ **Checksums & APK check** | Verify MD5, SHA-1 or SHA-256. A downloaded `.apk` shows who signed it. |
| 🩺 **Clear errors** | A failed download says in one sentence what went wrong, with a one-tap report. |
| 🔄 **Signed auto-updates** | Engines, yt-dlp and gallery-dl update weekly with official signatures, with **Roll back**. |
| 🎨 **Themes** | Material You, Light, Dark, Pure black, Glass, Galaxy, Supernova. |

## 📥 Install

1. Open the **[latest release](https://github.com/maan279/master-dm/releases/latest)** and download **`MasterDM.apk`** (about 90 MB: everything, including Python, yt-dlp and FFmpeg, is inside).
2. Open it from your **Files** app → **Install**. If Android asks, allow *Install unknown apps* for the Files app.
3. Android may warn that the app was *built for an older version of Android*. That is expected ([why?](#why-does-android-say-the-app-is-built-for-an-older-version)). Tap **Install anyway**.
4. Open the **About** tab: it should say **✓ Official build**.

> **Requirements:** Android 9 or newer on a 64-bit ARM phone (`arm64-v8a`), which covers almost every phone from the last several years. No root, no Termux.

**Updating:** install the new APK over the old one. Your downloads, settings and logins are kept.

## 🏁 Quick start

The Home tab asks what you want to download:

| Tile | Use it for |
|---|---|
| 🎬 **Social video & photo** | A YouTube, Instagram, TikTok, Facebook, X... link: a video, a post, or a whole profile. |
| 🔍 **Find videos on a website** | A page that plays a video but has no download button. |
| ⚡ **Big file (six engines)** | Direct links: ISOs, APKs, ZIPs, games, backups. |
| 🧲 **Torrent** | Magnet links and `.torrent` files. |

Or just use the **Paste any link** box at the top: Master DM works out what the link is and opens the right screen. Links shared from other apps are handled the same way.

## 🎬 Videos, photos & whole profiles

1. Paste a link. Master DM reads it and shows a preview (thumbnail, title, length).
2. You only see what that link offers: for a **video**, its real qualities with sizes (Best, 4K, 1080p... or *Most compatible*) and audio only (MP3 or M4A); for a **photo post**, its photos; for a **playlist**, its videos to tick.
3. For a **profile**, choose **Everything**, **Posts only**, **Reels only** or **Pick from grid** (thumbnails you tap), optionally as one ZIP.
4. Leave **Boost with aria2c** on for 16 connections per file.

**Instagram tips**

- Instagram shows whole profiles only to logged-in users, even public ones. Master DM asks only when Instagram refuses: tap **Log in** (you type your password on Instagram's own page) and it carries on by itself. Single public posts and reels often work without logging in.
- **Pace** sets the wait between Instagram pages: *Careful* (6-12 s), *Normal* (3-6 s) or *Fast* (1-2 s). Fast is quickest but Instagram may block your account for a while if you download a lot.
- Photos come in the largest size Instagram keeps (up to 1440 px wide).

> Only download what you have the right to save. Copy-protected (DRM) streams such as Netflix or Disney+ can't be downloaded.

## 🔍 Find videos on any website

Open **Find videos on a website**, enter the page address and press play on the video. The bar shows **N found**; pick one and Master DM downloads it (streams through yt-dlp, plain files through aria2c with 16 connections).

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
<summary><b>Instagram says I need to log in, but online tools work without it</b></summary>

Instagram only shows whole profiles to logged-in users, even public ones. Online tools work without *your* login because they run on servers with their own Instagram accounts. Log in once under **Settings → Accounts**: you type your password on Instagram's own page, Master DM never sees it, and only the session stays on your phone.
</details>

<details>
<summary><b>Why does a whole profile take a while?</b></summary>

Instagram blocks accounts that load pages too fast, so Master DM waits a few seconds between pages (see **Pace**). The photos and videos themselves download at full speed, videos with aria2c on 16 connections.
</details>

<details>
<summary><b>Can it download Netflix, Disney+ or other paid streaming?</b></summary>

No. Those streams are copy-protected (DRM). Master DM downloads what the site actually serves, and only content you have the right to save.
</details>

<details>
<summary><b>A site stopped working</b></summary>

Sites change often. yt-dlp and gallery-dl update automatically with the weekly signed engine bundle (**Settings → Engine updates → Check now**). If it still fails, use **Report on GitHub** on the failed download.
</details>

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

- **No ads, no analytics, no tracking, and no Master DM account.** The app talks only to the sites you download from and, for engine updates, to GitHub. Optional site logins (like Instagram) stay only on your phone.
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
| Video & photo | **Python** with **yt-dlp** and **gallery-dl**, **FFmpeg**, **QuickJS** (bundled via youtubedl-android) |
| Build & release | **Gradle**, **GitHub Actions**, **Python** (engine packaging), **Bash** (key setup) |
| Security | APK signing with a private key held only in GitHub secrets, ECDSA-signed engine bundles (SHA-256), Android Keystore encryption |


## 🔎 Looking for an alternative to…

Master DM is a free, open-source, ad-free alternative to:

- **Download managers:** ADM (Advanced Download Manager), 1DM / 1DM+, IDM+, FDM (Free Download Manager), Loader Droid
- **Video downloaders:** Snaptube, VidMate, TubeMate, Seal, YTDLnis, NewPipe's download feature
- **Instagram & social downloaders:** "Instagram profile downloader", "story saver", "reels downloader", TikTok downloader without watermark apps
- **Torrent clients** for one-off downloads: LibreTorrent, Flud, uTorrent

If you searched for *android download manager*, *download accelerator for Android*, *aria2 for Android*, *yt-dlp Android app*, *YouTube downloader*, *Instagram profile downloader* or *download whole Instagram profile as ZIP*, you're in the right place.

## 🙏 Credits & licence

Master DM is made with ♥ by **[MaaNn](https://github.com/maan279)** and released under the **[GPL-3.0](LICENSE)** licence.

All credit for the tools inside goes to their authors:

- **Download engines:** [Hydra](https://github.com/ja7ad/hydra), [aria2](https://github.com/aria2/aria2), [Wget2](https://gitlab.com/gnuwget/wget2), [Axel](https://github.com/axel-download-accelerator/axel), [lftp](https://github.com/lavv17/lftp), [curl](https://github.com/curl/curl). Android builds of the C engines come from [Termux](https://github.com/termux/termux-packages).
- **Video & photo tools:** [yt-dlp](https://github.com/yt-dlp/yt-dlp), [gallery-dl](https://github.com/mikf/gallery-dl), [FFmpeg](https://ffmpeg.org), [Python](https://www.python.org) and [QuickJS](https://bellard.org/quickjs/), packaged for Android by [youtubedl-android](https://github.com/yausername/youtubedl-android).

See [NOTICE.md](NOTICE.md) for licences.

<div align="center">

### ⭐ If Master DM saves you time, star this repository: it helps other people find it.

[![Star History Chart](https://api.star-history.com/svg?repos=maan279/master-dm&type=Date)](https://star-history.com/#maan279/master-dm&Date)

</div>
