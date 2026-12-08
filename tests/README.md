# 独立逻辑测试

这里包含四个具有 `main` 入口的 Java 测试，使用显式检查并在失败时抛出异常，不依赖 JUnit，也不需要 `-ea` 开关。请从项目根目录运行。

测试不在 Gradle 的标准测试源目录中。**仅运行 `gradlew test` 不会执行这些测试，它们也不会仅因存在本目录而在 CI 中自动运行。** CI 必须显式编译并运行四个入口；只通过 `assembleDebug` 不代表逻辑测试通过。

## 1.2.0 全部测试

新增的 `LibraryBackupTest` 直接运行应用中的 `BackupCodec`、`LibraryStore` 和 `ReviewStore`，仅以内存实现替换 Android 的 SharedPreferences，验证备份往返、重复导入、冲突编号映射、感想优先保留、非法数据拒绝与复习计划。它需要测试依赖 `org.json:json:20240303`，以便在普通 JVM 中运行 JSON 逻辑；此依赖只放入 `tests/build/dependencies/`，不会打包到应用。

下载该 Maven Central 测试 JAR 后，可在 PowerShell 运行：

```powershell
.\tests\run-tests.ps1 -JavaHome $env:JAVA_HOME `
  -AndroidJar "$env:ANDROID_HOME/platforms/android-35/android.jar" `
  -JsonJar 'tests/build/dependencies/json-20240303.jar'
```

固定 JAR 的 SHA-256 为 `3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed`。首次获取依赖需要网络，已有 JAR 时测试完全离线。JSON 实现与 Android 系统版本可能存在细节差异，此测试不能替代设备恢复验收。

以下为原有三个纯逻辑测试的单独运行方法，仍可继续使用。

## 环境

- JDK 17，并设置 `JAVA_HOME`。
- Android SDK Platform 35，并设置 `ANDROID_HOME`；对应文件为 `platforms/android-35/android.jar`。它用于编译 `ImageOrientation.java` 中的 Android 包装方法，测试执行的仍是纯 Java EXIF 解析部分。

下面将同一组七个源码文件编译到 `tests/build/`，再分别运行三个测试。该目录是本地生成物，不提交到 Git。

## Windows PowerShell

```powershell
if (-not $env:JAVA_HOME -or -not $env:ANDROID_HOME) {
    throw '请先将 JAVA_HOME 设置为 JDK 17 目录，并将 ANDROID_HOME 设置为 Android SDK 目录。'
}
$taskJava = Join-Path $env:JAVA_HOME 'bin'
$taskAndroidJar = Join-Path $env:ANDROID_HOME 'platforms/android-35/android.jar'
if (-not (Test-Path -LiteralPath $taskAndroidJar)) { throw '请安装 Android SDK Platform 35。' }
New-Item -ItemType Directory -Force -Path 'tests/build' | Out-Null
$taskSources = @(
    'app/src/main/java/cn/dayline/app/Quote.java'
    'app/src/main/java/cn/dayline/app/QuoteSelector.java'
    'app/src/main/java/cn/dayline/app/ImageOrientation.java'
    'app/src/main/java/cn/dayline/app/EnglishSelection.java'
    'tests/QuoteSelectorTest.java'
    'tests/JpegExifOrientationTest.java'
    'tests/EnglishSelectionTest.java'
)
& "$taskJava/javac.exe" -encoding UTF-8 -source 8 -target 8 -cp $taskAndroidJar -d 'tests/build' @taskSources
if ($LASTEXITCODE -ne 0) { throw '测试源码编译失败。' }
& "$taskJava/java.exe" -cp 'tests/build' cn.dayline.app.QuoteSelectorTest
if ($LASTEXITCODE -ne 0) { throw 'QuoteSelectorTest 失败。' }
& "$taskJava/java.exe" -cp 'tests/build' cn.dayline.app.JpegExifOrientationTest
if ($LASTEXITCODE -ne 0) { throw 'JpegExifOrientationTest 失败。' }
& "$taskJava/java.exe" -cp 'tests/build' cn.dayline.app.EnglishSelectionTest
if ($LASTEXITCODE -ne 0) { throw 'EnglishSelectionTest 失败。' }
```

## macOS / Linux

```sh
set -eu
: "${JAVA_HOME:?请先将 JAVA_HOME 设置为 JDK 17 目录}"
: "${ANDROID_HOME:?请先将 ANDROID_HOME 设置为 Android SDK 目录}"
task_android_jar="$ANDROID_HOME/platforms/android-35/android.jar"
test -f "$task_android_jar"
mkdir -p tests/build
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 8 -target 8 \
    -cp "$task_android_jar" -d tests/build \
    app/src/main/java/cn/dayline/app/Quote.java \
    app/src/main/java/cn/dayline/app/QuoteSelector.java \
    app/src/main/java/cn/dayline/app/ImageOrientation.java \
    app/src/main/java/cn/dayline/app/EnglishSelection.java \
    tests/QuoteSelectorTest.java \
    tests/JpegExifOrientationTest.java \
    tests/EnglishSelectionTest.java
"$JAVA_HOME/bin/java" -cp tests/build cn.dayline.app.QuoteSelectorTest
"$JAVA_HOME/bin/java" -cp tests/build cn.dayline.app.JpegExifOrientationTest
"$JAVA_HOME/bin/java" -cp tests/build cn.dayline.app.EnglishSelectionTest
```

JDK 17 对 Java 8 源码/目标级别可能打印引导类路径相关警告；请以编译退出码及三个测试各自的 `PASS` 输出为准。任一进程非零退出都应视为失败，不能只看最后一行输出。

## 测试覆盖

| 入口 | 覆盖范围 |
| --- | --- |
| `QuoteSelectorTest` | 空库和单句、闰年每日推荐的稳定性与边界、十二分类、刷新排除上一句、随机分布、模型空字段。 |
| `JpegExifOrientationTest` | 八种 EXIF 方向、大小端、APP1 读取、非法目录与截断数据、元数据变异、随机输入、1 MiB 读取上限。 |
| `EnglishSelectionTest` | 252 种筛选组合、每日选择稳定性、阅读推荐、空库和单句、刷新排除上一句、极大集合、随机分布及答案下标判定。 |
| `LibraryBackupTest` | JSON 备份往返、重复合并、摘抄编号冲突与引用映射、笔记保留、历史上限、字段／大小／嵌套层级校验、离线背景降级与复习间隔。 |

英语选择测试使用固定测试样例，不会代替对实际 `english.json` 的加载或逐题内容审核。应用的 `EnglishCorpus` 会在加载时检查必填字段、标签、ID、每题四个不重复选项、答案下标和原文证据；结构正确仍不能证明题目语义和答案正确。

## 验证边界

这些测试不运行 Android 页面、Bitmap 旋转绘制、系统图片选择器、系统分享或收藏导出，也不验证设备上的进度持久化、字体布局、性能、功耗及内存占用。

涉及界面和系统交互的修改，还需要在真机或模拟器检查：离线启动与跨日推荐、浅深主题、英语筛选与答题后重启、收藏与导出、图片授权失效、字体放大、横屏，以及不同 Android 版本的兼容性。请在提交或发布说明中记录实际验证范围。
