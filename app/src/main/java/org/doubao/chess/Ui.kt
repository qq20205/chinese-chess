package org.doubao.chess

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets

object Ui {
    fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    fun rounded(color: String, radiusDp: Float, ctx: Context): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(Color.parseColor(color))
        d.cornerRadius = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, radiusDp, ctx.resources.displayMetrics
        )
        return d
    }

    fun onSystemBarInsets(view: View, cb: (top: Int, bottom: Int) -> Unit) {
        view.setOnApplyWindowInsetsListener { _, insets ->
            val t: Int
            val b: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                t = bars.top
                b = bars.bottom
            } else {
                @Suppress("DEPRECATION")
                t = insets.systemWindowInsetTop
                @Suppress("DEPRECATION")
                b = insets.systemWindowInsetBottom
            }
            cb(t, b)
            insets
        }
        view.requestApplyInsets()
    }
}
