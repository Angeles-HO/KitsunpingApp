# KitsunpingApp

[English](README.md) · **Español**

App de Android para [Kitsunping](https://github.com/Angeles-HO/kitsunping), un módulo root que ajusta la red del teléfono. La app es el panel de control: eliges qué vas a hacer y el módulo se encarga del resto. Gratuita y sin fines de lucro.

| Inicio | Apps | Router | Ajustes |
|---|---|---|---|
| ![Inicio](docs/screenshots/es/home.png) | ![Apps](docs/screenshots/es/apps.png) | ![Router](docs/screenshots/es/router.png) | ![Ajustes](docs/screenshots/es/settings.png) |

## Qué puedes hacer

- **Modos de un toque:** automático, estable (llamadas), velocidad (descargas y video) y juegos (menos ping, descargas más lentas).
- **Un modo por app:** eliges una app y el modo que se aplica mientras está abierta.
- **DNS:** mide cuál responde más rápido. No cambia nada si no lo eliges.
- **Prueba de velocidad:** ping, jitter, descarga y subida.
- **Router (opcional):** vincula un router OpenWrt con el agente de Kitsunping y analiza los canales Wi-Fi.
- Español e inglés, temas claros y oscuros.

## Requisitos

- Android 7.0 o superior.
- Root (Magisk) con el [módulo Kitsunping](https://github.com/Angeles-HO/kitsunping/releases) instalado. La app pide acceso root.
- El modo *Automático* necesita un módulo posterior a la 7.0.3.

## Instalación

1. Instala el módulo y reinicia.
2. Descarga el APK desde [Releases](https://github.com/Angeles-HO/KitsunpingApp/releases) y ábrelo.
3. Concede el acceso root cuando lo pida.

## Actualizaciones

A partir de la versión siguiente a la 2.2.0, la app consulta a GitHub la última release, como mucho dos veces al día, y ofrece **Actualizar ahora** o **Más tarde**. "Actualizar ahora" descarga el APK y abre el instalador de Android; puede que Android te pida permitir instalaciones desde esta app, y solo acepta un APK firmado con la misma clave. La búsqueda se puede apagar en *Ajustes → Aplicación*.

## Conexiones de red y permisos

| Cuándo | Con quién se conecta |
|---|---|
| Busca actualizaciones (se puede apagar) | GitHub |
| Haces una prueba de velocidad | lista de servidores de speedtest.net, el servidor elegido y speed.cloudflare.com |
| Tocas *Medir DNS* | el DNS de tu operadora, Cloudflare, Google y Quad9 |
| Hay un router vinculado | tu router, en la red local |

Permisos: estado de red e internet, cámara (solo el QR de vinculación), notificaciones e instalar paquetes (solo actualizaciones).

## Compilar

Requiere JDK 17 y el SDK de Android (API 35).

```sh
./gradlew assembleDebug testDebugUnitTest
```
