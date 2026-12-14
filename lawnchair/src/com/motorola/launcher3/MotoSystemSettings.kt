package com.motorola.launcher3

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings

object MotoSystemSettings {
    const val KEY_SEARCH_ALL_ENTRYPOINTS = "search_all_entrypoints_enabled"
    const val KEY_HIDE_GESTURE_PILL = "hide_gesture_pill"
    const val KEY_PREF_ICON_PACK = "pref_icon_pack"
    const val SYSTEM_ICON_PACK_VALUE = "system"

    private const val MOTO_SETTINGS_SECURE_CLASS =
        "com.motorola.android.provider.MotorolaSettings\$Secure"

    fun isSearchViaHandleEnabled(context: Context): Boolean {
        return try {
            Settings.Secure.getInt(context.contentResolver, KEY_SEARCH_ALL_ENTRYPOINTS, 1) == 1
        } catch (_: Throwable) {
            true
        }
    }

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

    fun isHideGesturePillEnabled(context: Context): Boolean {
        return getMotoSecureInt(context, KEY_HIDE_GESTURE_PILL, 0) == 1
    }

    fun setHideGesturePillEnabled(context: Context, hide: Boolean): Boolean {
        return try {
            if (hide) {
                Settings.Secure.putInt(context.contentResolver, KEY_SEARCH_ALL_ENTRYPOINTS, 0)
            }
            putMotoSecureInt(context, KEY_HIDE_GESTURE_PILL, if (hide) 1 else 0)
        } catch (_: Throwable) {
            false
        }
    }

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

    fun setAppliedMotoIconPack(context: Context, packageName: String) {
        try {
            val value = packageName.ifBlank { SYSTEM_ICON_PACK_VALUE }
            Settings.Secure.putString(context.contentResolver, KEY_PREF_ICON_PACK, value)
        } catch (_: Throwable) {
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

    private fun getMotoSecureInt(context: Context, key: String, defaultValue: Int): Int {
        try {
            val clazz = Class.forName(MOTO_SETTINGS_SECURE_CLASS)
            val method = clazz.getMethod(
                "getInt",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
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
            val method = clazz.getMethod(
                "putInt",
                ContentResolver::class.java,
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            success = (method.invoke(null, context.contentResolver, key, value) as? Boolean) ?: true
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
