<p align="center">
  <img src="icon_hyperlight.png" alt="HyperLight" width="120">
</p>

<h1 align="center">HyperLight</h1>

<p align="center">
  <b>Light up your HyperOS</b><br>
  <span>Highly customizable soft glass · system beautification for HyperOS</span>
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

## Overview

HyperLight is a **highly customizable soft-glass module for HyperOS** that also packs many unique customization features — a **system beautification module** for the notification shade, notification center, lockscreen, control center, and launcher.

| Core | Description |
| :--- | :--- |
| **Soft Glass** | Bit-for-bit with the system's 42-slot glass parameters — blur, gloss, refraction, reflection, directional light, inner tint, burn — plus per-scene brightness and presets (primary stable capability) |
| **Liquid Glass** | Independent render pipeline (AGSL shader): refraction, chromatic aberration, depth, highlight stroke, touch glow — long-term Beta 2; mind battery and performance |
| **UI Tweaks** | Notification motion, centered large clock, stacked notifications, lockscreen capsule, unlock animation, lockscreen notification center, gesture line, volume bar, tile layout, icon colors |
| **Launcher** | Native hooks into the HyperOS 4 Rust launcher: animation curves, wallpaper zoom, blur & dim, Dock, layout, recents, widgets |

## Features

<details>
<summary><b>Soft Glass</b></summary>

- **Two separate sets**: system UI and launcher each keep their own switch, parameters and presets; the launcher Dock supports soft glass / translucent frosted
- **Enable & takeover**: enable custom soft glass, enable under third-party themes, unify soft glass globally
- **Basic params**: blur radius, luminance, saturation, brightness, darker, alpha, burn; refraction, edge thickness, reflection strength; directional light strength; background saturation
- **Advanced mode**: 4-segment luminance curve, shape edge width / power, reflection offset & lighten, directional light XYZ / opposite strength / angle range / edge power, inner tint (bottom / white / mixed), color power, overall alpha, remove shadow
- **Blend colors**: notification soft glass tint, control center tile & widget tint (color + opacity), managed in light / dark groups
- **Per-scene brightness**: shade & control center, lockscreen, AOD, PIN keypad, heads-up, side volume bar, negative-one screen, sidebar (video / game scenes), with automatic light-background darkening
- **Presets**: built-in plus custom presets (save / apply / rename / share / import via clipboard or JSON), with cross-scope import notices

</details>

<details>
<summary><b>Liquid Glass</b> · long-term Beta 2</summary>

- **Render params**: refraction height / amount, depth effect, chromatic aberration, saturation, highlight stroke (color / alpha / angle / falloff)
- **Blur & mask**: separate blur for launcher and non-launcher; layered masks for notification center and control center (light / dark)
- **Touch glow**: alpha, ambient brightness, radius; optional realtime dynamic stroke (raises power draw)
- **Backdrop source**: preferred / fallback state and fallback chain, surfaced for troubleshooting
- Enabling walks through power, first-frame jank and Beta feedback channels, then applies recommended defaults; it is mutually exclusive with soft glass, restart the affected scope process after switching

</details>

<details>
<summary><b>Notification / Lockscreen</b> · <code>com.android.systemui</code></summary>

- **Notifications**: custom corner radius; notification / heads-up text colors (light / dark / follow / anti-follow / smart invert / follow status bar palette); flashlight notification tint
- **Motion**: heads-up pop animation (scale, shift, flip, blur fade-in and separate exit; bezier / spring / iOS curves), notification appear / disappear animation, swipe-to-dismiss linkage, press tilt feedback, music card ambient light
- **Behavior**: long-text auto expand, disable history fold, keep notifications out of groups, grouped-notification stack (spacing / stack scale)
- **Background**: global blur radius, frosted palette tint, soft glass blend color, pull-down scale, header gradient blur
- **Notification center**: centered large clock and custom layout (clock / date size, weight, position, title row elements, landscape, compatibility mode, fine tuning), clock & date soft glass (per-element scope), custom date format, stack start line and progressive blur
- **Status bar / gesture line**: remove status bar mask, auto-invert landscape icons; hide gesture line and auto-hide on launcher, width & height, material, drag rebound
- **Lockscreen**: shortcut button background (soft glass / liquid glass / pure blur) with long-press launch, instant flashlight, icon color; show all notifications, keep after unlock, allow stacked sink; PIN keypad unblur, glass buttons and layout; hide fingerprint icon
- **Unlock animation**: duration, max lift, easing, wallpaper fade-in / fade-out, dim strength, cover material can be pure blur / soft glass / liquid glass
- **Live capsule**: status capsule (notification count, DND, charging ring, drag rebound, press glow) and music capsule (artist, cover size / shape, play button, scale, auto-hide media card), dual capsules stacked or side-by-side, hide in AOD
- **Lockscreen notification center**: pull-down scaling, cover material and edge refraction, background source (wallpaper / custom, portrait and landscape), clear-all, hide status bar, swipe to hide all, no-sink list

</details>

<details>
<summary><b>Control Center</b> · <code>miui.systemui.plugin</code></summary>

