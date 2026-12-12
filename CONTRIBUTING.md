# Cómo contribuir

¡Gracias por sumar! Lo más útil:

- **Tu TV en `examples/`.** Una carpeta con el modelo (por ejemplo `examples/marca-modelo/debloat.txt`) con la lista de paquetes que desactivaste, agrupados y comentados: qué es cada uno y por qué se puede desactivar. Seguí el formato de [xiaomi-mi-tv-stick](examples/xiaomi-mi-tv-stick/debloat.txt) y agregá la fila en [examples/README.md](examples/README.md).
- **Colecciones para la galería.** Ideas de colecciones o búsquedas que den buenos resultados en `tools/gallery/colecciones.json`.
- **Traducciones** de `launcher/app/src/main/res/values*/strings.xml`.
- **Correcciones** con una descripción del equipo donde lo probaste.

## Antes de mandar un cambio

- Probalo en un TV real si toca el launcher o los scripts, y contá en qué equipo y versión de Android.
- Compilá sin errores: `cd launcher && ./gradlew assembleDebug lint` (`gradlew.bat` en Windows).
- **Nada personal en el repo:** sin IPs, seriales, `android_id`, nombres de red, claves ADB (`tools/adbkey/`), volcados de `backup/` ni imágenes de la galería (`galeria/`). El `.gitignore` ya los excluye; revisá igual con `git status` antes de hacer commit.
- Las listas de `examples/` solo deben **desactivar** paquetes (`pm disable-user`), nunca desinstalar, y no incluir Play Store, servicios de Google, Ajustes, teclado, Bluetooth/control ni servicios de imagen del fabricante.
- Si agregás fuentes de imágenes a `tools/gallery/`, que sean de licencia libre (dominio público, CC0, CC BY, CC BY-SA) y que se guarde autor y licencia.

Al contribuir aceptás que tu aporte se publique bajo la licencia [MIT](LICENSE) del proyecto.
