package app.lawnchair.qsb

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.children
import androidx.lifecycle.lifecycleScope
import app.lawnchair.LawnchairLauncher
import app.lawnchair.animateToAllApps
import app.lawnchair.launcher
import app.lawnchair.preferences.observeAsState
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.asState
import app.lawnchair.preferences2.firstCached
import app.lawnchair.qsb.providers.AppSearch
import app.lawnchair.qsb.providers.Google
import app.lawnchair.qsb.providers.PixelSearch
import app.lawnchair.qsb.providers.QsbSearchProvider
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.Search
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.util.ProvideLifecycleState
import app.lawnchair.util.repeatOnAttached
import com.android.launcher3.BaseActivity
import com.android.launcher3.DeviceProfile
import com.android.launcher3.R
import com.android.launcher3.qsb.QsbContainerView
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.views.ActivityContext
import com.android.launcher3.views.OptionsPopupView
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class LawnQsbLayout(context: Context, attrs: AttributeSet?) : FrameLayout(context, attrs) {

    private val activity: ActivityContext = ActivityContext.lookupContext<BaseActivity>(context)
    private val composeView = ComposeView(context)
    private lateinit var preferenceManager2: PreferenceManager2

    private lateinit var searchProvider: QsbSearchProvider

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun onFinishInflate() {
        super.onFinishInflate()

        preferenceManager2 = PreferenceManager2.getInstance(context)
        searchProvider = getSearchProvider(context, preferenceManager2)

        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                LawnchairTheme {
                    ProvideLifecycleState {
                        val context = LocalContext.current

                        val prefs = preferenceManager()
                        val prefs2 = preferenceManager2

                        val searchProviderPref by prefs2.hotseatQsbProvider.asState()
                        val searchProvider = remember(searchProviderPref, context) {
                            getSearchProvider(context, searchProviderPref)
                        }
                        val themed by prefs2.themedHotseatQsb.asState()

                        val supportsLens = searchProvider == Google || searchProvider == PixelSearch
                        val voiceIntent = remember(searchProvider, context) {
                            getVoiceIntent(searchProvider, context)
                        }
                        val showLens = remember(supportsLens, searchProvider, context) {
                            supportsLens && isLensAvailable(context, searchProvider)
                        }

                        val state = rememberHotseatQsbState(
                            searchProvider = searchProvider,
                            themed = themed,
                            showMic = voiceIntent != null,
                            showLens = showLens,
                        )

                        val style = buildQsbStyle(
                            context = LocalContext.current,
                            themed = themed,
                            backgroundColor = getHotseatBackgroundColor(context, themed),
                            backgroundAlpha = prefs.hotseatQsbAlpha.observeAsState().value,
                            cornerRadius = prefs.hotseatQsbCornerRadius.observeAsState().value,
                            // Use light color as strokeColor is a static color that doesn't use darkColor
                            strokeColor = prefs2.strokeColorStyle.asState().value.colorPreferenceEntry.lightColor.invoke(context),
                            strokeWidth = prefs.hotseatQsbStrokeWidth.observeAsState().value,
                        )

                        val onQsbClick: () -> Unit = {
                            val launcher = context.launcher
                            launcher.lifecycleScope.launch {
                                if (prefs2.matchHotseatQsbStyle.firstCached()) {
                                    val searchUiManager = launcher.appsView.searchUiManager
                                    searchUiManager.setDirectFocus(true)
                                    searchUiManager.editText?.showKeyboard()
                                    launcher.animateToAllApps()
                                } else {
                                    searchProvider.launch(launcher)
                                }
                            }
                        }

                        val onAiModeClick: () -> Unit = {
                            val launcher = context.launcher
                            launcher.lifecycleScope.launch {
                                when (searchProvider) {
                                    Google, PixelSearch -> Google.launchAiMode(launcher)
                                    else -> searchProvider.launch(launcher)
                                }
                            }
                        }

                        val actions = QsbActions(
                            onQsbClick = onQsbClick,
                            onQsbLongClick = ::openOptions,
                            onStartIconClick = null,
                            onEndIconClick = { id ->
                                when (id) {
                                    QsbIconId.SEARCH -> onQsbClick()
                                    QsbIconId.AI_MODE -> onAiModeClick()
                                    QsbIconId.MIC -> voiceIntent?.let { runCatching { context.startActivity(it) } }
                                    QsbIconId.LENS -> {
                                        val launcher = context.launcher
                                        launcher.lifecycleScope.launch {
                                            when (searchProvider) {
                                                Google -> Google.launchLens(launcher)
                                                else -> launchLensFallback(launcher)
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            },
                        )

                        LawnQsbUi(
                            state = state,
                            style = style,
                            actions = actions,
                        )
                    }
                }
            }
        }

        // Stop Compose QSB from disappearing
        // https://stackoverflow.com/questions/72781705/jetpack-compose-view-not-drawing-when-coming-back-to-fragment/77496737#77496737
        composeView.addOnAttachStateChangeListener(object : OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                requestLayout()
                composeView.disposeComposition()
            }
            override fun onViewDetachedFromWindow(v: View) {
                composeView.disposeComposition()
            }
        })

        addView(
            composeView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )

        if (searchProvider == Google) {
            repeatOnAttached {
                val forceWebsite = preferenceManager2.hotseatQsbForceWebsite.get()
                forceWebsite
                    .flatMapLatest {
                        if (!it) Google.getSearchIntent(context) else flowOf(null)
                    }
                    .collect()
            }
        }
    }

    private fun openOptions() {
        val launcher = context.launcher
        val pos = Rect()
        launcher.dragLayer.getDescendantRectRelativeToSelf(composeView, pos)
        OptionsPopupView.show<LawnchairLauncher>(launcher, RectF(pos), listOf(getCustomizeOption()), true)
    }

    private fun getCustomizeOption() = OptionsPopupView.OptionItem(
        context,
        R.string.action_customize,
        R.drawable.ic_setting,
        StatsLogManager.LauncherEvent.IGNORE,
    ) {
        context.startActivity(PreferenceActivity.createIntent(context, Search()))
        true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val dp = activity.deviceProfile
        // Unlike Phone, for Foldable/Tablet we let the original onMeasure do that instead since it
        // matched what we need. It perfectly fit the QSB with the grid.
        if (!dp.deviceProperties.isPhone) {
            if (!composeView.isAttachedToWindow) {
                setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
                return
            }

            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }

        val requestedWidth = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val cellWidth = DeviceProfile.calculateCellWidth(
            requestedWidth,
            dp.cellLayoutBorderSpacePx.x,
            dp.numShownHotseatIcons,
        )
        val iconSize = (dp.iconSizePx * 0.92f).toInt()
        val widthReduction = cellWidth - iconSize
        val width = requestedWidth - widthReduction
        setMeasuredDimension(width, height)

        if (!composeView.isAttachedToWindow) {
            // Ignore to prevent crash on preview contexts
            return
        }

        children.forEach { child ->
            measureChildWithMargins(child, widthMeasureSpec, widthReduction, heightMeasureSpec, 0)
        }
    }

    companion object {
        fun getVoiceIntent(
            provider: QsbSearchProvider,
            context: Context,
        ): Intent? {
            val intent = if (provider.supportVoiceIntent) provider.createVoiceIntent() else null

            return if (intent == null || !resolveIntent(context, intent)) {
                null
            } else {
                intent
            }
        }

        private const val LENS_PACKAGE = "com.google.ar.lens"
        private const val LENS_ACTIVITY = "com.google.vr.apps.ornament.app.lens.LensLauncherActivity"
        private const val GOOGLE_LENS_ACTIVITY = "com.google.android.apps.search.lens.LensActivity"
        private const val GOOGLE_LENS_MAIN_ACTIVITY = "com.google.android.apps.lens.MainActivity"

        fun isLensAvailable(context: Context, provider: QsbSearchProvider): Boolean {
            if (provider != Google && provider != PixelSearch) return false
            if (getLensCandidateIntents(context).isNotEmpty()) return true
            return provider == Google &&
                QsbContainerView.getSearchWidgetProviderInfo(context, Google.packageName) != null
        }

        fun getLensIntent(context: Context): Intent? =
            getLensCandidateIntents(context).firstOrNull()

        fun launchLensFallback(context: Context): Boolean {
            for (intent in getLensCandidateIntents(context)) {
                val started = runCatching { context.startActivity(intent) }.isSuccess
                if (started) return true
            }
            return false
        }

        fun getLensCandidateIntents(context: Context): List<Intent> {
            val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            val rawCandidates = buildList {
                add(
                    Intent.makeMainActivity(ComponentName(LENS_PACKAGE, LENS_ACTIVITY))
                        .addFlags(flags),
                )
                context.packageManager.getLaunchIntentForPackage(LENS_PACKAGE)
                    ?.addFlags(flags)
                    ?.let { add(it) }
                add(
                    Intent(Intent.ACTION_VIEW)
                        .setComponent(ComponentName(Google.packageName, GOOGLE_LENS_ACTIVITY))
                        .addFlags(flags),
                )
                add(
                    Intent(Intent.ACTION_VIEW)
                        .setComponent(ComponentName(Google.packageName, GOOGLE_LENS_MAIN_ACTIVITY))
                        .addFlags(flags),
                )
                add(
                    Intent(Intent.ACTION_VIEW, Uri.parse("googleapp://lens"))
                        .setPackage(Google.packageName)
                        .addFlags(flags),
                )
                add(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com/"))
                        .setPackage(Google.packageName)
                        .addFlags(flags),
                )
                val legacyLensUri = Uri.parse("googleapp://lens")
                    .buildUpon()
                    .appendQueryParameter("lens_intent_type", "31")
                    .appendQueryParameter(
                        "ActivityLaunchTimestampNanos",
                        SystemClock.elapsedRealtimeNanos().toString(),
                    )
                    .build()
                add(
                    Intent(Intent.ACTION_VIEW, legacyLensUri)
                        .setPackage(Google.packageName)
                        .addFlags(flags),
                )
            }
            return rawCandidates.filter { intent ->
                val resolved = context.packageManager.resolveActivity(intent, 0)
                resolved?.activityInfo?.exported == true
            }
        }

        fun getSearchProvider(
            context: Context,
            provider: QsbSearchProvider,
        ): QsbSearchProvider {
            return if (provider == AppSearch ||
                resolveIntent(context, provider.createSearchIntent()) ||
                resolveIntent(context, provider.createWebsiteIntent())
            ) {
                provider
            } else {
                AppSearch
            }
        }

        fun getSearchProvider(
            context: Context,
            preferenceManager: PreferenceManager2,
        ): QsbSearchProvider {
            return getSearchProvider(context, preferenceManager.hotseatQsbProvider.firstCached())
        }

        fun resolveIntent(context: Context, intent: Intent): Boolean = context.packageManager.resolveActivity(intent, 0) != null
    }
}
