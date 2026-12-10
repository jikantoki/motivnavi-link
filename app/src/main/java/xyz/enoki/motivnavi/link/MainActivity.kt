package xyz.enoki.motivnavi.link

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executor

/** 設定画面：権限・接続先（Motivnavi 端末）の登録・自動共有のオン／オフ */
class MainActivity : Activity() {
    companion object {
        /** 位置情報の使いみちの説明。Google Play の「目立つ開示」として、権限を求める前に表示する */
        const val LOCATION_DISCLOSURE =
            "Motivnavi Link は、アプリを閉じているときや使っていないときも、位置情報を収集します。\n\n" +
            "使いみち：このスマホが、登録した車載タブレット（Motivnavi OS）と Bluetooth でつながったときに、" +
            "アプリを開かなくても自動で現在地をタブレットに送り、タブレットのオービス警報アプリ「レー探」で使えるようにするためです。\n\n" +
            "・位置情報は、選んだタブレットにだけ Bluetooth で送ります\n" +
            "・インターネットや開発者には送信せず、保存もしません\n" +
            "・送信中は通知を表示し、Bluetooth が切れると止まります\n\n" +
            "同意すると、このあと位置情報の権限を求めます。"
        private const val REQ_PERM = 1
        private const val REQ_BG_LOCATION = 2
        private const val REQ_ASSOCIATE = 3
    }

    private lateinit var prefs: Link.Prefs
    private lateinit var statusText: TextView
    private lateinit var permText: TextView
    private lateinit var permButton: Button
    private lateinit var batteryButton: Button
    private lateinit var targetText: TextView
    private lateinit var autoSwitch: Switch
    private val statusListener: () -> Unit = { refreshStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Link.Prefs(this)
        window.statusBarColor = Color.parseColor(BG)
        window.navigationBarColor = Color.parseColor(BG)
        setContentView(buildUi())
    }

    private var askedOnce = false

    override fun onResume() {
        super.onResume()
        Status.listen(statusListener)
        refreshAll()
        // 初めて開いたときなど、必須の権限が足りなければ自動で聞く（1回だけ）
        if (!askedOnce && Link.missingRequired(this).isNotEmpty()) {
            askedOnce = true
            requestNextPermission()
        }
    }

    override fun onPause() {
        Status.unlisten(statusListener)
        super.onPause()
    }

