package com.minimal.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AppItem(val label: String, val pkg: String, val icon: Drawable)

class MainActivity : Activity() {
    private lateinit var root: FrameLayout
    private lateinit var home: LinearLayout
    private lateinit var clock: TextView
    private lateinit var date: TextView
    private lateinit var greet: TextView
    private lateinit var info: TextView
    private lateinit var dock: LinearLayout
    private lateinit var drawer: GridView
    private lateinit var prefs: SharedPreferences
    private var apps: List<AppItem> = emptyList()
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 15000) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("p", 0)
        window.setDecorFitsSystemWindows(false)
        window.statusBarColor = 0
        window.navigationBarColor = 0

        root = FrameLayout(this)
        root.setOnApplyWindowInsetsListener { v, ins ->
            val b = ins.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(0, b.top, 0, b.bottom)
            ins
        }

        home = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(28), dp(48), dp(28), dp(24))
        }
        clock = TextView(this).apply { textSize = 76f; typeface = Typeface.create("sans-serif-light", Typeface.BOLD) }
        date = TextView(this).apply { textSize = 15f; letterSpacing = 0.12f }
        greet = TextView(this).apply { textSize = 30f; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(40), 0, 0) }
        info = TextView(this).apply { textSize = 14f; alpha = 0.7f; setPadding(0, dp(6), 0, 0) }
        val spacer = View(this)
        dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(14), dp(12), dp(14))
        }
        home.addView(clock); home.addView(date); home.addView(greet); home.addView(info)
        home.addView(spacer, LinearLayout.LayoutParams(1, 0, 1f))
        home.addView(dock, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (e1 != null && e1.y - e2.y > dp(80)) { openDrawer(); return true }
                return false
            }
            override fun onLongPress(e: MotionEvent) { showMenu() }
        })
        home.setOnTouchListener { _, e -> gd.onTouchEvent(e); true }

        drawer = GridView(this).apply {
            numColumns = 4
            visibility = View.GONE
            setPadding(dp(8), dp(24), dp(8), dp(8))
            verticalSpacing = dp(16)
            setBackgroundColor(android.graphics.Color.parseColor("#E6000000"))
        }
        root.addView(home, FrameLayout.LayoutParams(-1, -1))
        root.addView(drawer, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        apps = loadApps()
        drawer.adapter = object : BaseAdapter() {
            override fun getCount() = apps.size
            override fun getItem(p: Int) = apps[p]
            override fun getItemId(p: Int) = p.toLong()
            override fun getView(p: Int, cv: View?, parent: ViewGroup?): View {
                val a = apps[p]
                val tv = (cv as? TextView) ?: TextView(this@MainActivity)
                tv.text = a.label
                tv.textSize = 11f
                tv.maxLines = 1
                tv.gravity = Gravity.CENTER
                tv.setTextColor(android.graphics.Color.WHITE)
                tv.compoundDrawablePadding = dp(6)
                val ic = a.icon.constantState?.newDrawable()?.mutate() ?: a.icon
                ic.setBounds(0, 0, dp(48), dp(48))
                tv.setCompoundDrawables(null, ic, null, null)
                return tv
            }
        }
        drawer.setOnItemClickListener { _, _, p, _ -> launch(apps[p].pkg); closeDrawer() }
        drawer.setOnItemLongClickListener { _, _, p, _ -> addToDock(apps[p].pkg); true }
        buildDock()
        applyTheme()
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        handler.post(tick)
    }

    override fun onPause() { super.onPause(); handler.removeCallbacks(tick) }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        closeDrawer()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (drawer.visibility == View.VISIBLE) closeDrawer() }

    private fun loadApps(): List<AppItem> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { AppItem(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, it.loadIcon(packageManager)) }
            .sortedBy { it.label.lowercase() }
    }

    private fun launch(pkg: String) {
        val i = packageManager.getLaunchIntentForPackage(pkg) ?: return
        startActivity(i)
    }

    private fun dockList(): List<String> {
        val s = prefs.getString("dock", null)
        val l = s?.split(",")?.filter { it.isNotEmpty() } ?: apps.take(5).map { it.pkg }
        return l.filter { p -> apps.any { it.pkg == p } }
    }

    private fun addToDock(pkg: String) {
        val l = dockList().toMutableList()
        l.remove(pkg); l.add(pkg)
        while (l.size > 5) l.removeAt(0)
        prefs.edit().putString("dock", l.joinToString(",")).apply()
        buildDock()
        Toast.makeText(this, "Dock-la add aachu", Toast.LENGTH_SHORT).show()
    }

    private fun buildDock() {
        dock.removeAllViews()
        for (p in dockList()) {
            val a = apps.firstOrNull { it.pkg == p } ?: continue
            val iv = ImageView(this)
            iv.setImageDrawable(a.icon)
            iv.setOnClickListener { launch(p) }
            val lp = LinearLayout.LayoutParams(dp(52), dp(52))
            lp.setMargins(dp(8), 0, dp(8), 0)
            dock.addView(iv, lp)
        }
        val btn = TextView(this).apply {
            text = "⋯"; textSize = 26f; gravity = Gravity.CENTER
            setTextColor(Themes.current(this@MainActivity).text)
            setOnClickListener { openDrawer() }
        }
        dock.addView(btn, LinearLayout.LayoutParams(dp(52), dp(52)))
    }

    private fun openDrawer() { drawer.visibility = View.VISIBLE }
    private fun closeDrawer() { drawer.visibility = View.GONE }

    private fun showMenu() {
        val names = Themes.all.map { it.name } + "Lock screen wallpaper set pannu"
        AlertDialog.Builder(this).setTitle("Theme")
            .setItems(names.toTypedArray()) { _, which ->
                if (which < Themes.all.size) {
                    prefs.edit().putInt("theme", which).apply()
                    applyTheme()
                } else {
                    val i = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                        .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            ComponentName(this, ThemeWallpaperService::class.java))
                    try { startActivity(i) } catch (e: Exception) {
                        Toast.makeText(this, "Wallpaper picker open aagala", Toast.LENGTH_LONG).show()
                    }
                }
            }.show()
    }

    private fun applyTheme() {
        val t = Themes.current(this)
        root.background = Themes.gradient(t)
        clock.setTextColor(t.text); date.setTextColor(t.text)
        greet.setTextColor(t.text); info.setTextColor(t.text)
        dock.background = GradientDrawable().apply { cornerRadius = dp(32).toFloat(); setColor(t.pill) }
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
        window.insetsController?.setSystemBarsAppearance(if (t.light) mask else 0, mask)
        if (dock.childCount > 0) (dock.getChildAt(dock.childCount - 1) as? TextView)?.setTextColor(t.text)
        refresh()
    }

    private fun refresh() {
        val now = Date()
        clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        date.text = SimpleDateFormat("EEE, d MMMM", Locale.getDefault()).format(now).uppercase()
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        greet.text = when { hr < 12 -> "Good Morning"; hr < 17 -> "Good Afternoon"; else -> "Good Evening" }
        val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lvl = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val sc = b?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (lvl >= 0 && sc > 0) lvl * 100 / sc else 0
        info.text = "Battery $pct%  •  swipe up: apps  •  hold: themes"
    }
}
