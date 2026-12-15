package com.motorola.launcher3

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.Rect
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import app.lawnchair.util.isMotorolaStock
import org.json.JSONObject

object MotoSystemSettings {
    const val KEY_SEARCH_ALL_ENTRYPOINTS = "search_all_entrypoints_enabled"
    const val KEY_HIDE_GESTURE_PILL = "hide_gesture_pill"
    const val KEY_PREF_ICON_PACK = "pref_icon_pack"
    const val KEY_THEME_OVERLAY_PACKAGES = "theme_customization_overlay_packages"
    const val SYSTEM_ICON_PACK_VALUE = "system"
    const val PERSONALIZE_PACKAGE = "com.motorola.personalize"

    private const val MOTO_SETTINGS_SECURE_CLASS =
        "com.motorola.android.provider.MotorolaSettings\$Secure"
    private const val OVERLAY_CATEGORY_ICON_SHAPE =
        "android.theme.customization.adaptive_icon_shape"
    private const val WINDOWING_MODE_FREEFORM = 5
    private const val FLAG_INHERITABLE_MOTO_GLOBAL_FREEFORM = 0x1

    @Volatile
    private var personalizeInstalledCache: Boolean? = null

    @JvmStatic
    fun isPersonalizeInstalled(context: Context): Boolean {
        personalizeInstalledCache?.let { return it }
        val installed = try {
            context.packageManager.getPackageInfo(PERSONALIZE_PACKAGE, 0) != null
        } catch (_: Throwable) {
            false
        }
        personalizeInstalledCache = installed
        return installed
    }

