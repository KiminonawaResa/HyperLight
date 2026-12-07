# HyperLight SFG API 文档（v1）

本文档面向第三方 LSPosed 模块开发者，说明如何通过 **HyperLight SFG API**（跨进程只读 API）实时获取 HyperLight 当前使用的**柔光玻璃（系统界面）**全部参数与状态，并以与 HyperLight 完全一致的偏移计算逻辑，零冲突、零性能损耗地应用到任意非 HyperLight 管控的 `View` 上。

---

## 1. 概览

HyperLight SFG API 是 HyperLight 对外提供的**唯一**柔光玻璃接入通道：调用方在任意进程内只读获取当前玻璃参数，并按与 HyperLight 一致的偏移逻辑应用到自己的 `View` 上。

| 项目 | 说明 |
| --- | --- |
| 适用场景 | 需要精细控制场景亮度、动画、Doze 过渡、自绘 Shader，或跨进程（AOD / 设置 / 独立 App）使用柔光玻璃的模块 |
| 进程限制 | **任意进程**（支持 Direct Boot 开机未解锁阶段） |
| 参数透明度 | 完整获取 53 项预设参数、42 槽偏移、`slot_mask`、统一基参、开关状态 |
| 防冲突机制 | 给 View 打标记 `setTag(0x484C5347, true)`，HyperLight 1ns 早退放行 |
| 材质互斥 | 如实提供 `soft_glass_enabled` 与 `liquid_glass_enabled` 状态，**由调用方自主决定**是否应用 |

> **关键设计**：HyperLight SFG API 提供方运行在独立轻量级 `:api` 进程（`directBootAware="true"`），只读取原子快照文件，不拉起 HyperLight 主进程、不触发性能统计初始化；配置变更时通过 `ContentObserver` 推送通知，热路径**零 IPC、零锁、零分配**。

---

## 2. 快速接入（3 步集成）

将第 6 节的参考客户端 [`HyperLightSoftGlassClient.java`](./HyperLightSoftGlassClient.java) 复制到你的模块工程中（无任何第三方依赖），仅需以下 3 步：

### Kotlin 示例

```kotlin
// 1. 模块/进程初始化时启动一次（推荐传入模块包名、名称与版本，便于在 HyperLight SFG API 状态页展示）
//    若不传身份信息，也可使用两参构造 HyperLightSoftGlassClient(context) { ... }，HyperLight 会自动记录调用方宿主包名
val hlClient = HyperLightSoftGlassClient(
    context,
    BuildConfig.APPLICATION_ID,
    "MyModule",
    BuildConfig.VERSION_NAME
) { snapshot ->
    // 用户在 HyperLight 内拖动滑杆、切换预设或开关时自动回调（主线程）
    myGlassViews.forEach { applyMyGlass(it) }
}
hlClient.start()

// 2. 创建你自己的 View 时打上防冲突标记（仅一次，确保 HyperLight 不再改写该 View 的参数）
HyperLightSoftGlassClient.markExternalManaged(myView)

// 3. 计算并应用与 HyperLight 100% 一致的柔光玻璃参数
fun applyMyGlass(view: View) {
    val snap = hlClient.snapshot
    // 调用方自主决定：例如仅在柔光开启时应用，或兼容液态玻璃场景自行判断
    if (!snap.softGlassEnabled) return

    // 3.1 计算 42 槽参数（传 null 自动采用 HL 统一基参；若你有系统原参数可传入并设 followUnifyBase = true）
    val tuned = hlClient.tuneGlassParams(
        original = null,
        scene = HyperLightSoftGlassClient.Scene.LOCKSCREEN,
        tint = HyperLightSoftGlassClient.Tint.NOTIFICATION,
        dozeAmount = currentDozeAmount,       // 0f..1f，非锁屏传 0f
        isLightBackground = isLightWallpaper, // 仅用于浅色自适应压暗场景
        followUnifyBase = true
    )

    // 3.2 计算模糊半径
    val blurPair = hlClient.tuneGlassBlurRadius(36, 500)
    val bgBlur = hlClient.tuneBackgroundBlurRadius(100)

    // 3.3 校验哈希去重，避免重复触发 RenderNode JNI 与 Log.d
    if (!HyperLightSoftGlassClient.shouldApplyGlass(view, tuned)) return

    // 3.4 下发系统渲染属性
    HyperLightSoftGlassClient.applySystemGlass(
        view = view,
        glassParams = tuned,
        smallBlurRadius = blurPair[0],
        bigBlurRadius = blurPair[1],
        backgroundBlurRadius = bgBlur
    )
}
```

### Android 11+ 包可见性说明

- 在 **SystemUI / AOD / 负一屏 / 安全中心 / 设置** 等系统特权进程中，可直接访问 `com.kiminonawa.HyperLight.provider.softglass`，无需任何额外配置。
- 若在**模块自身 App 或普通第三方 App 进程**内调用，请在你的 `AndroidManifest.xml` 中添加：

```xml
<queries>
    <package android:name="com.kiminonawa.HyperLight" />
</queries>
```

---

## 3. 跨进程协议规范（ContentProvider v1）

### 3.1 基础端点

| 项目 | 值 |
| --- | --- |
| Authority | `com.kiminonawa.HyperLight.provider.softglass` |
| Call URI | `content://com.kiminonawa.HyperLight.provider.softglass` |
| 变更通知 URI | `content://com.kiminonawa.HyperLight.provider.softglass/snapshot` |
| 权限要求 | 无（只读公开柔光玻璃视觉参数，已启用 `android:exported="true"` 与 `android:directBootAware="true"`） |
| 调用方式 | `context.getContentResolver().call(URI, method, null, extras)` |

### 3.2 支持的方法

| Method | 请求 `extras` | 返回 `Bundle` 说明 |
| --- | --- | --- |
| `"get_snapshot"` | 可选 `include_json (boolean)`，默认 `false`；可选身份字段 `client_package` / `client_name` / `client_version` / `client_process` (`String`) | 返回完整状态、`slot_offsets`、`unified_base_params`、`scene_brightness`、Tint、`raw_params`；若 `include_json=true` 额外包含 `preset_json` |
| `"get_revision"` | 可选身份字段 `client_package` / `client_name` / `client_version` / `client_process` (`String`) | 超轻量探针，仅返回 `api_version`、`revision`、`hl_version_code`、`soft_glass_enabled`、`liquid_glass_enabled` |
| `"unregister_client"` | 可选身份字段 `client_package` / `client_process` (`String`) | 可选方法：在模块退出/停用时通知 HyperLight 将当前客户端标记为未活跃（`HyperLightSoftGlassClient.stop()` 会自动调用） |

