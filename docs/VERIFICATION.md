# 验证记录

## 1.2.0 功能更新 · 2026 年 12 月 8 日

本轮更新包含 JSON 备份、收藏整理与摘抄、全词库搜索、海报、小组件、离线朗读和英语复习。网站源码未同步这些 Android 新功能。

- 使用 JDK 17.0.13、Android SDK Platform 35 和 Build-Tools（API 35）完成 Java 8 源码／目标级别编译、aapt2 资源编译和链接、D8 转换、APK 签名与 zipalign 检查。使用仓库现有手工构建脚本，未运行 Gradle。
- 包名 `cn.dayline.app`，版本 `1.2.0`／`versionCode 4`，`minSdk 21`、`targetSdk 35`，调试标志关闭。安装包使用历史开发密钥，v1、v2、v3 签名验证通过；证书与 GitHub 上的 1.1.1 Release APK 一致。实际覆盖安装仍需要设备验证。
- 四组独立测试全部通过，详见下表。新增测试以内存 SharedPreferences 和测试专用 JSON 库运行生产数据代码，未替换备份、合并或复习算法。
- SQLite 完整性检查通过；10,489 句、12 类，96 个英语例句、24 篇阅读与 48 道题保持不变。APK 内三项 assets 与原有源码逐字一致。
- 对实际词库进行 8 组 SQLite 字面子串查询校验，包含中文、英文、百分号、下划线、反斜杠及 SQL 片段，结果与字面匹配一致。
- 清单没有新增任何 `uses-permission`；图片分享 provider 关闭外部导出，按单张 PNG URI 授予只读访问。
- 对 1,261 项二进制成员引用做 SDK API 数据检查；发现的六项 API 21 之后的引用均在源码中受对应版本条件保护。此静态检查不代替旧系统设备验收。

| 测试 | 结果 |
| --- | --- |
| QuoteSelectorTest | PASS：249,855 项 |
| JpegExifOrientationTest | PASS：40,097 项 |
| EnglishSelectionTest | PASS：1,130,346 项 |
| LibraryBackupTest | PASS：53 项 |

最终本地 APK SHA-256：`44442cfabb7b5058d2b7e1ef34b1940de7068a30c00fd2c6df7dd812a60f68fd`。

当前环境没有已配置的 Android 真机或模拟器。本轮未运行界面、安装升级、海报绘制／系统分享、文件选择器、系统语音或桌面小组件的设备测试，也未验证功耗和性能；1.2.0 发布包对应 GitHub 标签 `v1.2.0`。完整设备验收项目见 [1.2.0 说明](RELEASE_NOTES_1.2.0.md)。

## 历史：1.1.1 开源整理

检查日期：2026 年 11 月 28 日（Asia/Hong_Kong）。本记录针对本次整理的 1.1.1 源码副本，不表示已发布 GitHub Release。

## 本轮检查

- 应用业务源码、资源、构建配置、Gradle Wrapper 和现有构建脚本与原 1.1.1 项目保持一致；只新增或整理文档与仓库协作配置。
- 用 JDK 17.0.13 和 Android SDK Platform 35 的 android.jar、SDK core-lambda-stubs.jar，在单独的干净输出目录重新编译并执行三个独立 Java 逻辑测试，结果见下表和 [tests/results.txt](../tests/results.txt)。本轮在受限 Windows 环境中使用仓库现有的 `tools/manual-build/CompileSources.java` 编译辅助入口及 Java 8 源码/目标级别，以避开直接调用 javac 后的 SDK ZIP 文件系统清理异常；没有修改测试源码。
- SQLite 完整性检查、句子数、十二分类数量及 provenance 来源映射检查通过。
- 内置数据库、上游快照及其中 16 个文件的 SHA-256 与来源清单一致。
- 实际英语 JSON 的必填字段、标签、稳定 ID、题目四个唯一选项、答案下标和原文证据检查通过；计数为 96 个例句、24 篇阅读和 48 道题。此检查不判断教学内容的语义正确性。
- Gradle Wrapper 的 Apache 2.0 许可副本与 JAR 内许可逐字一致。
- 仓库内 Markdown 相对链接及 Python 脚本语法检查通过。
- 检查忽略规则会排除本地 SDK 配置、签名私钥、环境文件、APK/AAB 和构建缓存，同时保留 Wrapper JAR、quotes.db、词库源快照和来源清单。
- 随附的既有 1.1.1 APK 与历史构建报告中的 SHA-256 一致，包内三项 assets 与本次源码一致。该 APK 不包含在源码仓库中。

| 独立测试 | 本轮结果 |
| --- | --- |
| QuoteSelectorTest | PASS：249,855 项检查 |
| JpegExifOrientationTest | PASS：40,097 项检查 |
| EnglishSelectionTest | PASS：1,130,346 项检查 |

复现命令见 [测试说明](../tests/README.md)。编译产物留在验证工作目录，没有放进源码交付目录。

## 未覆盖的范围

- 本轮没有重新运行完整 Gradle 构建，不能把独立逻辑测试当作 `assembleDebug` 成功的证明。之前的手工 SDK 工具链构建记录也不能代替新环境上的 Gradle 验证。
- 没有运行真机或模拟器，未验证安装升级、实际 UI、Bitmap 绘制、系统选择器、持久化、帧率、功耗或内存占用。
- 没有逐句重新进行中文词库权利考证或英语教学内容人工复核。
- 没有执行 GitHub 登录、远端建库、推送或 Release 发布。上传由维护者按照 [上传指南](GITHUB_UPLOAD.md) 完成。

发布正式签名 APK 前，请按 [构建说明](BUILDING.md) 在自己的工具环境构建，并补充设备测试记录。
