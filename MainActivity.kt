package com.pemba.booster

import android.app.ActivityManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    // Pacotes próprios do sistema/launcher que NUNCA devem ser "otimizados".
    private val ignoredPrefixes = listOf(
        packageNameSelf(), "android", "com.android.systemui", "com.android.settings",
        "com.google.android.gms", "com.google.android.gsf",
    )

    // Jogos sugeridos por omissão (primeira vez que o app abre).
    private val defaultGamePkgs = setOf("com.dts.freefireth", "com.dts.freefiremax")

    private fun packageNameSelf() = "com.pemba.booster"

    private fun prefs() = getSharedPreferences("pemba_booster", MODE_PRIVATE)

    private fun getGamePkgs(): MutableSet<String> =
        prefs().getStringSet("games_pkgs", defaultGamePkgs)!!.toMutableSet()

    private fun saveGamePkgs(pkgs: Set<String>) {
        prefs().edit().putStringSet("games_pkgs", pkgs).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        updateStats()
        populateGames()

        findViewById<FrameLayout>(R.id.powerBtn).setOnClickListener { optimizeNow() }
        findViewById<android.widget.Button>(R.id.btnGrantDnd).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
        }
        findViewById<Button>(R.id.btnAddGame).setOnClickListener { showAddGameDialog() }
    }

    override fun onResume() {
        super.onResume()
        updateStats()
        updatePermBanner()
        populateGames()
    }

    /** Mostra, dentro do próprio app, os jogos que o utilizador escolheu (começa com o Free Fire
     *  e o Free Fire MAX sugeridos, mas dá para adicionar qualquer outro jogo instalado).
     *  Cada jogo aparece com o ícone e o nome reais, lidos do telemóvel — nunca inventados. */
    private fun populateGames() {
        val container = findViewById<LinearLayout>(R.id.gamesContainer)
        container.removeAllViews()
        val pm = packageManager
        var found = 0
        val saved = getGamePkgs()

        for (pkg in saved) {
            val appInfo = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } ?: continue

            found++
            val label = pm.getApplicationLabel(appInfo).toString()
            val row = LayoutInflater.from(this).inflate(R.layout.item_game, container, false)
            row.findViewById<ImageView>(R.id.gameIcon).setImageDrawable(pm.getApplicationIcon(appInfo))
            row.findViewById<TextView>(R.id.gameName).text = label
            val launch = { openPackage(pkg, label) }
            row.findViewById<Button>(R.id.gamePlayBtn).setOnClickListener { launch() }
            row.setOnClickListener { launch() }
            row.findViewById<Button>(R.id.gameRemoveBtn).setOnClickListener {
                AlertDialog.Builder(this)
                    .setTitle("Remover $label")
                    .setMessage("Tirar $label da tua lista de jogos?")
                    .setPositiveButton("Remover") { _, _ ->
                        val updated = getGamePkgs()
                        updated.remove(pkg)
                        saveGamePkgs(updated)
                        populateGames()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
            container.addView(row)
        }

        findViewById<TextView>(R.id.noGamesTxt).visibility =
            if (found == 0) android.view.View.VISIBLE else android.view.View.GONE
    }

    /** Lista todos os apps instalados (com atalho no ecrã principal) para o utilizador escolher
     *  qual quer adicionar à sua lista de jogos — com pesquisa, para telemóveis com muitos apps. */
    private fun showAddGameDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_game, null)
        val container = view.findViewById<LinearLayout>(R.id.addGameContainer)
        val search = view.findViewById<EditText>(R.id.searchInput)
        val pm = packageManager
        val already = getGamePkgs()

        data class AppEntry(val pkg: String, val label: String)
        val all = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != packageNameSelf() && it !in already }
            .mapNotNull { pkg ->
                try {
                    val info = pm.getApplicationInfo(pkg, 0)
                    AppEntry(pkg, pm.getApplicationLabel(info).toString())
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                }
            }
            .sortedBy { it.label.lowercase() }

        val dialog = AlertDialog.Builder(this).setView(view).setNegativeButton("Cancelar", null).create()

        fun render(filter: String) {
            container.removeAllViews()
            val list = if (filter.isBlank()) all else all.filter { it.label.lowercase().contains(filter.lowercase()) }
            for (entry in list) {
                val row = LayoutInflater.from(this).inflate(R.layout.item_app_simple, container, false)
                row.findViewById<ImageView>(R.id.appIcon).setImageDrawable(
                    try { pm.getApplicationIcon(entry.pkg) } catch (_: Exception) { null }
                )
                row.findViewById<TextView>(R.id.appName).text = entry.label
                row.setOnClickListener {
                    val updated = getGamePkgs()
                    updated.add(entry.pkg)
                    saveGamePkgs(updated)
                    populateGames()
                    dialog.dismiss()
                    Toast.makeText(this, "${entry.label} adicionado", Toast.LENGTH_SHORT).show()
                }
                container.addView(row)
            }
        }
        render("")

        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { render(s?.toString() ?: "") }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        dialog.show()
    }

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private fun activityManager() = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    private fun updatePermBanner() {
        val granted = notificationManager().isNotificationPolicyAccessGranted
        findViewById<LinearLayout>(R.id.permBanner).visibility =
            if (granted) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun readRamFreePercent(): Int {
        val am = activityManager()
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        if (info.totalMem <= 0) return 0
        return ((info.availMem.toDouble() / info.totalMem.toDouble()) * 100).toInt()
    }

    private fun readBatteryPercent(): Int {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (level in 0..100) return level
        // alternativa, caso a leitura acima falhe no aparelho
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val l = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val s = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (l >= 0 && s > 0) (l * 100 / s) else 0
    }

    private fun backgroundAppPackages(): List<String> {
        val pm = packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launchIntent, 0)
        return apps
            .map { it.activityInfo.packageName }
            .distinct()
            .filterNot { pkg -> ignoredPrefixes.any { pkg == it || pkg.startsWith("$it.") || pkg.startsWith(it) } }
    }

    private fun updateStats() {
        findViewById<TextView>(R.id.txtRam).text = "${readRamFreePercent()}%"
        findViewById<TextView>(R.id.txtBat).text = "${readBatteryPercent()}%"
        findViewById<TextView>(R.id.txtApps).text = backgroundAppPackages().size.toString()
    }

    private fun optimizeNow() {
        val powerLbl = findViewById<TextView>(R.id.txtPowerLbl)
        powerLbl.text = "A otimizar…"

        val am = activityManager()
        val targets = backgroundAppPackages()
        var killed = 0
        for (pkg in targets) {
            try {
                am.killBackgroundProcesses(pkg)
                killed++
            } catch (_: SecurityException) {
                // alguns pacotes do sistema não deixam — ignoramos e seguimos.
            }
        }

        val dndGranted = notificationManager().isNotificationPolicyAccessGranted
        if (dndGranted) {
            try {
                notificationManager().setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } catch (_: SecurityException) { }
        }

        findViewById<LinearLayout>(R.id.resultCard).visibility = android.view.View.VISIBLE
        findViewById<TextView>(R.id.resApps).text = "$killed apps"
        findViewById<TextView>(R.id.resDnd).text = if (dndGranted) "Ativado" else "Não autorizado"

        powerLbl.text = "Toca para otimizar"
        updateStats()
        updatePermBanner()
        Toast.makeText(this, "Otimização concluída", Toast.LENGTH_SHORT).show()
    }

    private fun openPackage(pkg: String, label: String) {
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "$label não está instalado neste telemóvel.", Toast.LENGTH_LONG).show()
        }
    }
}