> `extras` 中的身份字段均完全可选：不传时 HyperLight 会自动通过 Binder `getCallingPackage()` 记录宿主包名；当模块运行在 `com.android.systemui` 等宿主进程内时，传入模块自身的 `client_package` 与 `client_name` 可让用户在 HyperLight 的 **HyperLight SFG API** 页面中直观看到你的模块名称。
> `query()` / `insert()` / `update()` / `delete()` 均返回 `null` / `0`，严禁使用。

### 3.3 返回 `Bundle` 字段规范

#### 顶层字段

| Key | 类型 | 默认值 | 取值范围 | 作用说明与数值语义 |
| --- | --- | --- | --- | --- |
| `api_version` | `int` | `1` | `>= 1` | 协议版本号，当前固定为 `1` |
| `revision` | `long` | `0L` | `>= 0L` | 单调递增修订号（仅当参数或状态实际变化时递增，用于快速判重；Direct Boot 默认快照为 `0L`） |
| `hl_version_code` | `int` | 当前版本码 | `> 0` | HyperLight 当前 `BuildConfig.VERSION_CODE` |
| `soft_glass_enabled` | `boolean` | `false` | `true / false` | 柔光玻璃总开关（`enable_soft_glass_material`），表示用户是否启用自定义柔光玻璃材质 |
| `liquid_glass_enabled` | `boolean` | `false` | `true / false` | 液态玻璃总开关（`enable_real_liquid_glass`），**仅供调用方参考决策**，客户端不会自动拦截柔光计算 |
| `force_under_theme` | `boolean` | `false` | `true / false` | 第三方主题下强制启用柔光玻璃（`force_soft_glass_under_theme`） |
| `unify_enabled` | `boolean` | `false` | `true / false` | 统一全局柔光玻璃效果开关（`notification_glass_unify_enabled`）；为 `true` 时各场景对齐统一基参并附加场景补偿 |
| `current_preset_id` | `String` | `""` | 字符串 | 当前应用的预设 ID（如 `built_in_official`、`built_in_balanced`、`custom_<ts>_<idx>`，未选中或手动修改后可能为空串） |
| `material_active` | `boolean` | `false` | `true / false` | 32 槽偏移、6 个主要场景亮度（`lockscreen`/`aod`/`pin_key`/`heads_up`/`volume`/`side_pa`）或 `glass_blur_percent != 100` 是否存在非默认值，可用于 O(1) 快路径 |
| `slot_mask` | `long` | `0x0000001FFFFFC4FFL` | 64 位掩码（低 42 位有效） | 42 位位掩码；第 `i` 位为 `1` 表示 `slot_offsets[i]` 有效并参与偏移计算 |
| `slot_offsets` | `float[42]` | 全 `0f` | 单槽通常 `-50f..50f` | 预排布好的 42 槽滑杆偏移数组，按 `slot_mask` 遍历应用；具体语义见 3.4 |
| `unified_base_params` | `float[42]` | 系统统一基参 | 42 槽浮点数组 | HyperLight 权威统一基参（与系统 `notification_glass_params_normal` / `MiBackgroundStyle.defaultBionicsParams` 逐位一致） |
| `glass_blur_percent` | `int` | `100` | `0..200`（单位 `%`） | 玻璃模糊半径缩放百分比（对应 `soft_glass_global_blur_radius`）；`0` 关闭玻璃模糊（返回 `0`）、`100` 保持系统原值、`200` 双倍模糊 |
| `background_blur_percent` | `int` | `100` | UI `0..200`（单位 `%`） | 全局背景模糊半径缩放百分比（对应 `global_blur_radius`）；`0` 无背景模糊、`100` 原值、`200` 双倍 |
| `shade_blend_bionics_color` | `int` | `0xFF0D8000` | 32 位 ARGB 颜色 | 通知面板底色混合色（对应 `shade_blend_bionics_color`）；`0xAARRGGBB` 格式，Alpha 决定叠加浓度 |
| `scene_brightness` | `Bundle` | — | 子 Bundle | 各场景背景亮度及补偿常量（见下表） |
| `tint_notification` | `Bundle` | — | 子 Bundle | 通知柔光玻璃混色配置（见下表） |
| `tint_cc_off` | `Bundle` | — | 子 Bundle | 控制中心磁贴关态及组件混色配置（见下表） |
| `raw_params` | `Bundle` | — | 子 Bundle | 预设导入/导出同源的**全部 53 个原始键值对**（键名、类型、默认值、范围与语义见 3.5） |
| `preset_json` | `String` | 仅按需返回 | JSON 字符串 | 仅当请求 `include_json=true` 时返回，与剪切板导出格式完全一致 |

#### `scene_brightness` 子 Bundle

所有场景亮度参数均直接写入最终 42 槽数组的 `tuned[34]`（`bgColorBrightness`），采用**加性亮度偏移**语义：`0f` 表示系统默认亮度基准，**正值变亮、负值变暗**，典型有效区间在 `-1.5f..1.5f` 左右（UI 允许调节范围为 `-50f..50f`）。

