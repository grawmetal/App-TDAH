package app.insistente.alert

import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.nothing.ketchum.Common
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphManager

/**
 * Las luces de atrás del Nothing Phone (Glyph): parpadean mientras la alarma está en pantalla.
 * Sirve si dejaste el teléfono boca abajo. Nothing solo deja usarlas con la app abierta,
 * por eso se prenden en la pantalla de la alarma y no antes.
 * En cualquier otro teléfono no hace nada.
 */
object GlyphLight {
    private var manager: GlyphManager? = null
    private var wanted = false

    private fun supported(): Boolean =
        Build.VERSION.SDK_INT >= 34 && runCatching { Common.is24111() }.getOrDefault(false)

    fun start(context: Context) {
        if (!supported()) return
        wanted = true
        runCatching {
            val m = manager ?: GlyphManager.getInstance(context.applicationContext).also { manager = it }
            m.init(object : GlyphManager.Callback {
                override fun onServiceConnected(name: ComponentName?) {
                    runCatching {
                        m.register(Glyph.DEVICE_24111)
                        m.openSession()
                        if (wanted) blink(m) else m.turnOff()
                    }
                }
                override fun onServiceDisconnected(name: ComponentName?) {
                    runCatching { m.closeSession() }
                }
            })
        }
    }

    private fun blink(m: GlyphManager) {
        val frame = m.getGlyphFrameBuilder()
            .buildChannelA()
            .buildChannelC()
            .buildPeriod(900)
            .buildCycles(200)
            .buildInterval(300)
            .build()
        m.animate(frame)
    }

    fun stop() {
        wanted = false
        val m = manager ?: return
        runCatching { m.turnOff() }
        runCatching { m.closeSession() }
        runCatching { m.unInit() }
        manager = null
    }
}
