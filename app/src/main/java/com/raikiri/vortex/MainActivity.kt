package com.raikiri.vortex

import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import rikka.shizuku.Shizuku
import java.io.File

class MainActivity : Activity() {

    private val REQ_IMG = 2002
    private val IMG_FILE = "capa_custom.jpg"
    private val PREFS = "raikiri_prefs"
    private val KEY_BG = "use_as_bg"

    private var shellService: IShellService? = null
    private lateinit var txtStatus: TextView
    private lateinit var txtScreenInfo: TextView
    private lateinit var txtTelemetry: TextView
    private lateinit var txtLog: TextView
    private lateinit var logScroll: ScrollView
    private lateinit var btnAuth: Button
    private lateinit var gameSpinner: Spinner
    private lateinit var btnRes75: Button
    private lateinit var btnRes60: Button
    private lateinit var imgBanner: ImageView
    private lateinit var imgAppBg: ImageView
    private lateinit var bgScrim: View
    private lateinit var btnResetPhoto: TextView
    private lateinit var btnToggleBg: TextView

    private val appPackages = mutableListOf<String>()
    private val appLabels = mutableListOf<String>()
    private var maxHz = 60f
    private var physW = 1080
    private var physH = 2400
    private var physDpi = 420
    private var curW = 1080
    private var curH = 2400
    private var curDpi = 420

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, ShellUserService::class.java.name))
            .daemon(false).processNameSuffix("shell_service").debuggable(false).version(1)
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            shellService = IShellService.Stub.asInterface(binder)
            runOnUiThread { updateStatusUI(); log("✅ Shizuku conectado!") }
            refreshDisplayFromShell()
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
            runOnUiThread { updateStatusUI(); log("⚠️ Shizuku desconectado.") }
        }
    }

    private val binderListener = Shizuku.OnBinderReceivedListener { runOnUiThread { checkAndBind(); updateStatusUI() } }
    private val deadListener = Shizuku.OnBinderDeadListener { shellService = null; runOnUiThread { updateStatusUI() } }
    private val permListener = Shizuku.OnRequestPermissionResultListener { code, res ->
        if (code == 1001) {
            if (res == PackageManager.PERMISSION_GRANTED) { log("✅ Permissão concedida!"); checkAndBind() }
            else log("❌ Permissão negada.")
            updateStatusUI()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#070B14")
        window.navigationBarColor = Color.parseColor("#070B14")
        detectInitialDisplay()
        buildUI()
        loadInstalledGames()
        applyBanner()
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addBinderDeadListener(deadListener)
        Shizuku.addRequestPermissionResultListener(permListener)
        checkAndBind()
        updateStatusUI()
    }

    override fun onResume() { super.onResume(); updateLabels() }

    override fun onDestroy() {
        super.onDestroy()
        Shizuku.removeBinderReceivedListener(binderListener)
        Shizuku.removeBinderDeadListener(deadListener)
        Shizuku.removeRequestPermissionResultListener(permListener)
        try { Shizuku.unbindUserService(userServiceArgs, serviceConnection, true) } catch (_: Throwable) {}
    }

    @Suppress("DEPRECATION")
    private fun openGallery() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "image/*" }
        try { startActivityForResult(i, REQ_IMG) } catch (e: Throwable) { log("⚠️ Erro galeria: ${e.message}") }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == REQ_IMG && res == RESULT_OK) {
            data?.data?.let { uri ->
                try {
                    if (saveResizedPhoto(this, uri, IMG_FILE)) {
                        applyBanner(); log("🖼️ Foto aplicada na tela inicial!")
                    }
                } catch (e: Throwable) { log("⚠️ Erro foto: ${e.message}") }
            }
        }
    }

    private fun applyBanner() {
        val f = File(filesDir, IMG_FILE)
        val custom = f.exists()
        val bmp = if (custom) BitmapFactory.decodeFile(f.absolutePath) ?: createDefaultGamerBanner() else createDefaultGamerBanner()
        imgBanner.setImageBitmap(bmp)
        btnResetPhoto.visibility = if (custom) View.VISIBLE else View.GONE
        val useBg = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_BG, false)
        imgAppBg.setImageBitmap(if (useBg) bmp else null)
        imgAppBg.visibility = if (useBg) View.VISIBLE else View.GONE
        bgScrim.visibility = if (useBg) View.VISIBLE else View.GONE
        btnToggleBg.text = if (useBg) "🌄 Fundo: ON" else "🌄 Fundo: OFF"
    }

    @Suppress("DEPRECATION")
    private fun getDisp(): Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else windowManager.defaultDisplay

    private fun detectInitialDisplay() {
        val d = getDisp()
        maxHz = d?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 60f
        d?.mode?.let { physW = it.physicalWidth; physH = it.physicalHeight; curW = physW; curH = physH }
        physDpi = resources.displayMetrics.densityDpi; curDpi = physDpi
    }

    private fun refreshDisplayFromShell() {
        val svc = shellService ?: return
        Thread {
            try {
                val s = svc.exec("wm size"); val d = svc.exec("wm density")
                Regex("Physical size:\\s*(\\d+)x(\\d+)").find(s)?.let { physW = it.groupValues[1].toInt(); physH = it.groupValues[2].toInt() }
                val os = Regex("Override size:\\s*(\\d+)x(\\d+)").find(s)
                if (os != null) { curW = os.groupValues[1].toInt(); curH = os.groupValues[2].toInt() } else { curW = physW; curH = physH }
                Regex("Physical density:\\s*(\\d+)").find(d)?.let { physDpi = it.groupValues[1].toInt() }
                curDpi = Regex("Override density:\\s*(\\d+)").find(d)?.groupValues?.get(1)?.toInt() ?: physDpi
                runOnUiThread { updateLabels() }
            } catch (_: Throwable) {}
        }.start()
    }

    private fun calcRes(scale: Float): Triple<Int, Int, Int> {
        val w = maxOf(480, ((physW * scale).toInt() / 2) * 2)
        val r = w.toFloat() / physW.toFloat()
        return Triple(w, ((physH * r).toInt() / 2) * 2, maxOf(160, (physDpi * r).toInt()))
    }

    private fun updateLabels() {
        val curHz = getDisp()?.mode?.refreshRate?.toInt() ?: 60
        txtScreenInfo.text = "📐 ${curW}x${curH} (${curDpi} dpi)  •  ⚡ ${curHz}Hz / Máx ${maxHz.toInt()}Hz"
        txtTelemetry.text = "🌡️ ${readBatteryText(this)}  •  🧠 RAM livre: ${readRamText(this)}"
        val (w75, h75, d75) = calcRes(0.75f); val (w60, h60, d60) = calcRes(0.60f)
        btnRes75.text = "🎯 Tela 75% (${w75}x${h75} • ${d75} dpi)"
        btnRes60.text = "🔥 Tela 60% Ultra FPS (${w60}x${h60} • ${d60} dpi)"
    }

    private fun buildUI() {
        val container = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#070B14")) }
        val mp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        imgAppBg = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
        bgScrim = View(this).apply { setBackgroundColor(Color.parseColor("#CC070B14")); visibility = View.GONE }
        container.addView(imgAppBg, mp); container.addView(bgScrim, mp)

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; val p = dp(this@MainActivity, 16); setPadding(p, p, p, dp(this@MainActivity, 28)) }

        val bannerBox = FrameLayout(this).apply {
            background = boxBg(this@MainActivity, "#0B132B", "#00E5FF")
            val p = dp(this@MainActivity, 1); setPadding(p, p, p, p)
            outlineProvider = ViewOutlineProvider.BACKGROUND; clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(this@MainActivity, 175)).apply { setMargins(0, 0, 0, dp(this@MainActivity, 12)) }
        }
        imgBanner = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        bannerBox.addView(imgBanner, mp)
        bannerBox.addView(View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.parseColor("#1A000000"), Color.parseColor("#E6070B14")))
        }, mp)

        val overlay = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM; val p = dp(this@MainActivity, 14); setPadding(p, dp(this@MainActivity, 12), p, dp(this@MainActivity, 12)) }
        overlay.addView(TextView(this).apply { text = "⚡ RAIKIRI VORTEX PRO"; textSize = 21f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#00E5FF")) })
        overlay.addView(TextView(this).apply { text = "Hz • Resolução • Ping DNS • Game Booster"; textSize = 12f; setTextColor(Color.parseColor("#E2E8F0")); setPadding(0, dp(this@MainActivity, 2), 0, dp(this@MainActivity, 10)) })

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val btnPick = makePill(this, "🖼️ Trocar Foto", "#B30F172A", "#00E5FF", Color.WHITE) { openGallery() }
        btnToggleBg = makePill(this, "🌄 Fundo: OFF", "#B30F172A", "#94A3B8", Color.parseColor("#E2E8F0")) {
            val p = getSharedPreferences(PREFS, MODE_PRIVATE)
            p.edit().putBoolean(KEY_BG, !p.getBoolean(KEY_BG, false)).apply()
            applyBanner()
        }
        btnResetPhoto = makePill(this, "↺ Padrão", "#B31F1219", "#F43F5E", Color.parseColor("#FDA4AF")) {
            File(filesDir, IMG_FILE).delete(); applyBanner(); log("↺ Imagem padrão restaurada.")
        }.apply { visibility = View.GONE }
        row.addView(btnPick); row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(this@MainActivity, 8), 1) })
        row.addView(btnToggleBg); row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(this@MainActivity, 8), 1) }); row.addView(btnResetPhoto)
        overlay.addView(row); bannerBox.addView(overlay, mp); root.addView(bannerBox)

        val stCard = makeCard(this, "#D9111827", "#1E293B")
        txtStatus = TextView(this).apply { textSize = 14.5f; setTypeface(null, Typeface.BOLD) }
        txtScreenInfo = TextView(this).apply { textSize = 12.5f; setTextColor(Color.parseColor("#38BDF8")); setPadding(0, dp(this@MainActivity, 4), 0, dp(this@MainActivity, 2)) }
        txtTelemetry = TextView(this).apply { textSize = 12.5f; setTextColor(Color.parseColor("#34D399")); setPadding(0, dp(this@MainActivity, 2), 0, dp(this@MainActivity, 8)); setOnClickListener { updateLabels() } }
        btnAuth = makeBtn(this, "Conectar / Autorizar Shizuku", "#0284C7", Color.WHITE) { requestShizukuPermission() }
        stCard.addView(txtStatus); stCard.addView(txtScreenInfo); stCard.addView(txtTelemetry); stCard.addView(btnAuth)
        root.addView(stCard, makeMb(this, 12))

        val mCard = makeCard(this, "#D90F1D2E", "#00FF9D")
        mCard.addView(makeSec(this, "🎮 SELECIONAR JOGO OU APP ALVO"))
        gameSpinner = Spinner(this).apply { background = btnBg(this@MainActivity, "#1E293B"); setPadding(dp(this@MainActivity, 10), dp(this@MainActivity, 8), dp(this@MainActivity, 10), dp(this@MainActivity, 8)) }
        mCard.addView(gameSpinner, makeMb(this, 10))
        mCard.addView(makeBtn(this, "⚡ MODO RAIKIRI EXTREME (1 CLIQUE)", "#00FF9D", Color.BLACK) {
            val idx = gameSpinner.selectedItemPosition; val hz = maxHz.toInt().toString(); val (w75, h75, d75) = calcRes(0.75f)
            val cmds = mutableListOf(
                "settings put system peak_refresh_rate $hz", "settings put system min_refresh_rate $hz", "settings put secure user_refresh_rate $hz",
                "wm size ${w75}x${h75}", "wm density $d75", "cmd power set-fixed-performance-mode-enabled true",
                "settings put global window_animation_scale 0.5", "settings put global transition_animation_scale 0.5", "settings put global animator_duration_scale 0.5",
                "settings put system pointer_speed 7", "settings put global private_dns_mode hostname", "settings put global private_dns_specifier one.one.one.one",
                "settings put global wifi_sleep_policy 2", "settings put global cached_apps_freezer enabled", "am kill-all", "pm trim-caches 999999999999"
            )
            if (idx in appPackages.indices) {
                val p = appPackages[idx]
                cmds.addAll(listOf("cmd game mode performance $p", "cmd game set --downscale 0.75 --fps $hz $p",
                    "dumpsys deviceidle whitelist +$p", "am set-standby-bucket $p active", "cmd appops set $p RUN_IN_BACKGROUND allow", "cmd package compile -m speed-profile -f $p"))
            }
            runBatch("Modo Raikiri Extreme", cmds) { refreshDisplayFromShell() }
        })
        mCard.addView(makeSp(this, 8))
        mCard.addView(makeBtn(this, "▶ Abrir Jogo Selecionado Agora", "#059669", Color.WHITE) {
            val idx = gameSpinner.selectedItemPosition
            if (idx in appPackages.indices) {
                val l = packageManager.getLaunchIntentForPackage(appPackages[idx])
                if (l != null) startActivity(l) else log("⚠️ Não foi possível abrir.")
            }
        })
        root.addView(mCard, makeMb(this, 12))

        val rCard = makeCard(this, "#D9111827", "#A855F7")
        rCard.addView(makeSec(this, "📐 REDUZIR RESOLUÇÃO (FPS BOOST NA GPU)"))
        rCard.addView(makeBtn(this, "🎮 Só no Jogo Selecionado (70% - Android 12+)", "#A855F7", Color.WHITE) {
            val idx = gameSpinner.selectedItemPosition
            if (idx in appPackages.indices) {
                val p = appPackages[idx]; val hz = maxHz.toInt().toString()
                runBatch("Reduzindo resolução no jogo", listOf("cmd game mode performance $p", "cmd game set --downscale 0.7 --fps $hz $p", "device_config put game_overlay $p mode=2,downscaleFactor=0.7,fps=$hz"))
            } else log("⚠️ Selecione um jogo primeiro.")
        })
        rCard.addView(makeSp(this, 8))
        btnRes75 = makeBtn(this, "🎯 Tela 75%", "#9333EA", Color.WHITE) { val (w, h, d) = calcRes(0.75f); runBatch("Tela 75%", listOf("wm size ${w}x${h}", "wm density $d")) { refreshDisplayFromShell() } }
        rCard.addView(btnRes75); rCard.addView(makeSp(this, 8))
        btnRes60 = makeBtn(this, "🔥 Tela 60%", "#7E22CE", Color.WHITE) { val (w, h, d) = calcRes(0.60f); runBatch("Tela 60%", listOf("wm size ${w}x${h}", "wm density $d")) { refreshDisplayFromShell() } }
        rCard.addView(btnRes60); rCard.addView(makeSp(this, 8))
        rCard.addView(makeBtn(this, "↩️ Restaurar Resolução & DPI Original", "#334155", Color.WHITE) {
            val cmds = mutableListOf("wm size reset", "wm density reset")
            val idx = gameSpinner.selectedItemPosition
            if (idx in appPackages.indices) { cmds.add("cmd game reset ${appPackages[idx]}"); cmds.add("device_config delete game_overlay ${appPackages[idx]}") }
            runBatch("Restaurando resolução", cmds) { refreshDisplayFromShell() }
        })
        root.addView(rCard, makeMb(this, 12))

        val hCard = makeCard(this, "#D9111827", "#00E5FF")
        hCard.addView(makeSec(this, "🖥️ Hz MÁXIMO + TOQUE + PING BOOSTER"))
        hCard.addView(makeBtn(this, "🚀 Cravar no Máximo (${maxHz.toInt()}Hz Constante)", "#00B4D8", Color.BLACK) {
            val hz = maxHz.toInt().toString()
            runBatch("Travando ${hz}Hz", listOf("settings put system peak_refresh_rate $hz", "settings put system min_refresh_rate $hz", "settings put secure user_refresh_rate $hz")) { refreshDisplayFromShell() }
        })
        if (maxHz > 95f) {
            hCard.addView(makeSp(this, 8))
            hCard.addView(makeBtn(this, "⚡ Travar em 90Hz (FPS + Menos Calor)", "#0284C7", Color.WHITE) {
                runBatch("Travando 90Hz", listOf("settings put system peak_refresh_rate 90", "settings put system min_refresh_rate 90", "settings put secure user_refresh_rate 90")) { refreshDisplayFromShell() }
            })
        }
        hCard.addView(makeSp(this, 8))
        hCard.addView(makeBtn(this, "🌐 DNS Gamer 1.1.1.1 + Wi-Fi Baixo Ping", "#0EA5E9", Color.BLACK) {
            runBatch("Otimizando rede", listOf("settings put global private_dns_mode hostname", "settings put global private_dns_specifier one.one.one.one", "settings put global wifi_sleep_policy 2", "cmd wifi set-low-latency-mode enabled"))
        })
        hCard.addView(makeSp(this, 8))
        hCard.addView(makeBtn(this, "👆 Acelerar Toque & Resposta da Tela", "#0369A1", Color.WHITE) {
            runBatch("Otimizando toque", listOf("settings put system pointer_speed 7", "settings put secure long_press_timeout 200", "settings put secure multi_press_timeout 200"))
        })
        root.addView(hCard, makeMb(this, 12))

        val bCard = makeCard(this, "#D9111827", "#F59E0B")
        bCard.addView(makeSec(this, "🔥 BOOSTER AVANÇADO (CPU + RAM + BATERIA)"))
        bCard.addView(makeBtn(this, "⚡ Compilar Jogo (Speed) + Sem Limite Bateria", "#F59E0B", Color.BLACK) {
            val idx = gameSpinner.selectedItemPosition
            if (idx in appPackages.indices) {
                val p = appPackages[idx]
                runBatch("Compilando ${appLabels[idx]}", listOf("cmd game mode performance $p", "dumpsys deviceidle whitelist +$p", "am set-standby-bucket $p active", "cmd appops set $p RUN_IN_BACKGROUND allow", "cmd package compile -m speed -f $p"))
            } else log("⚠️ Selecione um jogo primeiro.")
        })
        bCard.addView(makeSp(this, 8))
        bCard.addView(makeBtn(this, "🧹 Animações 0x + Matar Apps + Limpar Cache", "#475569", Color.WHITE) {
            runBatch("Limpeza extrema", listOf("settings put global window_animation_scale 0", "settings put global transition_animation_scale 0", "settings put global animator_duration_scale 0", "am kill-all", "pm trim-caches 999999999999"))
        })
        bCard.addView(makeSp(this, 8))
        bCard.addView(makeBtn(this, "🛑 Forçar Parada do App Selecionado", "#B45309", Color.WHITE) {
            val idx = gameSpinner.selectedItemPosition
            if (idx in appPackages.indices) runBatch("Fechando ${appLabels[idx]}", listOf("am force-stop ${appPackages[idx]}"))
        })
        root.addView(bCard, makeMb(this, 12))

        val xCard = makeCard(this, "#D91F1219", "#F43F5E")
        xCard.addView(makeSec(this, "🛡️ SEGURANÇA TOTAL (DESFAZER TUDO)"))
        xCard.addView(makeBtn(this, "↩️ Restaurar Tudo ao Padrão de Fábrica", "#E11D48", Color.WHITE) {
            val cmds = mutableListOf(
                "wm size reset", "wm density reset", "cmd power set-fixed-performance-mode-enabled false",
                "settings put global window_animation_scale 1.0", "settings put global transition_animation_scale 1.0", "settings put global animator_duration_scale 1.0",
                "settings put system pointer_speed 0", "settings put secure long_press_timeout 400", "settings put global private_dns_mode opportunistic",
                "cmd wifi set-low-latency-mode disabled", "settings delete system min_refresh_rate", "settings delete system peak_refresh_rate", "settings delete secure user_refresh_rate"
            )
          
