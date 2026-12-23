<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_mark.png" width="112" alt="C17小窗工坊图标" />
</p>

<h1 align="center">C17小窗工坊</h1>

<p align="center">
  <img src="https://img.shields.io/badge/ROM-ColorOS-00A862" alt="面向 ColorOS" />
  <img src="https://img.shields.io/badge/minSdk-35-3DDC84?logo=android" alt="最低 API 35" />
  <img src="https://img.shields.io/badge/libxposed-API_102-4285F4" alt="libxposed API 102" />
  <img src="https://img.shields.io/badge/license-GPL--3.0-blue" alt="GPL-3.0" />
</p>

C17小窗工坊（C17WindowWorkshop）是面向 ColorOS 的自用小窗增强模块。它通过 Xposed 模块把轻巧的角落扇形交互带到 ColorOS，并采用与 C17通知工坊统一的 Mist Blue 管理界面。

> **Fork 声明**：本项目是 [Mangi-11/Flyna](https://github.com/Mangi-11/Flyna) 的 GPL-3.0 非官方独立 Fork，不是上游官方版本，也与魅族、Flyme、OPPO、ColorOS 及其关联方无关。上游版权与开源许可继续保留。

## 项目身份

| 项目 | 值 |
| --- | --- |
| 应用名 | C17小窗工坊 |
| 英文名 | C17WindowWorkshop |
| applicationId / namespace | `com.c17.window.workshop` |
| 模块入口 | `com.c17.window.workshop.ModuleMain` |
| 当前版本 | v1.0 |
| GitHub 仓库 | https://github.com/dreamdemo1993/C17WindowWorkshop |
| 上游项目 | https://github.com/Mangi-11/Flyna |

本模块使用独立包名、独立签名和独立 LSPosed 授权，可以与旧版 Flyna 同时安装；安装前请停用旧模块，避免两套手势同时生效。

## Fork 改动

- 应用改名为 **C17小窗工坊 / C17WindowWorkshop**，包名、namespace、Xposed 入口和模块身份迁移到 `com.c17.window.workshop`。
- 删除配置导入与配置导出功能。
- 重做 Mist Blue 管理界面，参考 [C17通知工坊](https://github.com/dreamdemo1993/C17NotifyWorkshop) 的视觉与交互方向，独立实现。
- 更换原创 Mist Blue 双层小窗应用图标。
- 优化设置页滚动、底部导航宽度与悬浮位置、首页快捷项展示。
- 保留四个作用域：`system`、`com.android.systemui`、`com.android.launcher`、`com.coloros.smartsidebar`。
- 保留原生扇形菜单的视觉与动画，不在系统进程中加载 Compose。

## 功能

- **快速唤出**：从屏幕左右下角向内或向上滑动，呼出扇形菜单，松手即可用小窗打开已固定的应用、分身或侧边栏工具与快捷方式。
- **快捷项管理**：最多固定 6 个应用、分身、侧边栏工具或快捷方式，支持拖动排序；未固定任何可用项时不显示扇形，角落手势交还系统。
- **统一圆形图标**：应用、分身、侧边栏工具、快捷方式以及用户自定义图标在扇形菜单和快捷项中统一裁剪为正圆；自适应图标会先去除透明留白再铺满，避免大小不一。
- **主题图标**：应用和快捷项优先读取桌面提供的图标资源，支持 ColorOS 桌面主题图标效果，保持与系统桌面一致的视觉风格。
- **自定义工具图标**：侧边栏工具支持从相册选择图片作为自定义图标，图片会自动裁剪为圆形并保存；长按工具图标可恢复默认图标。
- **窗外关闭**：支持单击或双击小窗外区域关闭小窗，也可关闭该功能。
- **上滑迷你窗**：快速上滑普通小窗底部横条，直接切为迷你窗。
- **触发区调节**：左右下角可独立开关，支持扇形/三角形热区及范围、横纵长度调节，拖动滑块时实时预览范围；图标距离触发角可调。
- **自动暂停**：默认在横屏和游戏模式下自动暂停，退出后自动恢复，均支持单独开关。
- **Mist Blue 管理界面**：首页状态卡、快捷项、设置和关于页面采用 C17 系列视觉风格。

## 安装与作用域

1. 停用旧版 Flyna 模块，安装 C17小窗工坊 APK。
2. 在 LSPosed 中启用「C17小窗工坊」。
3. 重新授权以下四个作用域：
   - `system`
   - `com.android.systemui`
   - `com.android.launcher`
   - `com.coloros.smartsidebar`
4. 重启设备后测试手势与小窗。

## 相关链接

- [GitHub 仓库](https://github.com/dreamdemo1993/C17WindowWorkshop)
- [Releases / 下载](https://github.com/dreamdemo1993/C17WindowWorkshop/releases)
- [问题反馈](https://github.com/dreamdemo1993/C17WindowWorkshop/issues)
- [更新日志](CHANGELOG.md)
- [第三方资源声明](THIRD_PARTY_NOTICES.md)
- [GPL-3.0 许可证](LICENSE)
- [上游 Flyna](https://github.com/Mangi-11/Flyna)

## 致谢

- [Mangi-11/Flyna](https://github.com/Mangi-11/Flyna)：上游项目与实现基础。本 Fork 的代码、历史与 GPL-3.0 许可均源自该项目。
- [C17通知工坊](https://github.com/dreamdemo1993/C17NotifyWorkshop)：Mist Blue 视觉方向参考，未复制其源码或资源。
- [Flyme](https://www.flyme.com/)：感谢其小窗交互的设计与巧思。
- [libxposed API](https://github.com/libxposed/api) / [libxposed Service](https://github.com/libxposed/service)：现代 Xposed API。
- [Miuix](https://github.com/compose-miuix-ui/miuix)：UI 组件库。
- [DexKit](https://github.com/LuckyPray/DexKit)：桌面符号解析。
- [AndroidX](https://github.com/androidx/androidx)、[Kotlin](https://github.com/JetBrains/kotlin)、[kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization)：基础运行与序列化依赖。

## 许可证

本项目基于 **GPL-3.0** 开源，详情请参阅 [LICENSE](LICENSE)。上游版权与第三方许可声明继续保留；第三方组件声明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
