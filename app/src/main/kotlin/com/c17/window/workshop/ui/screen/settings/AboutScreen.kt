package com.c17.window.workshop.ui.screen.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.c17.window.workshop.BuildConfig
import com.c17.window.workshop.R
import com.c17.window.workshop.ui.theme.MistButton
import com.c17.window.workshop.ui.theme.MistCard
import com.c17.window.workshop.ui.theme.MistSectionTitle
import com.c17.window.workshop.ui.theme.MistTopBar
import com.c17.window.workshop.ui.theme.mistColors
import top.yukonga.miuix.kmp.basic.Text

@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    val colors = mistColors()
    val uriHandler = LocalUriHandler.current
    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                MistTopBar(
                    title = "关于",
                    subtitle = "C17小窗工坊",
                    actions = { MistButton(text = "返回", onClick = onBack, primary = false) },
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher_mark),
                        contentDescription = "C17小窗工坊图标",
                        modifier = Modifier.size(96.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "C17小窗工坊",
                        color = colors.text,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} · 为 ColorOS 带来轻巧的小窗交互",
                        color = colors.subText,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "基于 Mangi-11/Flyna 的 GPL-3.0 非官方独立 Fork",
                        color = colors.subText,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                }

                MistSectionTitle(title = "项目链接")
                MistCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        PROJECT_LINKS.forEach { (title, summary, url) ->
                            AboutLinkRow(title, summary) { uriHandler.openUri(url) }
                        }
                    }
                }

                MistSectionTitle(title = "Fork 说明")
                MistCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        AboutNoteRow("独立版本", "本应用不是 Flyna 官方版本，与魅族、Flyme、OPPO、ColorOS 及其关联方无关。")
                        AboutNoteRow("身份隔离", "使用独立包名、独立签名和独立 LSPosed 授权，可与旧版 Flyna 同时安装。")
                        AboutNoteRow("许可延续", "保留上游版权、GPL-3.0 许可证及第三方资源声明；本 Fork 的修改同样按 GPL-3.0 提供。")
                        AboutNoteRow("界面参考", "Mist Blue 视觉方向参考 C17通知工坊，界面独立实现，未复制其源码或资源。")
                    }
                }

                MistSectionTitle(title = "致谢")
                MistCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        ACKNOWLEDGEMENT_LINKS.forEach { (title, summary, url) ->
                            AboutLinkRow(title, summary) { uriHandler.openUri(url) }
                        }
                    }
                }

                MistSectionTitle(title = "开源组件")
                MistCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        OPEN_SOURCE_ITEMS.forEach { (title, summary, url) ->
                            AboutLinkRow(title, summary) { uriHandler.openUri(url) }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "非官方独立修改版本 · GPL-3.0\n保留上游版权与开源许可",
                    color = colors.subText,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun AboutLinkRow(title: String, summary: String, onClick: () -> Unit) {
    val colors = mistColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(text = summary, color = colors.subText, fontSize = 11.sp, maxLines = 1)
        }
        Text(text = "›", color = colors.subText, fontSize = 20.sp)
    }
}

@Composable
private fun AboutNoteRow(title: String, content: String) {
    val colors = mistColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = title,
            color = colors.accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.widthIn(min = 64.dp),
        )
        Text(
            text = content,
            color = colors.text,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

private val PROJECT_LINKS = listOf(
    Triple(
        "GitHub 仓库",
        "github.com/dreamdemo1993/C17WindowWorkshop",
        "https://github.com/dreamdemo1993/C17WindowWorkshop",
    ),
    Triple(
        "Releases / 检查更新",
        "github.com/dreamdemo1993/C17WindowWorkshop/releases",
        "https://github.com/dreamdemo1993/C17WindowWorkshop/releases",
    ),
    Triple(
        "问题反馈",
        "github.com/dreamdemo1993/C17WindowWorkshop/issues",
        "https://github.com/dreamdemo1993/C17WindowWorkshop/issues",
    ),
    Triple(
        "更新日志",
        "CHANGELOG.md",
        "https://github.com/dreamdemo1993/C17WindowWorkshop/blob/main/CHANGELOG.md",
    ),
    Triple(
        "第三方资源声明",
        "THIRD_PARTY_NOTICES.md",
        "https://github.com/dreamdemo1993/C17WindowWorkshop/blob/main/THIRD_PARTY_NOTICES.md",
    ),
    Triple(
        "GPL-3.0 许可证",
        "LICENSE",
        "https://github.com/dreamdemo1993/C17WindowWorkshop/blob/main/LICENSE",
    ),
)

private val ACKNOWLEDGEMENT_LINKS = listOf(
    Triple(
        "Mangi-11/Flyna（上游项目）",
        "github.com/Mangi-11/Flyna",
        "https://github.com/Mangi-11/Flyna",
    ),
    Triple(
        "C17通知工坊（Mist Blue 参考）",
        "github.com/dreamdemo1993/C17NotifyWorkshop",
        "https://github.com/dreamdemo1993/C17NotifyWorkshop",
    ),
    Triple(
        "Flyme（交互设计灵感）",
        "www.flyme.com",
        "https://www.flyme.com/",
    ),
)

private val OPEN_SOURCE_ITEMS = listOf(
    Triple("libxposed API", "github.com/libxposed/api", "https://github.com/libxposed/api"),
    Triple("libxposed Service", "github.com/libxposed/service", "https://github.com/libxposed/service"),
    Triple("Miuix", "github.com/compose-miuix-ui/miuix", "https://github.com/compose-miuix-ui/miuix"),
    Triple("DexKit", "github.com/LuckyPray/DexKit", "https://github.com/LuckyPray/DexKit"),
    Triple("AndroidX", "github.com/androidx/androidx", "https://github.com/androidx/androidx"),
    Triple("Kotlin", "github.com/JetBrains/kotlin", "https://github.com/JetBrains/kotlin"),
    Triple(
        "kotlinx.serialization",
        "github.com/Kotlin/kotlinx.serialization",
        "https://github.com/Kotlin/kotlinx.serialization",
    ),
)
