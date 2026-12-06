package xyz.enoki.motivnavi.link

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView

/** Motivnavi Link が送った位置を使える、Motivnavi OS 側のアプリの一覧 */
class SupportedAppsActivity : Activity() {

    /** 対応アプリが増えたら、ここに足す */
    private class App(val name: String, val id: String, val summary: String, val steps: List<String>)

    private val apps = listOf(
        App(
            name = "レー探（Linux Radar）",
            id = "xyz.enoki.motivnavi.radar",
            summary = "固定オービスや取締りポイントに近づくと、音と画面で知らせるアプリです。" +
                    "このスマホの位置と速度を使います。",
            steps = listOf(
                "タブレットでレー探を開き、「スマホ連携」→「Bluetooth を準備する」を押す",
                "初めてのときは「スマホとペアリングする」を押し、このスマホの「設定 → Bluetooth」でタブレットとペアリングする",
                "Motivnavi Link の「接続先を選ぶ」でタブレットを選ぶ"
            )
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "対応アプリ"
        window.statusBarColor = Color.parseColor(BG)
        window.navigationBarColor = Color.parseColor(BG)
        setContentView(buildUi())
    }

    private fun gap(v: View, top: Int = 10) = v.apply { setPadding(0, dp(top), 0, 0) }

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(28))
        }
        root.addView(text("対応アプリ", 28f, bold = true))
        root.addView(text("Motivnavi Link が送ったスマホの位置を使える、Motivnavi OS のアプリです。" +
                "対応アプリは今後増やしていきます。", 15f, MUTED))

        apps.forEach { app ->
            val steps = app.steps.mapIndexed { i, s -> "${'\u2460' + i} $s" }.joinToString("\n")
            root.addView(card(app.name,
                text(app.id, 13f, MUTED),
                gap(text(app.summary, 15f)),
                gap(text("使い方", 15f, bold = true), 14),
                gap(text(steps, 14f, MUTED), 4)))
        }

        root.addView(button("戻る") { finish() })

        return ScrollView(this).apply {
            setBackgroundColor(Color.parseColor(BG))
            addView(root)
            fitSystemBars(root)
        }
    }
}
