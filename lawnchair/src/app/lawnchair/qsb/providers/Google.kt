package app.lawnchair.qsb.providers

import android.app.ActivityOptions
import android.app.PendingIntent
import android.appwidget.AppWidgetHostView
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import androidx.core.view.descendants
import app.lawnchair.HeadlessWidgetsManager
import app.lawnchair.qsb.LawnQsbLayout
import app.lawnchair.qsb.ThemingMethod
import app.lawnchair.resolveIntent
import app.lawnchair.util.pendingIntent
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.Utilities
import com.android.launcher3.qsb.QsbContainerView
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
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
        """\b(ai|ia|gemini|aimode)\b|ai\s*mode|modo\s*(?:de\s*)?ia""",
        RegexOption.IGNORE_CASE,
    )

    private val lensDescriptionRegex = Regex(
        """\b(lens|camera|c[aâ]mera|visual|imagem|imagens|image)\b|google\s*lens""",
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

    suspend fun launchLens(launcher: Launcher) {
        val lensPendingIntent = withTimeoutOrNull(250L) {
            getLensIntent(launcher).firstOrNull()
        }
        if (lensPendingIntent != null && launchPendingIntent(launcher, lensPendingIntent)) {
            return
        }

        if (LawnQsbLayout.launchLensFallback(launcher)) {
            return
        }

        launch(launcher, forceWebsite = false)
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

    fun getLensIntent(context: Context): Flow<PendingIntent?> {
        val info = QsbContainerView.getSearchWidgetProviderInfo(context, Google.packageName) ?: return flowOf(null)
        val headlessWidgetsManager = HeadlessWidgetsManager.INSTANCE.get(context)
        return headlessWidgetsManager.subscribeUpdates(info, "hotseatWidgetId")
            .filter { it.childCount > 0 }
            .map(::findLensIntent)
    }

    fun getAiModeIntent(context: Context): Flow<PendingIntent?> {
        val info = QsbContainerView.getSearchWidgetProviderInfo(context, Google.packageName) ?: return flowOf(null)
        val headlessWidgetsManager = HeadlessWidgetsManager.INSTANCE.get(context)
        return headlessWidgetsManager.subscribeUpdates(info, "hotseatWidgetId")
            .filter { it.childCount > 0 }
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

    private fun View.hostCenterX(root: View): Int {
        var x = left + measuredWidth / 2
        var current = parent as? View
        while (current != null && current !== root) {
            x += current.left
            current = current.parent as? View
        }
        return x
    }

    private fun findIconCandidates(view: AppWidgetHostView): List<View> {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, 1000, 100)
        val clickableDescendants = view.descendants
            .filter { it.pendingIntent != null && it.visibility == View.VISIBLE }
            .toList()
        if (clickableDescendants.isEmpty()) return emptyList()

        val maxArea = clickableDescendants.maxOf { it.measuredWidth * it.measuredHeight }
        return clickableDescendants
            .filter {
                val area = it.measuredWidth * it.measuredHeight
                area > 0 && area < maxArea && it.measuredWidth < view.measuredWidth * 0.45f
            }
            .sortedBy { it.hostCenterX(view) }
            .distinctBy { it.hostCenterX(view) / 16 }
    }

    private fun View.effectiveDescription(root: View): String? {
        val own = contentDescription?.toString()?.takeIf { it.isNotBlank() }
        if (own != null) return own
        val childDesc = (this as? ViewGroup)?.descendants
            ?.mapNotNull { it.contentDescription?.toString()?.takeIf(String::isNotBlank) }
            ?.firstOrNull()
        if (childDesc != null) return childDesc
        return (parent as? View)
            ?.takeIf { it !== root && it.measuredWidth < root.measuredWidth * 0.45f }
            ?.contentDescription
            ?.toString()
            ?.takeIf(String::isNotBlank)
    }

    private fun isVoiceDescription(desc: String): Boolean =
        desc.contains("mic", ignoreCase = true) ||
            desc.contains("voice", ignoreCase = true) ||
            desc.contains("voz", ignoreCase = true) ||
            desc.contains("falar", ignoreCase = true)

    private fun findLensCandidate(view: AppWidgetHostView, iconCandidates: List<View>): View? {
        if (iconCandidates.isEmpty()) return null

        iconCandidates
            .firstOrNull { candidate ->
                val desc = candidate.effectiveDescription(view).orEmpty()
                desc.isNotBlank() &&
                    lensDescriptionRegex.containsMatchIn(desc) &&
                    !isVoiceDescription(desc) &&
                    !aiModeDescriptionRegex.containsMatchIn(desc)
            }
            ?.let { return it }

        val rightIcons = iconCandidates.filter { it.hostCenterX(view) >= view.measuredWidth * 0.45f }
        if (rightIcons.size >= 2) {
            val voiceIndex = rightIcons.indexOfFirst {
                isVoiceDescription(it.effectiveDescription(view).orEmpty())
            }
            val candidate = when {
                voiceIndex >= 0 && voiceIndex + 1 < rightIcons.size -> rightIcons[voiceIndex + 1]
                voiceIndex < 0 -> rightIcons[1]
                else -> null
            }
            if (candidate != null) {
                val desc = candidate.effectiveDescription(view).orEmpty()
                val isMicOrAi = isVoiceDescription(desc) || aiModeDescriptionRegex.containsMatchIn(desc)
                if (!isMicOrAi) {
                    return candidate
                }
            }
        }
        return null
    }

    private fun findLensIntent(view: AppWidgetHostView): PendingIntent? {
        val iconCandidates = findIconCandidates(view)
        return findLensCandidate(view, iconCandidates)?.pendingIntent
    }

    private fun findAiModeIntent(view: AppWidgetHostView): PendingIntent? {
        val iconCandidates = findIconCandidates(view)
        if (iconCandidates.isEmpty()) return null
        val lensCandidate = findLensCandidate(view, iconCandidates)

        iconCandidates
            .firstOrNull { candidate ->
                if (candidate === lensCandidate) return@firstOrNull false
                val desc = candidate.effectiveDescription(view).orEmpty()
                desc.isNotBlank() &&
                    aiModeDescriptionRegex.containsMatchIn(desc) &&
                    !isVoiceDescription(desc) &&
                    !lensDescriptionRegex.containsMatchIn(desc)
            }
            ?.pendingIntent
            ?.let { return it }

        val rightIcons = iconCandidates.filter { it.hostCenterX(view) >= view.measuredWidth * 0.45f }
        if (rightIcons.size >= 3) {
            val rightmost = rightIcons.last()
            if (rightmost !== lensCandidate) {
                val desc = rightmost.effectiveDescription(view).orEmpty()
                val isMicOrLens = isVoiceDescription(desc) ||
                    lensDescriptionRegex.containsMatchIn(desc)
                if (!isMicOrLens) {
                    return rightmost.pendingIntent
                }
            }
        }
        return null
    }
}
