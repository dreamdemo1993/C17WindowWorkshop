package com.c17.window.workshop.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassNavigationItem

internal data class MistColors(
    val background: Color,
    val backgroundAlt: Color,
    val card: Color,
    val cardBorder: Color,
    val text: Color,
    val subText: Color,
    val accent: Color,
    val accentSoft: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroInk: Color,
    val heroSub: Color,
    val success: Color,
    val navBackground: Color,
    val navSelected: Color,
    val divider: Color,
)

internal val MistLightColors = MistColors(
    background = Color(0xFFF3F6FC),
    backgroundAlt = Color(0xFFEBF1FC),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFE9EDF5),
    text = Color(0xFF182338),
    subText = Color(0xFF68758A),
    accent = Color(0xFF375FED),
    accentSoft = Color(0xFFE6EDFF),
    heroStart = Color(0xFFDCE8FF),
    heroEnd = Color(0xFFF1F6FF),
    heroInk = Color(0xFF193266),
    heroSub = Color(0xFF2C4B68),
    success = Color(0xFF138367),
    navBackground = Color(0xFFF9FBFF),
    navSelected = Color(0xFFE6EDFF),
    divider = Color(0xFFE9EDF5),
)

internal val MistDarkColors = MistColors(
    background = Color(0xFF0F1522),
    backgroundAlt = Color(0xFF131B2B),
    card = Color(0xFF171F30),
    cardBorder = Color(0xFF283247),
    text = Color(0xFFF1F5FF),
    subText = Color(0xFF99A6BD),
    accent = Color(0xFF7C9BFF),
    accentSoft = Color(0xFF25345A),
    heroStart = Color(0xFF273B66),
    heroEnd = Color(0xFF17243F),
    heroInk = Color(0xFFF4F7FF),
    heroSub = Color(0xFFD4DFFF),
    success = Color(0xFF5CD69A),
    navBackground = Color(0xFF171F30),
    navSelected = Color(0xFF2A3963),
    divider = Color(0xFF2A344A),
)

internal val LocalMistColors = staticCompositionLocalOf { MistLightColors }

@Composable
internal fun mistColors(): MistColors = LocalMistColors.current

@Composable
internal fun MistCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(23.dp),
    contentPadding: Dp = 0.dp,
    containerColor: Color? = null,
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = mistColors()
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor ?: colors.card)
            .border(1.dp, borderColor ?: colors.cardBorder, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
internal fun MistSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val colors = mistColors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (!trailing.isNullOrBlank()) {
            Text(text = trailing, color = colors.subText, fontSize = 12.sp)
        }
    }
}

@Composable
internal fun MistTopBar(
    title: String,
    subtitle: String = "",
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = mistColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 22.dp, end = 18.dp, top = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.text,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = colors.subText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = actions,
        )
    }
}

@Composable
internal fun MistDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .height(1.dp)
            .background(mistColors().divider),
    )
}

@Composable
internal fun MistButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
) {
    val colors = mistColors()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (primary) colors.accent else colors.accentSoft)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (primary) Color.White else colors.accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
internal fun MistWindowIllustration(modifier: Modifier = Modifier) {
    val colors = mistColors()
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(116.dp)
                .height(72.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.accent.copy(alpha = 0.18f))
                .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
        )
        Box(
            modifier = Modifier
                .padding(start = 30.dp, top = 28.dp)
                .width(112.dp)
                .height(70.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(colors.card.copy(alpha = 0.98f), colors.accentSoft)))
                .border(1.dp, colors.cardBorder, RoundedCornerShape(18.dp)),
        ) {
            Row(
                modifier = Modifier.padding(start = 14.dp, top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.accent.copy(alpha = 0.75f)),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .padding(start = 14.dp, top = 32.dp)
                    .width(58.dp)
                    .height(9.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.accent.copy(alpha = 0.22f)),
            )
        }
        Spacer(Modifier.width(1.dp))
    }
}

@Composable
internal fun MistNavigationBar(
    items: List<GlassNavigationItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = mistColors()
    val shape = RoundedCornerShape(31.dp)
    Row(
        modifier = modifier
            .shadow(18.dp, shape, clip = false)
            .clip(shape)
            .background(colors.navBackground)
            .border(1.dp, colors.cardBorder, shape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(23.dp))
                    .background(if (selected) colors.navSelected else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.contentDescription ?: item.label.orEmpty(),
                    tint = if (selected) colors.accent else colors.subText,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = item.label.orEmpty(),
                    color = if (selected) colors.accent else colors.subText,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
