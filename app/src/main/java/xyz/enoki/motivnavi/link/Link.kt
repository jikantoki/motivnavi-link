package xyz.enoki.motivnavi.link

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.UUID

/** Linux 側の対応アプリ（Linux Radar など）と共通の約束ごと */
object Link {
    /** Linux 側の gps.py の LINK_UUID と同じにすること */
    val SERVICE_UUID: UUID = UUID.fromString("5a1d7e2c-8b3f-4c6a-9e0d-6d6f74697667")
    const val TAG = "MotivnaviLink"

    /** 接続先などの保存 */
    class Prefs(context: Context) {
        private val sp = context.getSharedPreferences("link", Context.MODE_PRIVATE)
        var targetAddress: String?
            get() = sp.getString("target_address", null)
            set(v) = sp.edit().putString("target_address", v).apply()
        var targetName: String?
            get() = sp.getString("target_name", null)
            set(v) = sp.edit().putString("target_name", v).apply()
        var autoShare: Boolean
            get() = sp.getBoolean("auto_share", true)
            set(v) = sp.edit().putBoolean("auto_share", v).apply()
        /** 位置情報の使いみち（アプリを閉じているときも使うこと）の説明に同意したか */
        var locationDisclosureAccepted: Boolean
            get() = sp.getBoolean("location_disclosure_v1", false)
            set(v) = sp.edit().putBoolean("location_disclosure_v1", v).apply()
    }

    fun isTarget(context: Context, address: String?): Boolean {
        val t = Prefs(context).targetAddress ?: return false
        return address != null && address.equals(t, ignoreCase = true)
    }

    /** 送信に必ず要る権限のうち、まだ許可されていないもの（表示名つき） */
    fun missingRequired(context: Context): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        fun ok(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
        if (!ok(Manifest.permission.ACCESS_FINE_LOCATION)) list += Manifest.permission.ACCESS_FINE_LOCATION to "位置情報（正確な位置）"
        if (Build.VERSION.SDK_INT >= 31 && !ok(Manifest.permission.BLUETOOTH_CONNECT)) {
            list += Manifest.permission.BLUETOOTH_CONNECT to "付近のデバイス（Bluetooth）"
        }
        return list
    }

    /** 権限が足りないときに出す通知（タップでアプリを開く） */
    fun notifyNeedPermission(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel("setup", "設定のお知らせ", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, 10, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(context, "setup")
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Motivnavi Link：権限の許可が必要です")
            .setContentText("位置を送るには、アプリを開いて権限を許可してください")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { nm.notify(2, n) } catch (_: SecurityException) {}
    }

    /** 共有を始める（すでに動いていれば何もしない） */
    fun startSharing(context: Context, reason: String) {
        val p = Prefs(context)
        val addr = p.targetAddress ?: return
        // 権限が足りないまま常駐（フォアグラウンドサービス）を始めると、
        // OS に強制終了されるので、ここで止めて知らせる
        if (missingRequired(context).isNotEmpty()) {
            Log.w(TAG, "missing permissions, not starting: $reason")
            Status.set(Status.State.ERROR, "権限が足りないため送信できません。下の「権限を許可する」から許可してください")
            notifyNeedPermission(context)
            return
        }
        Log.i(TAG, "start sharing: $reason")
        val i = Intent(context, GpsShareService::class.java)
            .setAction(GpsShareService.ACTION_START)
            .putExtra(GpsShareService.EXTRA_ADDRESS, addr)
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        } catch (e: Exception) {
            // バックグラウンドからの起動が OS に止められた場合など
            Log.w(TAG, "could not start service: $e")
            Status.set(Status.State.ERROR, "自動で開始できませんでした。アプリを開いて設定を確認してください")
        }
    }

    fun stopSharing(context: Context, reason: String) {
        Log.i(TAG, "stop sharing: $reason")
        context.stopService(Intent(context, GpsShareService::class.java))
    }
}

/** 画面に出す状態（アプリ内だけで共有） */
object Status {
    enum class State { IDLE, CONNECTING, SENDING, ERROR }

    @Volatile var state: State = State.IDLE
        private set
    @Volatile var message: String = "待機中"
        private set
    @Volatile var speedKmh: Float? = null

    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<() -> Unit>()

    fun set(s: State, msg: String) {
        state = s
        message = msg
        main.post { listeners.toList().forEach { it() } }
    }

    fun listen(l: () -> Unit) { listeners += l }
    fun unlisten(l: () -> Unit) { listeners -= l }
}
