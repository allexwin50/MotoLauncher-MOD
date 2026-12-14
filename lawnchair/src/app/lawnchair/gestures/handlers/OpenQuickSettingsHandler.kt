package app.lawnchair.gestures.handlers

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import app.lawnchair.LawnchairLauncher
import com.android.launcher3.R
import com.android.quickstep.SystemUiProxy

class OpenQuickSettingsHandler(
    context: Context,
) : GestureHandler(context) {

    @SuppressLint("WrongConstant", "PrivateApi")
    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        val sysUiProxy = SystemUiProxy.INSTANCE.get(context)
        if (sysUiProxy.isActive()) {
            sysUiProxy.toggleQuickSettingsPanel()
            return
        }
        try {
            Class.forName("android.app.StatusBarManager")
                .getMethod("expandSettingsPanel")
                .apply { isAccessible = true }
                .invoke(context.getSystemService("statusbar"))
        } catch (_: Exception) {
            GestureWithAccessibilityHandler.onTrigger(
                launcher,
                R.string.quick_settings_a11y_hint,
                AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS,
            )
        }
    }
}
