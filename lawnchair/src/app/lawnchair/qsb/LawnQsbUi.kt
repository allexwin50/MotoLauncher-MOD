package app.lawnchair.qsb

import android.content.Context
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lawnchair.qsb.providers.Google
import app.lawnchair.qsb.providers.GoogleGo
import app.lawnchair.qsb.providers.PixelSearch
import app.lawnchair.qsb.providers.QsbSearchProvider
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.ui.util.addIf
import app.lawnchair.ui.util.preview.PreviewLawnchair
import com.android.launcher3.R
import com.android.launcher3.util.Themes

/**
 * Enum representing the unique identifiers for icons displayed within the Quick Search Bar (QSB).
 */
enum class QsbIconId {
    SEARCH,
    MIC,
    LENS,
    AI_MODE,
    CLEAR,
}

/**
 * Represents the state and visual configuration of an individual icon within the Quick Search Bar (QSB).
 *
 * @property id The unique identifier for the icon (e.g., SEARCH, MIC, LENS, AI_MODE).
 * @property resId The drawable resource ID used for the icon's imagery.
 * @property themed Whether the icon should adapt its colors based on the current system or launcher theme.
 * @property contentDescription The accessibility label for the icon.
 * @property method The specific [ThemingMethod] to apply when rendering the icon (e.g., tinting or layer-based theming).
 * @property visible Whether the icon should be displayed in the UI.
 */
@Immutable
data class QsbIconState(
    val id: QsbIconId,
    @param:DrawableRes val resId: Int,
    val themed: Boolean,
    val contentDescription: String,
    val method: ThemingMethod = ThemingMethod.THEME_BY_LAYER_ID,
    val visible: Boolean = true,
)

/**
 * Represents the visual styling configuration for the Quick Search Bar (QSB).
 *
 * @property themed Whether the QSB should adapt to the system theme or wallpaper colors.
 * @property backgroundAlpha The opacity of the QSB background, ranging from 0.0f (transparent) to 1.0f (opaque).
 * @property backgroundColor The color integer for the QSB background.
 * @property strokeColor The color integer for the QSB border/outline.
 * @property strokeWidthPx The width of the QSB border in pixels.
 * @property cornerRadiusPx The corner radius of the QSB in pixels.
 */
@Immutable
data class QsbStyle(
    val themed: Boolean,
    val backgroundAlpha: Float,
    @param:ColorInt val backgroundColor: Int,
    @param:ColorInt val strokeColor: Int,
    val strokeWidthPx: Float,
    val cornerRadiusPx: Float,
)

/**
 * Represents the complete visual state of the Quick Search Bar (QSB).
 *
 * @property contentDescription The accessibility label for the entire search bar container.
 * @property startIcon The state of the primary icon displayed at the beginning of the bar (usually the search provider logo).
 * @property endIcons A list of icons to be displayed at the end of the bar (e.g., Microphone, Lens, or Clear).
 * @property actionPillIcon Optional trailing circular pill action (e.g., Pixel M3 Expressive AI Mode button).
 */
@Immutable
data class QsbState(
    val contentDescription: String,
    val startIcon: QsbIconState,
    val endIcons: List<QsbIconState>,
    val actionPillIcon: QsbIconState? = null,
)

/**
 * Defines the click handlers for the various interactive elements within the Quick Search Bar (QSB).
 *
 * @property onQsbClick Callback invoked when the main body of the search bar is clicked.
 * @property onQsbLongClick Callback invoked when the main body of the search bar is long clicked.
 * @property onStartIconClick Optional callback invoked when the leading icon (e.g., search provider logo) is clicked.
 * @property onEndIconClick Callback invoked when one of the trailing icons (e.g., Mic, Lens, AI Mode, or Clear) is clicked,
 * passing the specific [QsbIconId] of the clicked icon.
 */
@Immutable
data class QsbActions(
    val onQsbClick: () -> Unit,
    val onQsbLongClick: (() -> Unit)? = null,
    val onStartIconClick: (() -> Unit)? = null,
    val onEndIconClick: ((id: QsbIconId) -> Unit),
)

/**
 * Builds a [QsbStyle] instance based on the provided parameters.
 */
