package com.motorola.launcher3

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.lawnchair.icons.LawnchairThemeManager
import app.lawnchair.icons.iconpack.IconPackProvider
import app.lawnchair.preferences.PreferenceManager
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.LauncherAppState
import com.android.launcher3.graphics.ThemeManager
import com.android.launcher3.icons.LauncherIcons
import com.android.launcher3.util.Executors
import com.android.quickstep.RecentsModel

class MotoIconPackReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_ICON_PACK_CHANGED -> syncFromMotoSettings(context, forceReloadEvenIfUnchanged = true)
            ACTION_OVERLAY_CHANGED -> reloadAllIcons(context)
        }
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
                IconPackProvider.INSTANCE.get(appContext).clearCache()
                val motoPack = MotoSystemSettings.getAppliedMotoIconPack(appContext)
                val pref = PreferenceManager.getInstance(appContext).iconPackPackage
                val changed = motoPack != null && pref.get() != motoPack
                if (motoPack != null && changed) {
                    pref.set(motoPack)
                }
                if (forceReloadEvenIfUnchanged || changed) {
                    reloadAllIcons(appContext)
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to sync Motorola icon pack settings", t)
            }
        }

        @JvmStatic
        fun reloadAllIcons(context: Context) {
            try {
                val appContext = context.applicationContext
                IconPackProvider.INSTANCE.get(appContext).clearCache()
                val idp = InvariantDeviceProfile.INSTANCE.get(appContext)
                val las = LauncherAppState.INSTANCE.get(appContext)
                val reloadIcons = {
                    try {
                        RecentsModel.INSTANCE.get(appContext).onThemeChanged()
                    } catch (_: Throwable) {
                    }
                    Executors.MODEL_EXECUTOR.execute {
                        try {
                            LauncherIcons.clearPool(appContext)
                            las.iconCache.clearMemoryCache()
                            las.iconCache.updateIconParams(idp.fillResIconDpi, idp.iconBitmapSize)
                            las.model.forceReload()
                        } catch (t: Throwable) {
                            Log.e(TAG, "Failed to reload launcher icons", t)
                        }
                    }
                }
                val themeManager =
                    ThemeManager.INSTANCE.get(appContext) as? LawnchairThemeManager
                if (themeManager != null) {
                    themeManager.refreshThemeState(reloadIcons)
                } else {
                    reloadIcons()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to refresh launcher icons", t)
            }
        }

        private const val TAG = "MotoIconPackReceiver"
    }
}