| Key | 类型 | 默认值 | UI / 取值范围 | 作用说明与数值语义 |
| --- | --- | --- | --- | --- |
| `default` | `float` | `0f` | `-50f..50f` | 全局默认背景亮度（通知中心、控制中心等常规场景），等价于 `slot_offsets[34]` |
| `lockscreen` | `float` | `0f` | `-50f..50f` | 锁屏状态下的玻璃背景亮度；`unify_enabled=true` 时额外叠加 `offset_lockscreen`（`+0.48f`） |
| `aod` | `float` | `0f` | `-50f..50f` | 全屏 AOD 息屏显示下的背景亮度；进入/退出 AOD 时与 `lockscreen` 按 `dozeAmount` 线性插值 |
| `pin_key` | `float` | `0f` | `-50f..50f` | 锁屏数字密码按键亮度；为 `0f` 时在常规 `tuned[34]` 基础上叠加 `+1.0f`，非 `0f` 时直接取该值并随 `unify_enabled` 叠加 `+0.48f` |
| `heads_up` | `float` | `0f` | `-50f..50f` | 悬浮通知横幅亮度；应用时固定叠加 `offset_heads_up`（`+0.2f`） |
| `volume` | `float` | `0f` | `-50f..50f` | 侧边音量条亮度；应用时固定叠加 `offset_volume`（`+0.3f`） |
| `app_vault` | `float` | `0f` | `-50f..50f` | 负一屏卡片柔光背景亮度；`unify_enabled=true` 时额外叠加 `offset_side_panel`（`+0.6f`） |
| `sidebar` | `float` | `0f` | `-50f..50f` | 侧边栏（智能工具箱通用场景）亮度；`unify_enabled=true` 时叠加 `+0.6f` |
| `sidebar_video` | `float` | `0f` | `-50f..50f` | 侧边栏 · 视频工具箱亮度；`unify_enabled=true` 时叠加 `+0.6f` |
| `sidebar_game` | `float` | `-0.5f` | `-50f..50f` | 侧边栏 · 游戏工具箱亮度（默认压暗 `-0.5f` 以适配游戏高对比画面）；`unify_enabled=true` 时叠加 `+0.6f` |
| `auto_enabled` | `boolean` | `false` | `true / false` | 浅色背景自适应压暗开关；开启且目标处于浅色背景时从 `tuned[34]` 扣除 `auto_darken` |
| `auto_darken` | `float` | `0.3f` | `0f..2f` | 浅色背景减亮值；`0f` 不减亮，`0.3f` 温和压暗，`2f` 强力压暗，从 `tuned[34]` 中直接减去 |
| `offset_lockscreen` | `float` | `0.48f` | 只读常量 | `unify_enabled=true` 时锁屏 / AOD / 密码键的统一亮度补偿常量 |
| `offset_heads_up` | `float` | `0.2f` | 只读常量 | 悬浮通知场景亮度补偿常量 |
| `offset_volume` | `float` | `0.3f` | 只读常量 | 音量条场景亮度补偿常量 |
| `offset_side_panel` | `float` | `0.6f` | 只读常量 | `unify_enabled=true` 时负一屏 / 侧边栏的统一亮度补偿常量 |
| `offset_pin_key_fallback` | `float` | `1.0f` | 只读常量 | `pin_key == 0f` 时的相对默认提亮增量常量 |

#### `tint_notification` / `tint_cc_off` 子 Bundle

| Key | 类型 | 默认值 | 取值范围 | 作用说明与数值语义 |
| --- | --- | --- | --- | --- |
| `enabled` | `boolean` | `false` | `true / false` | 自定义混色开关；为 `false` 时完全不混色 |
| `color` | `int` | `0xFFFFFFFF` | 32 位 ARGB（`0xAARRGGBB`） | 目标混色颜色；其中 RGB 分量用于混合玻璃内部着色 `[11..13]` 与背景混色数组，背景混色 Alpha 向 `255` 混合 |
| `strength` | `float` | `0f` | `0f..1f` | 混色不透明度（混合强度）；`0f` 无混色、`1f` 完全替换为目标色，仅在 `enabled && strength > 0f` 时生效 |

### 3.4 42 槽位映射、`slot_mask` 与数值语义详解

`slot_mask = 0x0000001FFFFFC4FFL`（置位 32 个有效位）。未来若 HyperLight 开放更多未启用槽位，只需置位对应 bit 并写入 `slot_offsets[i]`，调用方按 `slot_mask` 循环即可自动前向兼容。

#### 两种偏移数值语义模型

HyperLight 对 42 槽参数统一执行 `applyParam(base[i], slotOffsets[i])`：
- **非零基参（乘性缩放）**：`tuned[i] = base[i] * (1f + slider / 10f)`
  - `slider = 0f` → 保持原值（`1.0×`）；`+10f` → `2.0×`；`+50f` → `6.0×`；`-10f` → 归零（`0.0×`）；`< -10f` → 符号反转（如 `-20f` → `-1.0×`）。
  - **负基参注意事项**：槽 `[6] brightness = -0.02`、`[25] dir_x = -0.4`、`[27] dir_z = -0.8` 的统一基参为负数；增大正滑杆会按乘性公式向**更负**的方向放大，`-10f` 使其归零，`< -10f` 使其转为正值。
- **零基参（直接赋值）**：当 `base[i] == 0f` 时，`tuned[i] = slider`（直赋模式）。在统一基参下，`[3] luminanceValue3`、`[34] bgColorBrightness`、`[35] burn`、`[36] unShade` 的基参均为 `0.0`，因此滑杆值即最终渲染值。

#### 0..41 槽位全量对照表

> 下表所有 32 个开放滑杆在 HyperLight UI 中的默认值为 `0f`，滑杆可调范围均为 `-50f..50f`。

