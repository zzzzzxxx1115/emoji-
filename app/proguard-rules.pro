# 在此处添加项目特定的 ProGuard 规则
# 你可以使用 build.gradle 中的 proguardFiles 设置来控制应用的配置文件集合
#
# 更多详情请参见：
#   http://developer.android.com/guide/developing/tools/proguard.html

# 如果你的项目使用了带 JS 的 WebView，请取消下面的注释
# 并为 JavaScript 接口类指定完整的限定类名：
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# 取消注释可以保留堆栈跟踪的行号信息，方便调试
#-keepattributes SourceFile,LineNumberTable

# 如果你保留了行号信息，取消注释可以隐藏原始源文件名
#-renamesourcefileattribute SourceFile


#/data/data/com.tom.rv2ide/files/home/android-sdk/build-tools/35.0.1/apksigner sign --ks /sdcard/AndroidIDEProjects/bikepic/app/zxapp.keystore --out /sdcard/Download/app-signed.apk /sdcard/Download/41e51b8a-bc56-4960-9f25-fe2787aa35be_hardened.apk
#111515
