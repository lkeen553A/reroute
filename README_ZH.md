![Reroute Banner](fastlane/metadata/android/en-US/images/featureGraphic.png)

<p align="center">
  <a href="README.md">English</a> · <a href="README_RU.md">Русский</a> · <strong>简体中文</strong>
</p>

# Reroute

**免费、开源（MIT）、免 Root、零遥测的国产系统增强工具箱，专为 Vivo / iQOO（OriginOS 4–7）与 OPPO / OnePlus / Realme（ColorOS）打造：电源键重映射、画圈搜索、后台推送保活、桌面角标、Shizuku 默认安装器与系统工具。**

[![Release](https://img.shields.io/github/v/release/lkeen553A/reroute?style=flat-square&color=10B981)](https://github.com/lkeen553A/reroute/releases/latest)
[![F-Droid Repo](https://img.shields.io/badge/F--Droid-Official%20Repo-10B981?style=flat-square)](https://lkeen553A.github.io/reroute/)
[![Obtainium](https://img.shields.io/badge/Obtainium-1--Tap%20Add-34D399?style=flat-square)](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22dev.reroute.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Flkeen553A%2Freroute%22%2C%22author%22%3A%22lkeen553A%22%2C%22name%22%3A%22Reroute%22%7D)
[![Telegram](https://img.shields.io/badge/Telegram-%40reroute__app-26A5E4?style=flat-square)](https://t.me/reroute_app)
[![YouTube](https://img.shields.io/badge/YouTube-Demos-FF0000?style=flat-square)](https://www.youtube.com/@reroute_android)
[![License: MIT](https://img.shields.io/badge/License-MIT-34D399?style=flat-square)](LICENSE)
[![Zero Telemetry](https://img.shields.io/badge/Telemetry-Zero-0D9488?style=flat-square)](#隐私与零遥测)
[![VirusTotal Lite](https://img.shields.io/badge/VirusTotal%20Lite-0%2F65%20Clean-10B981?style=flat-square)](https://www.virustotal.com/gui/file/2fb20abe88624f9692d366e401e770f8aa2d8443099465574f073ba68c4c9b7f/detection)

> **下载与自动更新：**
> - **官方 F-Droid 源（F-Droid / Droid-ify / Neo Store）：** 打开 [lkeen553A.github.io/reroute](https://lkeen553A.github.io/reroute/)（一键添加或扫码）
> - **Obtainium 一键订阅：** [添加到 Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium%3A%2F%2Fapp%2F%7B%22id%22%3A%22dev.reroute.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Flkeen553A%2Freroute%22%2C%22author%22%3A%22lkeen553A%22%2C%22name%22%3A%22Reroute%22%7D)
> - **官方签名 APK：** 在 [GitHub Releases](https://github.com/lkeen553A/reroute/releases/latest) 下载 **Lite（约 703 KB，通用版，VirusTotal 0/65 零报毒）** 或 **Full（13.4 MB，`arm64-v8a`，含本地 ONNX AI）**
> - **视频演示（YouTube）：** [47秒完整演示](https://youtu.be/WvKw7zb1R9I) · [电源键唤起 Gemini](https://youtube.com/shorts/6UlZGGrBtgg) · [推送修复与安装器](https://youtube.com/shorts/NRVV_QhZZv8) · [画圈搜索](https://youtube.com/shorts/cxkwH4roEmM)

---

## 核心功能

### 实体按键与手势重映射（免 Root）
- **长按电源键 0.5 秒：** 拦截自带语音助手（Jovi / 蓝心小V / Breeno），快速唤起 **Google Gemini**、**Gemini Live**、**ChatGPT 语音**、**Perplexity**、**Claude** 或任意指定应用，支持毫秒级延时微调。
- **连续长按电源键：** 保留系统原生关机/重启菜单。
- **双击电源键：** 替换系统钱包快捷键，改为 **画圈搜索（Circle to Search）**、**屏幕翻译**、**手电筒**、**截屏**、**分屏**或任意应用。
- **更多触发方式：** 双击手机背面（加速度传感器校准）、长按底部导航栏（键盘/全屏游戏自动隐藏）、侧边音量手势、音量组合键、快捷设置磁贴与桌面小组件。

### 后台推送与保活检测修复（Shizuku / ADB）
- 逐一检测每个应用的 **Doze 白名单**、**Standby Bucket**、**后台联网权限**、**`POST_NOTIFICATIONS`**、**Google FCM** 及系统 **自启动 / 关联启动** 状态（针对 OriginOS PEM 与 ColorOS Athena）。
- 支持通过 **Shizuku 一键应用**（执行前清晰预览每项操作）或导出 **电脑 ADB 脚本**，并支持安全回滚。

### 原生桌面实时角标
- 在 OriginOS / ColorOS 原生桌面上直接渲染未读数字角标（`1`、`5`、`99+`）或配色圆点，支持 WhatsApp、Telegram、Discord、Gmail 及 **应用分身 / 双开**，跟随桌面翻页并适配文件夹与 Dock 栏。

### Reroute Installer 安装器（APK / XAPK / APKS / APKM）
- 支持常见分包格式，内置 `apksig` 签名校验、一键复制签名证书 **SHA-256 指纹**与 `targetSdk` 预览。
- 支持通过 **Shizuku 一键设为默认安装器**（自动检测 OriginOS `priority=1` 并支持一键还原系统默认），以及 Android 14–17 低 targetSDK 绕过。

### OriginOS / ColorOS 系统工具箱
- **防变砖安全精简：** 停用不需要的预装应用，内置浏览器/输入法/桌面保护与一键恢复。
- **私人 DNS（DoT）与磁贴：** 内置 Cloudflare / Quad9 / AdGuard / Google DNS 预设或自定义域名。
- **A-GPS / GNSS 卫星监控**、**实时充电功率瓦特计**、**ServiceGuard 无障碍守护提醒**、**系统菜单中英词典**、**原子组件 / 快捷磁贴**。

### 本地离线 AI 工具与自定义唤醒词（Full 版）
- **本地离线唤醒词（ONNX Runtime）：** 基于 `Silero VAD` + `openWakeWord`，100% 端侧训练与识别自定义唤醒词，并支持拦截熄屏 `Hi Jovi` / `小V`。
- **离线 AI 魔法消除与 3× 超分放大：** 本地运行 `LaMa`、`SlimSAM`、`YOLOX`，无需上传云端。

---

## Lite 与 Full 版本区别

两版共用同一个包名（`dev.reroute.app`）和同一把 RSA-4096 正式签名证书，可随时覆盖切换且保留全部设置：

| 版本 | 体积 | 架构 | 包含内容 | VirusTotal |
| --- | --- | --- | --- | --- |
| **Reroute Lite** | **约 703 KB** | 通用 | 全部按键/手势映射、画圈搜索、推送修复、桌面角标、私人 DNS、A-GPS、安全精简、充电功率计、APK/XAPK 安装器（不含 ONNX 原生库） | [0/65 Clean](https://www.virustotal.com/gui/file/2fb20abe88624f9692d366e401e770f8aa2d8443099465574f073ba68c4c9b7f/detection) |
| **Reroute Full** | **13.4 MB** | `arm64-v8a` | Lite 全部功能 **+** 内置 ONNX Runtime（离线自定义唤醒词 + 离线 AI 照片消除/放大） | [67/68 Clean](https://www.virustotal.com/gui/file/2b6c5869bff5377509b5df8ae2ac4759a6966466ef278b2a3521c1f981958577) |

---

## 隐私与零遥测

- **零统计、零广告、零追踪 SDK、无需登录、不申请 `QUERY_ALL_PACKAGES`。**
- 联网权限仅在用户主动授权时用于检查 GitHub Releases 更新（每 24 小时最多 1 次，不发送设备 ID 或 Cookie，可在设置中完全关闭，F-Droid 构建中已彻底移除）或手动下载离线 AI 模型。

---

## 支持项目发展

Reroute 永久免费且基于 MIT 开源，无任何付费墙：
- 如果觉得好用，欢迎在 GitHub 点个 **★ Star**，让更多 OriginOS / ColorOS 用户看到这个项目！
- 欢迎在 [GitHub Issues](https://github.com/lkeen553A/reroute/issues) 提交机型适配反馈或 Pull Request，也可加入 [Telegram @reroute_app](https://t.me/reroute_app)。
- 自愿赞助（DonationAlerts / 加密货币）：[项目赞助页](https://lkeen553a.github.io/reroute/#support)
