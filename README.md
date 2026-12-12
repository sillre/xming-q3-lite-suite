# 小明 Q3 / 低配投影仪专属极简优化全套（Xming Q3 Lite Suite）

> **专为「小明 Q3 / 峰米（Formovie `spiderman` / MT5862 / 1GB RAM / Android 9 / 32 位 `armeabi-v7a`）」等入门级低配安卓投影仪打造的实测优化套件。**
>
> 解决低配投影仪 **系统卡顿、看电影调音量延迟几秒、虎牙官方 TV 版无弹幕、Simple Live 播直播发灰发白、TVBox 频繁闪退、误点 4K IPTV 直接死机** 六大痛点。

---

## 📦 包含内容（全部为 32 位 `armeabi-v7a` 实机实测版）

前往本仓库右侧 **[Releases](https://github.com/sillre/xming-q3-lite-suite/releases)** 下载单个 APK 或一键打包合集 `Xming-Q3-Lite-Suite-v1.0.3.zip`：

| 软件 / 工具 | 体积 | 解决的核心痛点 |
|---|---|---|
| **1. `LiteHome v1.3` 极简桌面**（自研纯原生 Java） | **37 KB** | 替代高占用桌面（Projectivy 72–102 MB / FLauncher 80 MB），后台主页接管进程仅占 **~7 MB（独占脏内存 <1 MB）**；支持冷开机/峰米快速开机/息屏唤醒自动直达桌面；**内置「床上大屏 / 椅子小屏」双画面模板（支持遥控器实时可视化缩放+平移、纯黑无漏光外框、DPI 等比联动整体缩小不裁切、永久记忆、一键秒切）**；**彻底关闭按键过滤（`capabilities=0`），根治看电影调音量延迟几秒的问题**；深炭黑 5 列大卡片网格，内置 **投屏 / HDMI / 画面模式 / 校正与画质 / 清理内存 / 隐藏管理 / 设置** 一键入口。 |
| **2. `Simple Live TV` 画质增强版**（基于 `simple_live_N v1.27.12` 二改） | **32.7 MB** | 完整支持 **虎牙 / 斗鱼 / B 站 / 抖音 + 实时弹幕**（解决官方虎牙 TV 版无弹幕且狂吃 174 MB 内存）。针对 MT5862 芯片 **「开兼容模式画面灰白、关兼容模式直接黑屏」** 的硬件特性，在视频层加入 **GPU 实时色彩矩阵增强**，默认「鲜艳通透」，播放菜单一键切换 **关闭 / 标准去灰 / 鲜艳通透 / 影院高对比**（只增强视频，不影响弹幕颜色）；**同步适配椅子小屏纯黑底色（外圈 0 漏光）**。 |
| **3. `FongMi 影视 TVBox v5.9.3`**（官方 32 位稳定版） | **47.4 MB** | 替换老旧易崩溃版本；原生 `SurfaceView` 硬解直出芯片硬件画质层不发灰；内置 `9978` 端口网页推送，手机/电脑免手输推送点播与直播接口。 |
| **4. 零变砖无损减负脚本 + IPTV 去 4K 脚本** | 脚本 | ADB 无损冻结 12 个无用原厂后台/遥测（实测开机可用内存从 **268 MB → 380+ MB**），**严格保留米家联动、投屏、对焦、梯形校正、HDMI、输入法、系统设置**，附一键恢复脚本；`filter_iptv_no4k.py` 自动剔除 4K 频道防止 1GB 机子死机。 |

---

## 🎯 适用机型与实测数据

- **实测机型**：小明 Q3 / 峰米 Formovie（代号 `spiderman`，芯片 MT5862 四核 1.55GHz，可用物理内存仅 **823 MB**，Android 9，32 位 `armeabi-v7a`）
- **同理适用**：其他搭载 **1GB / 2GB 内存、Android 9–11、32 位 ARMv7（`armeabi-v7a`）** 的入门级安卓投影仪或电视盒子（如峰米/小明/当贝/极米入门款、MStar/MTK 平台机子）。

| 对比项 | 优化前 | 优化后 |
|---|---|---|
| 开机可用物理内存 | ~268 MB（Swap 爆出 202 MB） | **340 ～ 419 MB** |
| 桌面常驻内存 | Projectivy 72–102 MB | **LiteHome 后台 ~7 MB（独占 <1 MB）** |
| 看电影调音量延迟 | 卡顿 2–5 秒突然跳变（无障碍按键拦截所致） | **0 延迟跟手（`capabilities=0`）** |
| 虎牙直播 + 弹幕 | 官方 TV 版无弹幕、吃 174 MB / 241% CPU | **Simple Live 增强版 ~80 MB、带弹幕、不发灰** |

---

## 🚀 快速使用指南

### 1. 开启投影仪 ADB 调试
在投影仪系统设置 → 关于本机 → 连续点击版本号打开开发者选项 → 开启 **ADB 调试**，查看投影仪局域网 IP（例如 `192.168.1.100`）。

### 2. 一键安装全部 3 个软件 + 开启极简桌面主页接管
下载 Release 里的 3 个 APK 放到本仓库 `release_assets/` 目录（或解压合集包），在 Windows PowerShell 运行：

```powershell
# 一键安装极简桌面 + Simple Live 画质增强版 + FongMi 影视 v5.9.3
.\scripts\install_all.ps1 -ProjectorIP 192.168.1.100
```

### 3. （可选）一键无损精简后台，释放 ~150 MB 内存
仅使用 `pm disable-user --user 0`，**不碰系统分区，零变砖风险**，完整保留手机投屏、对焦、梯形校正、HDMI 和输入法：

```powershell
# 执行无损减负（建议完成后重启一次投影仪效果最佳）
.\scripts\optimize_xming_q3.ps1 -ProjectorIP 192.168.1.100

# 随时一键完整恢复原状
.\scripts\restore_xming_q3.ps1 -ProjectorIP 192.168.1.100
```

### 4. 低配投影仪使用避坑贴士
1. **不要播放 4K 直播频道**：1GB 内存 MT5862 物理分辨率为 1080P，点 4K 50fps 直播流极易撑爆解码器死机（可用 `scripts/filter_iptv_no4k.py` 自动过滤掉 `iptv.m3u` 里的 4K 频道）。
2. **Simple Live TV 保持「兼容模式 = 开」**：切进任意直播间后按遥控器 **右键 / 菜单键** → **播放器 → 画质增强**，可实时切换 4 档去灰增艳效果。
3. **影视 TVBox 画质设置**：在「设置 → 播放设置 → 渲染方式」里选 **`SurfaceView`**，直接走投影仪硬件视频层，色彩更通透、CPU 更低。
4. **极简桌面日常操作**：
   - 在任意 App 图标上 **长按确认键** 或按 **菜单键**，可 **置顶 / 左右排序 / 隐藏 / 打开应用详情**；
   - 从应用退回桌面时**优先按「返回键」**可 0 延迟秒回桌面；
   - 梯形校正推荐点右上角 **「校正/画质 → 手动梯形校正」** 微调一次并关闭自动梯形校正，画面更方正清晰。

---

## 📁 目录说明

- `litehome/` — 自研 29 KB 纯原生极简桌面完整源码（零第三方库，纯 Android API 28 SDK 编译）
- `simple-live-enhance/` — Simple Live TV GPU 画质增强改动说明与修改后的 4 个 Dart 源码文件
- `scripts/` — ADB 一键安装、无损精简、一键还原、IPTV 去 4K 过滤脚本

---

## 🙏 致谢与协议

- 本仓库自研部分（`litehome/` 与 `scripts/`）采用 **MIT License** 开源。
- **Simple Live TV 画质增强版** 基于开源项目 [xiaoyaocz/dart_simple_live](https://github.com/xiaoyaocz/dart_simple_live) 与社区维护分支 [NishinoAkii/simple_live_N](https://github.com/NishinoAkii/simple_live_N)（GPL-3.0）二改编译，修改文件已在 `simple-live-enhance/modified_files/` 完整公开。
- **影视 TVBox (`v5.9.3`)** 来自官方开源发布 [FongMi/Release](https://github.com/FongMi/Release)，仅做 32 位适配版本搬运汇总。

---

## ⭐ Star History

[![Star History Chart](https://api.star-history.com/svg?repos=sillre/xming-q3-lite-suite&type=Date)](https://www.star-history.com/#sillre/xming-q3-lite-suite&Date)
