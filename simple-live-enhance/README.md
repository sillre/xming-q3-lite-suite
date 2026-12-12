# Simple Live TV GPU 画质增强补丁说明

针对小明 Q3 / 峰米 MT5862 等低配 32 位安卓投影仪在播放 Simple Live TV 时：
- 关闭「兼容模式」走 `vo=gpu` 会黑屏（仅显示弹幕）；
- 开启「兼容模式」走 `vo=mediacodec_embed` 时，TV 有限色域（16–235）未经灰阶展开直接送入 Flutter `SurfaceTexture`，导致画面发灰发白、色彩发淡。

## 改动原理（仅改 4 个文件）
1. 将 `playerControls`（含弹幕层）从 `Video(...)` 内部移出到 `Stack` 上层，确保滤镜**只作用在视频纹理层，绝不影响弹幕与菜单颜色**；
2. 用 Flutter `ColorFiltered(colorFilter: ColorFilter.matrix(...))` 在 Skia GPU 渲染阶段对视频纹理施加 4×5 RGB 色彩矩阵（展开 16–235 灰阶 + 压实黑位 + Rec.709 中性饱和度增强），在保持 `mediacodec_embed` 纯硬解不黑屏的前提下显著提升观感；
3. 在直播间右侧设置菜单（`播放器` 分区）新增 **「画质增强」** 实时切换项（默认 `鲜艳通透`）：
   - `0`：关闭（无滤镜零额外开销）
   - `1`：标准去灰（`scale=1.164, bias=-18.6, sat=1.15`）
   - `2`：鲜艳通透（`scale=1.24, bias=-26.0, sat=1.35`）
   - `3`：影院高对比（`scale=1.32, bias=-34.0, sat=1.28`）

修改后的 4 个完整 Dart 文件位于 `modified_files/` 目录，覆盖到 `NishinoAkii/simple_live_N` 的 `simple_live_tv_app/lib/` 对应路径后运行 `flutter build apk --release --target-platform android-arm --split-per-abi` 即可复现构建。
