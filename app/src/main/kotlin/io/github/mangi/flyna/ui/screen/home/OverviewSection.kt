package io.github.mangi.flyna.ui.screen.home

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.mangi.flyna.R
import io.github.mangi.flyna.apps.SelectableEntry
import io.github.mangi.flyna.config.ModulePreferences
import io.github.mangi.flyna.config.TriggerShape
import io.github.mangi.flyna.framework.FrameworkConnectionState
import io.github.mangi.flyna.framework.FrameworkConnectionStatus
import io.github.mangi.flyna.ui.component.CardItem
import io.github.mangi.flyna.ui.component.groupedCardItems
import io.github.mangi.flyna.ui.theme.StatusColors
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBackground
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

internal fun LazyListScope.overviewSection(
    state: FrameworkConnectionState,
    apps: List<SelectableEntry>,
    sidebarEntries: List<SelectableEntry>,
    onOpenPinnedApps: () -> Unit,
    onOpenGestureSettings: () -> Unit,
    onRequestScopes: () -> Unit,
) {
    item(key = "home_overview_title") {
        SmallTitle(
            text = stringResource(R.string.home_overview_title),
            modifier = Modifier.semantics { heading() },
            insideMargin = PaddingValues(horizontal = 28.dp, vertical = 8.dp),
        )
    }
    item(key = "home_overview_cards") {
        OverviewDualCards(
            state = state,
            apps = apps,
            sidebarEntries = sidebarEntries,
            onOpenPinnedApps = onOpenPinnedApps,
            onOpenGestureSettings = onOpenGestureSettings,
            horizontalPadding = LocalHomeCardHorizontalPadding.current,
        )
    }
    item(key = "home_interaction_summary") {
        InteractionSummaryCard(
            state = state,
            onClick = onOpenGestureSettings,
            horizontalPadding = LocalHomeCardHorizontalPadding.current,
        )
    }
    scopeStatusItems(
        state = state,
        onRequestScopes = onRequestScopes,
    )
}

@Composable
internal fun OverviewCardsContent(
    state: FrameworkConnectionState,
    apps: List<SelectableEntry>,
    sidebarEntries: List<SelectableEntry>,
    onOpenPinnedApps: () -> Unit,
    onOpenGestureSettings: () -> Unit,
    horizontalPadding: PaddingValues = LocalHomeCardHorizontalPadding.current,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SmallTitle(
            text = stringResource(R.string.home_overview_title),
            modifier = Modifier.semantics { heading() },
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 8.dp).let {
                PaddingValues(
                    start = horizontalPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr) + 16.dp,
                    top = 8.dp,
                    end = 16.dp,
                    bottom = 8.dp,
                )
            },
        )
        OverviewDualCards(
            state = state,
            apps = apps,
            sidebarEntries = sidebarEntries,
            onOpenPinnedApps = onOpenPinnedApps,
            onOpenGestureSettings = onOpenGestureSettings,
            horizontalPadding = horizontalPadding,
        )
        InteractionSummaryCard(
            state = state,
            onClick = onOpenGestureSettings,
            horizontalPadding = horizontalPadding,
        )
    }
}