| 槽位 | 掩码 | 系统字段 | UI 名称 | 对应配置键 | 统一基参 | 滑杆默认 / 范围 | 作用说明与数值语义 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `0` | `1` | `luminanceValue0` | 柔光曲线 1 | `soft_glass_global_luminance_value_0` | `0.67` | `0f` (`-50..50`) | 三次亮度映射曲线 `((v0·L+v1)·L+v2)·L+v3` 的三次项系数（`v0`），影响高光端响应斜率 |
| `1` | `1` | `luminanceValue1` | 柔光曲线 2 | `soft_glass_global_luminance_value_1` | `0.16` | `0f` (`-50..50`) | 三次亮度映射曲线的二次项系数（`v1`），影响中高亮过渡曲率 |
| `2` | `1` | `luminanceValue2` | 柔光曲线 3 | `soft_glass_global_luminance_value_2` | `0.09` | `0f` (`-50..50`) | 三次亮度映射曲线的一次项系数（`v2`），主导中灰亮度增益 |
| `3` | `1` | `luminanceValue3` | 柔光曲线 4 | `soft_glass_global_luminance_value_3` | `0.0` | `0f` (`-50..50`) | 三次亮度映射曲线的常数偏置（`v3`）；基参为 `0`，**直赋语义**，直接抬升或压低暗部基底亮度 |
| `4` | `1` | `luminanceAmount` | 柔光强度 | `soft_glass_global_luminance` | `0.24` | `0f` (`-50..50`) | 亮度曲线混合权重；`0` 关闭曲线映射，`1` 为满额混合（Shader 内 `mix(rgb, mappedRgb, amount)`） |
| `5` | `1` | `saturation` | 饱和度 | `soft_glass_global_saturation` | `1.4` | `0f` (`-50..50`) | 玻璃前景折射/反射层的色彩饱和度；`0` 变灰度，`1` 原色，`>1` 增强饱和 |
| `6` | `1` | `brightness` | 亮度 | `soft_glass_global_brightness` | `-0.02` | `0f` (`-50..50`) | 前景采样加性亮度偏置；统一基参为负值 `-0.02`（微压暗），正滑杆向更负放大，`-10` 归零，`< -10` 转正提亮 |
| `7` | `1` | `darker` | 压暗 | `soft_glass_global_darker` | `0.30` | `0f` (`-50..50`) | 高亮背景向深灰紫底色 `(0.07874, 0.02848, 0.09278)` 的压暗混合强度；`-10` 取消压暗，增大增强暗化 |
| `8` | `0` | `darkerRange0` | — | 保留未开放 | `0.6` | — | 高亮压暗起始亮度阈值（`smoothstep` 下界），当前固定系统原值 |
| `9` | `0` | `darkerRange1` | — | 保留未开放 | `1.0` | — | 高亮压暗满额亮度阈值（`smoothstep` 上界），当前固定系统原值 |
| `10` | `1` | `innerBottom` | 内部底部 | `soft_glass_global_inner_bottom` | `0.03` | `0f` (`-50..50`) | 玻璃内部从上到下的二次渐变泛白内高光强度（`vUv.y² * innerBottom`） |
| `11` | `0` | `innerColorR` | — | 由 Tint 混色控制 | `1.0` | — | 玻璃内部着色目标色 Red 通道（归一化 `0..1`），未启用 Tint 时为 `1.0` |
| `12` | `0` | `innerColorG` | — | 由 Tint 混色控制 | `1.0` | — | 玻璃内部着色目标色 Green 通道（归一化 `0..1`），未启用 Tint 时为 `1.0` |
| `13` | `0` | `innerColorB` | — | 由 Tint 混色控制 | `1.0` | — | 玻璃内部着色目标色 Blue 通道（归一化 `0..1`），未启用 Tint 时为 `1.0` |
| `14` | `1` | `alpha` | 透明度 | `soft_glass_global_alpha` | `0.10` | `0f` (`-50..50`) | 玻璃底色向 `uGlassColor`（`[11..13]`）的混合覆盖比例；值越大底色越实/越接近纯色，`-10` 归零 |
| `15` | `1` | `innerColorWhite` | 内部白色 | `soft_glass_global_inner_color_white` | `0.2` | `0f` (`-50..50`) | 背景模糊采样向纯白 `(1,1,1)` 漂白的混合权重；开启 Tint 时按 `strength` 向 `0` 混合 |
| `16` | `1` | `innerColorMix` | 内部混色 | `soft_glass_global_inner_color_mix` | `0.3` | `0f` (`-50..50`) | 前景材质与背景着色 `glassColorRatio` 的插值混合比；开启 Tint 时按 `strength` 向 `1` 混合 |
| `17` | `1` | `colorPow` | 颜色幂 | `soft_glass_global_color_pow` | `1.0` | `0f` (`-50..50`) | 输出颜色的幂次 Gamma 曲线（`pow(color, colorPow)`）；`1.0` 线性，`>1` 暗部更深对比增强，`<1` 整体提亮柔化 |
| `18` | `1` | `overallAlpha` | 整体透明度 | `soft_glass_global_overall_alpha` | `1.0` | `0f` (`-50..50`) | 整块玻璃最终输出的总 Alpha 乘数；`0` 完全透明隐藏，`1` 正常满显 |
| `19` | `1` | `shapeEdgePx` | 形状边缘宽度 | `soft_glass_global_shape_edge_px` | `72.0` | `0f` (`-50..50`) | 玻璃曲面边缘过渡带宽度（像素）；决定折射/反光边缘向内的延伸宽度，Shader 下限 `0.5px` |
| `20` | `1` | `shapeEdgePow` | 形状边缘幂 | `soft_glass_global_shape_edge_pow` | `3.8` | `0f` (`-50..50`) | 边缘 SDF 法线曲率曲线指数；越大边缘越陡峭锐利，越小越圆润平缓，Shader 下限 `0.05` |
| `21` | `1` | `shapeThicknessPx` | 边缘厚度 | `soft_glass_global_edge_thickness` | `80.0` | `0f` (`-50..50`) | 光学玻璃折射偏移厚度（像素）；越大边缘折射与色散形变越厚重 |
| `22` | `1` | `shapeReflectOffsetPx` | 形状反射偏移 | `soft_glass_global_shape_reflect_offset` | `800.0` | `0f` (`-50..50`) | 边缘镜面反射采样偏移距离（像素）；控制边缘倒影截取背景的跨度 |
| `23` | `1` | `reflectionLighten` | 反射亮化 | `soft_glass_global_reflection_lighten` | `1.2` | `0f` (`-50..50`) | 边缘反射光叠加提亮增益（`addLight` 强度系数）；增大使边缘反光更晶莹 |
| `24` | `1` | `reflectionStrength` | 反射强度 | `soft_glass_global_reflection` | `1.0` | `0f` (`-50..50`) | 边缘镜面反射与折射的混合权重；`-10` 归零取消反射，增大提升镜面反射占比 |
| `25` | `1` | `dirLightDirX` | 方向光 X | `soft_glass_global_dir_x` | `-0.4` | `0f` (`-50..50`) | 主方向光向量 X 分量；统一基参为负（偏左），正滑杆向更负方向放大，`-10` 归零 |
| `26` | `1` | `dirLightDirY` | 方向光 Y | `soft_glass_global_dir_y` | `0.6` | `0f` (`-50..50`) | 主方向光向量 Y 分量（正值偏上/下侧受光），配合 X/Z 决定边缘高光方位 |
| `27` | `1` | `dirLightDirZ` | 方向光 Z | `soft_glass_global_dir_z` | `-0.8` | `0f` (`-50..50`) | 主方向光向量 Z 分量（屏幕法线深度方向）；统一基参为负，正滑杆向更负方向放大 |
| `28` | `1` | `dirLightIntensity` | 方向光强度 | `soft_glass_global_directional_light` | `1.4` | `0f` (`-50..50`) | 迎光侧边缘高光强度；`-10` 归零关闭主高光，增大增强边缘高光亮度 |
| `29` | `1` | `dirLightOppositeIntensity` | 方向光反向强度 | `soft_glass_global_dir_opposite` | `0.7` | `0f` (`-50..50`) | 对角背光侧辅助高光强度（光源向量取反 `(-x,-y,z)`）；控制双边对角扫光感 |
| `30` | `1` | `dirLightAngleRange` | 方向光角度范围 | `soft_glass_global_dir_angle_range` | `0.8` | `0f` (`-50..50`) | 方向光覆盖角度系数（Shader 内乘以 `π` 为弧度）；越大高光沿边缘铺展越宽 |
| `31` | `1` | `dirLightEdgePow` | 方向光边缘幂 | `soft_glass_global_dir_edge_pow` | `1.15` | `0f` (`-50..50`) | 方向光沿曲面法线向内的衰减锐度（对应倒数次幂 `1/edgePow`） |
| `32` | `1` | `refractIOR` | 折射 | `soft_glass_global_refraction` | `4.0` | `0f` (`-50..50`) | 玻璃介质折射率（IOR）；`1.0` 无折射弯曲，越大边缘透镜拉伸与扭曲越明显 |
| `33` | `1` | `bgColorSaturation` | 背景饱和度 | `soft_glass_global_bg_saturation` | `2.0` | `0f` (`-50..50`) | 透底模糊背景采样层的色彩饱和度；`0` 变灰度底色，`1` 原色，`2` 鲜艳透底 |
| `34` | `1` | `bgColorBrightness` | 背景亮度 | `soft_glass_global_bg_brightness` | `0.0` | `0f` (`-50..50`) | 透底模糊背景的**加性**亮度偏置；基参为 `0` 走直赋语义，正值提亮背景、负值压暗背景，且会被场景亮度规则覆写 |
| `35` | `1` | `burn` | 烧灼 | `soft_glass_global_burn` | `0.0` | `0f` (`-50..50`) | 背景亮部过曝曲线指数；基参为 `0` 走直赋语义，Shader 内按 `max(burn, 0.5)` 生效，增大增强高光烧灼对比 |
| `36` | `1` | `unShade` | 去除阴影 | `soft_glass_global_unshade` | `0.0` | `0f` (`-50..50`) | 退化为纯色平滑填充的混合比例；`0` 保留完整光学折射/高光阴影，`0..1` 线性淡化，`>=1` 直接输出纯底色无光影 |
| `37` | `0` | `pressLightCenterFall` | — | 保留未开放 | `0.0` | — | 按压光效中心衰减，系统默认 `0.0` |
| `38` | `0` | `pressLightCenterStrength` | — | 保留未开放 | `0.0` | — | 按压光效中心强度，系统默认 `0.0` |
| `39` | `0` | `pressLightCenterPeak` | — | 保留未开放 | `0.0` | — | 按压光效中心峰值，系统默认 `0.0` |
| `40` | `0` | `pressLightRingStrength0` | — | 保留未开放 | `0.0` | — | 按压光环外圈强度 0，系统默认 `0.0` |
| `41` | `0` | `pressLightRingStrength1` | — | 保留未开放 | `0.0` | — | 按压光环外圈强度 1，系统默认 `0.0` |

