<div align="center">

<img src="https://frikimusic.org/assets/img/logo.png" width="140" height="140" alt="FrikiMusic">

<h1>FrikiMusic</h1>

<p>
<a href="README.md"><img src="https://img.shields.io/badge/🇪🇨%20Español-6366f1?style=for-the-badge&labelColor=1e1e2e" alt="Español"></a>
<a href="README_EN.md"><img src="https://img.shields.io/badge/🇺🇸%20English-6366f1?style=for-the-badge&labelColor=1e1e2e" alt="English"></a>
</p>

<p><strong>Tu música, con letra y a tu manera.</strong><br><em>Reproductor gratuito para Android, sin anuncios y con muchas formas de personalizarlo.</em></p>

<p>
<a href="https://frikimusic.org"><b>Sitio oficial</b></a> •
<a href="#features"><b>Funciones</b></a> •
<a href="#download"><b>Descargar</b></a> •
<a href="#screenshots"><b>Capturas</b></a> •
<a href="ADDONS.md"><b>Addons</b></a> •
<a href="https://github.com/jv8784815-ctrl/FrikiMusic/issues"><b>Soporte</b></a>
</p>

<img src="https://img.shields.io/github/v/release/jv8784815-ctrl/repositpory-for-apk-3wfqewfd32134?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Version">
<img src="https://img.shields.io/github/downloads/jv8784815-ctrl/repositpory-for-apk-3wfqewfd32134/total?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Downloads">
<img src="https://img.shields.io/github/stars/jv8784815-ctrl/FrikiMusic?style=for-the-badge&color=6366f1&labelColor=1e1e2e&logo=github" alt="Stars">
<img src="https://img.shields.io/badge/license-GPL--3.0-6366f1?style=for-the-badge&labelColor=1e1e2e" alt="GPL-3.0">
<a href="https://ko-fi.com/josexo67"><img src="https://img.shields.io/badge/Ko--fi-FF5E5B?style=for-the-badge&logo=kofi&logoColor=white" alt="Ko-fi"></a>

</div>

<hr>

> [!CAUTION]
> **Descarga FrikiMusic solo desde [frikimusic.org](https://frikimusic.org) o desde sus lanzamientos oficiales en GitHub.** No respondemos por APK compartidos en otros sitios.

**FrikiMusic** es un reproductor hecho en Kotlin y Jetpack Compose, con un motor de audio propio en Rust, creado por un desarrollador independiente.

> [!IMPORTANT]
> Si YouTube Music no está disponible en tu país, es posible que necesites una VPN.

---

## 📸 Capturas

<div align="center" id="screenshots">

<img src="https://frikimusic.org/assets/img/screen-home.webp" alt="Inicio" width="30%">
<img src="https://frikimusic.org/assets/img/screen-player.webp" alt="Reproductor" width="30%">
<img src="https://frikimusic.org/assets/img/screen-lyrics.webp" alt="Letras" width="30%">
<img src="https://frikimusic.org/assets/img/screen-search.webp" alt="Búsqueda" width="30%">
<img src="https://frikimusic.org/assets/img/screen-stats.webp" alt="Estadísticas" width="30%">
<img src="https://frikimusic.org/assets/img/screen-settings.webp" alt="Ajustes" width="30%">

</div>

---

## ✨ Funciones

<div id="features"></div>

<table>
<tr>
<td width="50%" valign="top">
<h3>Reproducción</h3>
<ul>
<li>YouTube Music y archivos locales</li>
<li>Reproducción en segundo plano</li>
<li>Descargas sin conexión</li>
<li>Widget y pantalla siempre activa</li>
<li>DJ con IA opcional</li>
</ul>
</td>
<td width="50%" valign="top">
<h3>Audio</h3>
<ul>
<li>Motor de alta calidad en Rust</li>
<li>Normalización EBU R128</li>
<li>Mezcla entre canciones</li>
<li>Recorte de silencios</li>
<li>Fuentes extra con addons</li>
</ul>
</td>
</tr>
<tr>
<td width="50%" valign="top">
<h3>Letras</h3>
<ul>
<li>Letras sincronizadas</li>
<li>Traducción bajo la original</li>
<li>Varios proveedores ordenables</li>
<li>Modo karaoke</li>
<li>Tarjetas para compartir</li>
</ul>
</td>
<td width="50%" valign="top">
<h3>Social y estilo</h3>
<ul>
<li>Modo Sala, perfiles y mensajes</li>
<li>Discord Rich Presence</li>
<li>Integración con Spotify</li>
<li>Varios diseños de reproductor</li>
<li>Canvas, colores dinámicos y Liquid Glass</li>
</ul>
</td>
</tr>
</table>

---

## 🧩 Addons

Puedes crear tus propias fuentes de audio con un servidor HTTPS. Lee la [guía para desarrolladores de addons](ADDONS.md).

## 📥 Descargar

<div align="center" id="download">

[![APK](https://img.shields.io/badge/Descargar_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/jv8784815-ctrl/repositpory-for-apk-3wfqewfd32134/releases/latest)
[![Web](https://img.shields.io/badge/frikimusic.org-6366f1?style=for-the-badge)](https://frikimusic.org)

Android 8.0 o superior

</div>

---

## 🛠️ Compilar

Necesitas **JDK 17** y el **Android SDK 37**.

```bash
git clone https://github.com/jv8784815-ctrl/FrikiMusic.git
cd FrikiMusic
./gradlew assembleDebug -PFRIKI_SKIP_RUST=true
```

Para incluir el motor en Rust, instala el NDK y `cargo-ndk`:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
./gradlew assembleDebug -PFRIKI_RUST_REQUIRED=true
```

Si haces un fork, cambia en `gradle.properties` los valores de Supabase, `FRIKI_SHARE_HOST` y `FRIKIMUSIC_SPOTIFY_CLIENT_ID` por los tuyos.

## 🤝 Contribuir

Haz un fork, crea una rama, comprueba que compile y abre un pull request.

---

## 💜 Agradecimientos

- [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor)
- [AndroidX Media3](https://github.com/androidx/media)
- [OkHttp](https://github.com/square/okhttp), [Ktor](https://github.com/ktorio/ktor), [Coil](https://github.com/coil-kt/coil) · [jsoup](https://github.com/jhy/jsoup)
- [LRCLIB](https://lrclib.net), [BetterLyrics](https://better-lyrics.boidu.dev), [SimpMusic](https://github.com/maxrave-dev/SimpMusic) para las letras

---

## ⚖️ Aviso legal y licencia

FrikiMusic es un cliente independiente. No está afiliado a Google, YouTube, Spotify, Apple ni Discord. Apoya a los artistas usando los canales oficiales.

El código se distribuye bajo la [GPL-3.0](LICENSE). Los forks no deben presentarse como versiones oficiales de FrikiMusic.

---

<div align="center">

<img src="https://frikimusic.org/assets/img/hero-devices-v5.webp" alt="FrikiMusic" width="500">

<p><b>Si te gusta FrikiMusic, regálanos una ⭐</b></p>

Hecho con ♥ por <a href="https://github.com/jv8784815-ctrl"><b>Josexo</b></a>

</div>
