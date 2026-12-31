# WeCarFlow CarPlay 媒体桥接 (`wecarflow-carplay-bridge`)

适用于广汽丰田凯美瑞先锋车机（Pioneer CEAM）的轻量化原厂桌面媒体卡片桥接包（包名 `com.tencent.wecarflow`，纯原生 Android SDK 实现，成品仅约 `16 KB`）。

## 功能说明

- **实现原厂 `FlowPlayControl` Messenger 协议**（`UpdateWidgetService`）：
  - 接管先锋原厂桌面「爱趣听」媒体卡片的通信服务（`com.tencent.wecarflow.service_init`）。
  - 接收 `OpenCamryPlay`（`com.gtmc.app.fengyunyx.b819`）推送的实时 CarPlay 媒体状态（歌名、歌手、专辑、播放/暂停状态、时长），实时同步显示到原厂桌面卡片。
  - 将原厂桌面卡片上的 **播放 / 暂停 / 停止 / 上一曲 / 下一曲** 点击指令透传给 `OpenCamryPlay`。
- **原厂兼容入口**：
  - `LauncherActivity`：保留 `MAIN + LAUNCHER` 入口以满足原厂 `FlowPlayControl.isAqtInstalled()` 检测，点击自动跳转 CarPlay。
  - `LastModeService` & `MediaStateReceiver`：兼容原厂后台拉起与实时媒体状态广播（`com.opencamry.carplay.ACTION_MEDIA_STATE`）。

## 成品安装

仓库根目录已提供编译好的成品包：`wecarflow-carplay-bridge.apk`（`versionCode=22101799`，`versionName=2.7.9-carplay-bridge`）。

- 若车机已预装原厂「爱趣听」（`com.tencent.wecarflow`），需先卸载/替换原厂包后再安装本桥接包，并保持其处于**启用状态**（请勿停用）。

## 自行编译

确保已配置 `ANDROID_HOME`（Android SDK）与 `JAVA_HOME`（JDK 17）：

```bash
bash build_bridge_apk.sh
```

构建脚本会输出并校验 `wecarflow-carplay-bridge.apk`。可通过 `KEYSTORE_PATH` 环境变量指定自定义签名密钥库（默认在本地生成临时 `debug.keystore`，已加入 `.gitignore`）。
