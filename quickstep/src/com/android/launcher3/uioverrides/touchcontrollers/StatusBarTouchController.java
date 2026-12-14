/*
 * Copyright (C) 2018 The Android Open Source Project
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
 *
 * Modifications copyright 2025, Lawnchair
 */
package com.android.launcher3.uioverrides.touchcontrollers;

import static android.view.MotionEvent.ACTION_CANCEL;
import static android.view.MotionEvent.ACTION_DOWN;
import static android.view.MotionEvent.ACTION_MOVE;
import static android.view.MotionEvent.ACTION_UP;
import static android.view.WindowManager.LayoutParams.FLAG_SLIPPERY;

import static com.android.launcher3.MotionEventsUtils.isTrackpadScroll;
import static com.android.launcher3.Utilities.shouldEnableMouseInteractionChanges;
import static com.android.launcher3.logging.StatsLogManager.LauncherEvent.LAUNCHER_SWIPE_DOWN_WORKSPACE_NOTISHADE_OPEN;

import android.annotation.SuppressLint;
import android.graphics.PointF;
import android.util.SparseArray;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;

import com.android.launcher3.AbstractFloatingView;
import com.android.launcher3.BaseActivity;
import com.android.launcher3.DeviceProfile;
import com.android.launcher3.Launcher;
import com.android.launcher3.Utilities;
import com.android.launcher3.util.MSDLPlayerWrapper;
import com.android.launcher3.util.TouchController;
import com.android.launcher3.util.VibratorWrapper;
import com.android.quickstep.SystemUiProxy;
import com.android.quickstep.util.CachedEventDispatcher;
import com.android.systemui.Flags;
import com.google.android.msdl.data.model.MSDLToken;

import java.lang.reflect.InvocationTargetException;
import java.util.function.Supplier;

import app.lawnchair.LawnchairAppKt;
import app.lawnchair.LawnchairLauncher;
import app.lawnchair.gestures.config.GestureHandlerConfig;
import app.lawnchair.util.CompatibilityKt;

public class StatusBarTouchController implements TouchController {

    private static final String TAG = "StatusBarController";

    private final BaseActivity mLauncher;
    private final SystemUiProxy mSystemUiProxy;
    private final float mTouchSlop;
    private int mLastAction;
    private final SparseArray<PointF> mDownEvents;
    private final Supplier<Boolean> mIsEnabledCheck;
    private final CachedEventDispatcher mEventDispatcher;

    private boolean mCanIntercept;
    private boolean mExpanded;
    private boolean mVibrated;

    public StatusBarTouchController(BaseActivity l, Supplier<Boolean> isEnabledCheck) {
        mLauncher = l;
        mSystemUiProxy = SystemUiProxy.INSTANCE.get(mLauncher);
        mTouchSlop = 2 * ViewConfiguration.get(l).getScaledTouchSlop();
        mDownEvents = new SparseArray<>();
        mIsEnabledCheck = isEnabledCheck;
        mEventDispatcher = new CachedEventDispatcher();
    }

    private boolean useCachedEventDispatcher() {
        return Utilities.ATLEAST_CINNAMON_BUN
                || (CompatibilityKt.isMotorolaStock() && Utilities.ATLEAST_BAKLAVA);
    }

    private void clearEventDispatcher() {
        mEventDispatcher.setConsumer(ev -> { });
        mEventDispatcher.clearConsumer();
    }

    @Override
    public String dump() {
        return "mCanIntercept:" + mCanIntercept
                + " , mLastAction:" + MotionEvent.actionToString(mLastAction)
                + " , mSysUiProxy available:" + SystemUiProxy.INSTANCE.get(mLauncher).isActive();
    }

    private void dispatchTouchEvent(MotionEvent ev) {
        if (mSystemUiProxy.isActive()) {
            mLastAction = ev.getActionMasked();
            mSystemUiProxy.onStatusBarTouchEvent(ev);
        } else if (!mExpanded) {
            mExpanded = true;
            expand();
        }
        if (!mVibrated) {
            mVibrated = true;
            vibrate();
        }
    }

    @SuppressLint({"WrongConstant", "PrivateApi"})
    private void expand() {
        if (mSystemUiProxy.isActive()) {
            mSystemUiProxy.expandNotificationPanel();
            return;
        }
        if (mLauncher instanceof LawnchairLauncher launcher) {
            launcher.getGestureController().handle(GestureHandlerConfig.OpenNotifications.INSTANCE);
        } else {
            try {
                Class.forName("android.app.StatusBarManager")
                        .getMethod("expandNotificationsPanel")
                        .invoke(mLauncher.getSystemService("statusbar"));
            } catch (IllegalAccessException | InvocationTargetException
                    | NoSuchMethodException | ClassNotFoundException e) {
                e.printStackTrace();
            }
        }
    }