### 3.5 `raw_params` 全部 53 键全量参数字典

`raw_params` 子 Bundle 与预设导入/导出完全 1:1 对应，包含全部 **53 个键**（另有 3 个顶层控制开关通过顶层 Bundle 字段暴露）。

#### A. 顶层控制开关（位于顶层 Bundle，不计入 53 项预设参数）

| 顶层 Bundle Key | 对应内部配置键 | 类型 | 默认值 | 作用说明 |
| --- | --- | --- | --- | --- |
| `soft_glass_enabled` | `enable_soft_glass_material` | `boolean` | `false` | 启用自定义柔光玻璃材质总开关 |
| `liquid_glass_enabled` | `enable_real_liquid_glass` | `boolean` | `false` | 液态玻璃材质总开关（供调用方参考，API 不做强制互斥屏蔽） |
| `force_under_theme` | `force_soft_glass_under_theme` | `boolean` | `false` | 第三方主题下仍允许控制中心/通知中心使用柔光玻璃 |

#### B. 模糊与全局底色（3 键）

| `raw_params` Key | UI 名称 | 类型 | 默认值 | UI / 取值范围 | 作用说明与数值语义 |
| --- | --- | --- | --- | --- | --- |
| `soft_glass_global_blur_radius` | 模糊半径 | `int` | `100` | `0..200`（%） | `setMiGlassBlurRadius(small, big)` 的缩放百分比；`0` 关闭、`100` 系统原值、`200` 双倍 |
| `global_blur_radius` | 全局背景模糊度 | `int` | `100` | `0..200`（%） | `setMiBackgroundBlurRadius(r)` 的缩放百分比；`0` 无模糊、`100` 原值、`200` 双倍 |
| `shade_blend_bionics_color` | 通知面板背景混色（柔光玻璃模式） | `long` | `0xFF0D8000L` | 32 位 ARGB (`0x00000000..0xFFFFFFFF`) | 通知面板背景混合色（`shade_blend_colors_bionics` 次色）；Alpha 决定混色浓度 |

#### C. 42 槽基础与高级滑杆（32 键，默认值均为 `0f`，UI 范围均为 `-50f..50f`）

> 数值语义遵循 3.4「乘性缩放（非零基参）/ 直接赋值（零基参）」规则。

