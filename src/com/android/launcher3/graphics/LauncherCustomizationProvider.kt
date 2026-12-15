/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.launcher3.graphics

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Binder
import android.os.Process
import com.android.launcher3.BuildConfig.APPLICATION_ID
import com.android.launcher3.R
import com.android.launcher3.dagger.LauncherComponentProvider.appComponent
import com.android.launcher3.util.ContentProviderProxy
import java.security.MessageDigest

/** Provider for various Launcher customizations exposed via a ContentProvider API */
class LauncherCustomizationProvider : ContentProviderProxy() {

    override fun getProxy(ctx: Context): ProxyProvider? {
        val callingUid = Binder.getCallingUid()
        if (callingUid == Process.myUid() || callingUid == Process.SYSTEM_UID || callingUid == 0) {
            return ctx.appComponent.gridCustomizationsProxy
        }

        val callerPackages = getCallerPackages(ctx, callingUid)

        // Always allow trusted Motorola Personalize & system packages
        if (callerPackages.any { it in MOTO_TRUSTED_CALLERS && isSystemOrSelf(ctx, it) }) {
            return ctx.appComponent.gridCustomizationsProxy
        }

        // Hide Lawnchair customization menus (Grid, Icon Shapes, Themed Icons) from Google Theme Picker
        if (callerPackages.any { it in BLOCKED_EXTERNAL_PICKERS }) {
            return null
        }

        // Allow callers explicitly granted GRID_CONTROL or listed in known signers
        if (ctx.checkCallingPermission(PERM_GRID_CONTROL) == PackageManager.PERMISSION_GRANTED) {
            return ctx.appComponent.gridCustomizationsProxy
        }

        val source = callingAttributionSource?.packageName ?: callerPackages.firstOrNull()
        if (source != null) {
            try {
                @Suppress("DEPRECATION")
                val signatures =
                    ctx.packageManager.getPackageInfo(source, PackageManager.GET_SIGNATURES)?.signatures
                if (signatures != null) {
                    val signature =
                        MessageDigest.getInstance("SHA-256")
                            .apply { signatures.forEach { update(it.toByteArray()) } }
                            .digest()
                            .joinToString("") { String.format("%02x", it) }
                    if (ctx.resources.getStringArray(R.array.grid_control_known_signers).contains(signature)) {
                        return ctx.appComponent.gridCustomizationsProxy
                    }
                }
            } catch (_: Throwable) {
                // Fall through to returning null
            }
        }

        return null
    }

    private fun getCallerPackages(ctx: Context, callingUid: Int): Set<String> {
        val pkgs = LinkedHashSet<String>()
        callingAttributionSource?.packageName?.let { pkgs.add(it) }
        try {
            ctx.packageManager.getPackagesForUid(callingUid)?.let { pkgs.addAll(it) }
        } catch (_: Throwable) {
        }
        return pkgs
    }

    private fun isSystemOrSelf(ctx: Context, pkg: String): Boolean {
        if (pkg == ctx.packageName) return true
        return try {
            val appInfo = ctx.packageManager.getApplicationInfo(pkg, 0)
            (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    override fun getType(uri: Uri) = "vnd.android.cursor.dir/launcher_grid"

    companion object {
        private const val PERM_GRID_CONTROL = "$APPLICATION_ID.permission.GRID_CONTROL"
        private val MOTO_TRUSTED_CALLERS = setOf(
            "com.motorola.personalize",
            "com.motorola.styles",
            "com.motorola.launcherconfig",
            "com.motorola.launcher3",
            "com.android.settings",
            "com.android.systemui",
        )
        private val BLOCKED_EXTERNAL_PICKERS = setOf(
            "com.google.android.apps.wallpaper",
            "com.android.wallpaper",
            "com.android.customization",
        )
    }
}
