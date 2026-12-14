# Crear addons para FrikiMusic

Un addon es un servidor HTTPS propio que entrega a FrikiMusic una fuente de audio para la canción que se va a reproducir. Responde JSON y no se instala código en el teléfono.

El usuario lo agrega en **Ajustes → Addons** pegando la URL base o la de `manifest.json`.

Publica solo audio que tengas derecho a distribuir.

## Endpoints

| Ruta | Obligatoria | Uso |
|---|---|---|
| `GET {base}/manifest.json` | Sí | Describe el addon |
| `GET {base}/search` | Sí | Busca la canción |
| `GET {base}/stream/{id}` | Solo si `search` no devuelve la URL | Entrega la URL del audio |

Reglas generales:

- Todo debe ser HTTPS, incluidas las redirecciones y las URL de audio.
- La URL base no puede llevar usuario, contraseña ni `#fragmento`.
- Cada respuesta debe ser un objeto JSON de menos de 1 MB.
- No hay autenticación. Si el servidor responde con `WWW-Authenticate: FrikiMusic`, la app lo rechaza.

## manifest.json

```json
{
  "id": "com.ejemplo.miaddon",
  "name": "Mi addon",
  "version": "1.0.0",
  "category": "music-source",
  "resources": ["search", "stream"],
  "allowDownloads": true,
  "settings": [
    {
      "key": "quality",
      "options": [
        { "label": "Sin pérdida", "value": "LOSSLESS" },
        { "label": "Alta", "value": "HIGH" }
      ]
    },
    { "key": "region", "default": "ec" }
  ]
}
```

| Campo | Obligatorio | Detalle |
|---|---|---|
| `id` | Sí | Único y estable. Usa letras, números, `.`, `_` o `-`. Agregar otro con el mismo `id` actualiza el anterior. |
| `name` | Sí | Nombre visible. |
| `version` | No | Texto libre. |
| `category` | No | Si la incluyes, debe ser `music-source`. |
| `resources` | No | Si la incluyes y no está vacía, debe contener `search`. |
| `allowDownloads` | No | Por defecto `true`. Con `false`, el addon no se usa para descargas. |
| `settings` | No | Parámetros que la app enviará en cada consulta. |
| `frikimusicAuth` | No | Debe omitirse o ser `false`. |

Sobre `settings`:

- `quality`: sus `options` se muestran al usuario. La primera queda seleccionada por defecto.
- Cualquier otra clave: la app envía su `default` tal cual. El usuario no puede cambiarla.

## Búsqueda

```
GET {base}/search?q=Título%20Artista&quality=LOSSLESS&region=ec
```

`quality` es la opción elegida por el usuario. Si tu addon no define opciones, llega `LOW`, `HIGH` o `LOSSLESS` según los ajustes de la app.

```json
{
  "tracks": [
    {
      "id": "abc123",
      "title": "Nombre de la canción",
      "artist": "Nombre del artista",
      "duration": 214,
      "streamUrl": "https://cdn.ejemplo.com/abc123.flac",
      "codec": "flac",
      "bitrate": 900
    }
  ]
}
```

La lista puede llamarse `tracks` o `results`. Si no encuentras nada, responde `200` con `"tracks": []`. No uses `404`, porque cuenta como fallo del addon.

| Campo | Detalle |
|---|---|
| `title` | Obligatorio. |
| `artist` | Muy recomendado. |
| `duration` o `durationSeconds` | En segundos. Un valor mayor que 10000 se lee como milisegundos. |
| `streamUrl`, `streamURL` o `url` | URL directa del audio. |
| `id` | Obligatorio si no envías la URL directa. |
| `codec`, `container`, `format`, `audioQuality` | Sirven para reconocer `flac`, `alac`, `m4a`, `mp4`, `aac`, `wav`, `aiff`, `opus`, `ogg` o `mp3`. |
| `bitrate`, `bitrateKbps`, `bitRate` o `kbps` | Calidad en kbps (o en bps si supera 10000). |
| `manifest` | `hls` o `dash` para streaming adaptativo. No sirve para descargas. |
| `encrypted` | Si es `true`, se descarta. No se admite DRM. |