| `raw_params` Key | UI 名称 | 对应槽位 | 统一基参 | 作用简述 |
| --- | --- | --- | --- | --- |
| `soft_glass_global_luminance` | 柔光强度 | `[4]` | `0.24` | 亮度曲线映射混合权重 |
| `soft_glass_global_saturation` | 饱和度 | `[5]` | `1.4` | 玻璃前景色彩饱和度 |
| `soft_glass_global_brightness` | 亮度 | `[6]` | `-0.02` | 玻璃前景加性亮度（负基参） |
| `soft_glass_global_darker` | 压暗 | `[7]` | `0.30` | 高亮背景压暗强度 |
| `soft_glass_global_alpha` | 透明度 | `[14]` | `0.10` | 底色向内部着色混合比 |
| `soft_glass_global_burn` | 烧灼 | `[35]` | `0.0`（直赋） | 背景亮部过曝对比曲线 |
| `soft_glass_global_refraction` | 折射 | `[32]` | `4.0` | 介质折射率（IOR） |
| `soft_glass_global_edge_thickness` | 边缘厚度 | `[21]` | `80.0` | 折射边缘偏移厚度（px） |
| `soft_glass_global_reflection` | 反射强度 | `[24]` | `1.0` | 边缘镜面反射占比 |
| `soft_glass_global_directional_light` | 方向光强度 | `[28]` | `1.4` | 迎光侧边缘高光强度 |
| `soft_glass_global_bg_saturation` | 背景饱和度 | `[33]` | `2.0` | 透底模糊背景饱和度 |
| `soft_glass_global_bg_brightness` | 背景亮度（通知，控制中心） | `[34]` | `0.0`（直赋） | 透底模糊背景亮度偏移 |
| `soft_glass_global_luminance_value_0` | 柔光曲线 1 | `[0]` | `0.67` | 亮度三次曲线 `x³` 项系数 |
| `soft_glass_global_luminance_value_1` | 柔光曲线 2 | `[1]` | `0.16` | 亮度三次曲线 `x²` 项系数 |
| `soft_glass_global_luminance_value_2` | 柔光曲线 3 | `[2]` | `0.09` | 亮度三次曲线 `x` 项系数 |
| `soft_glass_global_luminance_value_3` | 柔光曲线 4 | `[3]` | `0.0`（直赋） | 亮度三次曲线常数偏置 |
| `soft_glass_global_shape_edge_px` | 形状边缘宽度 | `[19]` | `72.0` | 边缘曲面过渡带宽度（px） |
| `soft_glass_global_shape_edge_pow` | 形状边缘幂 | `[20]` | `3.8` | 边缘法线曲率陡峭指数 |
| `soft_glass_global_shape_reflect_offset` | 形状反射偏移 | `[22]` | `800.0` | 边缘倒影采样距离（px） |
| `soft_glass_global_reflection_lighten` | 反射亮化 | `[23]` | `1.2` | 边缘反射提亮增益 |
| `soft_glass_global_dir_x` | 方向光 X | `[25]` | `-0.4` | 方向光向量 X（负基参） |
| `soft_glass_global_dir_y` | 方向光 Y | `[26]` | `0.6` | 方向光向量 Y |
| `soft_glass_global_dir_z` | 方向光 Z | `[27]` | `-0.8` | 方向光向量 Z（负基参） |
| `soft_glass_global_dir_opposite` | 方向光反向强度 | `[29]` | `0.7` | 对角背光侧辅助高光强度 |
| `soft_glass_global_dir_angle_range` | 方向光角度范围 | `[30]` | `0.8` | 方向光高光张角（× `π` 弧度） |
| `soft_glass_global_dir_edge_pow` | 方向光边缘幂 | `[31]` | `1.15` | 高光向内衰减锐度 |
| `soft_glass_global_inner_bottom` | 内部底部 | `[10]` | `0.03` | 底部渐变泛白内高光 |
| `soft_glass_global_inner_color_white` | 内部白色 | `[15]` | `0.2` | 背景采样漂白权重 |
| `soft_glass_global_inner_color_mix` | 内部混色 | `[16]` | `0.3` | 主体与背景着色混合比 |
| `soft_glass_global_color_pow` | 颜色幂 | `[17]` | `1.0` | 输出 Gamma 对比度幂次 |
| `soft_glass_global_overall_alpha` | 整体透明度 | `[18]` | `1.0` | 整块玻璃总 Alpha 乘数 |
| `soft_glass_global_unshade` | 去除阴影 | `[36]` | `0.0`（直赋） | 光影减弱/退化为纯色比例 |

#### D. 9 场景专属背景亮度（9 键，UI 范围均为 `-50f..50f`，全部为 `float`）

| `raw_params` Key | UI 名称 | 默认值 | 作用说明与数值语义 |
| --- | --- | --- | --- |
| `soft_glass_global_bg_brightness_lockscreen` | 背景亮度（锁屏） | `0f` | 锁屏场景背景亮度；`unify` 开启时 `+0.48f` |
| `soft_glass_global_bg_brightness_aod` | 背景亮度（AOD 息屏） | `0f` | 全屏 AOD 场景背景亮度；锁屏↔AOD 按 `dozeAmount` 插值 |
| `soft_glass_global_bg_brightness_pin_key` | 背景亮度（锁屏密码按钮） | `0f` | 密码按键背景亮度；`0f` 时走常规亮度 `+1.0f`，非 `0f` 时直取并随 `unify` `+0.48f` |
| `soft_glass_global_bg_brightness_heads_up` | 背景亮度（悬浮通知） | `0f` | 悬浮通知背景亮度；应用时固定 `+0.2f` |
| `soft_glass_global_bg_brightness_volume` | 背景亮度（侧边音量条） | `0f` | 侧边音量条背景亮度；应用时固定 `+0.3f` |
| `soft_glass_global_bg_brightness_side_pa` | 背景亮度（负一屏） | `0f` | 负一屏卡片背景亮度；`unify` 开启时 `+0.6f` |
| `soft_glass_global_bg_brightness_sidebar` | 背景亮度（侧边栏） | `0f` | 侧边栏通用场景背景亮度；`unify` 开启时 `+0.6f` |
| `soft_glass_global_bg_brightness_sidebar_video` | 背景亮度（侧边栏 · 视频场景） | `0f` | 侧边栏视频工具箱背景亮度；`unify` 开启时 `+0.6f` |
| `soft_glass_global_bg_brightness_sidebar_game` | 背景亮度（侧边栏 · 游戏场景） | `-0.5f` | 侧边栏游戏工具箱背景亮度（默认压暗）；`unify` 开启时 `+0.6f` |

#### E. 统一效果、场景自适应与混色（9 键）

| `raw_params` Key | UI 名称 | 类型 | 默认值 | UI / 取值范围 | 作用说明与数值语义 |
| --- | --- | --- | --- | --- | --- |
| `notification_glass_unify_enabled` | 统一全局柔光玻璃效果 | `boolean` | `false` | `true / false` | 统一各场景输入基参为 `unified_base_params` 并附加场景亮度补偿 |
| `soft_glass_scene_brightness_auto` | 启用场景自动变换 | `boolean` | `false` | `true / false` | 根据浅色背景状态自动降低背景亮度 |
| `soft_glass_scene_auto_darken` | 浅色背景减亮值 | `float` | `0.3f` | `0f..2f` | 浅色背景下从 `tuned[34]` 扣除的压暗量 |
| `soft_glass_notification_tint_enabled` | 通知 · 自定义混色 | `boolean` | `false` | `true / false` | 通知场景柔光玻璃混色开关 |
| `soft_glass_notification_tint_color` | 通知 · 混色颜色 | `long` | `0xFFFFFFFFL` | 32 位 ARGB | 通知混色目标色 |
| `soft_glass_notification_tint_strength` | 通知 · 混色不透明度 | `float` | `0f` | `0f..1f` | 通知混色强度（`0` 不混色，`1` 全覆盖） |
| `soft_glass_control_center_tint_off_enabled` | 控制中心 · 自定义混色 | `boolean` | `false` | `true / false` | 控制中心磁贴关态及组件混色开关 |
| `soft_glass_control_center_tint_off_color` | 控制中心 · 混色颜色 | `long` | `0xFFFFFFFFL` | 32 位 ARGB | 控制中心关态混色目标色 |
| `soft_glass_control_center_tint_off_strength` | 控制中心 · 混色不透明度 | `float` | `0f` | `0f..1f` | 控制中心关态混色强度（`0` 不混色，`1` 全覆盖） |

