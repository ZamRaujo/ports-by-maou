package games.portsbymaou.app

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

/** Sinal anônimo de abertura para estatísticas do projeto: código aleatório do aparelho,
 * versão do aplicativo, modelo e Android. No máximo uma vez por dia, só com as
 * estatísticas anônimas ligadas nas configurações. */
object Sinal {
    private const val PREFS = "sinal"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun enviar(context: Context) {
        if (!Stats.enabled) return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hoje = System.currentTimeMillis() / 86_400_000
        if (prefs.getLong("ultimo_dia", -1) == hoje) return
        var codigo = prefs.getString("codigo", null)
        val primeira = codigo == null
        if (codigo == null) {
            codigo = UUID.randomUUID().toString()
            prefs.edit().putString("codigo", codigo).apply()
        }
        val client = (app as? App)?.submissions ?: return
        scope.launch {
            client.sendSinal(codigo, BuildConfig.VERSION_NAME, "${Build.MANUFACTURER} ${Build.MODEL}".trim(), Build.VERSION.RELEASE ?: "", primeira)
                .onSuccess { prefs.edit().putLong("ultimo_dia", hoje).apply() }
        }
    }
}
