package xyz.enoki.motivnavi.link

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/* 画面の部品と色（MainActivity・SupportedAppsActivity で共通） */

internal const val BG = "#15191d"
internal const val CARD = "#1f252b"
internal const val ACCENT = "#3d9bff"
internal const val MUTED = "#9aa4ae"
internal const val FG = "#eef1f4"

internal fun Context.dp(v: Int) =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

internal fun Context.text(s: CharSequence, size: Float = 16f, color: String = FG, bold: Boolean = false) =
    TextView(this).apply {
        text = s
        textSize = size
        setTextColor(Color.parseColor(color))
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setLineSpacing(0f, 1.15f)
    }

internal fun Context.button(label: String, primary: Boolean = false, onClick: () -> Unit) = Button(this).apply {
    text = label
    isAllCaps = false
    textSize = 16f
    setTextColor(Color.WHITE)
    background = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        setColor(Color.parseColor(if (primary) ACCENT else "#2b333b"))
    }
    setPadding(dp(16), dp(12), dp(16), dp(12))
    setOnClickListener { onClick() }
    layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(10) }
}

internal fun Context.card(title: String, vararg children: View) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    background = GradientDrawable().apply {
        cornerRadius = dp(16).toFloat()
        setColor(Color.parseColor(CARD))
    }
    setPadding(dp(18), dp(16), dp(18), dp(18))
    layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(14) }
    addView(text(title, 18f, bold = true))
    children.forEach { addView(it) }
}

/**
 * Android 15 以降は画面全体（ステータスバー・ナビゲーションバーの裏）まで描画されるので、
 * その分の余白を足す。上はステータスバーの下で切り、下は最後まで
 * スクロールしたときにナビゲーションバーと重ならないよう中身の余白に足す。
 * それより前の Android では余白は 0 で届くので、見た目は変わらない。
 */
internal fun ScrollView.fitSystemBars(content: View) {
    val baseBottom = content.paddingBottom
    setOnApplyWindowInsetsListener { v, insets ->
        val (l, t, r, b) = if (Build.VERSION.SDK_INT >= 30) {
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            listOf(i.left, i.top, i.right, i.bottom)
        } else {
            @Suppress("DEPRECATION")
            listOf(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        v.setPadding(l, t, r, 0)
        content.setPadding(content.paddingLeft, content.paddingTop, content.paddingRight, baseBottom + b)
        insets
    }
    requestApplyInsets()
}
