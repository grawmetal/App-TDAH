# Insistente

App de recordatorios para Android que **no se pueden ignorar**: si no respondes, la alarma insiste cada vez más hasta ocupar toda la pantalla.

## Cómo conseguir el APK de prueba

1. En GitHub, entra a la pestaña **Actions** de este repositorio.
2. Abre la última ejecución con palomita verde de "Construir APK".
3. Abajo, en **Artifacts**, descarga `insistente-apk` (es un .zip con el APK dentro).
4. Pasa el `app-debug.apk` a tu teléfono e instálalo (Android te pedirá permitir "instalar apps desconocidas").

## Al abrir la app por primera vez

La app te muestra un cuadro con los permisos que faltan. Toca **Activar** en cada uno.
En Nothing OS, además: Ajustes → Apps → Insistente → Batería → **Sin restricciones**.

## Qué hace esta versión (pasos 1 a 4 del plan)

- Crear una tarea escribiendo solo el título. "Más opciones" deja poner día y hora, motivo, cuánto tardas y si es muy importante.
- A la hora: aviso con sonido. A los 2 min: alarma fuerte con vibración. A los 5 min: pantalla completa. Luego repite cada 3 min.
- Si quitas el aviso sin responder, vuelve en 1 minuto.
- La pantalla completa tiene solo tres botones: **Empezar ahora**, **Ya lo hice**, **Posponer…** (eliges día y hora exactos).
- Si el teléfono se reinicia, las alarmas se vuelven a poner solas.
