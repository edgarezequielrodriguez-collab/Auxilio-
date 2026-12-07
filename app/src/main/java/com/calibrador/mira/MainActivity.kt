package com.calibrador.mira

import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.widget.*
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

class MainActivity : android.app.Activity() {

    private val juegos = listOf("com.dts.freefireth", "com.dts.freefiremax")
    private lateinit var estado: TextView
    private lateinit var log: TextView

    private val permListener = Shizuku.OnRequestPermissionResultListener { _, _ -> runOnUiThread { actualizar() } }
    private val binderListener = Shizuku.OnBinderReceivedListener { runOnUiThread { actualizar() } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Shizuku.addRequestPermissionResultListener(permListener)
        Shizuku.addBinderReceivedListenerSticky(binderListener)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(40, 80, 40, 40); setBackgroundColor(Color.parseColor("#0E1A17"))
        }
        fun txt(t: String, s: Float, c: String = "#ECE8DC") = TextView(this).apply { text = t; textSize = s; setTextColor(Color.parseColor(c)) }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }

        root.addView(txt("Calibrador de Mira", 26f))
        estado = txt("", 15f, "#9BB0A9"); root.addView(estado)
        root.addView(btn("Dar permiso Shizuku") { pedirPermiso() })
        root.addView(btn("Optimizar todo (Free Fire)") { optimizarTodo() })
        root.addView(btn("Solo limpiar RAM y caché") { correr(limpiar()) })
        root.addView(btn("Modo juego: rendimiento") { correr(modoJuego("performance")) })
        root.addView(btn("Restaurar valores normales") { correr(restaurar()) })
        log = txt("", 13f, "#52D08F")
        root.addView(ScrollView(this).apply { addView(log) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        actualizar()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permListener)
        Shizuku.removeBinderReceivedListener(binderListener)
        super.onDestroy()
    }

    private fun listo() = Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED

    private fun actualizar() {
        estado.text = when {
            !Shizuku.pingBinder() -> "Shizuku no está activo. Abre la app Shizuku y arráncalo."
            Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> "Shizuku activo. Falta dar permiso."
            else -> "Listo: permisos de Shizuku concedidos."
        }
    }

    private fun pedirPermiso() {
        if (!Shizuku.pingBinder()) { actualizar(); return }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(0) else actualizar()
    }

    private fun sh(cmd: String): String {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java
        ).apply { isAccessible = true }
        val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
        val out = p.inputStream.bufferedReader().readText() + p.errorStream.bufferedReader().readText()
        p.waitFor()
        return out.trim()
    }

    private fun correr(cmds: List<Pair<String, String>>) {
        if (!listo()) { log.text = "Primero activa Shizuku y dale permiso a la app."; return }
        log.text = ""
        thread {
            for ((nombre, c) in cmds) {
                val r = try { sh(c) } catch (e: Exception) { "error: ${e.message}" }
                runOnUiThread { log.append("• $nombre\n" + (if (r.isNotEmpty()) "   ${r.take(160)}\n" else "")) }
            }
            runOnUiThread { log.append("\nListo.") }
        }
    }

    private fun limpiar() = listOf(
        "Cerrar apps en segundo plano" to "am kill-all",
        "Limpiar caché del sistema" to "pm trim-caches 999G"
    )

    private fun modoJuego(modo: String) = juegos.map { "Modo $modo: $it" to "cmd game mode $modo $it" }

    private fun optimizarTodo() = correr(
        limpiar() +
        modoJuego("performance") +
        juegos.map { "Compilar $it (carga más rápida)" to "cmd package compile -m speed -f $it" } +
        listOf(
            "Animaciones más rápidas (0.5x)" to
                "settings put global window_animation_scale 0.5; settings put global transition_animation_scale 0.5; settings put global animator_duration_scale 0.5"
        )
    )

    private fun restaurar() =
        modoJuego("standard") + listOf(
            "Animaciones normales (1x)" to
                "settings put global window_animation_scale 1.0; settings put global transition_animation_scale 1.0; settings put global animator_duration_scale 1.0"
        )
}