    // ================================================================== 画面
    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(28))
        }
        root.addView(text("Motivnavi Link", 28f, bold = true))
        root.addView(text("Motivnavi OS の端末と Bluetooth でつながると、自動でこのスマホの位置（GPS）を送ります。" +
                "送った位置は、Motivnavi OS の対応アプリで使われます。", 15f, MUTED))

        statusText = text("", 17f)
        root.addView(card("状態", statusText,
            button("今すぐ送信を開始") {
                when {
                    Link.missingRequired(this).isNotEmpty() -> {
                        toast("先に権限を許可してください")
                        requestNextPermission()
                    }
                    prefs.targetAddress == null -> toast("先に接続先を登録してください")
                    else -> Link.startSharing(this, "manual")
                }
            },
            button("停止") { Link.stopSharing(this, "manual") }))

        permText = text("", 15f, MUTED)
        permButton = button("権限を許可する", primary = true) { requestNextPermission() }
        batteryButton = button("電池の最適化をオフにする（おすすめ）") { askBatteryExemption() }
        root.addView(card("1. 権限", permText, permButton, batteryButton))

        targetText = text("", 15f, MUTED)
        root.addView(card("2. 接続先の Motivnavi 端末", targetText,
            button("接続先を選ぶ", primary = true) { pickDevice() }))

        autoSwitch = Switch(this).apply {
            text = "Bluetooth でつながったら自動で位置を送る"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, 0)
            setOnCheckedChangeListener { _, on -> prefs.autoShare = on }
        }
        root.addView(card("3. 自動で送る", autoSwitch,
            text("オンにすると、アプリを閉じているときも、登録した端末と Bluetooth でつながったら自動で現在地を送ります" +
                    "（送信中は通知を表示します）。切断されると自動で止まります。位置は Bluetooth でつながった端末にだけ送り、" +
                    "インターネットには送信せず、保存もしません。", 14f, MUTED)))

        root.addView(card("対応アプリ",
            text("このスマホの位置を使える Motivnavi OS のアプリと、それぞれの準備のしかたを確認できます。", 15f, MUTED),
            button("対応アプリ一覧を見る") { startActivity(Intent(this, SupportedAppsActivity::class.java)) }))

        root.addView(text("\n製作：エノキ電気 ENOKI ELECTRONICS（https://enoki.xyz）", 13f, MUTED))

        return ScrollView(this).apply {
            setBackgroundColor(Color.parseColor(BG))
            addView(root)
            fitSystemBars(root)
        }
    }

    private fun refreshAll() {
        refreshStatus()
        refreshPermissions()
        refreshTarget()
        autoSwitch.isChecked = prefs.autoShare
    }

    private fun refreshStatus() {
        val color = when (Status.state) {
            Status.State.SENDING -> "#4cd38a"
            Status.State.ERROR -> "#ff8a8f"
            Status.State.CONNECTING -> "#ffd23f"
            Status.State.IDLE -> "#eef1f4"
        }
        statusText.text = Status.message
        statusText.setTextColor(Color.parseColor(color))
    }

    // ================================================================== 権限
    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun missingPermissions(): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) list += Manifest.permission.ACCESS_FINE_LOCATION to "位置情報（正確な位置）"
        if (Build.VERSION.SDK_INT >= 31 && !granted(Manifest.permission.BLUETOOTH_CONNECT)) list += Manifest.permission.BLUETOOTH_CONNECT to "付近のデバイス（Bluetooth）"
        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) list += Manifest.permission.POST_NOTIFICATIONS to "通知"
        if (Build.VERSION.SDK_INT >= 29 && !granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) list += Manifest.permission.ACCESS_BACKGROUND_LOCATION to "位置情報を「常に許可」"
        return list
    }

    private fun batteryExempt(): Boolean =
        getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun refreshPermissions() {
        val missing = missingPermissions()
        permText.text = if (missing.isEmpty()) "必要な権限はすべて許可されています。"
        else "まだ許可されていない権限：\n・" + missing.joinToString("\n・") { it.second } +
                "\n\n位置情報は、アプリを閉じているときも、Bluetooth でつながった車載タブレットに現在地を送るために使います。"
        permButton.visibility = if (missing.isEmpty()) View.GONE else View.VISIBLE
        batteryButton.visibility = if (batteryExempt()) View.GONE else View.VISIBLE
    }

    private fun requestNextPermission() {
        val missing = missingPermissions()
        if (missing.isEmpty()) return
        // 位置情報の権限を求める前に、何のために（アプリを閉じているときも）使うのかを説明して同意をもらう
        val needsLocation = missing.any {
            it.first == Manifest.permission.ACCESS_FINE_LOCATION || it.first == Manifest.permission.ACCESS_BACKGROUND_LOCATION
        }
        if (needsLocation && !prefs.locationDisclosureAccepted) {
            showLocationDisclosure()
            return
        }
        val first = missing.filter { it.first != Manifest.permission.ACCESS_BACKGROUND_LOCATION }
        if (first.isNotEmpty()) {
            requestPermissions(first.map { it.first }.toTypedArray(), REQ_PERM)
            return
        }
        // 「常に許可」は Android の決まりで、最初の許可とは別に、設定画面で選んでもらう
        AlertDialog.Builder(this)
            .setTitle("位置情報を「常に許可」にしてください")
            .setMessage("アプリを閉じているときも、Bluetooth でつながった車載タブレットに現在地を送るために必要です。\n" +
                    "次の画面で「常に許可」を選んでください。")
            .setPositiveButton("設定を開く") { _, _ ->
                requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), REQ_BG_LOCATION)
            }
            .setNegativeButton("あとで", null)
            .show()
    }

    /** 位置情報の使いみちの説明（目立つ開示）。同意したときだけ、位置情報の権限を求める */
    private fun showLocationDisclosure() {
        AlertDialog.Builder(this)
            .setTitle("位置情報の利用について")
            .setMessage(LOCATION_DISCLOSURE)
            .setCancelable(false)
            .setPositiveButton("同意する") { _, _ ->
                prefs.locationDisclosureAccepted = true
                requestNextPermission()
            }
            .setNegativeButton("同意しない") { _, _ ->
                toast("位置情報を使わないと、タブレットに現在地を送れません")
                refreshPermissions()
            }
            .show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshPermissions()
        // 「今後表示しない」などで OS がもう聞いてくれない場合は、アプリの設定画面へ案内する
        val blocked = permissions.indices.any {
            grantResults.getOrNull(it) == PackageManager.PERMISSION_DENIED &&
                    !shouldShowRequestPermissionRationale(permissions[it])
        }
        if (blocked && Link.missingRequired(this).isNotEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("権限を設定画面で許可してください")
                .setMessage("この画面からは許可を求められなくなっています。\n" +
                        "アプリ情報の「権限」で、位置情報（常に許可）と付近のデバイスを許可してください。")
                .setPositiveButton("設定を開く") { _, _ ->
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("閉じる", null)
                .show()
            return
        }
        if (requestCode == REQ_PERM && missingPermissions().any { it.first == Manifest.permission.ACCESS_BACKGROUND_LOCATION }
            && granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestNextPermission()
        }
    }

    @SuppressLint("BatteryLife")
    private fun askBatteryExemption() {
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    // ================================================================== 接続先
    private fun refreshTarget() {
        val addr = prefs.targetAddress
        targetText.text = if (addr == null) "まだ登録されていません。\n" +
                "① タブレットの対応アプリで、スマホとペアリングできる状態にする（手順は下の「対応アプリ」で確認できます）\n" +
                "② このスマホの「設定 → Bluetooth」でタブレットとペアリングする\n" +
                "③ 下の「接続先を選ぶ」でタブレットを選ぶ"
        else "${prefs.targetName ?: "Motivnavi"}（$addr）" +
                if (isAssociated(addr)) "\nコンパニオン端末として登録済み" else "\n※ コンパニオン登録がまだです（もう一度選んでください）"
    }

    @SuppressLint("MissingPermission")
    private fun pickDevice() {
        if (Build.VERSION.SDK_INT >= 31 && !granted(Manifest.permission.BLUETOOTH_CONNECT)) {
            toast("先に「付近のデバイス」の権限を許可してください")
            requestNextPermission()
            return
        }
        val bt = getSystemService(BluetoothManager::class.java)?.adapter
        if (bt == null || !bt.isEnabled) {
            toast("Bluetooth をオンにしてください")
            return
        }
        val devices = try {
            bt.bondedDevices.sortedBy { it.name ?: it.address }
        } catch (e: SecurityException) {
            toast("Bluetooth の権限がありません。「権限を許可する」から許可してください")
            return
        }
        if (devices.isEmpty()) {
            toast("ペアリング済みの端末がありません。先にスマホの Bluetooth 設定でタブレットとペアリングしてください")
            return
        }
        val labels = devices.map { "${it.name ?: "（名前なし）"}\n${it.address}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Motivnavi 端末を選ぶ")
            .setItems(labels) { _, i -> choose(devices[i]) }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    @SuppressLint("MissingPermission")
    private fun choose(d: BluetoothDevice) {
        prefs.targetAddress = d.address
        prefs.targetName = try { d.name } catch (_: SecurityException) { null }
        refreshTarget()
        associate(d.address)
    }

    // ---- コンパニオン登録（これで、アプリを開いていなくても裏から送信を始められる）
    private val cdm by lazy { getSystemService(CompanionDeviceManager::class.java) }

    private fun isAssociated(addr: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= 33) cdm.myAssociations.any { it.deviceMacAddress?.toString().equals(addr, true) }
        else @Suppress("DEPRECATION") cdm.associations.any { it.equals(addr, true) }
    } catch (e: Exception) {
        false
    }

    private fun associate(addr: String) {
        if (isAssociated(addr)) {
            observePresence(addr)
            return
        }
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(addr).build())
            .setSingleDevice(true)
            .build()
        val callback = object : CompanionDeviceManager.Callback() {
            @Deprecated("Deprecated in API 33")
            override fun onDeviceFound(chooserLauncher: IntentSender) = launch(chooserLauncher)
            override fun onAssociationPending(intentSender: IntentSender) = launch(intentSender)
            override fun onAssociationCreated(associationInfo: AssociationInfo) {
                runOnUiThread { observePresence(addr); refreshTarget() }
            }
            override fun onFailure(error: CharSequence?) {
                runOnUiThread {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("コンパニオン登録ができませんでした")
                        .setMessage("理由：${error ?: "不明"}\n\n" +
                                "タブレットの対応アプリで、タブレットを見つけられる状態にしてから、" +
                                "もう一度「接続先を選ぶ」を押してください（手順は「対応アプリ一覧」で確認できます）。\n\n" +
                                "登録できなくても、このアプリを開いている間は手動で送信できます。")
                        .setPositiveButton("OK", null)
                        .show()
                }
            }
        }
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                val exec = Executor { runOnUiThread(it) }
                cdm.associate(request, exec, callback)
            } else {
                @Suppress("DEPRECATION") cdm.associate(request, callback, null)
            }
        } catch (e: Exception) {
            Log.w(Link.TAG, "associate failed: $e")
            toast("コンパニオン登録に失敗しました：${e.message}")
        }
    }

    private fun launch(sender: IntentSender) {
        try {
            startIntentSenderForResult(sender, REQ_ASSOCIATE, null, 0, 0, 0)
        } catch (e: Exception) {
            toast("登録画面を開けませんでした")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_ASSOCIATE) {
            if (resultCode == RESULT_OK) {
                prefs.targetAddress?.let { observePresence(it) }
                toast("登録しました。次に Bluetooth でつながると自動で送信を始めます")
            }
            refreshTarget()
        }
    }

    private fun observePresence(addr: String) {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                @Suppress("DEPRECATION") cdm.startObservingDevicePresence(addr)
            } catch (e: Exception) {
                Log.w(Link.TAG, "startObservingDevicePresence: $e")
            }
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
