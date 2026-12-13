package com.minimal.launcher

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ThemeWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = E()

    inner class E : Engine() {
        private val h = Handler(Looper.getMainLooper())
        private var visible = false
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val loop = object : Runnable {
            override fun run() { draw(); if (visible) h.postDelayed(this, 20000) }
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            h.removeCallbacks(loop)
            if (v) loop.run()
        }

        override fun onSurfaceChanged(holder: android.view.SurfaceHolder?, f: Int, w: Int, hh: Int) { draw() }

        override fun onDestroy() { h.removeCallbacks(loop) }

        private fun draw() {
            val sh = surfaceHolder
            val c: Canvas = try { sh.lockCanvas() } catch (e: Exception) { null } ?: return
            try {
                val t = Themes.current(applicationContext)
                val w = c.width.toFloat(); val hh = c.height.toFloat()
                paint.shader = LinearGradient(0f, 0f, 0f, hh, t.top, t.bottom, Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, hh, paint)
                paint.shader = null
                paint.color = t.text
                paint.typeface = Typeface.create("sans-serif-light", Typeface.BOLD)
                paint.textSize = w * 0.26f
                val now = Date()
                c.drawText(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), w * 0.08f, hh * 0.2f, paint)
                paint.typeface = Typeface.DEFAULT
                paint.textSize = w * 0.045f
                c.drawText(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now).uppercase(),
                    w * 0.09f, hh * 0.2f + w * 0.09f, paint)
            } finally {
                sh.unlockCanvasAndPost(c)
            }
        }
    }
}
