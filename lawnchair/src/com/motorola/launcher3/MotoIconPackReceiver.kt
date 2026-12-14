package com.motorola.launcher3

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.android.launcher3.LauncherAppState

/**
 * Receives Motorola Personalize / Themes icon pack change broadcasts
 * (`com.motorola.launcher3.ICON_PACK_CHANGED`) and reloads launcher icons.
 */
class MotoIconPackReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_ICON_PACK_CHANGED) return
        Log.d(TAG, "Received Motorola ICON_PACK_CHANGED broadcast; reloading launcher model")
        try {
            LauncherAppState.getInstance(context.applicationContext).model.forceReload()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to reload launcher model on ICON_PACK_CHANGED", e)
        }
    }

    companion object {
        private const val TAG = "MotoIconPackReceiver"
        const val ACTION_ICON_PACK_CHANGED = "com.motorola.launcher3.ICON_PACK_CHANGED"
    }
}
