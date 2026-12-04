package xyz.enoki.motivnavi.link

import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.os.Build
import androidx.annotation.RequiresApi

/**
 * Android 12 以降：コンパニオン登録した端末がつながった／離れたことを OS が知らせてくれる。
 * BtReceiver と二重に呼ばれても、GpsShareService 側で重複は無視される。
 */
@RequiresApi(31)
class LinkPresenceService : CompanionDeviceService() {
    @Deprecated("Deprecated in API 33")
    override fun onDeviceAppeared(address: String) {
        if (Link.Prefs(this).autoShare && Link.isTarget(this, address)) {
            Link.startSharing(this, "presence appeared")
        }
    }

    @Deprecated("Deprecated in API 33")
    override fun onDeviceDisappeared(address: String) {
        if (Link.isTarget(this, address)) Link.stopSharing(this, "presence disappeared")
    }

    @RequiresApi(33)
    override fun onDeviceAppeared(associationInfo: AssociationInfo) {
        val addr = associationInfo.deviceMacAddress?.toString() ?: return
        @Suppress("DEPRECATION") onDeviceAppeared(addr)
    }

    @RequiresApi(33)
    override fun onDeviceDisappeared(associationInfo: AssociationInfo) {
        val addr = associationInfo.deviceMacAddress?.toString() ?: return
        @Suppress("DEPRECATION") onDeviceDisappeared(addr)
    }
}
