package com.rotafacil.app

import android.content.Context
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object Repo {
    val addresses = LinkedHashMap<String, String>() // chave normalizada -> endereço
    var onChange: (() -> Unit)? = null

    private val rx = Regex("(?i)^(rua|r\\.|av\\.?|avenida|travessa|tv\\.|alameda|al\\.|estrada|rodovia|rod\\.|pra[cç]a|p[cç]a\\.?|largo|beco)\\s.+")

    fun add(line: String): Boolean {
        val t = line.trim().replace(Regex("\\s+"), " ")
        if (!rx.matches(t)) return false
        val k = t.lowercase().replace(Regex("[^a-z0-9]"), "")
        if (addresses.containsKey(k)) return false
        addresses[k] = t; onChange?.invoke(); return true
    }

    fun sorted(): List<String> = addresses.values.sortedWith(
        compareBy({ it.replace(Regex("[\\d,\\-].*$"), "").trim().lowercase() },
                  { Regex("\\d+").find(it)?.value?.toInt() ?: Int.MAX_VALUE }))

    private fun prefs(c: Context) = c.getSharedPreferences("rf", Context.MODE_PRIVATE)
    fun credits(c: Context) = prefs(c).getInt("credits", 0)
    fun setCredits(c: Context, v: Int) = prefs(c).edit().putInt("credits", v).apply()

    // >>> TROQUE ESTES DOIS VALORES ANTES DE GERAR O APK <<<
    const val ADMIN_PIN = "05078787"
    private const val SECRET = "troque-esta-chave-secreta"

    private fun sign(id: String, n: Int): String {
        val m = Mac.getInstance("HmacSHA256"); m.init(SecretKeySpec(SECRET.toByteArray(), "HmacSHA256"))
        return m.doFinal("$id:$n".toByteArray()).joinToString("") { "%02X".format(it) }.take(10)
    }

    fun makeCode(c: Context, n: Int): String {
        val abc = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val id = (1..6).map { abc.random() }.joinToString("")
        val code = "RF-$id-$n-${sign(id, n)}"
        val h = prefs(c).getStringSet("gerados", emptySet())!!.toMutableSet(); h.add(code)
        prefs(c).edit().putStringSet("gerados", h).apply()
        return code
    }

    fun generated(c: Context): List<String> = prefs(c).getStringSet("gerados", emptySet())!!.toList().sorted()

    /** Retorna créditos adicionados, ou 0 se o código for inválido/já usado. */
    fun redeem(c: Context, raw: String): Int {
        val p = raw.trim().uppercase().split("-")
        if (p.size != 4 || p[0] != "RF") return 0
        val n = p[2].toIntOrNull() ?: return 0
        if (n < 1 || sign(p[1], n) != p[3]) return 0
        val used = prefs(c).getStringSet("usados", emptySet())!!.toMutableSet()
        if (!used.add(p[1])) return 0
        prefs(c).edit().putStringSet("usados", used).apply()
        setCredits(c, credits(c) + n); return n
    }
}
