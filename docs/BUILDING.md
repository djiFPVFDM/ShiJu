# 构建与签名

## 环境

| 项目 | 本仓库配置 |
| --- | --- |
| JDK | 17 |
| Gradle | 8.11.1，通过仓库 Wrapper 使用 |
| Android Gradle Plugin | 8.9.2 |
| Android SDK Platform | 35 |
| Android SDK Build-Tools | 35.0.0 |
| 最低 Android | 5.0 / API 21 |
| 编译 / 目标 SDK | 35 / 35 |
| Java 源码 / 目标级别 | Java 8 |

应用 ID 为 `cn.dayline.app`，版本来自 `app/build.gradle`：`1.2.0` / `versionCode 4`。Python 仅用于可选的手工构建和词库重建；标准 Gradle 构建不需要 Python。

## Android Studio

1. 安装能够使用 AGP 8.9.2 的 Android Studio。打开本仓库的根目录，即包含 `settings.gradle` 的目录。
2. 在 SDK Manager 安装 Android SDK Platform 35 与 Build-Tools 35.0.0。
3. 将 Gradle JDK 指定为 JDK 17，使用仓库 Wrapper，然后执行 Gradle 同步。首次同步需要访问 Google Maven、Maven Central 和 Gradle 分发服务。
4. 连接已允许 USB 调试的设备，或启动 Android 模拟器，再运行 `app`。

SDK 位置由 Android Studio 生成到 `local.properties`；此文件只用于本机，已加入忽略规则。命令行也可以设置 `ANDROID_HOME`。不要把自己的 SDK 路径提交到 Git。

## 命令行

先将 `JAVA_HOME` 指向 JDK 17，并确保 SDK 路径可由 `ANDROID_HOME` 或 `local.properties` 解析。在仓库根目录执行：

Windows PowerShell：

~~~powershell
.\gradlew.bat --version
.\gradlew.bat assembleDebug
~~~

macOS / Linux：

~~~sh
chmod +x gradlew
./gradlew --version
./gradlew assembleDebug
~~~

产物：`app/build/outputs/apk/debug/app-debug.apk`。Wrapper JAR、启动脚本和 properties 均需保留；不要用全局 `*.jar` 忽略规则误删 Wrapper。

## 正式发布与签名

项目没有配置正式发布密钥。Android Studio 可使用 **Generate Signed Bundle / APK** 流程选择 APK，并创建或选择你自己保管的发布密钥。单独执行 `assembleRelease` 不代表已完成正式签名。

将密钥和密码安全备份到仓库之外；`.jks`、`.keystore`、`.p12`、`.pfx`、签名配置与本地环境文件已在 `.gitignore` 中排除。后续更新必须保持相同应用 ID 和签名，并提高 `versionCode`。更换签名一般无法覆盖安装旧包。

已有安装包使用历史开发签名，源码不包含该私钥。自行重建会使用不同证书，不能承诺覆盖原安装；1.2.0 可在卸载前导出 JSON 完整备份，旧版纯文本仍不能直接导入恢复。公开发布时，将 APK 作为 GitHub Release 附件，并指向相应源码标签。

## 可选：不使用 Gradle

[tools/manual-build/README.md](../tools/manual-build/README.md) 提供 Python 3.9+ 与官方 aapt2、javac、D8、zipalign、apksigner 的本地开发构建步骤，需要事先安装工具，不会下载依赖。

该脚本只处理开发密钥：固定别名 `shiju`，开发密码 `android`；`--keystore` 用于兼容同格式的已有开发密钥，不是任意正式签名的通用配置。正式发布采用上文签名流程。

## 测试与词库重建

- 独立逻辑测试请运行 [tests/README.md](../tests/README.md) 的命令。它们不属于 Gradle 默认测试任务。
- Python 3.9+：运行 `python licenses/build_quote_database.py`，从随附源快照重建 `quotes.db` 与来源清单；快照缺失时脚本才尝试下载固定上游版本。
- 数据库重建应在提交前检查差异，保留来源对照与许可；不要用个人收藏替换内置词库。

## 常见问题

- **找不到 SDK**：检查 `ANDROID_HOME` 或 `local.properties`，并安装 Platform 35。
- **Java / Gradle 版本不符**：检查 `JAVA_HOME` 与 Android Studio 的 Gradle JDK，使用仓库内脚本而非全局 Gradle。
- **依赖下载失败**：检查网络访问与代理配置，不要删除源码、许可证或词库来绕过下载失败。
- **无法覆盖安装**：检查签名、应用 ID 和版本代码；不要在未保存重要数据时卸载。

1.2.0 已使用手工 SDK 工具链完成本地 APK 构建，并执行独立测试及签名检查；尚未执行标准 Gradle 全量构建，也没有连接真机或模拟器。验证边界见 [VERIFICATION.md](VERIFICATION.md)。

## 官方参考

- [AGP 8.9 兼容性与发布说明](https://developer.android.com/build/releases/agp-8-9-0-release-notes)
- [从命令行构建](https://developer.android.com/build/building-cmdline)
- [应用签名](https://developer.android.com/studio/publish/app-signing)
