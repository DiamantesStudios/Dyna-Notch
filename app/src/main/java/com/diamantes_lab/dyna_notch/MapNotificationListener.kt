package com.diamantes_lab.dyna_notch

import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MapNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return

        // Check for Google Maps, Waze, or OsmAnd
        if (packageName == "com.google.android.apps.maps" ||
            packageName == "com.waze" ||
            packageName.contains("navigation")) {

            val extras = sbn.notification.extras
            val title = extras.getCharSequence("android.title")?.toString().orEmpty()
            val text = extras.getCharSequence("android.text")?.toString().orEmpty()
            val subText = extras.getCharSequence("android.subText")?.toString().orEmpty()

            if (title.isNotBlank() || text.isNotBlank()) {
                val intent = Intent(IslandEventContract.ACTION_ACTIVITY_UPDATE).apply {
                    setPackage(this@MapNotificationListener.packageName)
                    putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, "nav_$packageName")
                    putExtra(IslandEventContract.EXTRA_ACTIVITY_TYPE, IslandEventContract.EVENT_NAVIGATION)
                    putExtra(IslandEventContract.EXTRA_ACTIVITY_TITLE, title)
                    putExtra(IslandEventContract.EXTRA_ACTIVITY_SUBTITLE, text)
                    putExtra(IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION, subText)
                    putExtra(IslandEventContract.EXTRA_EVENT_ACTIVE, true)
                }
                sendBroadcast(intent)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: return
        if (packageName == "com.google.android.apps.maps" || packageName == "com.waze") {
            val intent = Intent(IslandEventContract.ACTION_ACTIVITY_REMOVE).apply {
                setPackage(this@MapNotificationListener.packageName)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, "nav_$packageName")
            }
            sendBroadcast(intent)
        }
    }
}