<div align="center">

<img src="https://frikimusic.org/assets/img/logo.png" alt="Logo de FrikiMusic" width="96" height="96">

# FrikiMusic

**Tu música, con letra y a tu manera.**

Código fuente de la app para Android.

[![Descargar](https://img.shields.io/badge/Descargar-APK-2f7bf5?style=for-the-badge)](https://frikimusic.org/#descargas)
[![Sitio web](https://img.shields.io/badge/Sitio_web-frikimusic.org-8A5CF6?style=for-the-badge)](https://frikimusic.org)
[![Addons](https://img.shields.io/badge/Crear-addons-555?style=for-the-badge)](ADDONS.md)

![Android](https://img.shields.io/badge/Android_8.0+-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Rust](https://img.shields.io/badge/Rust-000?style=flat-square&logo=rust&logoColor=white)
![Supabase](https://img.shields.io/badge/Supabase-3ECF8E?style=flat-square&logo=supabase&logoColor=white)
![GPL-3.0](https://img.shields.io/badge/Licencia-GPL--3.0-blue?style=flat-square)

<br>

<img src="https://frikimusic.org/assets/img/og-image-es.jpg" alt="FrikiMusic" width="100%">

</div>

---

## ✨ ¿Qué es FrikiMusic?

Un reproductor de música **gratuito** para **Android**, creado por **Josexo**, un desarrollador independiente. Está pensado para escuchar música con letra, sin anuncios y sin registro obligatorio.

| | |
| --- | --- |
| 🎤 **Letras sincronizadas y traducidas** | Línea a línea, con varios proveedores y modo karaoke. |
| 🎨 **Color dinámico** | La interfaz toma el color predominante de la carátula. |
| ⬇️ **Streaming y descargas** | Escucha en línea o sin conexión. |
| 🔁 **Tus playlists** | Inicio de sesión opcional con Spotify y YouTube Music. |
| 🧩 **Addons** | Añade tus propias fuentes de audio. |
| 💬 **Discord** | Muestra lo que estás escuchando. |

> También incluye gestos, estadísticas, Modo Sala, Canvas, widget y DJ con IA opcional.

## 📱 Capturas

<div align="center">
<table>
  <tr>
    <td align="center"><img src="https://frikimusic.org/assets/img/screen-home.webp" alt="Inicio" width="200"><br><sub>Inicio</sub></td>
    <td align="center"><img src="https://frikimusic.org/assets/img/screen-lyrics.webp" alt="Letras" width="200"><br><sub>Letras</sub></td>
    <td align="center"><img src="https://frikimusic.org/assets/img/screen-player.webp" alt="Reproductor" width="200"><br><sub>Reproductor</sub></td>
    <td align="center"><img src="https://frikimusic.org/assets/img/screen-stats.webp" alt="Estadísticas" width="200"><br><sub>Estadísticas</sub></td>
  </tr>
</table>

</div>

## 🛠️ Compilar

Necesitas **JDK 17** y el **Android SDK 37**.

```bash
git clone <URL-de-este-repositorio> FrikiMusic
cd FrikiMusic
./gradlew assembleDebug -PFRIKI_SKIP_RUST=true
```

En Windows usa `gradlew.bat`. El APK queda en `app/build/outputs/apk/debug/`.

Para incluir el motor de audio en Rust, instala también el NDK y `cargo-ndk`:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk
./gradlew assembleDebug -PFRIKI_RUST_REQUIRED=true
```

## ⚙️ Configuración

Si haces un fork, usa tus propios servicios en `gradle.properties`:

| Propiedad | Para qué sirve |
| --- | --- |
| `FRIKI_SUPABASE_URL` | Proyecto de Supabase para las funciones sociales |
| `FRIKI_SUPABASE_ANON_KEY` | Clave pública de ese proyecto |
| `FRIKI_SHARE_HOST` | Dominio de los enlaces compartidos |
| `FRIKIMUSIC_SPOTIFY_CLIENT_ID` | Client ID de Spotify (registra `frikimusic://spotify-callback`) |

## 📁 Estructura

| Carpeta | Contenido |
| --- | --- |
| `app/` | Aplicación Android |
| `ytengine/` | Cliente de YouTube Music |
| `frikiaudio/` | Motor de audio en Rust |
| `supabase/` | Base de datos y funciones |

## 🤝 Contribuir

Haz un fork, crea una rama, comprueba que compile y abre un pull request. Para errores o ideas, usa los [issues](../../issues).

## 🔗 Enlaces

- 🌐 Sitio y descargas: <https://frikimusic.org/#descargas>
- ▶️ Reproductor web: <https://frikimusic.org/reproductor/>
- ☕ Apoyar el proyecto: <https://ko-fi.com/josexo67>
- 🧑‍💻 Desarrollador: [jv8784815-ctrl](https://github.com/jv8784815-ctrl)

---

## 🇬🇧 English

**FrikiMusic** is a free music player for **Android**, made by **Josexo**, an independent developer. Synced and translated lyrics, dynamic color, streaming, offline downloads and addons. No ads and no mandatory account. This repository contains the source code of the Android app.

---

<div align="center">

Hecho con ♥ por **[Josexo](https://github.com/jv8784815-ctrl)**

FrikiMusic no es una aplicación oficial de Spotify, YouTube, Google, Discord ni de ninguna otra marca mencionada, y no está afiliada a ellas.

</div>