---

## 4. 偏移与应用算法规范（保证 100% 视觉一致）

要让非 HyperLight 管控的视图在应用同一套参数后与 HyperLight 管控视图效果完全一致，请严格按以下 4 步执行：

### 第 1 步：基参对齐
- 如果 `original == null`，或 `followUnifyBase && snapshot.unifyEnabled`，则以 `snapshot.unifiedBaseParams` 拷贝作为基础数组；否则拷贝 `original`。

### 第 2 步：42 槽位偏移（按 `slot_mask`）
对所有 `i ∈ [0, 41]` 且 `((slotMask >>> i) & 1L) != 0L`：
```java
tuned[i] = (base[i] == 0f) ? slotOffsets[i] : base[i] * (1f + slotOffsets[i] / 10f);
```

### 第 3 步：场景背景亮度覆写（`tuned[34]`）

| `Scene` | `tuned[34]` 计算公式 |
| --- | --- |
| `DEFAULT` / `NOTIFICATION` | `applyParam(base[34], sceneDefault)`；若 `autoEnabled && isLightBackground` 再减去 `autoDarken` |
| `LOCKSCREEN` | `bgBrightnessLockscreen + (unifyEnabled ? 0.48f : 0f)` |
| `AOD` | `bgBrightnessAod + (unifyEnabled ? 0.48f : 0f)` |
| `LOCKSCREEN`（带 `dozeAmount` 插值） | `lerp(bgBrightnessLockscreen, bgBrightnessAod, clamp01(dozeAmount)) + (unifyEnabled ? 0.48f : 0f)` |
| `PIN_KEY` | `bgBrightnessPinKey == 0f ? (tuned[34] + 1.0f) : (bgBrightnessPinKey + (unifyEnabled ? 0.48f : 0f))` |
| `HEADS_UP` | `bgBrightnessHeadsUp + 0.2f` |
| `VOLUME` | `bgBrightnessVolume + 0.3f`（若开启自适应且处于浅色背景，可减去 `autoDarken`） |
| `APP_VAULT` | `bgBrightnessSidePa + (unifyEnabled ? 0.6f : 0f)` |
| `SIDEBAR` | `bgBrightnessSidebar + (unifyEnabled ? 0.6f : 0f)` |
| `SIDEBAR_VIDEO` | `bgBrightnessSidebarVideo + (unifyEnabled ? 0.6f : 0f)` |
| `SIDEBAR_GAME` | `bgBrightnessSidebarGame + (unifyEnabled ? 0.6f : 0f)` |
| `RAW_GLOBAL` | 保留第 2 步结果不变，由调用方自行覆盖 `tuned[34]` |

### 第 4 步：取色（Tint）与模糊半径缩放

1. **取色叠加**（必须在第 2、3 步之后执行）：当对应 `Tint` 的 `enabled && strength > 0f` 时：
   ```java
   tuned[11] = mix(tuned[11], ((color >> 16) & 0xFF) / 255f, strength);
   tuned[12] = mix(tuned[12], ((color >> 8) & 0xFF) / 255f, strength);
   tuned[13] = mix(tuned[13], (color & 0xFF) / 255f, strength);
   tuned[16] = mix(tuned[16], 1f, strength);
   tuned[15] = mix(tuned[15], 0f, strength);
   ```
   若同时使用 `setMiBackgroundBlendColors(int[])`，对每个 ARGB 颜色同样按 `strength` 向 `color`（Alpha 向 `255`）线性混合。

2. **模糊半径缩放**：
   - **玻璃模糊半径**（`View.setMiGlassBlurRadius(small, big)`）：
     `glassBlurPercent == 0 ? 0 : Math.max(1, Math.round(radius * glassBlurPercent / 100f))`
   - **背景模糊半径**（`View.setMiBackgroundBlurRadius(r)`）：
     `(int) (radius * backgroundBlurPercent / 100f)`

3. **系统 View 完整渲染前置序列**（缺一不可，否则边缘高光/圆角 SDF 或底色会偏差）：
   1. `view.setPassWindowBlurEnabled(true)`
   2. `view.setMiViewBlurMode(1)` / `view.setMiBackgroundBlurMode(1)`
   3. `view.setMiBackgroundBlurRadius(tunedBgBlur)`
   4. `view.setMiBackgroundBlendColors(tunedBlendColors, 1.0f)`（如有混色）
   5. `view.setMiViewMaterialType(1)`
   6. `view.setMiGlassSdfMaxSize((float) view.getWidth(), (float) view.getHeight())`（需在布局有宽高后调用）
   7. `view.setMiGlassBlurRadius(tunedSmall, tunedBig)`
   8. `view.setMiGlass(tuned42Params)`

---

## 5. 零冲突隔离与性能最佳实践

1. **防冲突 Tag（必须调用）**：
   HyperLight 在 `SoftGlassMaterialHook`、`SoftGlassTintHook`、`NotificationGlassUnifyHook`、`NotificationBlurRadiusHook` 的入口首行检查：
   ```java
   // 0x484C5347 = ASCII "HLSG"
   view.setTag(0x484C5347, Boolean.TRUE);
   ```
   - 在未打标的 View 上，Android `View.getTag(int)` 仅做一次 `mKeyedTags == null` 判空（~1ns，零分配）。
   - 在已打标的 View 上，HyperLight 直接早退放行：不会二次乘算 42 槽参数，不会缩放模糊半径，不会将其加入锁屏/亮灭屏重放队列。
2. **零 IPC 热路径**：不要在 `onDraw`、`setMiGlass` hook 或动画每帧里调用 `ContentResolver.call`。请使用参考客户端内置的「启动异步拉取 + `ContentObserver` 刷新内存 `volatile` 快照」模式，计算耗时 < 200ns。
3. **零分配重载与参数哈希去重**：`framework.apk` 的 `View.setMiGlass(float[])` 每次都会调用 JNI `RenderNode.setMiGlass` 并在参数未变时输出 `Log.d`。使用 `tuneInto(original, out, ...)` 复用数组，并在调用 `setMiGlass` 前通过 `shouldApplyGlass(view, tuned)` 比对内容哈希，可将重复写入降为 0。

---

## 6. 开箱即用参考客户端

参考客户端以**独立单文件**的形式提供，不依赖任何第三方库，可直接复制进模块工程：