fun buildQsbStyle(
    context: Context,
    themed: Boolean,
    backgroundAlpha: Int,
    backgroundColor: Int,
    cornerRadius: Float,
    strokeColor: Int?,
    strokeWidth: Float,
) = QsbStyle(
    themed = themed,
    backgroundAlpha = backgroundAlpha / 100f,
    backgroundColor = backgroundColor,
    strokeColor = strokeColor ?: Themes.getColorAccent(context),
    strokeWidthPx = strokeWidth,
    cornerRadiusPx = getHotseatQsbCornerRadius(context, cornerRadius),
)

/**
 * Creates and remembers a [QsbState] tailored for the Hotseat (dock) search bar.
 */
@Composable
fun rememberHotseatQsbState(
    searchProvider: QsbSearchProvider,
    themed: Boolean,
    showMic: Boolean,
    showLens: Boolean,
): QsbState {
    val searchLabel = stringResource(R.string.label_search)
    val voiceSearchLabel = stringResource(R.string.label_voice_search)
    val lensLabel = stringResource(R.string.label_lens)
    val aiModeLabel = stringResource(R.string.label_ai_mode)
    return remember(
        searchProvider,
        themed,
        showMic,
        showLens,
        searchLabel,
        voiceSearchLabel,
        lensLabel,
        aiModeLabel,
    ) {
        val iconRes = if (themed) searchProvider.themedIcon else searchProvider.icon
        val isGoogleProvider = searchProvider == Google || searchProvider == GoogleGo || searchProvider == PixelSearch
        val showAiMode = searchProvider == Google || searchProvider == PixelSearch

        QsbState(
            contentDescription = searchLabel,
            startIcon = QsbIconState(
                id = QsbIconId.SEARCH,
                resId = iconRes,
                themed = themed || iconRes == R.drawable.ic_qsb_search,
                method = searchProvider.themingMethod,
                contentDescription = searchLabel,
            ),
            endIcons = listOf(
                QsbIconState(
                    id = QsbIconId.MIC,
                    resId = if (isGoogleProvider) R.drawable.ic_mic_color else R.drawable.ic_mic_flat,
                    themed = (isGoogleProvider && themed) || !isGoogleProvider,
                    method = if (isGoogleProvider) ThemingMethod.THEME_BY_LAYER_ID else ThemingMethod.TINT,
                    contentDescription = voiceSearchLabel,
                    visible = showMic,
                ),
                QsbIconState(
                    id = QsbIconId.LENS,
                    resId = R.drawable.ic_lens_color,
                    themed = themed,
                    method = ThemingMethod.THEME_BY_LAYER_ID,
                    contentDescription = lensLabel,
                    visible = showLens,
                ),
            ),
            actionPillIcon = QsbIconState(
                id = QsbIconId.AI_MODE,
                resId = R.drawable.ic_ai_mode_color,
                themed = themed,
                method = ThemingMethod.THEME_BY_LAYER_ID,
                contentDescription = aiModeLabel,
                visible = showAiMode,
            ),
        )
    }
}

/**
 * Creates and remembers a [QsbState] tailored for the All Apps search bar.
 */
