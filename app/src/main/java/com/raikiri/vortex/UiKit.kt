package com.raikiri.vortex

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.view.*
import android.widget.*
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

fun dp(c: Context, v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

fun boxBg(c: Context, bg: String, st: String, r: Int = 16) = GradientDrawable().apply {
    setColor(Color.parseColor(bg)); cornerRadius = dp(c, r).toFloat(); setStroke(dp(c, 1), Color.parseColor(st))
}

fun btnBg(c: Context, bg: String) = GradientDrawable().apply {
    setColor(Color.parseColor(bg)); cornerRadius = dp(c, 12).toFloat()
}

fun makeCard(c: Context, bg: String, st: String) = LinearLayout(c).apply {
    orientation = LinearLayout.VERTICAL; background = boxBg(c, bg, st)
    val p = dp(c, 14); setPadding(p, p, p, p)
}

fun makeSec(c: Context, t: String) = TextView(c).apply {
    text = t; textSize = 12.5f; setTypeface(null, Typeface.BOLD)
    setTextColor(Color.parseColor("#E2E8F0")); setPadding(0, 0, 0, dp(c, 8))
}

fun makePill(c: Context, t: String, bg: String, st: String, tc: Int, act: () -> Unit) = TextView(c).apply {
    text = t; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(tc)
    background = boxBg(c, bg, st, 20); setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6))
    setOnClickListener { act() }
}

fun makeBtn(c: Context, t: String, bg: String, tc: Int, act: () -> Unit) = Button(c).apply {
    text = t; textSize = 13.5f; isAllCaps = false; setTypeface(null, Typeface.BOLD); setTextColor(tc)
    background = btnBg(c, bg); gravity = Gravity.CENTER
    setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11)); setOnClickListener { act() }
}

fun makeSp(c: Context, h: Int) = View(c).apply {
    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, h))
}

fun makeMb(c: Context, b: Int) = LinearLayout.LayoutParams(
    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
).apply { setMargins(0, 0, 0, dp(c, b)) }

fun readRamText(c: Context): String = try {
    val mi = ActivityManager.MemoryInfo()
    (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
    String.format(Locale.US, "%.1f/%.1fGB", mi.availMem / 1073741824.0, mi.totalMem / 1073741824.0)
} catch (_: Throwable) { "--" }

fun readBatteryText(c: Context): String = try {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val t = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
    val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    String.format(Locale.US, "%.1f°C • %d%%", t, l)
} catch (_: Throwable) { "--°C" }

fun saveResizedPhoto(c: Context, uri: Uri, fileName: String): Boolean {
    val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
    var s = 1
    while (b.outWidth / s > 1280 || b.outHeight / s > 1280) s *= 2
    val bmp = c.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
    } ?: return false
    FileOutputStream(File(c.filesDir, fileName)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    return true
}

fun createDefaultGamerBanner(): Bitmap {
    val w = 960; val h = 420
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(Color.parseColor("#090E23"), Color.parseColor("#131D3B"), Color.parseColor("#062B2D")),
            null, Shader.TileMode.CLAMP)
    })
    val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(45, 0, 229, 255); strokeWidth = 3f; style = Paint.Style.STROKE }
    for (x in -200..w + 200 step 70) c.drawLine(x.toFloat(), h.toFloat(), (x + 190).toFloat(), 0f, gp)
    val cx = 755f; val cy = 190f; val r = 115f
    val hex = Path().apply {
        moveTo(cx, cy - r); lineTo(cx + r * 0.87f, cy - r * 0.5f); lineTo(cx + r * 0.87f, cy + r * 0.5f)
        lineTo(cx, cy + r); lineTo(cx - r * 0.87f, cy + r * 0.5f); lineTo(cx - r * 0.87f, cy - r * 0.5f); close()
    }
    c.drawPath(hex, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 10, 18, 36); style = Paint.Style.FILL })
    c.drawPath(hex, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E5FF"); strokeWidth = 8f; style = Paint.Style.STROKE })
    c.drawText("RV", cx, cy + 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00FF9D"); textSize = 94f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC); textAlign = Paint.Align.CENTER
    })
    return bmp
}
