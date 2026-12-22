<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_mark.png" width="112" alt="Flyna 图标" />
</p>

<h1 align="center">Flyna</h1>

<p align="center">
  <img src="https://img.shields.io/badge/ROM-ColorOS-00A862" alt="面向 ColorOS" />
  <img src="https://img.shields.io/badge/minSdk-35-3DDC84?logo=android" alt="最低 API 35" />
  <img src="https://img.shields.io/badge/libxposed-API_102-4285F4" alt="libxposed API 102" />
</p>

魅族 Flyme 的小窗，将“呼之即来，挥之即去”做得轻巧又顺手。几次简单的滑动与轻点，便能处理眼前的小事，这份细腻的巧思让人愉悦。

当前项目通过 Xposed 模块把这份即用即走的快捷交互带到 ColorOS。

## 预览

<p align="center">
  <img src="docs/images/preview.gif" width="360" alt="Flyna 交互预览" />
</p>

## 功能

- **快速唤出**：从屏幕左右下角向内或向上滑动，呼出扇形菜单，松手即可用小窗打开已固定的应用、分身或侧边栏工具与快捷方式。
- **快捷项管理**：最多固定 6 个应用、分身、侧边栏工具或快捷方式，支持拖动排序；未固定任何可用项时不显示扇形，角落手势交还系统。
- **窗外关闭**：支持单击或双击小窗外区域关闭小窗，也可关闭该功能。
- **上滑迷你窗**：快速上滑普通小窗底部横条，直接切为迷你窗。
- **触发区调节**：左右下角可独立开关，支持扇形/三角形热区及范围、横纵长度调节，拖动滑块时实时预览范围；图标距离触发角可调。
- **自动暂停**：默认在横屏和游戏模式下自动暂停，退出后自动恢复，均支持单独开关。
- **设置导出**：可将外观与模块配置导出为 JSON 留存；本版本不提供导入，导出文件不含自定义工具图标。

*更多功能持续开发中。*

## 设计与实现

本项目借鉴 Flyme 的快捷交互，复刻扇形菜单的滑选体验；应用小窗仍交由系统自由窗能力启动与管理。

完整照搬另一套系统的界面，容易造成视觉与操作上的割裂；另建一套小窗能力，也会增加系统适配与后续维护的成本。因此，我们保留 Flyme 的交互巧思，同时沿用 ColorOS 的界面与窗口能力，让这份体验自然融入当前系统。

## 致谢

- [Flyme](https://www.flyme.com/)：感谢其小窗细腻的设计与交互巧思。
- [libxposed API](https://github.com/libxposed/api)：现代 Xposed API。
- [Miuix](https://github.com/compose-miuix-ui/miuix)：UI 组件库。

## 许可证

本项目基于 GPL-3.0 开源，详情请参阅 [LICENSE](LICENSE)。
