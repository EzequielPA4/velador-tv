# Listas de limpieza por modelo

Listas de paquetes agrupadas y comentadas para desactivar en cada equipo. Son **puntos de partida para ese firmware**, no garantías: revisá cada línea y comentá con `#` lo que uses o no sepas qué es.

Instalá y probá Ambient TV **antes** de aplicar una lista que desactive el launcher de fábrica, y guardá el estado original (ver el [README](../README.md#2-guardar-el-estado-original)).

| Carpeta | Equipo | Sistema | Notas |
|---|---|---|---|
| [xiaomi-mi-tv-stick](xiaomi-mi-tv-stick/debloat.txt) | Xiaomi Mi TV Stick (MiTV-AESP0, aquaman) | Android TV 9 | PatchWall, telemetría Xiaomi, MiLink, Alphonso (cómo frenarlo), Netflix/Prime opcionales |
| [xiaomi-mi-tv-4a](xiaomi-mi-tv-4a/debloat.txt) | Xiaomi Mi TV 4A (MiTV-MOOQ1) | Android TV 10 | PatchWall, analíticas Mi, SmartShare, MiLink |
| [tcl-g10-google-tv](tcl-g10-google-tv/debloat.txt) | TCL 55" 4K Google TV, 2023 (G10) | Google TV 12 | TCL TV+, TCL Live, modo demo |
| [xiaomi-mitv-axso0](xiaomi-mitv-axso0/debloat.txt) | Xiaomi MiTV-AXSO0 (dangal) | Android TV 9 | PatchWall, analíticas Mi, MiLink |
| [sanyo-atv-r2](sanyo-atv-r2/debloat.txt) | SANYO ATV R2 (Realtek RTD285O) | Android TV 9 | S-Channels, E-SHOW demo, Vewd, OTA |
| [oneplus-tv-dubai](oneplus-tv-dubai/debloat.txt) | OnePlus TV (D00, Dubai) | Google TV 14 | HeyTap/OnePlus, OnePlus Connect |

Las listas que no son del Mi TV Stick vienen del proyecto original ([Claude TV](https://github.com/MinTALI/claude-tv) / [tv-vibehack](https://github.com/Gathin23/tv-vibehack)) y están comentadas en inglés.

Para sumar tu TV, mirá [CONTRIBUTING.md](../CONTRIBUTING.md). La forma más rápida de armar la lista es seguir [PROMPT.md](../PROMPT.md) con Claude y copiar los paquetes que se desactivaron.
