<p align="center">
  <img src="icon_hyperlight.png" alt="HyperLight" width="120">
</p>

<h1 align="center">HyperLight</h1>

<p align="center">
  <b>Light up your HyperOS</b><br>
  <span>可高度自定义的 HyperOS 柔光玻璃 · 系统美化模块</span>
</p>

<p align="center">
  <a href="./README.md">简体中文</a> ·
  <a href="./README_EN.md">English</a>
</p>

<p align="center">
  <a href="https://github.com/KiminonawaResa/HyperLight/releases/latest"><img src="https://img.shields.io/github/v/release/KiminonawaResa/HyperLight?display_name=tag&label=release" alt="Release"></a>
  <a href="https://github.com/KiminonawaResa/HyperLight/stargazers"><img src="https://img.shields.io/github/stars/KiminonawaResa/HyperLight?style=flat&label=stars" alt="Stars"></a>
  <a href="https://github.com/KiminonawaResa/HyperLight/issues"><img src="https://img.shields.io/github/issues/KiminonawaResa/HyperLight" alt="Issues"></a>
  <img src="https://img.shields.io/badge/Android-16%2B-3DDC84?logo=android&logoColor=white" alt="Android">
  <img src="https://img.shields.io/badge/Xposed-API%20102-5C6BC0" alt="Xposed API">
  <img src="https://img.shields.io/badge/version-1.2.5-informational" alt="Version">
</p>

---

## 简介

HyperLight 是一个可高度自定义 **HyperOS 柔光玻璃**、且集成众多独有特色功能的 **系统美化模块**。  
面向通知栏、通知中心、锁屏、控制中心、系统桌面等系统界面，带来统一、精致的视觉体验。

| 核心能力 | 说明 |
| :--- | :--- |
| **柔光玻璃** | 与系统 42 槽玻璃参数逐位对齐，模糊、光影、折射、反射、方向光、内部着色、烧灼全参数可调，支持分场景亮度与预设（主推稳定能力） |
| **液态玻璃** | 独立渲染管线（AGSL Shader），折射、色散、景深、高光描边与触摸光晕，长期 Beta 2，功耗与性能需自行权衡 |
| **界面定制** | 通知条动效、居中大时钟、堆叠通知、锁屏胶囊、解锁动画、锁屏通知中心、手势线、音量条、磁贴布局与图标配色 |
| **系统桌面** | OS4 Rust 桌面原生注入：动画曲线、壁纸缩放、模糊压暗、Dock、布局、最近任务、小组件 |

## 功能

<details>
<summary><b>柔光玻璃</b></summary>

- **双套参数**：系统界面与系统桌面各自独立的开关、参数与预设，互不影响；桌面 Dock 可选柔光玻璃 / 清透磨砂
- **启用与接管**：启用自定义柔光玻璃材质、第三方主题下启用、统一全局柔光玻璃效果
- **基础参数**：模糊半径、柔光强度、饱和度、亮度、压暗、透明度、烧灼；折射、边缘厚度、反射强度；方向光强度；背景饱和度
- **高级模式**：4 段柔光曲线、形状边缘宽度与幂、形状反射偏移与反射亮化、方向光 XYZ / 反向强度 / 角度范围 / 边缘幂、内部着色（底部 / 白色 / 混色）、颜色幂、整体透明度、去除阴影
- **混色**：通知柔光玻璃混色、控制中心磁贴及组件混色（颜色 + 不透明度），浅色 / 深色分组管理
- **分场景亮度**：通知与控制中心、锁屏、AOD、锁屏密码、悬浮通知、侧边音量条、负一屏、侧边栏（含视频 / 游戏场景），支持按浅色背景自动减亮
- **预设**：内置预设 + 自定义预设保存 / 应用 / 重命名 / 分享 / 导入（剪贴板、JSON 文件），跨作用域导入有明确提示

</details>

<details>
<summary><b>液态玻璃</b> · 长期 Beta 2</summary>

- **渲染参数**：折射高度、折射强度、深度效果、色散、饱和度、高光描边（颜色 / 强度 / 角度 / 衰减）
- **模糊与遮罩**：桌面与非桌面分别设置模糊度；通知中心、控制中心分层遮罩（浅色 / 深色）
- **触摸光晕**：强度、环境亮度、半径；可选实时动态描边（会提高功耗）
- **背景供给源**：首选 / 降级状态与降级链路可视化，便于定位性能问题
- 启用时逐项确认功耗上升、首帧卡顿与 Beta 反馈渠道，并自动套用推荐配置；与柔光玻璃互斥，切换后需重启对应作用域进程