- Soft glass / liquid glass material replacement for the control center panel
- **Corner radius**: panel, large tile, small tile, brightness & volume slider, media card, device center, secondary panel, side volume bar, timer bar
- **Icon colors**: custom color switch; disabled mode (light / dark / follow / anti-follow); light & dark palettes with primary / secondary colors, silent and DND colors; monet palette and per-icon colors when enabled
- **Thin volume bar**: length, thin width, margins and shrink animation; press start / return response & damping, max hold duration; pop and return scale, shift, duration, damping and non-linear power; long-press to expand the secondary panel
- **Custom tile layout**: free layout, landscape edit button, merged folders, 2×2 and strip tile corner radii, one-tap reset
- **Drag rebound animation**: control center and clear-all button, with selectable scope

</details>

<details>
<summary><b>Other</b></summary>

- **Launcher** <code>com.miui.home</code>: native hooks into the Rust launcher — recents (card radius & size, clear-button mode, hide status bar, center first card), Dock, blur & dim, global animation duration and wallpaper zoom, animation curve customization and presets, icon grid and margins, folder layout, offset stacked widgets; requires LSPosed ≥ 2.20-7854 and Zygisk Next ≥ 1.50, launcher 7751 ~ 0311 verified
- **Personal Assistant & sidebar**: widget blur optimization, soft glass and blend colors, liquid glass
- **AOD / lockscreen edit**: lift depth-avoidance limits, soft glass clock on live wallpapers
- **Wallpaper / sub-screen**: live wallpaper loop and wallpaper zoom animation; sub-screen left-swipe gesture injection and custom launch package
- **System settings**: module entry, force advanced color style mode
- **The app**: Compose + Miuix two-page UI with global search, first-run onboarding (system / activation / root checks), one-tap scope restart, config backup (local JSON), language and popup style, hook performance monitor, public HyperLight SFG API

</details>

## Compatibility

| Item | Requirement |
| :--- | :--- |
| System | **HyperOS 4** (this branch, 1.2.x; HyperOS 3 unsupported since 1.2.0) |
| Android | **16+** (minSdk 36 / targetSdk 37, arm64-v8a only) |
| Framework | LSPosed with libxposed **API 102** (launcher features additionally need Zygisk Next ≥ 1.50) |
| Prerequisites | Bootloader unlocked + Root (Magisk / KernelSU), and the system "advanced material" must stay enabled |
| Device | Phones only; tablets unsupported |

> For HyperOS 3, use the last supported release [1.1.7](https://github.com/KiminonawaResa/HyperLight/releases/tag/1.1.7). Launcher versions must stay within **7751 ~ 0311**; outside that range the app warns that some features may fail.

## Installation

1. Unlock Bootloader and obtain Root
2. Install an LSPosed build that supports API 102 (launcher features additionally need Zygisk Next ≥ 1.50)
3. Install the [HyperLight APK](https://github.com/KiminonawaResa/HyperLight/releases/latest)
4. Enable the module in LSPosed. The module declares a static scope, so it applies to the processes below automatically; if your framework build still asks for manual selection, tick all of them:

   - `com.miui.home` — Launcher (native injection)
   - `com.android.systemui` — Notification shade / notification center / lockscreen / gesture line
   - `miui.systemui.plugin` — Control center
   - `com.miui.aod` — AOD / lockscreen edit
   - `com.miui.miwallpaper` — Wallpaper
   - `com.miui.personalassistant` — Personal Assistant
   - `com.miui.securitycenter` — Security Center sidebar
   - `com.android.settings` — System settings entry
   - `com.xiaomi.subscreencenter` — Sub-screen
   - `system` — System framework (wallpaper zoom strength)

5. Reboot the device or the relevant apps (a full reboot is recommended after the first activation; afterwards restarting the affected scope is enough — wait 3–5 seconds after installing so LSPosed refreshes its APK path cache)
6. Open HyperLight, follow the onboarding for environment checks, then enable soft glass / liquid glass as desired

## Bug reports

Please open an [Issue](https://github.com/KiminonawaResa/HyperLight/issues) and include:

1. LSPosed verbose logs (Settings → Logs → Verbose logs)
2. Device model and system version (HyperOS version + Android version; include the launcher version for launcher issues, and whether liquid glass rendering is enabled for liquid-glass issues)
3. Steps to reproduce and expected vs actual behavior
4. Screenshots if available

## Tech stack

- Kotlin · Java · C++17 · Jetpack Compose
- Xposed API 102 · libxposed · LSPosed native injection (`libhyperlight_desktop.so`)
- [MiuiX](https://github.com/miuix-kotlin-multiplatform/miuix) · Haze · Capsule

## License

For educational and personal use only.

## Community

| Role | Member | Contribution |
| :--- | :--- | :--- |
| Main developer | 愛君の名は / KiminonawaResa | [GitHub](https://github.com/KiminonawaResa) · module development and maintenance |
| Contributor | Aymon | Liquid glass rendering code |
| Contributor | CypressFjord | HyperOS Runtime Hook capability |

- Telegram group: [HyperLight](https://t.me/+8M40i3aiAEc0ZTg1)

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