@Composable
fun rememberAllAppsQsbState(
    searchProvider: QsbSearchProvider,
    themed: Boolean,
    shouldShowIcons: Boolean,
    queryEmpty: Boolean,
    showMic: Boolean,
    showLens: Boolean,
): QsbState {
    val searchLabel = stringResource(R.string.label_search)
    val voiceSearchLabel = stringResource(R.string.label_voice_search)
    val lensLabel = stringResource(R.string.label_lens)
    val clearLabel = stringResource(R.string.search_input_action_clear_results)
    return remember(searchProvider, themed, shouldShowIcons, queryEmpty, showMic, showLens, searchLabel, voiceSearchLabel, lensLabel, clearLabel) {
        val iconRes = if (themed && shouldShowIcons) searchProvider.themedIcon else searchProvider.icon
        val resId = if (shouldShowIcons) iconRes else R.drawable.ic_qsb_search
        val isGoogleProvider = searchProvider == Google || searchProvider == GoogleGo || searchProvider == PixelSearch

        QsbState(
            contentDescription = searchLabel,
            startIcon = QsbIconState(
                id = QsbIconId.SEARCH,
                resId = resId,
                themed = themed || resId == R.drawable.ic_qsb_search,
                method = if (shouldShowIcons) searchProvider.themingMethod else ThemingMethod.TINT,
                contentDescription = searchLabel,
            ),
            endIcons = listOf(
                QsbIconState(
                    id = QsbIconId.MIC,
                    resId = if (isGoogleProvider) R.drawable.ic_mic_color else R.drawable.ic_mic_flat,
                    themed = (isGoogleProvider && themed) || !isGoogleProvider,
                    method = if (isGoogleProvider) ThemingMethod.THEME_BY_LAYER_ID else ThemingMethod.TINT,
                    contentDescription = voiceSearchLabel,
                    visible = shouldShowIcons && showMic && queryEmpty,
                ),
                QsbIconState(
                    id = QsbIconId.LENS,
                    resId = R.drawable.ic_lens_color,
                    themed = themed,
                    method = ThemingMethod.THEME_BY_LAYER_ID,
                    contentDescription = lensLabel,
                    visible = shouldShowIcons && showLens && queryEmpty,
                ),
                QsbIconState(
                    id = QsbIconId.CLEAR,
                    resId = R.drawable.ic_remove_no_shadow,
                    themed = true,
                    method = ThemingMethod.TINT,
                    contentDescription = clearLabel,
                    visible = !queryEmpty,
                ),
            ),
        )
    }
}

/**
 * Calculates the corner radius for the Hotseat Quick Search Bar (QSB) based on a scaling factor.
 */
fun getHotseatQsbCornerRadius(context: Context, cornerRadiusFactor: Float): Float {
    val resources = context.resources
    val qsbWidgetHeight = resources.getDimension(R.dimen.qsb_widget_height)
    val qsbWidgetPadding = resources.getDimension(R.dimen.qsb_widget_vertical_padding)
    val innerHeight = qsbWidgetHeight - 2 * qsbWidgetPadding
    return innerHeight / 2 * cornerRadiusFactor
}

/**
 * Calculates the default background color for the Hotseat Quick Search Bar (QSB).
 */
fun getHotseatBackgroundColor(context: Context, themed: Boolean, themedBackgroundColor: Int? = null): Int {
    return if (themed) {
        themedBackgroundColor ?: Themes.getColorBackgroundFloating(context)
    } else {
        Themes.getAttrColor(context, R.attr.qsbFillColor)
    }
}

/**
 * Renders the Quick Search Bar (QSB), supporting both Pixel Material 3 Expressive segmented
 * search bar layout (with AI Mode action pill) and the standard single-pill layout.
 */