@Composable
private fun OverviewDualCards(
    state: FrameworkConnectionState,
    apps: List<SelectableEntry>,
    sidebarEntries: List<SelectableEntry>,
    onOpenPinnedApps: () -> Unit,
    onOpenGestureSettings: () -> Unit,
    horizontalPadding: PaddingValues,
) {
    val allEntries = remember(apps, sidebarEntries) { apps + sidebarEntries }
    val entryMap = remember(allEntries) { allEntries.associateBy(SelectableEntry::target) }
    val pinnedEntries = remember(state.settings.pinnedTargets, entryMap) {
        state.settings.pinnedTargets.mapNotNull { entryMap[it] }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontalPadding)
            .padding(bottom = 12.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 触发区域卡：按当前形状绘制底层热区水印
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            insideMargin = PaddingValues(0.dp),
            onClick = onOpenGestureSettings,
            showIndication = true,
            pressFeedbackType = PressFeedbackType.Sink,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                CornerTriggerWatermark(
                    shape = state.settings.triggerShape,
                    rangeDp = state.settings.cornerTriggerRangeDp,
                    horizontalDp = state.settings.triggerHorizontalDp,
                    verticalDp = state.settings.triggerVerticalDp,
                    leftEnabled = state.settings.leftCornerEnabled,
                    rightEnabled = state.settings.rightCornerEnabled,
                    modifier = Modifier
                        .matchParentSize()
                        .clipToBounds(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_trigger_area_title),
                            fontSize = 14.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                        )
                        BadgeLabel(
                            text = when (state.settings.triggerShape) {
                                TriggerShape.Sector -> stringResource(R.string.trigger_shape_sector)
                                TriggerShape.Triangle -> stringResource(R.string.trigger_shape_triangle)
                            },
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when (state.settings.triggerShape) {
                            TriggerShape.Sector -> stringResource(R.string.dp_value, state.settings.cornerTriggerRangeDp)
                            TriggerShape.Triangle -> stringResource(
                                R.string.home_trigger_extent_badge,
                                state.settings.triggerHorizontalDp,
                                state.settings.triggerVerticalDp,
                            )
                        },
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when (state.settings.triggerShape) {
                            TriggerShape.Sector -> stringResource(R.string.corner_trigger_range_title)
                            TriggerShape.Triangle -> stringResource(R.string.home_trigger_extent_label)
                        },
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }

        // 快捷项卡：已固定应用图标横排预览
        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            insideMargin = PaddingValues(16.dp),
            onClick = onOpenPinnedApps,
            showIndication = true,
            pressFeedbackType = PressFeedbackType.Sink,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_pinned_title),
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
                BadgeLabel(
                    text = stringResource(
                        R.string.home_pinned_count_badge,
                        state.settings.pinnedTargets.size,
                        ModulePreferences.MAX_PINNED_APPS,
                    ),
                )
            }
            Spacer(Modifier.height(14.dp))
            when {
                pinnedEntries.isNotEmpty() -> {
                    PinnedIconsStrip(entries = pinnedEntries)
                }
                state.settings.pinnedTargets.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.home_pinned_more_only),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                else -> {
                    Text(
                        text = "${state.settings.pinnedTargets.size}",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinnedIconsStrip(entries: List<SelectableEntry>) {
    val ringColor = MiuixTheme.colorScheme.surfaceContainer
    Row(
        horizontalArrangement = Arrangement.spacedBy((-5).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val outlineColor = MiuixTheme.colorScheme.outline.copy(alpha = 0.35f)
        entries.take(ModulePreferences.MAX_PINNED_APPS).forEach { entry ->
            val iconBitmap = remember(entry.icon) { entry.icon.asImageBitmap() }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(ringColor, CircleShape)
                    .padding(1.5.dp),
            ) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(0.5.dp, outlineColor, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun CornerTriggerWatermark(
    shape: TriggerShape,
    rangeDp: Int,
    horizontalDp: Int,
    verticalDp: Int,
    leftEnabled: Boolean,
    rightEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val neutralColor = StatusColors.neutral

    Canvas(modifier = modifier) {
        val maxSpan = maxOf(rangeDp, horizontalDp, verticalDp).coerceAtLeast(1).dp.toPx()
        val fit = (minOf(size.width, size.height) * 0.78f / maxSpan).coerceAtMost(1f)
        val radius = rangeDp.dp.toPx() * fit
        val horizontal = horizontalDp.dp.toPx() * fit
        val vertical = verticalDp.dp.toPx() * fit
        val bottom = size.height
        val leftColor = if (leftEnabled) primaryColor else neutralColor
        val rightColor = if (rightEnabled) primaryColor else neutralColor

        when (shape) {
            TriggerShape.Sector -> {
                drawArc(
                    color = leftColor.copy(alpha = if (leftEnabled) 0.22f else 0.12f),
                    startAngle = 270f,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = Offset(-radius, bottom - radius),
                    size = Size(radius * 2f, radius * 2f),
                )
                drawArc(
                    color = rightColor.copy(alpha = if (rightEnabled) 0.22f else 0.12f),
                    startAngle = 180f,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = Offset(size.width - radius, bottom - radius),
                    size = Size(radius * 2f, radius * 2f),
                )
            }
            TriggerShape.Triangle -> {
                val leftPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, bottom)
                    lineTo(horizontal, bottom)
                    lineTo(0f, bottom - vertical)
                    close()
                }
                drawPath(
                    leftPath,
                    color = leftColor.copy(alpha = if (leftEnabled) 0.22f else 0.12f),
                )
                val rightPath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width, bottom)
                    lineTo(size.width - horizontal, bottom)
                    lineTo(size.width, bottom - vertical)
                    close()
                }
                drawPath(
                    rightPath,
                    color = rightColor.copy(alpha = if (rightEnabled) 0.22f else 0.12f),
                )
            }
        }
    }
}

@Composable
private fun InteractionSummaryCard(
    state: FrameworkConnectionState,
    onClick: () -> Unit,
    horizontalPadding: PaddingValues,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontalPadding)
            .padding(bottom = 12.dp),
        insideMargin = PaddingValues(vertical = 14.dp, horizontal = 8.dp),
        onClick = onClick,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InteractionCell(
                label = stringResource(R.string.home_interaction_mini),
                enabled = state.settings.handleSwipeUpToMiniEnabled,
                modifier = Modifier.weight(1f),
            )
            VerticalHairline()
            InteractionCell(
                label = stringResource(R.string.home_interaction_landscape),
                enabled = state.settings.pauseInLandscape,
                modifier = Modifier.weight(1f),
            )
            VerticalHairline()
            InteractionCell(
                label = stringResource(R.string.home_interaction_game),
                enabled = state.settings.pauseInGameMode,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun InteractionCell(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(if (enabled) R.string.state_on else R.string.state_off),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

@Composable
private fun VerticalHairline() {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .fillMaxHeight()
            .padding(vertical = 4.dp)
            .background(MiuixTheme.colorScheme.dividerLine),
    )
}

internal fun LazyListScope.scopeStatusItems(
    state: FrameworkConnectionState,
    onRequestScopes: () -> Unit,
    horizontalPadding: PaddingValues = PaddingValues(horizontal = 12.dp),
) {
    val startPad = horizontalPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr)
    item(key = "home_scope_title") {
        SmallTitle(
            text = stringResource(R.string.scope_section_title),
            modifier = Modifier.semantics { heading() },
            insideMargin = PaddingValues(start = startPad + 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp),
        )
    }
    val connected = state.status == FrameworkConnectionStatus.Connected
    groupedCardItems(
        keyPrefix = "home_scopes",
        outerHorizontalPadding = startPad,
        outerBottomPadding = 12.dp,
        items = SCOPE_ENTRIES.map { spec ->
            val granted = connected && spec.packageName in state.grantedScopes
            CardItem(spec.packageName) {
                BasicComponent(
                    title = stringResource(spec.titleRes),
                    summary = spec.packageName,
                    endActions = {
                        if (connected) {
                            BadgeLabel(
                                text = stringResource(
                                    if (granted) R.string.scope_granted_badge else R.string.scope_missing_badge,
                                ),
                                contentColor = if (granted) StatusColors.healthy else StatusColors.warning,
                                containerColor = if (granted) {
                                    StatusColors.runStateContainer(io.github.mangi.flyna.ui.theme.ModuleRunState.Running)
                                } else {
                                    StatusColors.warningContainer()
                                },
                            )
                        } else {
                            Text(
                                text = "--",
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    },
                    onClick = if (!granted && state.canRequestScope) onRequestScopes else null,
                )
            }
        },
    )
}

@Composable
internal fun BadgeLabel(
    text: String,
    contentColor: Color = MiuixTheme.colorScheme.primary,
    containerColor: Color = MiuixTheme.colorScheme.secondaryContainer,
) {
    Text(
        text = text,
        modifier = Modifier
            .squircleBackground(containerColor, 6.dp)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = contentColor,
        maxLines = 1,
    )
}

private data class ScopeSpec(
    val packageName: String,
    @param:StringRes val titleRes: Int,
)

private val SCOPE_ENTRIES = listOf(
    ScopeSpec("system", R.string.scope_system_label),
    ScopeSpec("com.android.systemui", R.string.scope_systemui_label),
    ScopeSpec("com.android.launcher", R.string.scope_launcher_label),
    ScopeSpec("com.coloros.smartsidebar", R.string.scope_sidebar_label),
)
