package xyz.enoki.motivnavi.link

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import java.io.IOException
import java.io.OutputStream

/**
 * 登録した Motivnavi 端末に Bluetooth（RFCOMM）でつなぎ、1秒ごとに位置を NMEA で送る。
 * つながっている間だけ GPS を使い、つながらなければ少しずつ間隔をあけて再接続する。
 */
class GpsShareService : Service() {
    companion object {
        const val ACTION_START = "xyz.enoki.motivnavi.link.START"
        const val ACTION_STOP = "xyz.enoki.motivnavi.link.STOP"
        const val EXTRA_ADDRESS = "address"
        private const val CHANNEL = "share"
        private const val NOTIFY_ID = 1
        /** これだけつながらなければ諦める（タブレット側の対応アプリが動いていない等） */
        private const val GIVE_UP_MS = 5 * 60 * 1000L
    }

    private lateinit var io: HandlerThread
    private lateinit var ioHandler: Handler
    private val main = Handler(Looper.getMainLooper())
    private var device: BluetoothDevice? = null
    private var socket: BluetoothSocket? = null
    private var out: OutputStream? = null
    private var running = false
    private var gpsOn = false
    private var failSince = 0L
    private var backoff = 2000L
    private var deviceName = "Motivnavi"
    private var fixCount = 0

    private val lm by lazy { getSystemService(LocationManager::class.java) }

    private val listener = object : LocationListener {
        override fun onLocationChanged(loc: Location) = send(loc)
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {
            Status.set(Status.State.ERROR, "スマホの位置情報（GPS）がオフになっています")
            updateNotification()
        }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        io = HandlerThread("link-io").apply { start() }
        ioHandler = Handler(io.looper)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()  // 手動で止めたときは、次に Bluetooth がつながるまで自動では始めない
            return START_NOT_STICKY
        }
        // 先にフォアグラウンド化する（5秒以内に呼ばないと OS に止められる）
        if (!goForeground()) {
            Link.notifyNeedPermission(this)
            stopSelf()
            return START_NOT_STICKY
        }
        val addr = intent?.getStringExtra(EXTRA_ADDRESS) ?: Link.Prefs(this).targetAddress
        if (addr == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running && device?.address.equals(addr, true)) return START_STICKY
        val bt = getSystemService(BluetoothManager::class.java)?.adapter
        if (bt == null || !bt.isEnabled) {
            Status.set(Status.State.ERROR, "Bluetooth がオフです")
            stopSelf()
            return START_NOT_STICKY
        }
        device = bt.getRemoteDevice(addr)
        deviceName = Link.Prefs(this).targetName ?: addr
        running = true
        failSince = SystemClock.elapsedRealtime()
        backoff = 2000L
        Status.set(Status.State.CONNECTING, "$deviceName に接続しています…")
        updateNotification()
        ioHandler.post(::connect)
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        stopGps()
        ioHandler.removeCallbacksAndMessages(null)
        ioHandler.post { closeSocket() }
        io.quitSafely()
        Status.speedKmh = null
        Status.set(Status.State.IDLE, "待機中")
        super.onDestroy()
    }

    // ------------------------------------------------------------------ 接続
    @SuppressLint("MissingPermission")
    private fun connect() {
        if (!running || socket != null) return
        val dev = device ?: return
        try {
            // 検索中だと接続が遅くなるので止める。Android 12 以降は別の権限（付近のデバイスの検索）が
            // 要るため、その権限が無ければ何もしない（無くても接続はできる）
            if (Build.VERSION.SDK_INT < 31 ||
                checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED) {
                try {
                    getSystemService(BluetoothManager::class.java)?.adapter?.cancelDiscovery()
                } catch (_: SecurityException) {}
            }
            val s = dev.createRfcommSocketToServiceRecord(Link.SERVICE_UUID)
            s.connect()
            socket = s
            out = s.outputStream
            backoff = 2000L
            Log.i(Link.TAG, "connected to ${dev.address}")
            Status.set(Status.State.SENDING, "$deviceName に位置を送っています")
            main.post { startGps(); updateNotification() }
        } catch (e: SecurityException) {
            Status.set(Status.State.ERROR, "Bluetooth の権限がありません。アプリを開いて許可してください")
            main.post { stopSelf() }
        } catch (e: IOException) {
            Log.i(Link.TAG, "connect failed: ${e.message}")
            closeSocket()
            if (SystemClock.elapsedRealtime() - failSince > GIVE_UP_MS) {
                Status.set(Status.State.ERROR, "$deviceName に接続できませんでした")
                main.post { stopSelf() }
                return
            }
            Status.set(Status.State.CONNECTING, "$deviceName を待っています…\n" +
                    "（つながらない場合：タブレットの対応アプリで受信の準備ができているか確認してください。手順は「対応アプリ一覧」にあります" +
                    (e.message?.let { "／詳細：$it" } ?: "") + "）")
            ioHandler.postDelayed(::connect, backoff)
            backoff = (backoff * 2).coerceAtMost(15000L)
        }
    }

    private fun closeSocket() {
        try { socket?.close() } catch (_: IOException) {}
        socket = null
        out = null
    }

    private fun send(loc: Location) {
        Status.speedKmh = if (loc.hasSpeed()) loc.speed * 3.6f else null
        val data = Nmea.sentences(loc).toByteArray(Charsets.US_ASCII)
        ioHandler.post {
            val o = out ?: return@post
            try {
                o.write(data)
                o.flush()
            } catch (e: IOException) {
                Log.i(Link.TAG, "send failed: ${e.message}")
                closeSocket()
                main.post { stopGps(); updateNotification() }
                if (running) {
                    failSince = SystemClock.elapsedRealtime()
                    Status.set(Status.State.CONNECTING, "接続が切れました。再接続しています…")
                    ioHandler.postDelayed(::connect, 2000L)
                }
            }
        }
        if (++fixCount % 5 == 0) updateNotification()
    }

    // ------------------------------------------------------------------ GPS
    @SuppressLint("MissingPermission")
    private fun startGps() {
        if (gpsOn || !running) return
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            Status.set(Status.State.ERROR, "位置情報の権限がありません。アプリを開いて許可してください")
            return
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            gpsOn = true
            if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                Status.set(Status.State.ERROR, "スマホの位置情報（GPS）がオフになっています")
            }
        } catch (e: Exception) {
            Status.set(Status.State.ERROR, "GPS を使えません: ${e.message}")
        }
    }

    private fun stopGps() {
        if (gpsOn) {
            lm.removeUpdates(listener)
            gpsOn = false
        }
    }

    // ------------------------------------------------------------------ 通知
    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_share), NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, GpsShareService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val sp = Status.speedKmh
        val text = Status.message + if (Status.state == Status.State.SENDING && sp != null) "（${sp.toInt()} km/h）" else ""
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "停止", stop).build())
            .build()
    }

    private fun goForeground(): Boolean = try {
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            // 種類ごとに必要な権限があるものだけ付ける（無い種類を付けると OS がエラーにする）
            var type = 0
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            }
            if (Build.VERSION.SDK_INT < 31 ||
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) {
                type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            }
            if (type == 0) type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            startForeground(NOTIFY_ID, n, type)
        } else {
            startForeground(NOTIFY_ID, n)
        }
        true
    } catch (e: Exception) {
        Log.w(Link.TAG, "startForeground failed: $e")
        Status.set(Status.State.ERROR, "常駐を開始できませんでした（権限を確認してください）")
        false
    }

    private fun updateNotification() {
        if (!running) return
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIFY_ID, buildNotification())
        } catch (_: SecurityException) {}
    }
}