| 项目 | 值 |
| --- | --- |
| 文件 | [`HyperLightSoftGlassClient.java`](./HyperLightSoftGlassClient.java) |
| 包名 | `com.example.yourmodule`（复制后改成你的包名，类名可保留） |
| 依赖 | 仅 Android framework 公开 API，反射调用 HyperOS 的 `View` 扩展方法 |
| 协议版本 | `API_VERSION = 1`，与 HyperLight 的 `SoftGlassApiContract` 逐位对齐 |

接入步骤：

1. 把该文件放进模块源码目录（与自己的 hook 类同级即可）；
2. 将首行 `package com.example.yourmodule;` 改成你的包名；
3. 按第 2 节的三步调用接入。

若在模块自身的 App 进程（非系统特权进程）内调用，还需按第 2 节末尾补充 `<queries>` 声明。

### 6.1 对外接口

| 成员 | 作用 | 可用于热路径 |
| --- | --- | --- |
| `start()` / `stop()` | 注册 `ContentObserver` 并异步拉取首个快照；退出时注销监听 | 否，各调用一次 |
| `getSnapshot()` | 读取内存中的 `volatile` 快照 | 是 |
| `refreshAsync()` / `refreshNow()` | 主动刷新，前者切后台线程 | 否 |
| `tuneInto(original, out, ...)` | 把 42 槽结果写入调用方提供的数组，零分配 | 是 |
| `tuneGlassParams(...)` | 分配新数组的便捷重载 | 否，每帧请改用 `tuneInto` |
| `tuneGlassBlurRadius(small, big)` | 按 `glass_blur_percent` 缩放玻璃模糊半径 | 是，但每次分配 `int[2]` |
| `tuneBackgroundBlurRadius(radius)` | 按 `background_blur_percent` 缩放背景模糊半径 | 是 |
| `tuneBlendColors(colors, tint)` | 按 Tint 调和 `setMiBackgroundBlendColors` 的颜色 | 否，会克隆数组 |
| `shouldApplyGlass(view, params)` | 内容哈希去重，避免重复触发 JNI 与 `Log.d` | 是 |
| `applySystemGlass(view, params, ...)` | 打防冲突标记并按系统前置序列下发全部框架调用 | 否，每次布局或参数变更新一次 |
| `markExternalManaged(view)` | 打 `0x484C5347` 标记，声明该 View 由调用方接管 | 是，一次即可 |

### 6.2 反射依赖的框架方法

`applySystemGlass` 通过反射调用下表方法，任一缺失都只做静默降级（`catch (Throwable)`）：不会崩溃，但也不会有玻璃。

| 方法 | 作用 |
| --- | --- |
| `setPassWindowBlurEnabled(boolean)` | 开启窗口模糊通道，是背景供给的前置条件 |
| `setMiViewBlurMode(int)` / `setMiBackgroundBlurMode(int)` | 置 1，进入模糊模式 |
| `setMiBackgroundBlurRadius(int)` | 背景模糊半径 |
| `setMiViewMaterialType(int)` | 置 1，选择柔光玻璃材质 |
| `setMiGlassSdfMaxSize(float, float)` | SDF 计算上限，须在布局出宽高后调用 |
| `setMiGlassBlurRadius(int, int)` | 玻璃模糊半径（small / big） |
| `setMiGlass(float[42])` | 下发 42 槽参数本体 |

`setMiBackgroundBlendColors(int[], float)` **不在**该序列内：需要混色时由调用方自行下发，`tuneBlendColors()` 只负责算出调和后的颜色。

### 6.3 使用约束

1. **每个进程只 `start()` 一次**：内部已做重复调用保护，退出时记得 `stop()`。
2. **禁止在热路径调用 `call()`**：`ContentResolver.call` 是一次 IPC，只允许在初始化与 `ContentObserver` 回调里通过 `refreshAsync()` 刷新内存快照。
3. **标记值必须是 `Boolean.TRUE`**：HyperLight 使用 `Boolean.TRUE.equals(...)` 判定，传字符串或整型不生效。
4. **`applySystemGlass` 需在布局完成后调用**：宽高为 0 时会整体跳过 `setMiGlassSdfMaxSize`，边缘高光与圆角会偏。
5. **打标记即接管**：HyperLight 不再改写该 View 的参数，也不再将其纳入重放队列，参数刷新责任转由调用方承担。
6. **`Scene` 必须按真实场景传入**：全部传 `Scene.DEFAULT` 会在「统一全局柔光玻璃」开启时丢失 0.48 / 0.6 的场景补偿。

---

## 7. 常见问题排查（FAQ）

1. **为什么我的 View 看起来过曝了（亮度明显比 HyperLight 高）？**
   - 检查是否漏调 `HyperLightSoftGlassClient.markExternalManaged(view)`（`view.setTag(0x484C5347, Boolean.TRUE)`），否则 HyperLight 仍可能按自身规则处理该 View（例如调用栈命中通知或控制中心场景），参数会被再次改写。
   - 检查你是否在 `original` 中传入了非 `unifiedBaseParams` 的参数，同时又对非零槽位做了一次偏移，或者 `applySystemGlass` 之前在系统组件已调过一次的前提下再次调用。
2. **为什么开启「统一全局柔光玻璃」后锁屏/侧边栏亮度不对？**
   - 请确保 `tuneGlassParams` 时按场景传入正确的 `Scene`（如 `Scene.LOCKSCREEN` / `Scene.SIDEBAR`），而不是全部传 `Scene.DEFAULT`。
3. **开机未解锁时（Direct Boot 锁屏）能否拿到参数？**
   - 可以。`SoftGlassApiProvider` 已启用 `directBootAware="true"` 并读取 DE 原子快照。首次安装/升级 HyperLight 后若尚未打开过一次 HyperLight 主界面，在解锁前会返回官方默认快照，打开主界面后即永久持久化到 DE 目录。
4. **在自己模块的 App 进程（非 SystemUI）调用返回 `null`？**
   - 检查 `AndroidManifest.xml` 是否已添加 `<queries><package android:name="com.kiminonawa.HyperLight" /></queries>`，并确认用户已安装且启用 HyperLight。

---

## 8. 已接入的参考项目

| 项目 | 说明 |
| --- | --- |
| [HyperIsland](https://github.com/1812z/HyperIsland) | 超级岛模块，已接入本 API，使岛内柔光玻璃跟随 HyperLight 的滑杆参数与模糊半径 |

感谢 HyperIsland 开发者对本 API 的验证与反馈。