## Stream

Solo se llama si el resultado elegido no trae URL.

```
GET {base}/stream/abc123?quality=LOSSLESS&region=ec
```

```json
{
  "url": "https://cdn.ejemplo.com/abc123.flac",
  "codec": "flac",
  "bitrate": 900
}
```

Acepta los mismos campos de audio que la búsqueda.

## Cómo se elige una canción

Para que tu resultado no se descarte:

1. **Versión:** `live`, `remix`, `acoustic`, `instrumental`, `karaoke`, `cover`, `sped up`, `slowed`, `reverb`, `nightcore`, `demo` y `8d` deben coincidir con la canción original. La app los busca entre paréntesis, entre corchetes o después de ` - `.
2. **Título:** debe ser al menos 72 % similar, o contener el original (o estar contenido en él).
3. **Artista:** debe coincidir en buena parte. Si lo omites, no se compara.
4. **Duración:** se tolera una diferencia del 8 %, con un mínimo de 5 y un máximo de 12 segundos.

No se distinguen mayúsculas ni tildes.

## Cuándo se usa tu audio

- Si hay varios addons activos, se consultan a la vez y gana el primero con un resultado válido.
- Con calidad baja o en descargas, la app espera al addon antes de recurrir a YouTube.
- Con calidades más altas, espera 1,5 segundos. Si no llega, empieza con YouTube y después puede cambiar a tu audio.
- Para ese cambio, tu audio debe ser sin pérdida, mejorar en al menos 96 kbps o no declarar bitrate. La duración no puede diferir más de 3 segundos.
- Las URL de audio deben aceptar peticiones `Range` y responder `200` o `206`, con un `Content-Type` que no sea texto ni JSON.
- Las transmisiones en vivo no consultan addons.

## Tiempos y caché

| Concepto | Valor |
|---|---|
| Límite de `search` y `stream` | 10 s de lectura, 12 s en total |
| Límite de `manifest.json` | 75 s en total |
| Caché de una URL encontrada | 3 minutos |
| Caché de "sin resultados" | 10 minutos |
| Pausa tras un error | 30 s, se duplica hasta 10 minutos |

Si tus URL caducan, deben durar bastante más de 3 minutos.

## Ejemplo mínimo

`server.js`, para Node sin dependencias:

```js
const http = require("http");

const songs = [
  {
    id: "1",
    title: "Mi cancion",
    artist: "Mi banda",
    duration: 180,
    streamUrl: "https://cdn.ejemplo.com/mi-cancion.mp3",
    codec: "mp3",
    bitrate: 320,
  },
];

const manifest = {
  id: "com.ejemplo.miaddon",
  name: "Mi addon",
  version: "1.0.0",
  category: "music-source",
  resources: ["search"],
};

http
  .createServer((req, res) => {
    const url = new URL(req.url, "http://localhost");
    const send = (status, body) => {
      res.writeHead(status, { "Content-Type": "application/json" });
      res.end(JSON.stringify(body));
    };
    if (url.pathname === "/manifest.json") return send(200, manifest);
    if (url.pathname === "/search") {
      const q = (url.searchParams.get("q") || "").toLowerCase();
      return send(200, {
        tracks: songs.filter((s) => q.includes(s.title.toLowerCase())),
      });
    }
    send(404, { error: "not found" });
  })
  .listen(process.env.PORT || 3000);
```

Ejecútalo detrás de un proxy o un servicio que le ponga HTTPS.

## Si algo falla

- **No se puede agregar:** abre `manifest.json` en el navegador y comprueba que sea JSON válido, con `id` y `name`.
- **Se agrega pero no suena:** revisa título, artista, duración y que la URL de audio sea HTTPS.
- **Dejó de consultarse:** puede estar en pausa por errores, o la canción quedó guardada como "sin resultados".
