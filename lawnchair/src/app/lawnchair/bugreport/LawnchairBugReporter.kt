package app.lawnchair.bugreport

import android.app.NotificationManager
import android.content.Context
import app.lawnchair.util.MainThreadInitializedObject
import app.lawnchair.util.requireSystemService

class LawnchairBugReporter(context: Context) {

    init {
        try {
            val nm: NotificationManager = context.requireSystemService()
            nm.deleteNotificationChannel(BugReportReceiver.NOTIFICATION_CHANNEL_ID)
            nm.deleteNotificationChannel(BugReportReceiver.STATUS_CHANNEL_ID)
        } catch (_: Throwable) {
        }
    }

    companion object {
        val INSTANCE = MainThreadInitializedObject(::LawnchairBugReporter)
    }
}
