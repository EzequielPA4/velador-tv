# Instalá Ambient TV con Claude

Abrí esta carpeta en **[Claude Code](https://claude.com/claude-code)** (app de escritorio de Claude o terminal), completá lo que está entre `< >` y pegale el texto de abajo. Claude va a trabajar sobre tu TV real, así que te va a explicar cada paso y pedirte el visto bueno antes de cambiar algo.

Antes de empezar:
- En el TV, activá **Opciones para desarrolladores** (Ajustes → Preferencias del dispositivo → Información → tocá **Compilación** 7 veces) y la **Depuración USB / ADB por red**.
- Anotá la IP del TV (Ajustes → Red) y tené el control a mano: el TV te va a pedir autorizar la conexión.

> Ambient TV no está afiliado a Anthropic. Podés hacer todo a mano siguiendo el [README](README.md).

---

Quiero instalar **Ambient TV** en mi TV con Android TV / Google TV.

- Modelo de TV: `<MODELO>`
- IP del TV: `<IP>`
- Ciudad para el clima: `<CIUDAD, PAÍS>`
- Apps que uso más: `<por ejemplo: YouTube, Netflix, Spotify>`
- Temas para el salvapantallas: `<por ejemplo: arte, paisajes de mi país, espacio, montañas>`

Trabajá en esta carpeta; no clones otra copia ni armes otra app. Primero leé README.md, los scripts de `tools/`, `tools/gallery/` y `launcher/app/src/main/res/values/config.xml`, y la lista de `examples/` más parecida a mi modelo.

**Reglas**
- Explicame cada cambio en el TV antes de hacerlo y esperá mi confirmación.
- Nada de factory reset, root, desbloquear el bootloader, ROMs ni tocar particiones.
- Desactivá con `pm disable-user --user 0`; no desinstales apps del sistema.
- No toques Play Store, servicios de Google (GMS/GSF), Ajustes, SystemUI, el teclado, Bluetooth/control remoto, WebView ni los servicios del fabricante que manejan la imagen o el Wi-Fi. Si no sabés qué hace un paquete, preguntame o dejalo como está.
- Cambios de a poco: después de cada tanda, reiniciá el TV y verificá que todo siga andando.
- Llevá un registro (un archivo .md en `backup/`) con cada cambio, cómo deshacerlo y el resultado.

**Pasos**
1. Conectate con `tools/tv.py` (ver README), identificá el equipo (`--probe`), la RAM y qué corre en segundo plano. Guardá el estado original en `backup/` (paquetes, desactivadas, launcher de inicio, settings).
2. Mostrame qué ocupa memoria y qué apps de fábrica, publicidad o rastreo hay. Proponé qué desactivar, en tandas chicas, con el motivo de cada una.
3. Configurá `config.xml`: mi ciudad (coordenadas), mis apps y las de streaming que tenga. Compilá e instalá el launcher; elegilo como inicio y recién cuando yo confirme que anda bien, desactivá el launcher de fábrica.
4. Armá mi galería: adaptá `tools/gallery/colecciones.json` a mis temas, descargala con `galeria.py`, mostrame algunas muestras, copiala al TV y activá el salvapantallas **Ambient TV · Galería**.
5. Si quiero, configurá un DNS privado que bloquee publicidad (AdGuard) y verificá que la red quede validada.
6. Al final: resumen de lo hecho y cómo deshacerlo, y recordame **apagar la depuración ADB**.

No hagas commits ni subas nada a Internet sin que te lo pida.