    @JvmStatic
    fun createPersonalizeIntent(context: Context): Intent? {
        if (!isPersonalizeInstalled(context)) return null
        val pm = context.packageManager
        val explicit = Intent("com.motorola.personalize.action.PERSONALIZE")
            .setPackage(PERSONALIZE_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (pm.resolveActivity(explicit, 0) != null) return explicit

        val launch = pm.getLaunchIntentForPackage(PERSONALIZE_PACKAGE)
        if (launch != null) {
            return launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val wallpaperIntent = Intent(Intent.ACTION_SET_WALLPAPER)
            .setPackage(PERSONALIZE_PACKAGE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (pm.resolveActivity(wallpaperIntent, 0) != null) return wallpaperIntent
        return null
    }

    @JvmStatic
    fun isSearchViaHandleEnabled(context: Context): Boolean {
        return try {
            Settings.Secure.getInt(context.contentResolver, KEY_SEARCH_ALL_ENTRYPOINTS, 1) == 1
        } catch (_: Throwable) {
            true
        }
    }

    @JvmStatic
    fun setSearchViaHandleEnabled(context: Context, enabled: Boolean): Boolean {
        return try {
            Settings.Secure.putInt(
                context.contentResolver,
                KEY_SEARCH_ALL_ENTRYPOINTS,
                if (enabled) 1 else 0,
            )
            if (enabled && isHideGesturePillEnabled(context)) {
                putMotoSecureInt(context, KEY_HIDE_GESTURE_PILL, 0)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    fun isHideGesturePillEnabled(context: Context): Boolean {
        return getMotoSecureInt(context, KEY_HIDE_GESTURE_PILL, 0) == 1
    }

    @JvmStatic
    fun setHideGesturePillEnabled(context: Context, hide: Boolean): Boolean {
        return try {
            if (hide) {
                try {
                    Settings.Secure.putInt(context.contentResolver, KEY_SEARCH_ALL_ENTRYPOINTS, 0)
                } catch (_: Throwable) {
                }
            }
            putMotoSecureInt(context, KEY_HIDE_GESTURE_PILL, if (hide) 1 else 0)
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    fun getAppliedMotoIconPack(context: Context): String {
        val raw = try {
            Settings.Secure.getString(context.contentResolver, KEY_PREF_ICON_PACK)
        } catch (_: Throwable) {
            null
        }?.trim().orEmpty()
        if (raw.isEmpty() || raw.equals(SYSTEM_ICON_PACK_VALUE, ignoreCase = true)) {
            return ""
        }
        val systemPack = getMotoSystemIconPackName(context)
        if (systemPack.isNotEmpty() && raw == systemPack) {
            return ""
        }
        return raw
    }

    @JvmStatic
    fun setAppliedMotoIconPack(context: Context, packageName: String) {
        try {
            val value = packageName.ifBlank { SYSTEM_ICON_PACK_VALUE }
            Settings.Secure.putString(context.contentResolver, KEY_PREF_ICON_PACK, value)
        } catch (_: Throwable) {
        }
    }

    @JvmStatic
    fun getThemeOverlayKey(context: Context): String {
        return try {
            Settings.Secure.getString(context.contentResolver, KEY_THEME_OVERLAY_PACKAGES).orEmpty()
        } catch (_: Throwable) {
            ""
        }
    }

    @JvmStatic
    fun getActiveRroIconShapePackage(context: Context): String? {
        val raw = getThemeOverlayKey(context)
        if (raw.isBlank()) return null
        return try {
            val json = JSONObject(raw)
            json.optString(OVERLAY_CATEGORY_ICON_SHAPE, "").takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    @JvmStatic
    fun getActiveSystemIconMaskPath(context: Context): String? {
        val rroPkg = getActiveRroIconShapePackage(context)
        if (!rroPkg.isNullOrBlank()) {
            try {
                val rroRes = context.packageManager.getResourcesForApplication(rroPkg)
                val id = rroRes.getIdentifier("config_icon_mask", "string", rroPkg)
                    .takeIf { it != 0 }
                    ?: rroRes.getIdentifier("config_icon_mask", "string", "android")
                if (id != 0) {
                    val path = rroRes.getString(id).trim()
                    if (path.isNotEmpty()) return path
                }
            } catch (_: Throwable) {
            }
        }
        return try {
            val sysRes = context.resources
            val id = sysRes.getIdentifier("config_icon_mask", "string", "android")
            if (id != 0) sysRes.getString(id).trim().takeIf { it.isNotEmpty() } else null
        } catch (_: Throwable) {
            null
        }
    }

    @JvmStatic
    fun isMotoFreeformAvailable(context: Context): Boolean {
        if (isMotorolaStock) return true
        return try {
            Settings.Global.getInt(
                context.contentResolver,
                Settings.Global.DEVELOPMENT_ENABLE_FREEFORM_WINDOWS_SUPPORT,
                0,
            ) != 0
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    @JvmOverloads
    fun createMotoFreeformOptions(
        context: Context,
        fallbackBounds: Rect? = null,
    ): ActivityOptions {
        val options = ActivityOptions.makeBasic()
        try {
            val setMode = ActivityOptions::class.java.getMethod(
                "setLaunchWindowingMode",
                java.lang.Integer.TYPE,
            )
            setMode.invoke(options, WINDOWING_MODE_FREEFORM)
        } catch (_: Throwable) {
        }

        var usedMotoGlobalBounds = false
        try {
            val addMotoFlag = ActivityOptions::class.java.getMethod(
                "addMotoFlag",
                java.lang.Integer.TYPE,
            )
            addMotoFlag.invoke(options, FLAG_INHERITABLE_MOTO_GLOBAL_FREEFORM)
        } catch (_: Throwable) {
        }
        try {
            val setUseGlobalDefaultBounds = ActivityOptions::class.java.getMethod(
                "setUseGlobalDefaultBounds",
                java.lang.Boolean.TYPE,
            )
            setUseGlobalDefaultBounds.invoke(options, true)
            usedMotoGlobalBounds = true
        } catch (_: Throwable) {
        }

        if (!usedMotoGlobalBounds) {
            val bounds = fallbackBounds ?: run {
                val dm = context.resources.displayMetrics
                val w = (dm.widthPixels * 0.72f).toInt().coerceAtLeast(300)
                val h = (dm.heightPixels * 0.56f).toInt().coerceAtLeast(400)
                val left = (dm.widthPixels - w) / 2
                val top = (dm.heightPixels - h) / 3
                Rect(left, top, left + w, top + h)
            }
            try {
                options.launchBounds = bounds
            } catch (_: Throwable) {
            }
        }
        return options
    }

    @JvmStatic
    fun launchComponentInPopout(
        context: Context,
        componentName: ComponentName,
        user: UserHandle = Process.myUserHandle(),
    ): Boolean {
        val options = createMotoFreeformOptions(context)
        val bundle = options.toBundle()
        try {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            if (launcherApps != null) {
                launcherApps.startMainActivity(componentName, user, null, bundle)
                return true
            }
        } catch (_: Throwable) {
        }
        return try {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(componentName)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK,
                )
            context.startActivity(intent, bundle)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun getMotoSystemIconPackName(context: Context): String {
        return try {
            val res = context.packageManager.getResourcesForApplication("com.motorola.launcherconfig")
            val id = res.getIdentifier("system_icon_pack", "string", "com.motorola.launcherconfig")
            if (id != 0) res.getString(id).trim() else ""
        } catch (_: Throwable) {
            ""
        }
    }

    private fun currentUserId(): Int {
        return try {
            val m = UserHandle::class.java.getMethod("myUserId")
            (m.invoke(null) as? Int) ?: 0
        } catch (_: Throwable) {
            0
        }
    }

    private fun getMotoSecureInt(context: Context, key: String, defaultValue: Int): Int {
        try {
            val clazz = Class.forName(MOTO_SETTINGS_SECURE_CLASS)
            try {
                val methodForUser = clazz.getMethod(
                    "getIntForUser",
                    ContentResolver::class.java,
                    String::class.java,
                    java.lang.Integer.TYPE,
                    java.lang.Integer.TYPE,
                )
                val value = methodForUser.invoke(
                    null,
                    context.contentResolver,
                    key,
                    defaultValue,
                    currentUserId(),
                ) as? Int
                if (value != null) return value
            } catch (_: Throwable) {
            }
            val method = clazz.getMethod(
                "getInt",
                ContentResolver::class.java,
                String::class.java,
                java.lang.Integer.TYPE,
            )
            val value = method.invoke(null, context.contentResolver, key, defaultValue) as? Int
            if (value != null) return value
        } catch (_: Throwable) {
        }
        return try {
            Settings.Secure.getInt(context.contentResolver, key, defaultValue)
        } catch (_: Throwable) {
            defaultValue
        }
    }

    private fun putMotoSecureInt(context: Context, key: String, value: Int): Boolean {
        var success = false
        try {
            val clazz = Class.forName(MOTO_SETTINGS_SECURE_CLASS)
            try {
                val methodForUser = clazz.getMethod(
                    "putIntForUser",
                    ContentResolver::class.java,
                    String::class.java,
                    java.lang.Integer.TYPE,
                    java.lang.Integer.TYPE,
                )
                success = (
                    methodForUser.invoke(
                        null,
                        context.contentResolver,
                        key,
                        value,
                        currentUserId(),
                    ) as? Boolean
                    ) ?: true
            } catch (_: Throwable) {
            }
            if (!success) {
                val method = clazz.getMethod(
                    "putInt",
                    ContentResolver::class.java,
                    String::class.java,
                    java.lang.Integer.TYPE,
                )
                success = (method.invoke(null, context.contentResolver, key, value) as? Boolean) ?: true
            }
        } catch (_: Throwable) {
        }
        if (!success) {
            try {
                success = Settings.Secure.putInt(context.contentResolver, key, value)
            } catch (_: Throwable) {
                success = false
            }
        }
        return success
    }
}
