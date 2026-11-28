# 可选：不使用 Gradle 的开发包构建

推荐使用项目根目录 README 中的 Android Studio / Gradle 构建方式，正式签名见 [构建与签名](../../docs/BUILDING.md)。此目录是交付 APK 所用官方工具链的可移植版本，供需要时复现构建步骤。适用于拾句 1.1.1，更新日期为 2026 年 11 月 28 日。

需要 Python 3.9 或以上版本、JDK 17、Android SDK Platform 35 和 Build-Tools 35.0.0。脚本不下载依赖，无第三方 Python 包。

在项目根目录设置 JAVA_HOME 为 JDK 目录、ANDROID_HOME 为 SDK 目录，然后运行：

~~~powershell
python tools/manual-build/build_apk.py
~~~

也可以明确指定目录：

~~~powershell
python tools/manual-build/build_apk.py --java-home "C:/path/to/jdk-17" --android-sdk "C:/path/to/android-sdk" --output "build/ShiJu-1.1.1.apk"
~~~

脚本依次调用官方 aapt2、javac、D8、zipalign 和 apksigner。它使用 Java 8 源码级别，版本名称、版本代码和 SDK 范围自动读取 `app/build.gradle`；当前为版本 1.1.1、版本代码 3、最低 API 21、目标 API 35。默认生成关闭 Android 调试的开发签名包，传入 `--debuggable` 可启用调试。输出旁会有检查报告。签名同时包含 v1/v2/v3，以支持旧版系统。

首次构建默认在 build/manual-build 中生成一把仅用于本地开发的密钥，密码为 android；`--keystore` 可指定已有的同格式开发密钥，便于延续签名。交付的 1.1.1 APK 复用 1.0.0 与 1.1.0 的开发签名以支持更新安装，但源码包没有包含该签名私钥。使用新生成密钥重建的 APK 会具有不同证书，无法直接覆盖安装原开发签名包；测试时先导出收藏，再卸载旧包。正式发布请使用你保管的发布密钥并按 Android Studio 的发布流程打包。

脚本输出完整工具结果，失败会以非零状态中止。编译与签名检查不能代替真机运行验证。
