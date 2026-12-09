package app.insistente.alert

/** Con el celular en silencio (y si así lo quieres en Ajustes) la alarma no suena: solo vibra y sale en pantalla. */
fun shouldPlaySound(respectSilent: Boolean, ringerNormal: Boolean): Boolean = !respectSilent || ringerNormal
