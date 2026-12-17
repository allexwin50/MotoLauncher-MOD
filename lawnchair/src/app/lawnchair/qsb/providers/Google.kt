package app.lawnchair.qsb.providers

import android.app.ActivityOptions
import android.app.PendingIntent
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.core.view.descendants
import app.lawnchair.HeadlessWidgetsManager
import app.lawnchair.qsb.ThemingMethod
import app.lawnchair.resolveIntent
import app.lawnchair.util.pendingIntent
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.qsb.QsbContainerView
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull

data object Google : QsbSearchProvider(
    id = "google",
    name = R.string.search_provider_google,
    icon = R.drawable.ic_super_g_color,
    themingMethod = ThemingMethod.THEME_BY_LAYER_ID,
    packageName = "com.google.android.googlequicksearchbox",
    action = "android.search.action.GLOBAL_SEARCH",
    supportVoiceIntent = true,
    website = "https://www.google.com/",
) {
    private val aiModeDescriptionRegex = Regex(
        """\b(ai|ia|gemini|aimode)\b|ai\s*mode|modo\s*ia""",
        RegexOption.IGNORE_CASE,
    )

    override fun handleCreateVoiceIntent(): Intent =
        Intent(Intent.ACTION_VOICE_ASSIST)
            .addFlags(INTENT_FLAGS)
            .setPackage(packageName)

    override suspend fun launch(launcher: Launcher, forceWebsite: Boolean) {
        if (!forceWebsite) {
            val pendingIntent = withTimeoutOrNull(250L) {
                getSearchIntent(launcher).firstOrNull()
            }
            if (pendingIntent != null && launchPendingIntent(launcher, pendingIntent)) {
                return
            }
        }
        super.launch(launcher, forceWebsite)
    }

    suspend fun launchAiMode(launcher: Launcher) {
        val aiPendingIntent = withTimeoutOrNull(250L) {
            getAiModeIntent(launcher).firstOrNull()
        }
        if (aiPendingIntent != null && launchPendingIntent(launcher, aiPendingIntent)) {
            return
        }

        val candidates = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?udm=50"))
                .addFlags(INTENT_FLAGS)
                .setPackage(packageName),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/ai"))
                .addFlags(INTENT_FLAGS)
                .setPackage(packageName),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?udm=50"))
                .addFlags(INTENT_FLAGS),
        )
        for (intent in candidates) {
            if (launcher.resolveIntent(intent) != null) {
                val started = runCatching { launcher.startActivity(intent) }.isSuccess
                if (started) return
            }
        }

        launch(launcher, forceWebsite = false)
    }

    private fun launchPendingIntent(launcher: Launcher, pendingIntent: PendingIntent): Boolean {
        val options = ActivityOptions.makeBasic()
        if (Utilities.ATLEAST_U) {
            options.setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
            )
        }
        return runCatching {
            launcher.startIntentSender(
                pendingIntent.intentSender,
                null,
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
                0,
                options.toBundle(),
            )
        }.isSuccess
    }

    fun getSearchIntent(context: Context): Flow<PendingIntent?> {
        val info = QsbContainerView.getSearchWidgetProviderInfo(context, Google.packageName) ?: return flowOf(null)
        val headlessWidgetsManager = HeadlessWidgetsManager.INSTANCE.get(context)
        return headlessWidgetsManager.subscribeUpdates(info, "hotseatWidgetId")
            .map(::findSearchIntent)
    }

    fun getAiModeIntent(context: Context): Flow<PendingIntent?> {
        val info = QsbContainerView.getSearchWidgetProviderInfo(context, Google.packageName) ?: return flowOf(null)
        val headlessWidgetsManager = HeadlessWidgetsManager.INSTANCE.get(context)
        return headlessWidgetsManager.subscribeUpdates(info, "hotseatWidgetId")
            .map(::findAiModeIntent)
    }

    private fun findSearchIntent(view: AppWidgetHostView): PendingIntent? {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY),
        )
        return view.descendants
            .filter { it.pendingIntent != null }
            .sortedByDescending { it.measuredWidth * it.measuredHeight }
            .firstOrNull()
            ?.pendingIntent
    }

    private fun findAiModeIntent(view: AppWidgetHostView): PendingIntent? {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 1000, 100)
        val clickableDescendants = view.descendants
            .filter { it.pendingIntent != null && it.visibility == View.VISIBLE }
            .toList()
        if (clickableDescendants.isEmpty()) return null

        val maxArea = clickableDescendants.maxOf { it.measuredWidth * it.measuredHeight }
        val iconCandidates = clickableDescendants.filter {
            val area = it.measuredWidth * it.measuredHeight
            area > 0 && area < maxArea && it.measuredWidth < view.measuredWidth * 0.45f
        }

        iconCandidates
            .firstOrNull { candidate ->
                val desc = candidate.contentDescription?.toString()
                desc != null && aiModeDescriptionRegex.containsMatchIn(desc)
            }
            ?.pendingIntent
            ?.let { return it }

        if (iconCandidates.size >= 3) {
            val rightmost = iconCandidates.maxByOrNull { it.left + it.measuredWidth / 2 }
            val desc = rightmost?.contentDescription?.toString().orEmpty()
            val isMicOrLens = desc.contains("mic", ignoreCase = true) ||
                desc.contains("voice", ignoreCase = true) ||
                desc.contains("voz", ignoreCase = true) ||
                desc.contains("lens", ignoreCase = true)
            if (!isMicOrLens) {
                return rightmost?.pendingIntent
            }
        }
        return null
    }
}
