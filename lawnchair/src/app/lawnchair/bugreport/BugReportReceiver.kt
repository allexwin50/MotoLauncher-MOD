package app.lawnchair.bugreport

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.android.launcher3.BuildConfig

class BugReportReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Disabled: user captures logs externally (e.g. LogFox).
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "${BuildConfig.APPLICATION_ID}.bugreport.ERROR"
        const val STATUS_CHANNEL_ID = "${BuildConfig.APPLICATION_ID}.bugreport.STATUS"
        const val COPY_ACTION = "${BuildConfig.APPLICATION_ID}.bugreport.COPY"
        const val UPLOAD_ACTION = "${BuildConfig.APPLICATION_ID}.bugreport.UPLOAD"
        const val UPLOAD_COMPLETE_ACTION = "${BuildConfig.APPLICATION_ID}.bugreport.UPLOAD_COMPLETE"

        fun notify(context: Context, report: BugReport, uploading: Boolean = false) {
            // Disabled: no crash/log share notifications.
        }
    }
}
