package com.raikiri.vortex

import android.graphics.Color
import android.widget.LinearLayout
import android.widget.Spinner

fun addBoosterCards(a: MainActivity, root: LinearLayout) {
    val mCard = makeCard(a, "#D90F1D2E", "#00FF9D")
    mCard.addView(makeSec(a, "🎮 SELECIONAR JOGO OU APP ALVO"))
    a.gameSpinner = Spinner(a).apply {
        background = btnBg(a, "#1E293B")
        setPadding(dp(a, 10), dp(a, 8), dp(a, 10), dp(a, 8))
    }
    mCard.addView(a.gameSpinner, makeMb(a, 10))
    mCard.addView(makeBtn(a, "⚡ MODO RAIKIRI EXTREME (1 CLIQUE)", "#00FF9D", Color.BLACK) {
        val idx = a.gameSpinner.selectedItemPosition
        val hz = a.maxHz.toInt().toString()
        val (w75, h75, d75) = a.calcRes(0.75f)
        val cmds = mutableListOf(
            "settings put system peak_refresh_rate $hz",
            "settings put system min_refresh_rate $hz",
            "settings put secure user_refresh_rate $hz",
            "wm size ${w75}x${h75}",
            "wm density $d75",
            "cmd power set-fixed-performance-mode-enabled true",
            "settings put global window_animation_scale 0.5",
            "settings put global transition_animation_scale 0.5",
            "settings put global animator_duration_scale 0.5",
            "settings put system pointer_speed 7",
            "settings put global private_dns_mode hostname",
            "settings put global private_dns_specifier one.one.one.one",
            "settings put global wifi_sleep_policy 2",
            "settings put global cached_apps_freezer enabled",
            "am kill-all",
            "pm trim-caches 999999999999"
        )
        if (idx in a.appPackages.indices) {
            val p = a.appPackages[idx]
            cmds.addAll(listOf(
                "cmd game mode performance $p",
                "cmd game set --downscale 0.75 --fps $hz $p",
                "dumpsys deviceidle whitelist +$p",
                "am set-standby-bucket $p active",
                "cmd appops set $p RUN_IN_BACKGROUND allow",
                "cmd package compile -m speed-profile -f $p"
            ))
        }
        a.runBatch("Modo Raikiri Extreme", cmds) { a.refreshDisplayFromShell() }
    })
    mCard.addView(makeSp(a, 8))
    mCard.addView(makeBtn(a, "▶ Abrir Jogo Selecionado Agora", "#059669", Color.WHITE) {
        val idx = a.gameSpinner.selectedItemPosition
        if (idx in a.appPackages.indices) {
            val l = a.packageManager.getLaunchIntentForPackage(a.appPackages[idx])
            if (l != null) a.startActivity(l) else a.log("⚠️ Não foi possível abrir.")
        }
    })
    root.addView(mCard, makeMb(a, 12))

    val rCard = makeCard(a, "#D9111827", "#A855F7")
    rCard.addView(makeSec(a, "📐 REDUZIR RESOLUÇÃO (FPS BOOST NA GPU)"))
    rCard.addView(makeBtn(a, "🎮 Só no Jogo Selecionado (70% - Android 12+)", "#A855F7", Color.WHITE) {
        val idx = a.gameSpinner.selectedItemPosition
        if (idx in a.appPackages.indices) {
            val p = a.appPackages[idx]; val hz = a.maxHz.toInt().toString()
            a.runBatch("Reduzindo resolução no jogo", listOf(
                "cmd game mode performance $p",
                "cmd game set --downscale 0.7 --fps $hz $p",
                "device_config put game_overlay $p mode=2,downscaleFactor=0.7,fps=$hz"
            ))
        } else a.log("⚠️ Selecione um jogo primeiro.")
    })
    rCard.addView(makeSp(a, 8))
    a.btnRes75 = makeBtn(a, "🎯 Tela 75%", "#9333EA", Color.WHITE) {
        val (w, h, d) = a.calcRes(0.75f)
        a.runBatch("Tela 75%", listOf("wm size ${w}x${h}", "wm density $d")) { a.refreshDisplayFromShell() }
    }
    rCard.addView(a.btnRes75); rCard.addView(makeSp(a, 8))
    a.btnRes60 = makeBtn(a, "🔥 Tela 60%", "#7E22CE", Color.WHITE) {
        val (w, h, d) = a.calcRes(0.60f)
        a.runBatch("Tela 60%", listOf("wm size ${w}x${h}", "wm density $d")) { a.refreshDisplayFromShell() }
    }
    rCard.addView(a.btnRes60); rCard.addView(makeSp(a, 8))
    rCard.addView(makeBtn(a, "↩️ Restaurar Resolução & DPI Original", "#334155", Color.WHITE) {
        val cmds = mutableListOf("wm size reset", "wm density reset")
        val idx = a.gameSpinner.selectedItemPosition
        if (idx in a.appPackages.indices) {
            cmds.add("cmd game reset ${a.appPackages[idx]}")
            cmds.add("device_config delete game_overlay ${a.appPackages[idx]}")
        }
        a.runBatch("Restaurando resolução", cmds) { a.refreshDisplayFromShell() }
    })
    root.addView(rCard, makeMb(a, 12))

    val hCard = makeCard(a, "#D9111827", "#00E5FF")
    hCard.addView(makeSec(a, "🖥️ Hz MÁXIMO + TOQUE + PING BOOSTER"))
    hCard.addView(makeBtn(a, "🚀 Cravar no Máximo (${a.maxHz.toInt()}Hz Constante)", "#00B4D8", Color.BLACK) {
        val hz = a.maxHz.toInt().toString()
        a.runBatch("Travando ${hz}Hz", listOf(
            "settings put system peak_refresh_rate $hz",
            "settings put system min_refresh_rate $hz",
            "settings put secure user_refresh_rate $hz"
        )) { a.refreshDisplayFromShell() }
    })
    if (a.maxHz > 95f) {
        hCard.addView(makeSp(a, 8))
        hCard.addView(makeBtn(a, "⚡ Travar em 90Hz (FPS + Menos Calor)", "#0284C7", Color.WHITE) {
            a.runBatch("Travando 90Hz", listOf(
                "settings put system peak_refresh_rate 90",
                "settings put system min_refresh_rate 90",
                "settings put secure user_refresh_rate 90"
            )) { a.refreshDisplayFromShell() }
        })
    }
    hCard.addView(makeSp(a, 8))
    hCard.addView(makeBtn(a, "🌐 DNS Gamer 1.1.1.1 + Wi-Fi Baixo Ping", "#0EA5E9", Color.BLACK) {
        a.runBatch("Otimizando rede", listOf(
            "settings put global private_dns_mode hostname",
            "settings put global private_dns_specifier one.one.one.one",
            "settings put global wifi_sleep_policy 2",
            "cmd wifi set-low-latency-mode enabled"
        ))
    })
    hCard.addView(makeSp(a, 8))
    hCard.addView(makeBtn(a, "👆 Acelerar Toque & Resposta da Tela", "#0369A1", Color.WHITE) {
        a.runBatch("Otimizando toque", listOf(
            "settings put system pointer_speed 7",
            "settings put secure long_press_timeout 200",
            "settings put secure multi_press_timeout 200"
        ))
    })
    root.addView(hCard, makeMb(a, 12))

    val bCard = makeCard(a, "#D9111827", "#F59E0B")
    bCard.addView(makeSec(a, "🔥 BOOSTER AVANÇADO (CPU + RAM + BATERIA)"))
    bCard.addView(makeBtn(a, "⚡ Compilar Jogo (Speed) + Sem Limite Bateria", "#F59E0B", Color.BLACK) {
        val idx = a.gameSpinner.selectedItemPosition
        if (idx in a.appPackages.indices) {
            val p = a.appPackages[idx]
            a.runBatch("Compilando ${a.appLabels[idx]}", listOf(
                "cmd game mode performance $p",
                "dumpsys deviceidle whitelist +$p",
                "am set-standby-bucket $p active",
                "cmd appops set $p RUN_IN_BACKGROUND allow",
                "cmd package compile -m speed -f $p"
            ))
        } else a.log("⚠️ Selecione um jogo primeiro.")
    })
    bCard.addView(makeSp(a, 8))
    bCard.addView(makeBtn(a, "🧹 Animações 0x + Matar Apps + Limpar Cache", "#475569", Color.WHITE) {
        a.runBatch("Limpeza extrema", listOf(
            "settings put global window_animation_scale 0",
            "settings put global transition_animation_scale 0",
            "settings put global animator_duration_scale 0",
            "am kill-all",
            "pm trim-caches 999999999999"
        ))
    })
    bCard.addView(makeSp(a, 8))
    bCard.addView(makeBtn(a, "🛑 Forçar Parada do App Selecionado", "#B45309", Color.WHITE) {
        val idx = a.gameSpinner.selectedItemPosition
        if (idx in a.appPackages.indices) a.runBatch("Fechando ${a.appLabels[idx]}", listOf("am force-stop ${a.appPackages[idx]}"))
    })
    root.addView(bCard, makeMb(a, 12))

    val xCard = makeCard(a, "#D91F1219", "#F43F5E")
    xCard.addView(makeSec(a, "🛡️ SEGURANÇA TOTAL (DESFAZER TUDO)"))
    xCard.addView(makeBtn(a, "↩️ Restaurar Tudo ao Padrão de Fábrica", "#E11D48", Color.WHITE) {
        val cmds = mutableListOf(
            "wm size reset", "wm density reset", "cmd power set-fixed-performance-mode-enabled false",
            "settings put global window_animation_scale 1.0", "settings put global transition_animation_scale 1.0", "settings put global animator_duration_scale 1.0",
            "settings put system pointer_speed 0", "settings put secure long_press_timeout 400", "settings put global private_dns_mode opportunistic",
            "cmd wifi set-low-latency-mode disabled", "settings delete system min_refresh_rate", "settings delete system peak_refresh_rate", "settings delete secure user_refresh_rate"
        )
        val idx = a.gameSpinner.selectedItemPosition
        if (idx in a.appPackages.indices) {
            val p = a.appPackages[idx]
            cmds.addAll(listOf("cmd game mode standard $p", "cmd game reset $p", "device_config delete game_overlay $p"))
        }
        a.runBatch("Restaurando padrão", cmds) { a.refreshDisplayFromShell() }
    })
    root.addView(xCard, makeMb(a, 12))
}
