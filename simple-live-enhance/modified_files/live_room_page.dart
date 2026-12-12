import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_smart_dialog/flutter_smart_dialog.dart';
import 'package:get/get.dart';
import 'package:media_kit_video/media_kit_video.dart';
import 'package:simple_live_tv_app/app/app_style.dart';
import 'package:simple_live_tv_app/app/controller/app_settings_controller.dart';
import 'package:simple_live_tv_app/app/log.dart';
import 'package:simple_live_tv_app/modules/live_room/live_room_controller.dart';
import 'package:simple_live_tv_app/modules/live_room/player/player_controls.dart';

class LiveRoomPage extends GetView<LiveRoomController> {
  const LiveRoomPage({Key? key}) : super(key: key);

  @override
  Widget build(BuildContext context) {
    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, result) {
        if (!didPop) {
          //双击返回键退出
          if (controller.doubleClickExit) {
            controller.doubleClickTimer?.cancel();
            Get.back();
            return;
          }
          controller.doubleClickExit = true;
          SmartDialog.showToast("再按一次退出播放器");
          controller.doubleClickTimer = Timer(const Duration(seconds: 2), () {
            controller.doubleClickExit = false;
            controller.doubleClickTimer!.cancel();
          });
        }
      },
      child: KeyboardListener(
        focusNode: controller.focusNode,
        autofocus: true,
        onKeyEvent: onKeyEvent,
        child: Scaffold(
          backgroundColor: Colors.black,
          body: Obx(
            () => buildMediaPlayer(context),
          ),
        ),
      ),
    );
  }

  void onKeyEvent(KeyEvent key) {
    if (key is KeyUpEvent) {
      return;
    }
    Log.logPrint(key);

    // if (key.logicalKey == LogicalKeyboardKey.escape ||
    //     key.logicalKey == LogicalKeyboardKey.backspace ||
    //     key.logicalKey == LogicalKeyboardKey.goBack) {
    //   // Get.back();
    //   return;
    // }
    // 点击OK、Enter、Select键时显示/隐藏控制器
    if (key.logicalKey == LogicalKeyboardKey.select ||
        key.logicalKey == LogicalKeyboardKey.enter ||
        key.logicalKey == LogicalKeyboardKey.space) {
      if (!controller.showControlsState.value) {
        controller.showControls();
      } else {
        controller.hideControls();
      }
      return;
    }

    // 点击Menu打开/关闭设置
    if (key.logicalKey == LogicalKeyboardKey.keyM ||
        key.logicalKey == LogicalKeyboardKey.contextMenu ||
        key.logicalKey == LogicalKeyboardKey.arrowRight) {
      showPlayerSettings(controller);
      return;
    }

    // 点击左键显示关注用户
    if (key.logicalKey == LogicalKeyboardKey.arrowLeft) {
      showFollowUser(controller);
      return;
    }

    // // 点击右键关注/取消关注
    // if (key.logicalKey == LogicalKeyboardKey.arrowRight) {
    //   if (controller.followed.value) {
    //     controller.removeFollowUser();
    //   } else {
    //     controller.followUser();
    //   }

    //   return;
    // }

    // 点击上键切换上一个直播
    if (key.logicalKey == LogicalKeyboardKey.arrowUp) {
      controller.prevChannel();
      return;
    }

    // 点击下键切换下一个直播
    if (key.logicalKey == LogicalKeyboardKey.arrowDown) {
      controller.nextChannel();
      return;
    }
  }

  ColorFilter? _buildVideoColorFilter(int mode) {
    if (mode == 0) return null;
    double scale;
    double bias;
    double sat;
    if (mode == 1) {
      // 标准去灰：完整 TV 16-235 -> 0-255 灰阶拉伸 + 轻度饱和度
      scale = 1.164;
      bias = -18.6;
      sat = 1.15;
    } else if (mode == 3) {
      // 影院高对比：深黑位 + 高对比 + 浓郁色彩
      scale = 1.32;
      bias = -34.0;
      sat = 1.28;
    } else {
      // 默认 2 鲜艳通透：去灰 + 鲜活色彩，贴近官方斗鱼/虎牙观感
      scale = 1.24;
      bias = -26.0;
      sat = 1.35;
    }
    const double wr = 0.2126;
    const double wg = 0.7152;
    const double wb = 0.0722;
    final double invSat = 1.0 - sat;
    final double r0 = (wr * invSat + sat) * scale;
    final double r1 = (wg * invSat) * scale;
    final double r2 = (wb * invSat) * scale;
    final double g0 = (wr * invSat) * scale;
    final double g1 = (wg * invSat + sat) * scale;
    final double g2 = (wb * invSat) * scale;
    final double b0 = (wr * invSat) * scale;
    final double b1 = (wg * invSat) * scale;
    final double b2 = (wb * invSat + sat) * scale;
    return ColorFilter.matrix(<double>[
      r0, r1, r2, 0, bias,
      g0, g1, g2, 0, bias,
      b0, b1, b2, 0, bias,
      0,  0,  0,  1, 0,
    ]);
  }

  Widget buildMediaPlayer(BuildContext context) {
    var boxFit = BoxFit.contain;
    double? aspectRatio;
    if (AppSettingsController.instance.scaleMode.value == 0) {
      boxFit = BoxFit.contain;
    } else if (AppSettingsController.instance.scaleMode.value == 1) {
      boxFit = BoxFit.fill;
    } else if (AppSettingsController.instance.scaleMode.value == 2) {
      boxFit = BoxFit.cover;
    } else if (AppSettingsController.instance.scaleMode.value == 3) {
      boxFit = BoxFit.contain;
      aspectRatio = 16 / 9;
    } else if (AppSettingsController.instance.scaleMode.value == 4) {
      boxFit = BoxFit.contain;
      aspectRatio = 4 / 3;
    }
    final enhanceMode = AppSettingsController.instance.videoEnhanceMode.value;
    final colorFilter = _buildVideoColorFilter(enhanceMode);
    final Widget videoWidget = Video(
      key: controller.globalPlayerKey,
      controller: controller.videoController,
      pauseUponEnteringBackgroundMode:
          AppSettingsController.instance.playerAutoPause.value,
      resumeUponEnteringForegroundMode:
          AppSettingsController.instance.playerAutoPause.value,
      controls: NoVideoControls,
      aspectRatio: aspectRatio,
      fit: boxFit,
    );
    return Stack(
      children: [
        if (colorFilter != null)
          ColorFiltered(
            colorFilter: colorFilter,
            child: videoWidget,
          )
        else
          videoWidget,
        buildControlsOverlay(context, controller),
        Obx(
          () => Visibility(
            visible:
                !controller.liveStatus.value && !controller.pageLoadding.value,
            child: Center(
              child: Text(
                "未开播",
                style: AppStyle.textStyleWhite,
              ),
            ),
          ),
        ),
      ],
    );
  }
}
