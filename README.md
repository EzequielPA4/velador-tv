<div align="center">

# Ambient TV

### Una pantalla de inicio tranquila para Android TV

Tus apps, el clima, el Sol y la Luna, y un salvapantallas de arte y fotografía que vos elegís.<br>
Sin publicidad, sin recomendaciones, sin rastreo.

[![Plataforma](https://img.shields.io/badge/Plataforma-Android_TV_%2F_Google_TV-3DDC84?style=flat-square)](#equipos-compatibles)
[![SDK mínimo](https://img.shields.io/badge/SDK_m%C3%ADnimo-26-CC785C?style=flat-square)](launcher/app/build.gradle)
[![Java](https://img.shields.io/badge/Java-17-555555?style=flat-square)](launcher/app/build.gradle)
[![Licencia](https://img.shields.io/badge/Licencia-MIT-blue?style=flat-square)](LICENSE)

![Pantalla de inicio de Ambient TV](docs/inicio.jpg)

**Hecho y configurado con [Claude](https://claude.ai) en un Xiaomi Mi TV Stick de 1 GB.**<br>
Vos podés hacer lo mismo con tu TV: [instalalo con Claude](#instalalo-con-claude) o [a mano](#instalación-manual).

</div>

---

## Qué tiene

| | |
|---|---|
| **Inicio limpio** | Fondo oscuro, tus apps en mosaicos con un color propio para cada una (aunque los logos se parezcan), hora, fecha y saludo. |
| **Clima completo** | Temperatura, cielo, viento con dirección, humedad, sensación térmica, visibilidad, índice UV, presión, punto de rocío y lluvia, de [Open-Meteo](https://open-meteo.com) (gratis, sin cuenta ni clave). |
| **Sol y Luna** | Arco del Sol con amanecer, puesta y horas de luz. Fase lunar dibujada, % iluminado, próxima luna llena y salida/puesta de la Luna, **calculadas en el propio TV** (fórmulas de Meeus, sin Internet), respetando el hemisferio. |
| **Ordená las apps con el control** | Botón ⇅, mantener OK o el botón Menú: movés cada app con las flechas y el orden queda guardado. |
| **Salvapantallas Galería** | Tus imágenes a pantalla completa con fundido y zoom lento, título, autor y licencia, hora y clima. **Alterna colecciones** (una de arte, una de paisajes, una del espacio...) y **no repite** hasta mostrar todas; si apagás el TV, sigue donde quedó. |
| **Streaming bajo control** | Un botón muestra si Netflix, Prime Video u otras están activas o pausadas y te lleva a activarlas o pausarlas (pausadas no arrancan solas ni ocupan memoria). |
| **Liviano** | ~20 MB de RAM. La única conexión a Internet es la del clima. |
| **Limpieza del sistema** | Herramientas para desactivar (no desinstalar) apps de fábrica que no usás, con listas comentadas por modelo y restauración. |

## Capturas

| Ordenar apps desde el control | Botón Streaming |
|:---:|:---:|
| ![Moviendo una app con las flechas](docs/mover-apps.jpg) | ![Menú de apps de streaming](docs/streaming.jpg) |

**Salvapantallas Galería**: pasa una imagen de cada colección por vez (arte, Argentina, espacio...) y muestra título, autor y licencia, con la hora y el clima.

![Salvapantallas mostrando una foto de Cachi con su crédito](docs/galeria-argentina.jpg)

**Colecciones de ejemplo** (6 imágenes de cada una, de la galería del autor):

| Arte | Argentina | Espacio |
|:---:|:---:|:---:|
| ![Arte](docs/colecciones/arte.jpg) | ![Argentina](docs/colecciones/argentina.jpg) | ![Espacio](docs/colecciones/espacio.jpg) |
| **Naturaleza** | **Aviación** | **Ciudades de noche** |
| ![Naturaleza](docs/colecciones/naturaleza.jpg) | ![Aviación](docs/colecciones/aviacion.jpg) | ![Ciudades de noche](docs/colecciones/ciudades.jpg) |
| **Mundo submarino** | **Arquitectura** | **Ciencia** |
| ![Mundo submarino](docs/colecciones/submarino.jpg) | ![Arquitectura](docs/colecciones/arquitectura.jpg) | ![Ciencia](docs/colecciones/ciencia.jpg) |

Autores y licencias de cada imagen: [docs/CREDITOS.md](docs/CREDITOS.md). Pinturas del Cleveland Museum of Art (CC0), fotos de la NASA (dominio público) y de Wikimedia Commons (CC BY / CC BY-SA).

> El repositorio **no incluye imágenes**: cada uno arma su galería con sus temas favoritos (ver [Tu galería](#tu-galería)).

---

## Instalalo con Claude

Este proyecto se hizo conversando con Claude: diagnosticar el TV, desactivar lo que sobraba, diseñar el launcher, armar la galería y probar todo en el equipo real. Podés repetir el proceso en el tuyo.

1. En el TV, activá las **Opciones para desarrolladores** (Ajustes → Preferencias del dispositivo → Información → tocá **Compilación** 7 veces) y dentro de ellas la **Depuración USB / ADB por red**.
2. Anotá la IP del TV (Ajustes → Red).
3. Descargá este repositorio y abrí la carpeta con **[Claude Code](https://claude.com/claude-code)** (en la app de escritorio de Claude o en la terminal).
4. Pegale el texto de **[PROMPT.md](PROMPT.md)** completando tu modelo de TV, la IP y tu ciudad.

Claude revisa tu equipo, te pregunta qué apps usás, te explica cada cambio antes de hacerlo, compila e instala el launcher, arma tu galería y deja anotado cómo deshacer cada paso.

> Ambient TV no está afiliado a Anthropic ni avalado por ella. Claude es opcional: todo se puede hacer a mano con las instrucciones de abajo.

---

## Equipos compatibles

Necesita **Android 8.0 (API 26) o superior** en Android TV o Google TV, con depuración ADB por red y posibilidad de cambiar la pantalla de inicio. Probado en:

| Equipo | Sistema | Lista de limpieza |
|---|---|---|
| **Xiaomi Mi TV Stick** · MiTV-AESP0 (aquaman) | Android TV 9 | [Ver](examples/xiaomi-mi-tv-stick/debloat.txt) |
| Xiaomi Mi TV 4A · MiTV-MOOQ1 | Android TV 10 | [Ver](examples/xiaomi-mi-tv-4a/debloat.txt) |
| Xiaomi MiTV-AXSO0 · dangal | Android TV 9 | [Ver](examples/xiaomi-mitv-axso0/debloat.txt) |
| TCL 55" G10 · 2023 | Google TV 12 | [Ver](examples/tcl-g10-google-tv/debloat.txt) |
| SANYO ATV R2 | Android TV 9 | [Ver](examples/sanyo-atv-r2/debloat.txt) |
| OnePlus TV D00 | Google TV 14 | [Ver](examples/oneplus-tv-dubai/debloat.txt) |

Las listas de los demás equipos vienen del proyecto original. **No sirve** para LG webOS, Samsung Tizen ni Amazon Fire TV.

## Requisitos

| | |
|---|---|
| TV | Android TV / Google TV con depuración ADB por red (puerto 5555). |
| Computadora | Windows (PowerShell) o macOS/Linux (Bash), en la misma red que el TV. |
| Python 3 | Para las herramientas: `pip install -r tools/requirements.txt` (cliente ADB propio, no hace falta `adb`). |
| Java 17 + Android SDK 34 | Para compilar. [Android Studio](https://developer.android.com/studio) trae ambos. |
| Android Platform Tools (`adb`) | Solo para copiar la galería al TV. |

No hace falta root ni desbloquear nada.

---

## Instalación manual

Reemplazá `192.168.1.50` por la IP de tu TV. Todos los comandos se corren desde la carpeta del proyecto.

### 1. Conectarse al TV

```powershell
# Windows (PowerShell)
python -m venv tools/venv
./tools/venv/Scripts/python.exe -m pip install -r tools/requirements.txt
$env:TV_HOST = '192.168.1.50'
./tools/venv/Scripts/python.exe -I tools/tv.py --probe
```

```bash
# macOS / Linux
python3 -m venv tools/venv
tools/venv/bin/python -m pip install -r tools/requirements.txt
export TV_HOST=192.168.1.50
tools/venv/bin/python -I tools/tv.py --probe
```

Aceptá el permiso de depuración que aparece en el TV. La clave se guarda en `tools/adbkey/` (ignorada por git: no la compartas).

### 2. Guardar el estado original

Antes de cambiar nada, guardá qué apps tenés y cuál es el launcher de fábrica:

```powershell
New-Item -ItemType Directory -Force backup | Out-Null
$py = './tools/venv/Scripts/python.exe'
& $py -I tools/tv.py 'pm list packages' > backup/paquetes.txt
& $py -I tools/tv.py 'pm list packages -d' > backup/desactivadas-antes.txt
& $py -I tools/tv.py 'settings list secure' > backup/settings-secure.txt
& $py -I tools/tv.py 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' > backup/inicio-antes.txt
```

(En Bash, usá `tools/venv/bin/python` en lugar de `./tools/venv/Scripts/python.exe`.) La carpeta `backup/` está ignorada por git.

### 3. Configurar

Editá [`launcher/app/src/main/res/values/config.xml`](launcher/app/src/main/res/values/config.xml):

| Opción | Qué hace |
|---|---|
| `weather_city`, `weather_latitude`, `weather_longitude` | Tu ciudad y sus coordenadas, para el clima y la Luna. Latitud negativa = hemisferio sur. |
| `dock_apps` | Apps que van primero, en orden (después las reordenás desde el control). |
| `hidden_apps` | Apps que no se muestran (no las desactiva). |
| `streaming_apps` | Apps del botón Streaming. |
| `live_tv_package` | App de TV en vivo, si tu equipo tiene sintonizador. Vacío = sin botón. |
| `columns` | Mosaicos por fila (5 por defecto). |

Para ver los paquetes instalados: `tools/tv.py 'pm list packages'`.

### 4. Compilar e instalar

El script compila, instala, elige Ambient TV como inicio y desactiva el launcher de fábrica (solo si la instalación salió bien):

```powershell
powershell -ExecutionPolicy Bypass -File launcher/build-and-install.ps1 -TvHost 192.168.1.50 -StockLauncher com.google.android.tvlauncher
```

```bash
TV_HOST=192.168.1.50 STOCK_LAUNCHER=com.google.android.tvlauncher bash launcher/build-and-install.sh
```

Usá como `StockLauncher` el paquete que quedó en `backup/inicio-antes.txt` (en Google TV suele ser `com.google.android.apps.tv.launcherx`). Apretá Inicio en el control y listo.

### 5. Activar el salvapantallas Galería

Elegí **Ambient TV · Galería** en Ajustes → Salvapantallas, o:

```powershell
./tools/venv/Scripts/python.exe -I tools/tv.py 'settings put secure screensaver_components io.github.ezequielpa4.ambienttv/.ArtDream'
./tools/venv/Scripts/python.exe -I tools/tv.py 'settings put secure screensaver_enabled 1'
```

Sin imágenes, la Galería muestra un aviso con la hora y el clima. También está **Ambient TV · Reloj**, un salvapantallas que muestra solo la hora.

---

## Tu galería

Las imágenes se eligen por **colecciones** en [`tools/gallery/colecciones.json`](tools/gallery/colecciones.json). Vienen de ejemplo las 10 que usa el autor (arte, Argentina, espacio, informática, naturaleza, aviación, ciudades, submarino, arquitectura, ciencia). Cambiá las búsquedas, borrá las que no te interesen o agregá las tuyas:

```json
"montaña": {
  "max": 80,
  "commons": ["Dolomites", "Patagonia", "Himalaya", "alpine lake"],
  "requiere": "mount|peak|lake|glacier|cerro|lago"
}
```

- `commons`: búsquedas en Wikimedia Commons (solo **fotos destacadas o de calidad** con licencia libre).
- `nasa`: NASA Image Library (dominio público). `cleveland`: pinturas CC0 del Cleveland Museum of Art.
- `requiere` (opcional): texto que debe aparecer en el título, para descartar resultados fuera de tema.

```powershell
pip install -r tools/gallery/requirements.txt
python tools/gallery/galeria.py descargar              # todas las colecciones
python tools/gallery/galeria.py descargar arte espacio # solo algunas
python tools/gallery/galeria.py subir 192.168.1.50     # copia al TV (necesita adb)
```

Todo se adapta a 1920×1080 sin recortes feos: lo que no es 16:9 se muestra completo sobre un fondo desenfocado de la misma imagen. ~400 KB por imagen (800 imágenes ≈ 350 MB). La galería queda en `galeria/` (ignorada por git). Podés volver a correr `descargar` para completar colecciones: no repite lo que ya tenés.

**Licencias:** se aceptan solo imágenes de dominio público, CC0, CC BY y CC BY-SA (nunca "no comercial" ni "sin derivadas"). El salvapantallas muestra autor y licencia de cada una, como piden esas licencias. Las imágenes son de sus autores, no de este proyecto.

¿Querés las mismas colecciones en el orden de rotación? El orden está en `Gallery.ORDER` ([Gallery.java](launcher/app/src/main/java/io/github/ezequielpa4/ambienttv/Gallery.java)); las colecciones nuevas se agregan al final.

---

## Usarlo con el control

| Dónde | Tecla | Qué hace |
|---|---|---|
| Inicio | ◀ ▶ ▲ ▼ / OK | Moverse y abrir apps. ▼ muestra la grilla completa, ▲ vuelve. |
| Sobre una app | Mantener **OK** o **Menú ≡** | Modo mover: flechas para llevarla a otro lugar, OK para soltarla. |
| Arriba | **⇅** | Ordenar apps: elegís la app, OK, la movés, OK. |
| Arriba | **🖼** | Arranca el salvapantallas ya. |
| Arriba | **▶** | Streaming: estado de cada app y acceso a activarla/pausarla. |
| Arriba | Wi-Fi / Ajustes | Atajos a la red y a los ajustes del sistema. |

---

## Limpieza del sistema

Copiá la [lista de tu modelo](examples/README.md) (o la más parecida) a `backup/lista-revisada.txt`, **leela entera** y comentá con `#` todo lo que uses o no sepas qué es.

```powershell
# Windows: aplicar / deshacer
powershell -ExecutionPolicy Bypass -File tools/disable.ps1 -TvHost 192.168.1.50 -List backup/lista-revisada.txt
powershell -ExecutionPolicy Bypass -File tools/restore.ps1 -TvHost 192.168.1.50 -List backup/lista-revisada.txt -Stock com.google.android.tvlauncher
```

```bash
# macOS / Linux (con TV_HOST exportado)
bash tools/disable.sh backup/lista-revisada.txt
bash tools/restore.sh backup/lista-revisada.txt com.google.android.tvlauncher
```

Todo se **desactiva** con `pm disable-user` y se revierte con `pm enable`; no se desinstala nada. Nunca desactives Play Store, servicios de Google, Ajustes, el teclado, el Bluetooth/control remoto ni los servicios del fabricante que manejan la imagen.

**Publicidad en la red (opcional):** un DNS privado como AdGuard bloquea publicidad y rastreo de todo el TV, sin instalar nada. Ajustes → Red → DNS privado, o:

```powershell
./tools/venv/Scripts/python.exe -I tools/tv.py 'settings put global private_dns_specifier dns.adguard-dns.com'
./tools/venv/Scripts/python.exe -I tools/tv.py 'settings put global private_dns_mode hostname'
# Deshacer: settings put global private_dns_mode off
```

**Al terminar, apagá la depuración ADB** en las Opciones para desarrolladores: deja el TV abierto a cualquier equipo de tu red.

---

## Privacidad

- La única conexión a Internet de Ambient TV es la consulta del clima a `api.open-meteo.com` (cada 30 minutos como mucho), con las coordenadas que vos pusiste en `config.xml`.
- No usa cuentas, no tiene publicidad ni analíticas, no envía nada sobre lo que mirás.
- La Luna se calcula en el TV. La galería se lee de la memoria del TV.
- El permiso de ubicación solo sirve para mostrar el nombre de la red Wi-Fi (Android lo exige para eso).

## Cómo está hecho

```text
launcher/app/src/main/java/io/github/ezequielpa4/ambienttv/
  MainActivity.java   inicio, navegación con el control, clima, botones, modo mover
  AppAdapter.java     apps, orden guardado, colores distintos por app
  Weather.java        Open-Meteo (caché de 30 min)
  Astro.java          fase, salida y puesta de la Luna (Meeus, baja precisión)
  ArcView, MoonView   dibujo del arco del Sol y de la fase lunar
  ArtDream.java       salvapantallas Galería (rotación por colecciones, continúa tras apagar)
  Gallery.java        lectura de la galería y armado de la lista de reproducción
  Frost*, GlassView   paneles translúcidos y resaltado de foco
tools/                cliente ADB por red, limpieza y restauración
tools/gallery/        descarga y preparación de la galería
examples/             listas de limpieza por modelo
```

Java 17, `minSdk 26`, `compileSdk 34`, `targetSdk 29`. Sin dependencias de red ni librerías de terceros más allá de AndroidX RecyclerView y DynamicAnimation.

## Créditos y licencia

- Basado en **[Claude TV](https://github.com/MinTALI/claude-tv)** (Vishal), a su vez derivado de **[tv-vibehack](https://github.com/Gathin23/tv-vibehack)** de Gathin: el launcher base, la navegación, el cliente ADB y las listas de limpieza de otros modelos. Gracias.
- Ambient TV agrega el clima completo, el Sol y la Luna, el salvapantallas Galería, la herramienta de galería, el reordenamiento desde el control, el menú Streaming, el diseño nuevo y la configuración para el Xiaomi Mi TV Stick.
- Código bajo licencia **MIT** (ver [LICENSE](LICENSE)). Tipografías **Inter** y **Outfit** bajo SIL Open Font License 1.1 ([Inter](launcher/INTER-FONT-LICENSE-OFL.txt), [Outfit](launcher/FONT-LICENSE-OFL.txt)).
- Datos del clima: [Open-Meteo](https://open-meteo.com) (CC BY 4.0).
- Las imágenes de las capturas y de las colecciones de ejemplo pertenecen a sus autores; ver [docs/CREDITOS.md](docs/CREDITOS.md).
- No está afiliado a Anthropic, Google, Xiaomi ni a ninguna de las apps mencionadas; sus nombres y logos son de sus dueños.
