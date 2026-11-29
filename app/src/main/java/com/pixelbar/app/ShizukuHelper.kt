package com.pixelbar.app

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/**
 * Integração com o Shizuku: roda comandos com permissão de shell
 * para conceder ao app o que normalmente exigiria telas de configuração
 * (sobreposição, notificações, estado do telefone).
 */
object ShizukuHelper {
    const val REQ_CODE = 4242

    fun isRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (e: Throwable) {
            false
        }
    }

    fun hasPermission(): Boolean {
        return try {
            isRunning() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (e: Throwable) {
            false
        }
    }

    fun request() {
        try {
            Shizuku.requestPermission(REQ_CODE)
        } catch (e: Throwable) {
            // Shizuku indisponível
        }
    }

    /** Executa um comando como shell. Retorna (código de saída, saída). */
    fun exec(vararg cmd: String): Pair<Int, String> {
        return try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            val args: Array<String> = arrayOf(*cmd)
            val p = m.invoke(null, args, null, null) as Process
            val out = p.inputStream.bufferedReader().readText()
            val err = p.errorStream.bufferedReader().readText()
            val code = p.waitFor()
            Pair(code, (out + err).trim())
        } catch (e: Throwable) {
            Pair(-1, e.message ?: e.javaClass.simpleName)
        }
    }

    /** Concede sobreposição, notificações e leitura do estado do telefone ao app. */
    fun grantAll(pkg: String): String {
        val steps = listOf(
            "Sobreposição" to arrayOf("appops", "set", pkg, "SYSTEM_ALERT_WINDOW", "allow"),
            "Notificações" to arrayOf("pm", "grant", pkg, "android.permission.POST_NOTIFICATIONS"),
            "Estado do telefone" to arrayOf("pm", "grant", pkg, "android.permission.READ_PHONE_STATE")
        )
        val sb = StringBuilder()
        for ((name, cmd) in steps) {
            val (code, out) = exec(*cmd)
            sb.append(name).append(": ")
            if (code == 0) {
                sb.append("ok")
            } else {
                sb.append("falhou")
                if (out.isNotEmpty()) sb.append(" (").append(out.take(60)).append(")")
            }
            sb.append('\n')
        }
        return sb.toString().trim()
    }
} 
