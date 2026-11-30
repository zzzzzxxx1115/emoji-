import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

plugins {
// 应用 Android Application 插件
alias(libs.plugins.android.application)
}

android {
// 命名空间，用于生成 R 类
namespace = "com.myzxapp.emoji"
// 编译时使用的 SDK 版本
compileSdk = 37

defaultConfig {
// 应用包名
applicationId = "com.myzxapp.emoji"
// 最低支持版本（Android 12）
minSdk = 31
// 目标版本
targetSdk = 37
// 版本号
versionCode = 1
// 版本名
val buildTime = LocalDateTime.now()
versionName = "26_${buildTime.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))}"
// 是否启用 MultiDex
multiDexEnabled = false
// 测试用 Instrumentation Runner
testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
}

buildFeatures {
// 启用 ViewBinding
viewBinding = true
}

compileOptions {
// Java 源码兼容级别
sourceCompatibility = JavaVersion.VERSION_17
// Java 目标字节码兼容级别
targetCompatibility = JavaVersion.VERSION_17
}

signingConfigs {
// 创建 Release 签名配置
create("release") {
// Keystore 文件路径（项目根目录下）
storeFile = file("zxapp.keystore")
// Keystore 密码
storePassword = "111515"
// 密钥别名
keyAlias = "zxapp"
// 密钥密码
keyPassword = "111515"
// 禁用 V1 签名（JAR 签名，安全性较低）
enableV1Signing = false
// 启用 V2 签名（APK 签名方案 v2，Android 7.0+）
enableV2Signing = false
// 启用 V3 签名（APK 签名方案 v3，Android 9.0+）
enableV3Signing = true
// 启用 V4 签名（APK 签名方案 v4，Android 11+）
enableV4Signing = true
}

buildTypes {
// Release 正式版
release {
// 启用代码混淆（减小 APK 大小，增加反编译难度）
isMinifyEnabled = true
// 启用资源压缩（移除未使用的资源）
isShrinkResources = true
// 使用 Release 签名配置
signingConfig = signingConfigs.getByName("release")
// ProGuard 混淆规则文件
proguardFiles(
getDefaultProguardFile("proguard-android-optimize.txt"),
"proguard-rules.pro"
)
}
// Debug 调试版
debug {
// 使用 Release 签名（方便调试时测试签名功能）
signingConfig = signingConfigs.getByName("release")
}
}
}
}

dependencies {
// AndroidX 核心库
implementation(libs.androidx.core)
// AndroidX AppCompat 库
implementation(libs.androidx.appcompat)
// Material Components 库
implementation(libs.material)
// 启动页兼容库
implementation(libs.androidx.splashscreen)
// Emoji2 库
implementation(libs.androidx.emoji2)
// 第三方库：MTDataFilesProvider
implementation(libs.mt.data.files.provider)
// ConstraintLayout 布局库
implementation(libs.androidx.constraintlayout)
}