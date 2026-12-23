<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_mark.png" width="112" alt="C17小窗工坊图标" />
</p>

<h1 align="center">C17小窗工坊</h1>

<p align="center">
  <img src="https://img.shields.io/badge/ROM-ColorOS-00A862" alt="面向 ColorOS" />
  <img src="https://img.shields.io/badge/minSdk-35-3DDC84?logo=android" alt="最低 API 35" />
  <img src="https://img.shields.io/badge/libxposed-API_102-4285F4" alt="libxposed API 102" />
</p>

C17小窗工坊（C17WindowWorkshop）是面向 ColorOS 的自用小窗增强模块。通过 Xposed 模块把轻巧的角落扇形交互带到 ColorOS，并采用与 C17通知工坊统一的 Mist Blue 管理界面。

## 项目身份

| 项目 | 值 |
| --- | --- |
| 应用名 | C17小窗工坊 |
| 英文名 | C17WindowWorkshop |
| applicationId / namespace | `com.c17.window.workshop` |
| 模块入口 | `com.c17.window.workshop.ModuleMain` |
| 当前版本 | v1.0 |
| 仓库 | https://github.com/dreamdemo1993/C17WindowWorkshop |

本模块与上游 Flyna 的包名、配置和 LSPosed 授权相互独立，可以与旧版同时安装；安装前请停用旧模块，避免两套手势同时生效。

## 功能

- **快速唤出**：从屏幕左右下角向内或向上滑动，呼出扇形菜单，松手即可用小窗打开已固定的应用、分身或侧边栏工具与快捷方式。
- **快捷项管理**：最多固定 6 个应用、分身、侧边栏工具或快捷方式，支持拖动排序；未固定任何可用项时不显示扇形，角落手势交还系统。
- **窗外关闭**：支持单击或双击小窗外区域关闭小窗，也可关闭该功能。
- **上滑迷你窗**：快速上滑普通小窗底部横条，直接切为迷你窗。
- **触发区调节**：左右下角可独立开关，支持扇形/三角形热区及范围、横纵长度调节，拖动滑块时实时预览范围；图标距离触发角可调。
- **自动暂停**：默认在横屏和游戏模式下自动暂停，退出后自动恢复，均支持单独开关。
- **Mist Blue 管理界面**：首页状态卡、快捷项、设置和关于页面采用 C17 系列视觉风格。

*更多功能持续开发中。*

## 设计与实现

本项目借鉴 Flyme 的快捷交互，复刻扇形菜单的滑选体验；应用小窗仍交由系统自由窗能力启动与管理。系统进程内的原生扇形菜单保持纯原生绘制，不加载 Compose。

## 致谢

- [Mangi-11/Flyna](https://github.com/Mangi-11/Flyna)：上游项目与实现基础。
- [Flyme](https://www.flyme.com/)：感谢其小窗细腻的设计与交互巧思。
- [libxposed API](https://github.com/libxposed/api)：现代 Xposed API。
- [Miuix](https://github.com/compose-miuix-ui/miuix)：UI 组件库。
- [DexKit](https://github.com/LuckyPray/DexKit)：桌面符号解析。
- [C17NotifyWorkshop](https://github.com/dreamdemo1993/C17NotifyWorkshop)：Mist Blue 视觉方向参考。

## 许可证

本项目基于 GPL-3.0 开源，详情请参阅 [LICENSE](LICENSE)。上游版权与第三方许可声明继续保留。