</details>

<details>
<summary><b>通知 / 锁屏</b> · <code>com.android.systemui</code></summary>

- **通知条**：自定义圆角；通知 / 悬浮通知文本颜色（浅 / 深 / 跟随 / 反跟随 / 智能反色 / 跟随状态栏取色）；手电筒通知混色优化
- **动效**：悬浮通知弹出动画（缩放、位移、翻转、模糊渐显与独立退场，非线性 / 弹簧 / iOS 曲线）、通知显示消失动画、横滑消除联动回弹、按压倾斜反馈、音乐卡片氛围光效
- **通知行为**：长文本自动展开、禁止折叠为历史通知、禁止收纳为通知组、通知组堆叠（间距 / 层叠缩放）
- **背景**：全局背景模糊度、轻透磨砂取色、柔光玻璃混色、下拉缩放程度、头部渐变模糊
- **通知中心**：居中大时钟与自定义布局（时钟 / 日期大小、字重、位置、标题行元素、横屏、兼容模式、微调）、时钟与日期柔光玻璃（可细分应用范围）、日期格式自定义、堆叠通知起始线与渐进模糊
- **状态栏 / 手势线**：去除状态栏遮罩、横屏图标自动反色；手势线隐藏与桌面自动隐藏、宽高、材质、拖拽回弹
- **锁屏**：快捷按钮背景（柔光 / 液态 / 纯模糊）与长按直达、手电筒快速点亮、图标颜色；显示全部通知、退出后保留通知、允许下沉；数字密码去模糊与玻璃按钮及布局；隐藏指纹图标
- **解锁动画**：时长、最大位移、收尾缓动、壁纸淡入淡出、压暗强度，盖板材质可选纯模糊 / 柔光 / 液态
- **灵动胶囊**：状态胶囊（通知计数、勿扰、充电环、拖拽回弹、按压光晕）与音乐胶囊（歌手、封面尺寸形状、播放键、缩放、自动收起媒体卡片），双胶囊支持堆叠 / 并排，AOD 下可隐藏
- **锁屏通知中心**：下拉缩放、盖板材质与边缘折射、背景来源（跟随壁纸 / 自定义，横竖屏分别设置）、一键清理、隐藏状态栏、可下滑隐藏全部、通知不下沉

</details>

<details>
<summary><b>控制中心</b> · <code>miui.systemui.plugin</code></summary>

- 柔光玻璃 / 液态玻璃材质替换控制中心面板
- **圆角**：面板、大磁贴、小磁贴、亮度音量条、媒体卡片、设备中心、二级面板、侧边音量条、定时横条
- **图标颜色**：自定义颜色开关；未启用模式（浅 / 深 / 跟随 / 反跟随）；深浅色系主次色、静音与勿扰配色；启用状态支持莫奈取色与逐项颜色
- **细音量条**：长度、窄条宽度、边距与收缩动画；按压开始 / 返回的响应与阻尼、最大停留时长；弹出与退回的缩放、位移、时长、阻尼与非线性指数；长按展开二级面板
- **自定义磁贴布局**：自由布局、横屏编辑按钮、融合文件夹、2×2 与条形磁贴圆角、一键恢复默认
- **拖拽回弹动画**：控制中心与通知清理按钮，可限定生效范围

</details>

<details>
<summary><b>其他</b></summary>

- **系统桌面** <code>com.miui.home</code>：Rust 桌面原生注入，支持最近任务（卡片圆角与大小、清理按钮、隐藏状态栏、首卡居中）、Dock、模糊压暗、全局动画时长与壁纸缩放、动画曲线自定义与预设、图标网格与边距、文件夹布局、小组件错位堆叠；需 LSPosed ≥ 2.20-7854 与 Zygisk Next ≥ 1.50，系统桌面 7751 ~ 0311 已验证
- **负一屏与侧边栏**：组件模糊优化、柔光玻璃与混色接入、液态玻璃
- **息屏与锁屏编辑**：解除景深避让限制、动态壁纸允许柔光玻璃时钟
- **壁纸 / 背屏**：动态壁纸循环播放与允许缩放动画；背屏左滑手势注入、自定义启动包名
- **系统设置**：模块入口、强制开启色彩风格高级模式
- **应用本体**：Compose + Miuix 双页界面与全局搜索、首次安装引导（系统 / 激活 / Root 检测）、一键重启作用域、配置备份（本地 JSON）、语言与弹窗样式、Hook 性能监控、对外 HyperLight SFG API

