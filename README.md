# emoji

![app icon](app/src/main/res/drawable/icon.png)

一个 Android Emoji 背景动画应用。以全屏随机平铺的 Emoji 图案作为动态背景，支持实时调色、模糊滤镜、壁纸取色、导出分享、横竖屏切换，并提供桌面小组件（爆炸图）。

## ✨ 功能特性

### 背景动画
- 🎨 **全屏 Emoji 背景** —— 自定义 `Drawable` 在画布上随机平铺最多 2000 个 Emoji，每个 Emoji 半径随机、位置随机，带碰撞检测避免重叠
- 🔄 **长按刷新** —— 长按屏幕重新生成 Emoji 布局，保留当前显示直到新布局算完，避免中途空白
- 🖌️ **实时调色** —— 侧边滑出颜色选择器（ARGB 四通道滑块），颜色变化实时同步到背景
- 🎯 **壁纸取色** —— 一键从系统壁纸提取颜色作为背景（解析主题 `colorPrimaryContainer`）
- 🌫️ **模糊滤镜** —— 一键开关窗口模糊（`RenderEffect.createBlurEffect`）

### 交互手势
- 👆 **双击** —— 弹出菜单（壁纸颜色 / 分享 / 取色 / 模糊 / 关于 / 报错 / 横竖屏）
- 👆 **长按** —— 刷新 Emoji 布局
- 🔄 **横竖屏切换** —— 菜单一键切换屏幕方向，通过 `configChanges` 声明避免 Activity 重建

### 导出与分享
- 📤 **导出分享** —— 将当前背景导出为 PNG（`Bitmap.compress`），通过 `FileProvider` 生成 `content://` Uri，拉起系统分享面板

### 桌面小组件
- 🧩 **爆炸图小组件** —— `App_EmojiWidgetProvider`，显示爆炸图，点击进入 `WidgetSelectActivity` 配置
- 🧩 **启动器小组件** —— `App_LauncherWidgetProvider`，桌面快捷入口

### 稳定性
- 🛡️ **崩溃捕获** —— `UncaughtExceptionHandler` 全局捕获未处理异常，跳转 `CrashReportActivity` 展示崩溃报告（时间 / 线程 / 系统版本 / 设备型号 / 异常类型 / 堆栈），支持分享日志
- 🌙 **沉浸式体验** —— `WindowInsetsUtils` 沉浸式状态栏 + 输入法适配；`core-splashscreen` 启动页

## 📸 截图

![screenshot 1](1.jpg)
![screenshot 2](2.jpg)
![screenshot 3](3.jpg)

## 🏗️ 架构与技术要点

### Emoji 背景绘制（EmojiBackgroundDrawable）
- 自定义 `Drawable`，挂载到根布局背景
- **空间网格碰撞检测**：画布按 24dp 网格划分，每个 Emoji 只与周围单元格比较，将 O(n²) 降到接近 O(n)
- **异步布局计算**：单线程 `ExecutorService` 后台计算，通过 `Handler` 切回主线程应用结果
- **代次控制（layoutGeneration）**：每次刷新递增代次，旧任务结果因代次不匹配被安全丢弃，避免旧任务覆盖新结果，也避免 `Future.get()` 阻塞
- **Emoji2 / EmojiCompat**：解决新 Emoji 在旧系统显示空白；手动绘制 `EmojiSpan`（`Canvas.drawText` 不认识 `EmojiSpan`）
- **资源释放**：`release()` 取消任务、关闭线程池、注销 EmojiCompat 回调，避免内存泄漏

### 交互与 UI
- 视图绑定（ViewBinding）替代 `findViewById`
- Material `SideSheetDialog` 承载颜色选择器
- `GestureDetector` 识别双击 / 长按
- `PopupMenu` 弹出功能菜单

### 横竖屏不重建
- `AndroidManifest.xml` 中 MainActivity 声明 `android:configChanges="orientation|keyboardHidden|screenSize|screenLayout"`
- `onConfigurationChanged()` 接收配置变化，避免系统销毁重建 Activity

### 依赖管理
- 版本目录（`gradle/libs.versions.toml`）统一管理全部依赖版本
- `app/build.gradle.kts` 通过 `libs.xxx` 引用，无硬编码版本号

## 🛠️ 技术栈

| 依赖 | 版本 |
| --- | --- |
| Android Gradle Plugin | 9.4.1 |
| Gradle | 9.9.3 |
| compileSdk / targetSdk | 37 / 37 |
| minSdk | 31 (Android 12) |
| Java | 17 |
| AndroidX Core | 1.19.1 |
| AndroidX AppCompat | 1.8.0 |
| Material Components | 1.13.0 |
| ConstraintLayout | 2.2.1 |
| Emoji2 | 1.7.0 |
| core-splashscreen | 1.2.0 |
| MTDataFilesProvider (JitPack) | v1.0.0 |

## 📁 项目结构

```
emoji/
├── app/
│   ├── build.gradle.kts              # 应用模块构建脚本
│   ├── proguard-rules.pro            # ProGuard 混淆规则
│   ├── zxapp.keystore                # Release 签名文件
│   └── src/main/
│       ├── AndroidManifest.xml       # 清单：权限、四大组件、configChanges
│       ├── java/com/myzxapp/emoji/
│       │   ├── MainActivity.java              # 主界面：背景动画、调色、菜单、分享、横竖屏
│       │   ├── EmojiBackgroundDrawable.java  # Emoji 背景绘制：网格碰撞 + 异步布局 + EmojiCompat
│       │   ├── color.java                    # ARGB 颜色选择器（四通道滑块）
│       │   ├── WindowInsetsUtils.java        # 沉浸式状态栏 + 输入法适配
│       │   ├── CrashReportActivity.java      # 崩溃报告页面
│       │   ├── UncaughtExceptionHandler.java # 全局未捕获异常捕获
│       │   ├── WidgetSelectActivity.java     # 小组件配置界面
│       │   ├── App_LauncherWidgetProvider.java  # 桌面启动器小组件
│       │   └── App_EmojiWidgetProvider.java     # 爆炸图小组件
│       └── res/                       # 布局、主题、颜色、字符串、小组件 XML
├── build.gradle.kts                  # 顶层构建脚本
├── settings.gradle.kts               # 仓库配置（google / mavenCentral / aliyun / jitpack）
├── gradle/
│   ├── libs.versions.toml             # 版本目录（依赖版本统一管理）
│   └── wrapper/                       # Gradle Wrapper
├── gradle.properties                  # Gradle / Android 配置
├── gradlew / gradlew.bat             # Gradle Wrapper 脚本
├── LICENSE                            # MIT 协议
└── README.md
```

## 🔨 构建

> 需要 JDK 17。

```bash
# 生成 Debug APK
./gradlew assembleDebug

# 生成 Release APK（已启用 R8 代码混淆 + 资源压缩）
./gradlew assembleRelease
```

构建产物位于 `app/build/outputs/apk/`。

### 签名配置

Release 构建使用 `zxapp.keystore` 签名，启用 APK Signature Scheme v3 / v4（禁用 v1 / v2）。

## 📜 权限说明

| 权限 | 用途 |
| --- | --- |
| `MANAGE_EXTERNAL_STORAGE` | 管理外部存储（Android 11+ 访问所有文件） |
| `INTERNET` | 网络访问 |

## 📄 许可证

本项目采用 [MIT License](LICENSE) 开源。