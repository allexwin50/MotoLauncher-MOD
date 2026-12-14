package com.android.launcher3.appprediction

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.util.Log

/**
 * Exposes `content://com.motorola.launcher3.PredictedApps` for Motorola Android 17 SystemUI
 * (`StageCoordinator` & `SmartSuggestionController`) split-screen app suggestions.
 */
class PredictedAppsProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        return when (method) {
            METHOD_GET_PREDICTED_SPLIT_APPS -> {
                val inputApps = extras?.getStringArrayList(KEY_SPLIT_APPS)
                Log.d(TAG, "get_predicted_split_apps called with=${inputApps?.size ?: 0}")
                Bundle().apply {
                    putStringArrayList(KEY_PREDICTED_SPLIT_APPS, ArrayList(lastStartedSplitApps))
                }
            }
            METHOD_SEND_STARTED_SPLIT_APPS -> {
                val started = extras?.getStringArrayList(KEY_SPLIT_APPS)
                if (!started.isNullOrEmpty()) {
                    lastStartedSplitApps = started.toList()
                }
                Log.d(TAG, "send_started_split_apps recorded=${started?.size ?: 0}")
                Bundle()
            }
            else -> super.call(method, arg, extras)
        }
    }

    companion object {
        private const val TAG = "PredictedAppsProvider"
        private const val METHOD_GET_PREDICTED_SPLIT_APPS = "get_predicted_split_apps"
        private const val METHOD_SEND_STARTED_SPLIT_APPS = "send_started_split_apps"
        private const val KEY_SPLIT_APPS = "split_apps"
        private const val KEY_PREDICTED_SPLIT_APPS = "predicted_split_apps"

        @Volatile
        private var lastStartedSplitApps: List<String> = emptyList()
    }
}
