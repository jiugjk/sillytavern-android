# 工程模块与依赖边界

本仓库是 Android 启动器、设备运行时验证工具和首启安装资源的组合工程。Android 构建使用两个独立 Gradle 根工程，启动器和运行时探测器共用 JNI/CMake Node 入口。只有启动器依赖纯 Kotlin 核心模块。

## 模块

| 路径 | 职责 | 依赖方向 |
| --- | --- | --- |
| `android-app/core` | 会话与启动状态、进度值、更新版本模型、本地来源校验、边缘手势几何和后台生成活动判定 | 不依赖 Android SDK，可在 JVM 上测试 |
| `android-app/app` | Android Activity、WebView、绑定式 Node 服务、通知与唤醒锁、私有文件和 APK 更新查询 | 依赖 `:core`，持有平台 I/O 与 UI |
| `android/native-bridge` | `NativeNode` JNI 声明、CMake 入口及 `libnode` 链接规则 | 被启动器和 `android/runtime-probe` 两个 Android 应用编译 |
| `android/runtime-probe` | 独立的 Android arm64 Node 能力验证应用 | 只依赖共享 native bridge，不依赖启动器 UI/会话模块 |
| `runtime/mobile` 与 `tools/` | Node 首装器、安全策略、构建产物生成与校验 | 由宿主测试、构建任务和 APK 安装流程调用 |

核心模块使用 `dev.stshell.core` 包名。Android 适配使用 `dev.stshell.app`，探测应用使用 `dev.stshell.probe`，共享 JNI 声明使用 `dev.stshell.runtime`。

## 运行边界

- Node 仍在独立的 `:server` 服务进程内运行。UI 进程不承载 Node。
- Android 持久化目录、固定 loopback 来源、WebView 网络限制、内容校验和原子安装行为保持在平台集成层。
- 运行时探测器继续独立打包和独立验收，不依赖启动器状态，也不作为 APK 真机验收的替代品。
- 纯状态逻辑、版本比较和几何策略放在 core，避免 JVM 单元测试启动 Android framework。
- APK 身份散列覆盖应用、核心模块、共享桥接代码、资源、构建脚本和锁定输入。测试代码变更不会改变 APK 的运行身份。

## 构建与测试

```bash
git submodule update --init --recursive
python3 tools/verify_project.py
python3 tools/build_node.py
python3 tools/verify_runtime_artifacts.py
python3 tools/app/prepare_installer.py
cd android-app
./gradlew :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
cd ..
python3 tools/app/verify.py --variant debug android-app/app/build/outputs/apk/debug/app-debug.apk
```

纯 Kotlin 核心模块也可脱离 Android SDK 单独运行 JVM 测试。

```bash
cd android-app
./gradlew -p core test
```

探测器仍在 `android/` 根工程中单独构建。

```bash
cd android
./gradlew :runtime-probe:testDebugUnitTest :runtime-probe:assembleDebug
```

启动器集成测试需要 Android SDK、JDK 21、Android NDK 和构建锁文件中指定的工具版本。JVM core 测试只需要 JDK 17 或更高版本。

## 资源生成

图标生成依赖在 `tools/icons/requirements.txt` 中锁定。CI 使用 Ubuntu 24.04 的 Cairo 渲染库，PNG 编码显式使用锁定的 zlib-ng，避免不同 Pillow 发行包链接的 zlib 版本改变输出。生成检查逐字节比较全部图标和来源清单。

## 回归约束

PR 检查会验证 core 不导入 Android、启动器或探测器代码。构建身份测试确保 core 与共享桥接代码变更会更新 APK 身份，测试代码和独立探测器变更不会改变启动器身份。