</details>

## 兼容性

| 项目 | 要求 |
| :--- | :--- |
| 系统 | **HyperOS 4**（本分支 1.2.x，自 1.2.0 起不再适配 HyperOS 3） |
| Android | **16+**（minSdk 36 / targetSdk 37，仅 arm64-v8a） |
| 框架 | 支持 libxposed **API 102** 的 LSPosed（系统桌面功能另需 Zygisk Next ≥ 1.50） |
| 前提 | 解锁 Bootloader + Root（Magisk / KernelSU），并保持系统「高级材质」开启 |
| 设备 | 仅手机；平板不适配且不接受相关反馈 |

> HyperOS 3 请使用最后适配版本 [1.1.7](https://github.com/KiminonawaResa/HyperLight/releases/tag/1.1.7)。系统桌面版本需在 **7751 ~ 0311** 区间，超出会提示可能存在功能失效。

## 安装

1. 解锁 Bootloader，并获取 Root
2. 安装支持 API 102 的 LSPosed（使用系统桌面功能还需 Zygisk Next ≥ 1.50）
3. 安装 [HyperLight APK](https://github.com/KiminonawaResa/HyperLight/releases/latest)
4. 在 LSPosed 中启用模块（本模块使用静态作用域，启用后会自动作用于下列进程；若框架要求手动勾选，请全部勾选）：

   - `com.miui.home` — 系统桌面（原生注入）
   - `com.android.systemui` — 通知 / 通知中心 / 锁屏 / 手势线
   - `miui.systemui.plugin` — 控制中心
   - `com.miui.aod` — 息屏与锁屏编辑
   - `com.miui.miwallpaper` — 壁纸
   - `com.miui.personalassistant` — 智能助理（负一屏）
   - `com.miui.securitycenter` — 安全中心侧边栏
   - `com.android.settings` — 系统设置入口
   - `com.xiaomi.subscreencenter` — 背屏
   - `system` — 系统框架（壁纸缩放幅度）

5. 重启设备或相关应用（首次启用建议整机重启，之后改配置只需重启对应作用域；安装后等待 3–5 秒再重启，让 LSPosed 刷新 APK 路径缓存）
6. 打开 HyperLight，按引导完成环境检测，并按需启用柔光玻璃 / 液态玻璃并调参

## 反馈

请通过 [Issues](https://github.com/KiminonawaResa/HyperLight/issues) 提交，并附上：

1. LSPosed 详细日志（设置 → 日志 → 详细日志）
2. 机型与系统版本（HyperOS 版本 + Android 版本；桌面问题请附系统桌面版本，液态玻璃问题请注明是否启用渲染）
3. 复现步骤与预期 / 实际行为
4. 相关截图

## 技术栈

- Kotlin · Java · C++17 · Jetpack Compose
- Xposed API 102 · libxposed · LSPosed 原生注入（`libhyperlight_desktop.so`）
- [MiuiX](https://github.com/miuix-kotlin-multiplatform/miuix) · Haze · Capsule

## 许可证

本项目仅供学习交流使用。

## 社区

| 角色 | 成员 | 贡献 |
| :--- | :--- | :--- |
| 主开发者 | 愛君の名は / KiminonawaResa | [GitHub](https://github.com/KiminonawaResa) · 模块开发与维护 |
| 项目贡献者 | Aymon | 提供液态玻璃渲染代码 |
| 项目贡献者 | CypressFjord | 提供 HyperOS Runtime Hook 能力 |

- Telegram 群组：[HyperLight](https://t.me/+8M40i3aiAEc0ZTg1)

## Star History

<p align="center">
  <a href="https://www.star-history.com/?repos=KiminonawaResa%2FHyperLight&amp;type=date&amp;legend=top-left">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=KiminonawaResa/HyperLight&amp;type=date&amp;theme=dark&amp;legend=top-left" />
      <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=KiminonawaResa/HyperLight&amp;type=date&amp;legend=top-left" />
      <img alt="HyperLight GitHub star history" src="https://api.star-history.com/chart?repos=KiminonawaResa/HyperLight&amp;type=date&amp;legend=top-left" />
    </picture>
  </a>
</p>

