# 更新记录

## v1.0 — C17小窗工坊

- 应用名改为 **C17小窗工坊**，英文项目名 `C17WindowWorkshop`。
- 包名、namespace、Xposed 入口和模块身份迁移到 `com.c17.window.workshop`，与旧版 Flyna 完全分离。
- 迁移并重命名全部 Hook ID、日志 TAG、线程名、窗口标题、缓存目录与协议身份。
- 彻底删除配置导入与配置导出功能，保留选图、主题、固定项和自定义图标持久化。
- 重做管理界面：Mist Blue 配色、雾蓝渐变首页状态卡、快捷项概览、Mist 底部导航、设置页和关于页。
- 原创 Mist Blue 双层小窗应用图标，替换旧版固件图标。
- 输入就绪协议升级到 v2；无可用固定项时不展示空扇形，并通知 SystemUI 撤销输入就绪状态。
- 修复扇形滑选在旧保持半径内不能切换到相邻图标的问题。
- 修复退场超时可能残留遮罩、设置广播接收器生命周期及 Launcher 缓存替换的 Windows 兼容问题。
- 新增独立长期签名配置与 GitHub Actions 测试/签名发布工作流（签名私钥不入库）。
- 保留四个作用域：`system`、`com.android.systemui`、`com.android.launcher`、`com.coloros.smartsidebar`。
- 保留纯原生扇形菜单视觉与动画，不在系统进程中加载 Compose。

### 升级提示

v1.0 是新包，不覆盖旧 Flyna，不继承旧配置和 LSPosed 授权。请先停用旧模块，安装后重新授权作用域并重启设备。
