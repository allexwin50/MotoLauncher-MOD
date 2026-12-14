package app.lawnchair.ui.preferences.destinations

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.lawnchair.gestures.handlers.SleepMode
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.GestureHandlerPreference
import app.lawnchair.ui.preferences.components.controls.ListPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.util.isMotorolaStock
import com.android.launcher3.R
import com.motorola.launcher3.MotoSystemSettings

@Composable
fun GesturePreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = preferenceManager2()
    PreferenceLayout(
        label = stringResource(id = R.string.gestures_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        PreferenceGroup {
            GestureHandlerPreference(
                adapter = prefs.doubleTapGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_double_tap),
            )
            GestureHandlerPreference(
                adapter = prefs.swipeUpGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_swipe_up),
            )
            GestureHandlerPreference(
                adapter = prefs.swipeDownGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_swipe_down),
            )
            GestureHandlerPreference(
                adapter = prefs.twoFingerSwipeUpGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_two_finger_swipe_up),
            )
            GestureHandlerPreference(
                adapter = prefs.twoFingerSwipeDownGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_two_finger_swipe_down),
            )
            GestureHandlerPreference(
                adapter = prefs.homePressGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_home_tap),
            )
            GestureHandlerPreference(
                adapter = prefs.backPressGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_back_tap),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.sleep_mode_label)) {
            ListPreference(
                adapter = prefs.sleepMode.getAdapter(),
                entries = SleepMode.entries(),
                label = stringResource(id = R.string.sleep_mode_label),
            )
        }
        if (isMotorolaStock) {
            var searchViaHandle by remember {
                mutableStateOf(MotoSystemSettings.isSearchViaHandleEnabled(context))
            }
            var hideGesturePill by remember {
                mutableStateOf(MotoSystemSettings.isHideGesturePillEnabled(context))
            }
            PreferenceGroup(heading = stringResource(id = R.string.moto_navbar_category)) {
                SwitchPreference(
                    checked = searchViaHandle,
                    onCheckedChange = { enabled ->
                        if (MotoSystemSettings.setSearchViaHandleEnabled(context, enabled)) {
                            searchViaHandle = enabled
                            hideGesturePill = MotoSystemSettings.isHideGesturePillEnabled(context)
                        }
                    },
                    label = stringResource(id = R.string.moto_search_via_handle_label),
                    description = stringResource(id = R.string.moto_search_via_handle_description),
                )
                SwitchPreference(
                    checked = hideGesturePill,
                    onCheckedChange = { hide ->
                        if (MotoSystemSettings.setHideGesturePillEnabled(context, hide)) {
                            hideGesturePill = hide
                            searchViaHandle = MotoSystemSettings.isSearchViaHandleEnabled(context)
                        }
                    },
                    label = stringResource(id = R.string.moto_hide_gesture_pill_label),
                    description = stringResource(id = R.string.moto_hide_gesture_pill_description),
                )
            }
        }
    }
}
