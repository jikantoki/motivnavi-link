package xyz.enoki.motivnavi.link

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/** 登録した Motivnavi 端末との Bluetooth 接続・切断で、共有を自動で開始・停止する */
class BtReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Link.Prefs(context)
        if (!prefs.autoShare) return
        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        if (!Link.isTarget(context, device?.address)) return

        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> Link.startSharing(context, "ACL connected")
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> Link.stopSharing(context, "ACL disconnected")
            else -> {
                // A2DP / ハンズフリーの接続状態（Mediablue で音楽をつないだとき等）
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                if (state == BluetoothProfile.STATE_CONNECTED) Link.startSharing(context, "profile connected")
            }
        }
    }
}
