package com.rotafacil.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.*
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var credits: TextView
    private val NAVY = Color.parseColor("#1F3A5F")
    private val ORANGE = Color.parseColor("#FB8C00")

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val d = resources.displayMetrics.density
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((24*d).toInt(), (48*d).toInt(), (24*d).toInt(), (24*d).toInt()); setBackgroundColor(Color.parseColor("#FBF5FD")) }
        fun text(t: String, sp: Float, c: Int, bold: Boolean = false) = TextView(this).apply { text = t; textSize = sp; setTextColor(c); if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD) }
        fun btn(t: String, bg: Int, onClick: () -> Unit) = Button(this).apply { text = t; setTextColor(Color.WHITE); setBackgroundColor(bg); setOnClickListener { onClick() } }
            .also { it.layoutParams = LinearLayout.LayoutParams(-1, (56*d).toInt()).apply { topMargin = (14*d).toInt() } }

        root.addView(text("Olá!", 28f, NAVY, true))
        root.addView(text("Pronto para acelerar?", 16f, Color.GRAY))
        root.addView(text("Como mapear sua rota", 20f, NAVY, true).apply { setPadding(0, (28*d).toInt(), 0, (8*d).toInt()) })
        root.addView(text("1. Toque em Mapear e aceite as permissões.\n2. Abra o app da transportadora (Shopee, ML...).\n3. Use o botão flutuante CAPTURAR em cada tela da lista (role a lista e capture de novo).\n4. Toque em FIM para ver e ordenar a rota.", 16f, NAVY))
        root.addView(btn("MAPEAR MINHA ROTA (1 crédito)", ORANGE) { start() })
        root.addView(btn("BIPAGEM DE PACOTES (grátis)", NAVY) { startActivity(Intent(this, BipagemActivity::class.java)) })
        root.addView(text("Seus créditos", 16f, Color.GRAY).apply { setPadding(0, (28*d).toInt(), 0, 0) })
        credits = text("", 48f, NAVY, true); root.addView(credits)
        val cod = EditText(this).apply { hint = "Código de recarga (RF-XXXXXX-10-XXXXXXXXXX)"; isSingleLine = true }
        root.addView(cod)
        root.addView(btn("RESGATAR CÓDIGO", NAVY) {
            val n = Repo.redeem(this, cod.text.toString())
            Toast.makeText(this, if (n > 0) "+$n créditos!" else "Código inválido ou já usado", Toast.LENGTH_LONG).show()
            cod.setText(""); refresh() })
        root.addView(btn("PAINEL CORPORATIVO", Color.GRAY) {
            val pin = EditText(this).apply { hint = "PIN de administrador"; inputType = 18; isSingleLine = true }
            android.app.AlertDialog.Builder(this).setTitle("Painel corporativo").setView(pin)
                .setPositiveButton("Entrar") { _, _ ->
                    if (pin.text.toString() == Repo.ADMIN_PIN) startActivity(Intent(this, AdminActivity::class.java))
                    else Toast.makeText(this, "PIN errado", Toast.LENGTH_SHORT).show() }
                .setNegativeButton("Cancelar", null).show() })
        setContentView(root)
    }

    override fun onResume() { super.onResume(); refresh() }
    private fun refresh() { credits.text = Repo.credits(this).toString() }

    private fun start() {
        if (Repo.credits(this) < 1) { Toast.makeText(this, "Sem créditos", Toast.LENGTH_LONG).show(); return }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Permita exibir sobre outros apps", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); return
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0) {
            @Suppress("NewApi")
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1); return
        }
        val mpm = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), 42)
    }

    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) {
        @Suppress("DEPRECATION")
        super.onRequestPermissionsResult(r, p, g); start()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(req, res, data)
        if (req == 42 && res == RESULT_OK && data != null) {
            Repo.addresses.clear()
            ContextCompat.startForegroundService(this, Intent(this, CaptureService::class.java).putExtra("code", res).putExtra("data", data))
            moveTaskToBack(true)
        }
    }
}
