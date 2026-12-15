/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.preferences.components

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import com.android.launcher3.R
import com.android.launcher3.notification.NotificationListener
import com.android.launcher3.settings.SettingsActivity.EXTRA_FRAGMENT_ARGS
import com.android.launcher3.settings.SettingsActivity.EXTRA_FRAGMENT_HIGHLIGHT_KEY
import com.android.launcher3.util.MSDLPlayerWrapper
import com.android.launcher3.util.SettingsCache
import com.android.launcher3.util.SettingsCache.NOTIFICATION_BADGING_URI
import com.google.android.msdl.data.model.MSDLToken
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

private const val ACTION_MOTO_NOTIFICATION_BADGE = "com.motorola.intent.action.NOTIFICATION_BADGE"
private const val KEY_ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"

@Composable
fun NotificationDotsPreference(
    enabled: Boolean,
    serviceEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var showPermissionDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val showWarning = enabled && !serviceEnabled
    val summary = when {
        showWarning -> R.string.missing_notification_access_label
        enabled -> R.string.notification_dots_desc_on
        else -> R.string.notification_dots_desc_off
    }
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(context)

    PreferenceTemplate(
        title = { Text(text = stringResource(id = R.string.notification_dots)) },
        modifier = modifier,
        description = { Text(text = stringResource(id = summary)) },
        endWidget = if (showWarning) {
            {
                Icon(
                    modifier = Modifier
                        .padding(8.dp)
                        .size(24.dp),
                    painter = painterResource(id = R.drawable.ic_warning),
                    contentDescription = "",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75F),
                )
            }
        } else {
            null
        },
        onClick = {
            mMSDLPlayerWrapper.playToken(MSDLToken.TAP_HIGH_EMPHASIS)
            if (showWarning) {
                showPermissionDialog = true
            } else {
                val motoIntent = Intent(ACTION_MOTO_NOTIFICATION_BADGE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (context.packageManager.resolveActivity(motoIntent, 0) != null) {
                    try {
                        context.startActivity(motoIntent)
                        return@PreferenceTemplate
                    } catch (_: Throwable) {
                    }
                }
                val extras = bundleOf(EXTRA_FRAGMENT_HIGHLIGHT_KEY to "notification_badging")
                val intent = Intent("android.settings.NOTIFICATION_SETTINGS")
                    .putExtra(EXTRA_FRAGMENT_ARGS, extras)
                context.startActivity(intent)
            }
        },
    )

    if (showPermissionDialog) {
        NotificationAccessConfirmation {
            showPermissionDialog = false
        }
    }
}

@Composable
fun NotificationAccessConfirmation(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val appName = stringResource(id = R.string.derived_app_name)
    PermissionDialog(
        title = stringResource(id = R.string.missing_notification_access_label),
        modifier = modifier,
        text = stringResource(id = R.string.missing_notification_access_desc, appName),
        isPermanentlyDenied = true,
        onConfirm = {},
        onDismiss = onDismissRequest,
        onGoToSettings = {
            onDismissRequest()
            val cn = ComponentName(context, NotificationListener::class.java)
            val showFragmentArgs = Bundle()
            showFragmentArgs.putString(
                EXTRA_FRAGMENT_HIGHLIGHT_KEY,
                cn.flattenToString(),
            )
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_FRAGMENT_HIGHLIGHT_KEY, cn.flattenToString())
                .putExtra(EXTRA_FRAGMENT_ARGS, showFragmentArgs)
            context.startActivity(intent)
        },
    )
}

private fun readNotificationBadgingEnabled(context: Context): Boolean {
    return try {
        Settings.Secure.getInt(context.contentResolver, "notification_badging", 1) == 1
    } catch (_: Throwable) {
        SettingsCache.INSTANCE.get(context).getValue(NOTIFICATION_BADGING_URI)
    }
}

fun notificationDotsEnabled(context: Context) = callbackFlow {
    val emitCurrent = {
        trySend(readNotificationBadgingEnabled(context))
    }
    val settingsCache = SettingsCache.INSTANCE.get(context)
    val cacheListener = SettingsCache.OnChangeListener { emitCurrent() }
    val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            emitCurrent()
        }
    }
    emitCurrent()
    settingsCache.register(NOTIFICATION_BADGING_URI, cacheListener)
    try {
        context.contentResolver.registerContentObserver(
            NOTIFICATION_BADGING_URI,
            false,
            contentObserver,
        )
    } catch (_: Throwable) {
    }
    awaitClose {
        settingsCache.unregister(NOTIFICATION_BADGING_URI, cacheListener)
        try {
            context.contentResolver.unregisterContentObserver(contentObserver)
        } catch (_: Throwable) {
        }
    }
}

fun isNotificationServiceEnabled(context: Context): Boolean {
    val myListener = ComponentName(context, NotificationListener::class.java)

    var granted = false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        try {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm != null && nm.isNotificationListenerAccessGranted(myListener)) {
                granted = true
            }
        } catch (_: Throwable) {
        }
    }

    if (!granted && NotificationListener.getInstanceIfConnected() != null) {
        granted = true
    }

    if (!granted) {
        val enabledListeners = try {
            Settings.Secure.getString(
                context.contentResolver,
                KEY_ENABLED_NOTIFICATION_LISTENERS,
            )
        } catch (_: Throwable) {
            null
        }
        granted = enabledListeners != null &&
            (
                enabledListeners.contains(myListener.flattenToString()) ||
                    enabledListeners.contains(myListener.flattenToShortString())
                )
    }

    if (granted && NotificationListener.getInstanceIfConnected() == null) {
        try {
            NotificationListenerService.requestRebind(myListener)
        } catch (_: Throwable) {
        }
    }

    return granted
}

@Composable
fun notificationServiceEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(isNotificationServiceEnabled(context)) }

    LifecycleResumeEffect(Unit) {
        enabled = isNotificationServiceEnabled(context)
        onPauseOrDispose { }
    }

    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = isNotificationServiceEnabled(context)
            }
        }
        try {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(KEY_ENABLED_NOTIFICATION_LISTENERS),
                false,
                observer,
            )
            context.contentResolver.registerContentObserver(
                NOTIFICATION_BADGING_URI,
                false,
                observer,
            )
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                context.contentResolver.unregisterContentObserver(observer)
            } catch (_: Throwable) {
            }
        }
    }

    return enabled
}