    private void vibrate() {
        if (!LawnchairAppKt.getLawnchairApp(mLauncher).isVibrateOnIconAnimation()) {
            if (Flags.msdlFeedback()) {
                MSDLPlayerWrapper.INSTANCE.get(mLauncher).playToken(MSDLToken.SWIPE_THRESHOLD_INDICATOR);
            } else {
                VibratorWrapper.INSTANCE.get(mLauncher).vibrate(VibratorWrapper.OVERVIEW_HAPTIC);
            }
        }
    }

    @Override
    public final boolean onControllerInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        int idx = ev.getActionIndex();
        int pid = ev.getPointerId(idx);
        boolean cachedStream = useCachedEventDispatcher();
        if (action == ACTION_DOWN) {
            mCanIntercept = canInterceptTouch(ev);
            if (!mCanIntercept) {
                if (cachedStream) {
                    clearEventDispatcher();
                }
                return false;
            }
            mDownEvents.clear();
            mExpanded = false;
            mVibrated = false;
            mDownEvents.put(pid, new PointF(ev.getX(), ev.getY()));
            if (cachedStream) {
                clearEventDispatcher();
            }
        } else if (ev.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) {
            mDownEvents.put(pid, new PointF(ev.getX(idx), ev.getY(idx)));
        }
        if (!mCanIntercept) {
            if (cachedStream) {
                clearEventDispatcher();
            }
            return false;
        }
        if (!Utilities.ATLEAST_R) {
            return false;
        }
        if (cachedStream) {
            if (action == ACTION_UP || action == ACTION_CANCEL) {
                clearEventDispatcher();
                return false;
            }
            mEventDispatcher.dispatchEvent(ev);
        }
        if (action == ACTION_MOVE && mDownEvents.contains(pid)) {
            float dy = ev.getY(idx) - mDownEvents.get(pid).y;
            float dx = ev.getX(idx) - mDownEvents.get(pid).x;
            if (dy > mTouchSlop && dy > Math.abs(dx) && ev.getPointerCount() == 1) {
                if (cachedStream) {
                    if (!mEventDispatcher.hasConsumer()) {
                        mEventDispatcher.setConsumer(this::dispatchTouchEvent);
                    }
                    return true;
                }
                ev.setAction(ACTION_DOWN);
                dispatchTouchEvent(ev);
                setWindowSlippery(true);
                return true;
            }
            if (Math.abs(dx) > mTouchSlop) {
                mCanIntercept = false;
                if (cachedStream) {
                    clearEventDispatcher();
                }
            }
        }
        return false;
    }

    @Override
    public final boolean onControllerTouchEvent(MotionEvent ev) {
        int action = ev.getAction();
        if (useCachedEventDispatcher()) {
            mEventDispatcher.dispatchEvent(ev);
            if (action == ACTION_UP || action == ACTION_CANCEL) {
                mLauncher.getStatsLogManager().logger()
                        .log(LAUNCHER_SWIPE_DOWN_WORKSPACE_NOTISHADE_OPEN);
                clearEventDispatcher();
            }
            return true;
        }
        if (action == ACTION_UP || action == ACTION_CANCEL) {
            dispatchTouchEvent(ev);
            mLauncher.getStatsLogManager().logger()
                    .log(LAUNCHER_SWIPE_DOWN_WORKSPACE_NOTISHADE_OPEN);
            setWindowSlippery(false);
            return true;
        } else if (CompatibilityKt.isOnePlusStock() && action == ACTION_MOVE) {
            dispatchTouchEvent(ev);
        }
        return true;
    }

    private void setWindowSlippery(boolean enable) {
        Window w = mLauncher.getWindow();
        WindowManager.LayoutParams wlp = w.getAttributes();
        if (enable) {
            wlp.flags |= FLAG_SLIPPERY;
        } else {
            wlp.flags &= ~FLAG_SLIPPERY;
        }
        w.setAttributes(wlp);
    }

    private boolean canInterceptTouch(MotionEvent ev) {
        if (mLauncher instanceof Launcher launcher) {
            if (launcher.getWorkspace() != null && launcher.getDragLayer() != null) {
                float[] coord = new float[]{ev.getX(), ev.getY()};
                launcher.getDragLayer().mapCoordInSelfToDescendant(launcher.getWorkspace(), coord);
                if (launcher.getWorkspace()
                        .isTouchOnIconWithSwipeGesture(coord[0], coord[1], true)) {
                    return false;
                }
            }
        }
        if (isTrackpadScroll(ev) || !mIsEnabledCheck.get()
                || AbstractFloatingView.getTopOpenViewWithType(mLauncher,
                AbstractFloatingView.TYPE_STATUS_BAR_SWIPE_DOWN_DISALLOW) != null || (
                shouldEnableMouseInteractionChanges(mLauncher.asContext())
                        && ev.getSource() == InputDevice.SOURCE_MOUSE)) {
            return false;
        } else {
            DeviceProfile dp = mLauncher.getDeviceProfile();
            if (ev.getY() > (mLauncher.getDragLayer().getHeight() - dp.getInsets().bottom)) {
                return false;
            }
        }
        return true;
    }
}