@Composable
fun LawnQsbUi(
    state: QsbState,
    style: QsbStyle,
    actions: QsbActions,
    modifier: Modifier = Modifier,
    showSearchEffects: Boolean = true,
) {
    val density = LocalDensity.current
    val cornerRadius = with(density) { style.cornerRadiusPx.toDp() }
    val strokeWidth = with(density) { style.strokeWidthPx.toDp() }
    val outerShape = RoundedCornerShape(cornerRadius)
    val actionIcon = state.actionPillIcon?.takeIf { it.visible }

    if (actionIcon != null) {
        val outerPadding = if (showSearchEffects) 4.dp else 0.dp
        val innerCornerRadius = (cornerRadius - outerPadding).coerceAtLeast(0.dp)
        val innerShape = RoundedCornerShape(innerCornerRadius)
        val outerAlpha = if (style.backgroundAlpha >= 0.99f) 1f else style.backgroundAlpha * 0.72f
        val baseInnerColor = ComposeColor(style.backgroundColor)
        val innerBgColor = (
            if (style.themed) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                baseInnerColor
            }
            ).copy(alpha = style.backgroundAlpha)
        val outerBgColor = if (!showSearchEffects) {
            innerBgColor
        } else (
            if (style.themed) {
                lerp(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.colorScheme.secondaryContainer,
                    0.55f,
                )
            } else if (baseInnerColor.luminance() < 0.5f) {
                ComposeColor(0xFF35373C)
            } else {
                ComposeColor(0xFFE6E8EC)
            }
            ).copy(alpha = outerAlpha)

        Row(
            modifier = modifier
                .fillMaxWidth()
                .semantics { contentDescription = state.contentDescription }
                .clip(outerShape)
                .background(outerBgColor, outerShape)
                .addIf(style.strokeWidthPx > 0f) {
                    border(strokeWidth, ComposeColor(style.strokeColor), outerShape)
                }
                .padding(outerPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(innerShape)
                    .background(innerBgColor, innerShape)
                    .combinedClickable(
                        onClick = actions.onQsbClick,
                        onLongClick = actions.onQsbLongClick,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = if (showSearchEffects) {
                            ripple(
                                color = MaterialTheme.colorScheme.onSurface,
                                focusRingShape = innerShape,
                            )
                        } else {
                            null
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .requiredWidth(48.dp)
                        .fillMaxHeight()
                        .then(
                            if (actions.onStartIconClick != null) {
                                Modifier
                                    .clip(innerShape)
                                    .qsbClickable(
                                        onClick = actions.onStartIconClick,
                                        shape = innerShape,
                                        showRipple = showSearchEffects,
                                    )
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = rememberThemedIconPainter(
                            resId = state.startIcon.resId,
                            themed = state.startIcon.themed,
                            method = state.startIcon.method,
                        ),
                        contentDescription = state.startIcon.contentDescription,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Spacer(Modifier.weight(1f))

                val visibleIcons = state.endIcons.filter { it.visible }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    visibleIcons.forEach { icon ->
                        QsbExpressiveIcon(
                            icon = icon,
                            shape = innerShape,
                            onClick = { actions.onEndIconClick(icon.id) },
                            showRipple = showSearchEffects,
                        )
                    }
                }
            }

            Spacer(Modifier.width(outerPadding))

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .clip(innerShape)
                    .background(innerBgColor, innerShape)
                    .combinedClickable(
                        onClick = { actions.onEndIconClick(actionIcon.id) },
                        onLongClick = actions.onQsbLongClick,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = if (showSearchEffects) {
                            ripple(
                                color = MaterialTheme.colorScheme.onSurface,
                                focusRingShape = innerShape,
                            )
                        } else {
                            null
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = rememberThemedIconPainter(
                        resId = actionIcon.resId,
                        themed = actionIcon.themed,
                        method = actionIcon.method,
                    ),
                    contentDescription = actionIcon.contentDescription,
                    tint = ComposeColor.Unspecified,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        return
    }

    val containerModifier = modifier
        .fillMaxWidth()
        .semantics { contentDescription = state.contentDescription }
        .clip(outerShape)
        .background(ComposeColor(style.backgroundColor).copy(alpha = style.backgroundAlpha), outerShape)
        .combinedClickable(
            onClick = actions.onQsbClick,
            onLongClick = actions.onQsbLongClick,
            interactionSource = remember { MutableInteractionSource() },
            indication = if (showSearchEffects) {
                ripple(
                    color = MaterialTheme.colorScheme.onSurface,
                    focusRingShape = outerShape,
                )
            } else {
                null
            },
        )
        .addIf(style.strokeWidthPx > 0f) {
            border(strokeWidth, ComposeColor(style.strokeColor), outerShape)
        }

    Row(
        modifier = containerModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .requiredWidth(dimensionResource(R.dimen.qsb_icon_width))
                .fillMaxHeight()
                .then(
                    if (actions.onStartIconClick != null) {
                        Modifier
                            .clip(outerShape)
                            .qsbClickable(
                                onClick = actions.onStartIconClick,
                                shape = outerShape,
                                showRipple = showSearchEffects,
                            )
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = rememberThemedIconPainter(
                    resId = state.startIcon.resId,
                    themed = state.startIcon.themed,
                    method = state.startIcon.method,
                ),
                contentDescription = state.startIcon.contentDescription,
                modifier = Modifier.size(24.dp),
            )
        }

        Spacer(Modifier.weight(1f))

        val visibleIcons = state.endIcons.filter { it.visible }
        Row(verticalAlignment = Alignment.CenterVertically) {
            visibleIcons.forEachIndexed { index, icon ->
                val isLast = index == visibleIcons.lastIndex
                QsbIcon(
                    icon = icon,
                    shape = outerShape,
                    onClick = { actions.onEndIconClick(icon.id) },
                    modifier = Modifier.addIf(isLast) {
                        offset(x = (-6).dp)
                    },
                    showRipple = showSearchEffects,
                )
            }
        }
    }
}

@Composable
private fun QsbExpressiveIcon(
    icon: QsbIconState,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showRipple: Boolean = true,
) {
    Box(
        modifier = modifier
            .requiredWidth(44.dp)
            .fillMaxHeight()
            .clip(shape)
            .qsbClickable(
                onClick = onClick,
                shape = shape,
                showRipple = showRipple,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberThemedIconPainter(
                resId = icon.resId,
                themed = icon.themed,
                method = icon.method,
            ),
            contentDescription = icon.contentDescription,
            tint = ComposeColor.Unspecified,
            modifier = Modifier.size(if (icon.id == QsbIconId.MIC) 22.dp else 24.dp),
        )
    }
}

/**
 * A composable representing an icon button within the standard Quick Search Bar (QSB).
 */
@Composable
fun QsbIcon(
    icon: QsbIconState,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showRipple: Boolean = true,
) {
    Box(
        modifier = modifier
            .requiredWidth(dimensionResource(R.dimen.qsb_icon_width))
            .fillMaxHeight()
            .clip(shape)
            .qsbClickable(
                onClick = onClick,
                shape = shape,
                showRipple = showRipple,
            )
            .padding(dimensionResource(R.dimen.qsb_icon_padding)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = rememberThemedIconPainter(
                resId = icon.resId,
                themed = icon.themed,
                method = icon.method,
            ),
            contentDescription = icon.contentDescription,
            tint = ComposeColor.Unspecified,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun Modifier.qsbClickable(
    onClick: () -> Unit,
    shape: Shape,
    showRipple: Boolean = true,
) = this.clickable(
    onClick = onClick,
    role = Role.Button,
    interactionSource = remember { MutableInteractionSource() },
    indication = if (showRipple) {
        ripple(
            color = MaterialTheme.colorScheme.onSurface,
            focusRingShape = shape,
        )
    } else {
        null
    },
)

@PreviewLawnchair
@Composable
private fun LawnQsbUiPreview() {
    LawnchairTheme {
        LawnQsbUi(
            state = QsbState(
                contentDescription = "Search",
                startIcon = QsbIconState(
                    id = QsbIconId.SEARCH,
                    resId = R.drawable.ic_qsb_search,
                    themed = false,
                    contentDescription = "Search",
                    method = ThemingMethod.TINT,
                ),
                endIcons = listOf(
                    QsbIconState(
                        id = QsbIconId.MIC,
                        resId = R.drawable.ic_mic_flat,
                        themed = false,
                        contentDescription = "Voice Search",
                        method = ThemingMethod.TINT,
                    ),
                    QsbIconState(
                        id = QsbIconId.LENS,
                        resId = R.drawable.ic_lens_color,
                        themed = false,
                        contentDescription = "Lens",
                        method = ThemingMethod.THEME_BY_LAYER_ID,
                    ),
                ),
                actionPillIcon = QsbIconState(
                    id = QsbIconId.AI_MODE,
                    resId = R.drawable.ic_ai_mode_color,
                    themed = false,
                    contentDescription = "AI Mode",
                    method = ThemingMethod.THEME_BY_LAYER_ID,
                ),
            ),
            style = QsbStyle(
                themed = true,
                backgroundAlpha = 1f,
                backgroundColor = MaterialTheme.colorScheme.surfaceVariant.toArgb(),
                strokeColor = MaterialTheme.colorScheme.outline.toArgb(),
                strokeWidthPx = 0f,
                cornerRadiusPx = 100f,
            ),
            actions = QsbActions(
                onQsbClick = {},
                onStartIconClick = {},
                onEndIconClick = {},
            ),
            modifier = Modifier
                .padding(16.dp)
                .height(56.dp),
        )
    }
}
