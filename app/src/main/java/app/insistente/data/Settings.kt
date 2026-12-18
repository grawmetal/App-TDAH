package app.insistente.data

/** Ajustes de la app. Los valores por defecto vienen del diseño. */
data class Settings(
    val intensity: Intensity = Intensity.STRONG,
    val morningHour: Int = 8,
    val morningMinute: Int = 0,
    val verifyMinutes: Int = 10,
    val nudgeEveryDays: Int = 2,
    val nightSummary: Boolean = false,
    val homeSsid: String? = null,
    /** "Ya lo hice" pide mantener oprimido unos segundos para confirmar. */
    val holdToConfirm: Boolean = true,
    /** En modo silencio o vibración, la alarma solo vibra (no suena). */
    val respectSilent: Boolean = true,
    /** Un sonido corto y una animación al terminar algo. */
    val celebrate: Boolean = true,
    /** Aviso suave unos minutos antes de que suene la alarma. */
    val preAlert: Boolean = true,
    /** Cada aviso suena distinto y los sonidos cambian cada semana. */
    val rotateSounds: Boolean = true,
    /** Qué tan fuerte llega la alarma en pantalla: 0 bajo, 1 medio, 2 alto. */
    val alarmVolume: Int = 1,
)
