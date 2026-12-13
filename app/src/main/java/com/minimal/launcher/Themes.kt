package com.minimal.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

data class AppTheme(val name: String, val top: Int, val bottom: Int, val text: Int, val pill: Int, val light: Boolean)

object Themes {
    val all = listOf(
        AppTheme("Ocean", Color.parseColor("#2B2E34"), Color.parseColor("#0B0C0E"),
            Color.parseColor("#FFFFFF"), Color.parseColor("#33FFFFFF"), false),
        AppTheme("Forest", Color.parseColor("#F4C9CE"), Color.parseColor("#1D1F24"),
            Color.parseColor("#2A1F23"), Color.parseColor("#CCF4C9CE"), true),
        AppTheme("Mountain", Color.parseColor("#F2F0EF"), Color.parseColor("#1A1B1E"),
            Color.parseColor("#111111"), Color.parseColor("#CCFFFFFF"), true)
    )

    fun current(c: Context): AppTheme =
        all[c.getSharedPreferences("p", 0).getInt("theme", 0).coerceIn(0, all.size - 1)]

    fun gradient(t: AppTheme) =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(t.top, t.bottom))
}
