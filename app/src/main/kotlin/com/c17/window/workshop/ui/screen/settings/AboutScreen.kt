package com.c17.window.workshop.ui.screen.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
                    Spacer(Modifier.height(18.dp))
                }

                MistSectionTitle(title = "项目")
                MistCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        AboutLinkRow("项目主页", "github.com/dreamdemo1993/C17WindowWorkshop") {
                            uriHandler.openUri("https://github.com/dreamdemo1993/C17WindowWorkshop")
                        }
                        AboutLinkRow("检查更新", "GitHub Releases") {
                            uriHandler.openUri("https://github.com/dreamdemo1993/C17WindowWorkshop/releases")
                        }
                        AboutLinkRow("上游 Flyna", "github.com/Mangi-11/Flyna") {
                            uriHandler.openUri("https://github.com/Mangi-11/Flyna")
                        }
                    }
                }

                MistSectionTitle(title = "开源许可")
                MistCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        OPEN_SOURCE_ITEMS.forEach { (name, url) ->
                            AboutLinkRow(name, url.removePrefix("https://")) {
                                uriHandler.openUri(url)
                            }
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

private val OPEN_SOURCE_ITEMS = listOf(
    "libxposed API" to "https://github.com/libxposed/api",
    "libxposed Service" to "https://github.com/libxposed/service",
    "Miuix" to "https://github.com/compose-miuix-ui/miuix",
    "DexKit" to "https://github.com/LuckyPray/DexKit",
    "AndroidX" to "https://github.com/androidx/androidx",
    "Kotlin" to "https://github.com/JetBrains/kotlin",
    "kotlinx.serialization" to "https://github.com/Kotlin/kotlinx.serialization",
)
