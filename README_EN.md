<div align="center">

<img src="https://frikimusic.org/assets/img/logo.png" width="140" height="140" alt="FrikiMusic">

<h1>FrikiMusic</h1>

<p>
<a href="README.md"><img src="https://img.shields.io/badge/🇪🇨%20Español-6366f1?style=for-the-badge&labelColor=1e1e2e" alt="Español"></a>
<a href="README_EN.md"><img src="https://img.shields.io/badge/🇺🇸%20English-6366f1?style=for-the-badge&labelColor=1e1e2e" alt="English"></a>
</p>

<p><strong>Your music, with lyrics, your way.</strong><br><em>A free Android player with no ads and plenty of ways to make it yours.</em></p>

<p>
<a href="https://frikimusic.org/en/"><b>Official website</b></a> •
<a href="#features"><b>Features</b></a> •
<a href="#download"><b>Download</b></a> •
<a href="#screenshots"><b>Screenshots</b></a> •
<a href="ADDONS.md"><b>Addons</b></a> •
<a href="https://github.com/jv8784815-ctrl/FrikiMusic/issues"><b>Support</b></a>
</p>

<img src="https://img.shields.io/github/v/release/jv8784815-ctrl/repositpory-for-apk-3wfqewfd32134?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Version">
<img src="https://img.shields.io/github/downloads/jv8784815-ctrl/repositpory-for-apk-3wfqewfd32134/total?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Downloads">
<img src="https://img.shields.io/github/stars/jv8784815-ctrl/FrikiMusic?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Stars">
<img src="https://img.shields.io/badge/license-GPL--3.0-6366f1?style=for-the-badge&labelColor=1e1e2e" alt="GPL-3.0">
<a href="https://ko-fi.com/josexo67"><img src="https://img.shields.io/badge/Ko--fi-FF5E5B?style=for-the-badge&logo=kofi&logoColor=white" alt="Ko-fi"></a>

</div>

<hr>

> [!CAUTION]
> **Download FrikiMusic only from [frikimusic.org](https://frikimusic.org/en/) or its official GitHub releases.** We are not responsible for APKs shared elsewhere.

**FrikiMusic** is a player built with Kotlin and Jetpack Compose, with its own Rust audio engine, made by an independent developer.

> [!IMPORTANT]
> If YouTube Music is not available in your country, you may need a VPN.

---

## 📸 Screenshots

<div align="center" id="screenshots">

<img src="https://frikimusic.org/assets/img/screen-home.webp" alt="Home" width="30%">
<img src="https://frikimusic.org/assets/img/screen-player.webp" alt="Player" width="30%">
<img src="https://frikimusic.org/assets/img/screen-lyrics.webp" alt="Lyrics" width="30%">
<img src="https://frikimusic.org/assets/img/screen-search.webp" alt="Search" width="30%">
<img src="https://frikimusic.org/assets/img/screen-stats.webp" alt="Statistics" width="30%">
<img src="https://frikimusic.org/assets/img/screen-settings.webp" alt="Settings" width="30%">

</div>

---

## ✨ Features

<div id="features"></div>

<table>
<tr>
<td width="50%" valign="top">
<h3>Playback</h3>
<ul>
<li>YouTube Music and local files</li>
<li>Background playback</li>
<li>Offline downloads</li>
<li>Widget and always-on display</li>
<li>Optional AI DJ</li>
</ul>
</td>
<td width="50%" valign="top">
<h3>Audio</h3>
<ul>
<li>High-quality Rust engine</li>
<li>EBU R128 normalization</li>
<li>Crossfade</li>
<li>Silence trimming</li>
<li>Extra sources through addons</li>
</ul>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<h3>Lyrics</h3>
<ul>
<li>Synced lyrics</li>
<li>Translation under the original</li>
<li>Several sortable providers</li>
<li>Karaoke mode</li>
<li>Shareable cards</li>
</ul>
</td>
<td width="50%" valign="top">
<h3>Social and style</h3>
<ul>
<li>Rooms, profiles and messages</li>
<li>Discord Rich Presence</li>
<li>Spotify integration</li>
<li>Several player designs</li>
<li>Canvas, dynamic color and Liquid Glass</li>
</ul>
</td>
</tr>
</table>

---

## 🧩 Addons

You can build your own audio sources with an HTTPS server. Read the [addon developer guide](ADDONS.md) (in Spanish).

## 📥 Download

<div align="center" id="download">

[![APK](https://img.shields.io/badge/Download_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/jv8784815-ctrl/repositpory-for-apk-3wfqewfd32134/releases/latest)
[![Web](https://img.shields.io/badge/frikimusic.org-6366f1?style=for-the-badge)](https://frikimusic.org/en/)

Android 8.0 or later

</div>

---

## 🛠️ Build

You need **JDK 17** and **Android SDK 37**.

```bash
git clone https://github.com/jv8784815-ctrl/FrikiMusic.git
cd FrikiMusic
./gradlew assembleDebug -PFRIKI_SKIP_RUST=true
```

To include the Rust engine, install the NDK and `cargo-ndk`:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
./gradlew assembleDebug -PFRIKI_RUST_REQUIRED=true
```

If you fork the project, replace the Supabase values, `FRIKI_SHARE_HOST` and `FRIKIMUSIC_SPOTIFY_CLIENT_ID` in `gradle.properties` with your own.

## 🤝 Contributing

Fork the repository, create a branch, check that it builds and open a pull request.

---

## 💜 Acknowledgments

- [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor)
- [AndroidX Media3](https://github.com/androidx/media)
- [OkHttp](https://github.com/square/okhttp), [Ktor](https://github.com/ktorio/ktor), [Coil](https://github.com/coil-kt/coil) · [jsoup](https://github.com/jhy/jsoup)
- [LRCLIB](https://lrclib.net), [BetterLyrics](https://better-lyrics.boidu.dev), [SimpMusic](https://github.com/maxrave-dev/SimpMusic) for lyrics

---

## ⚖️ Legal notice and license

FrikiMusic is an independent client. It is not affiliated with Google, YouTube, Spotify, Apple or Discord. Support artists through official channels.

The code is licensed under [GPL-3.0](LICENSE). Forks must not present themselves as official FrikiMusic releases.

---

<div align="center">

<img src="https://frikimusic.org/assets/img/hero-devices-v5.webp" alt="FrikiMusic" width="500">

<p><b>If you enjoy FrikiMusic, give us a ⭐</b></p>

Made with ♥ by <a href="https://github.com/jv8784815-ctrl"><b>Josexo</b></a>

</div>
