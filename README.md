# Insistente

App de recordatorios para Android que **no se pueden ignorar**: si no respondes, la alarma insiste cada vez más hasta ocupar toda la pantalla. Hecha para personas con TDAH. Funciona sin internet y sin cuenta: todo se guarda en tu teléfono.

## Cómo conseguir el APK

1. En GitHub, entra a la pestaña **Actions** de este repositorio.
2. Abre la última ejecución con palomita verde de "Construir APK".
3. Abajo, en **Artifacts**, descarga `insistente-apk` (es un .zip).
4. Descomprímelo: adentro está `insistente.apk`.
5. Pásalo al teléfono (por ejemplo con LocalSend) y ábrelo. Android te pedirá permitir "instalar apps desconocidas".

Las versiones nuevas se instalan encima de la anterior sin borrar tus tareas.

## Al abrir la app por primera vez

Sale la pantalla **"Antes de empezar"** con los permisos. Toca **Activar** en cada uno y vuelve a la app:

- **Notificaciones**: para que lleguen los avisos.
- **Alarmas a la hora exacta**: para que suene justo a la hora.
- **Pantalla completa**: para que la alarma tape la pantalla.
- **Mostrar sobre otras apps**: para que salga aunque estés usando el teléfono.
- **Batería sin restricciones**: para que Android no "duerma" la app.
- **Ubicación (todo el tiempo)**: solo para leer el nombre de tu Wi-Fi en las rutinas con "No estoy en casa". Si no usas eso, puedes saltarlo.

En **Nothing Phone**, además: Ajustes → Apps → Insistente → Batería → **Sin restricciones**.

## Qué hace

- **Crear tarea** escribiendo solo el título. "Más opciones" deja poner día y hora, por qué te importa, cuánto tardas y si es muy importante.
- **Alarma que escala**: aviso a la hora; a los 2 min suena fuerte y vibra; a los 5 min pantalla completa; luego repite cada 3 min. Si quitas el aviso, vuelve en 1 minuto.
- **Pantalla completa** con solo tres botones: Empezar ahora, Ya lo hice, Posponer… (eliges día y hora exactos).
- **"¿Seguro que lo hiciste?"** a los 10 minutos de tocar "Ya lo hice". Si la tarea es muy importante, pide una foto.
- **Pantalla de la mañana** que sale sola con lo del día y 1 o 2 tareas sin fecha que no debes olvidar.
- **"Estoy libre, ¿qué hago?"**: dices cuánto tiempo tienes y te sugiere 1 o 2 tareas (primero las de dinero).
- **"Avancé"** guarda el siguiente paso; **"Esperando a…"** te pregunta ese día si ya te respondieron y prepara un mensaje de WhatsApp (no lo envía solo).
- **Rutinas** (por ejemplo, medicinas): una casilla por elemento; no se cierra hasta marcar todo ("Tomada" u "Hoy no la tomo"). Si marcas dos veces, te avisa a qué hora lo marcaste. "No estoy en casa" la pausa hasta que llegues al Wi-Fi de casa.
- **Ajustes**: intensidad suave, media o fuerte; hora de la mañana; tiempo de verificación; cada cuántos días recordar tareas sin fecha; resumen de noche.

La app no da consejos médicos: solo recuerda lo que tú escribes.

## Lista de prueba en el teléfono

- [ ] Suena con la pantalla apagada.
- [ ] Suena con ahorro de batería activo.
- [ ] Suena después de reiniciar el teléfono.
- [ ] Ignorada 5 min, sale en pantalla completa.
- [ ] Quitas el aviso y vuelve en menos de 1 minuto.
- [ ] "Ya lo hice" pregunta a los 10 min.
- [ ] La pantalla de la mañana sale sola.
- [ ] La rutina no se cierra hasta marcar todo y vuelve al llegar al Wi-Fi de casa.
- [ ] Se instala en un segundo teléfono.
