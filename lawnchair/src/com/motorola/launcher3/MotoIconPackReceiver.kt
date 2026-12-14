package com.motorola.launcher3

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.lawnchair.preferences.PreferenceManager
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.icons.LauncherIcons
import com.android.launcher3.util.Executors
import com.android.quickstep.RecentsModel

class MotoIconPackReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_ICON_PACK_CHANGED) return
        syncFromMotoSettings(context.applicationContext, forceReloadEvenIfUnchanged = true)
    }

    companion object {
        const val ACTION_ICON_PACK_CHANGED = "com.motorola.launcher3.ICON_PACK_CHANGED"
        const val ACTION_OVERLAY_CHANGED = "android.intent.action.OVERLAY_CHANGED"

        @JvmStatic
        @JvmOverloads
        fun syncFromMotoSettings(
            context: Context,
            forceReloadEvenIfUnchanged: Boolean = false,
        ) {
            try {
                val appContext = context.applicationContext
                val motoPack = MotoSystemSettings.getAppliedMotoIconPack(appContext)
                val pref = PreferenceManager.getInstance(appContext).iconPackPackage
                if (pref.get() != motoPack) {
                    pref.set(motoPack)
                } else if (forceReloadEvenIfUnchanged) {
                    reloadAllIcons(appContext)
                }
            } catch (_: Throwable) {
            }
        }

        @JvmStatic
        fun reloadAllIcons(context: Context) {
            try {
                val appContext = context.applicationContext
                val idp = InvariantDeviceProfile.INSTANCE.get(appContext)
                val las = LauncherAppState.INSTANCE.get(appContext)
                RecentsModel.INSTANCE.get(appContext).onThemeChanged()
                Executors.MODEL_EXECUTOR.execute {
                    try {
                        LauncherIcons.clearPool(appContext)
                        las.iconCache.clearMemoryCache()
                        las.iconCache.updateIconParams(idp.fillResIconDpi, idp.iconBitmapSize)
                        las.model.forceReload()
                    } catch (_: Throwable) {
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }
}
