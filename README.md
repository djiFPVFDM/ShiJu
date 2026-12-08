# 拾句 · ShiJu

一个简洁、离线的 Android 每日一言与英语学习应用。无需账号，无广告，应用不申请联网权限。

当前源码版本 **1.2.0**，作者 **汐狸**。原生 Java 开发，最低支持 **Android 5.0（API 21）**。

## 新功能（Android 1.2.0）

- 收藏夹、标签、感想、个人摘抄和最近浏览；支持全词库搜索。
- 按当前主题制作并分享句子海报，桌面小组件显示每日推荐。
- 收藏与答题进度完整 JSON 备份／合并恢复；英语离线朗读、错题复习和间隔复习。

以上功能属于 Android 应用；网站源码未同步这些功能。本地 APK 构建、四组逻辑测试及未覆盖设备测试的实际范围，见 [1.2.0 验证记录](docs/VERIFICATION.md)。

## 功能

- **每日一言**：内置 10,489 句、12 个分类；按本地日期推荐，支持换一句、上一句和回到今日推荐。
- **英语学习**：96 个例句，支持按语序、主句时态和从句类型组合筛选，附译文、句型结构及语法说明。
- **阅读练习**：24 篇阅读、48 道选择题，提供答案、原文证据和解析，本地保存答题进度。
- **寻找与整理**：全词库按句子、作者、出处搜索及分类筛选；收藏夹、标签和感想；手动摘抄、编辑与删除，以及最近 100 条浏览记录。
- **句子海报**：沿用当前主题，切换字体、排版及纯色／柔光／已选图片背景，保留作者与出处，保存 PNG 或分享图片。
- **英语复习与朗读**：已安装的离线英语语音支持正常、慢速与单句循环；错题自动收录、隐藏答案重新练习，例句按 1、3、7、14、30 天复习。
- **桌面小组件**：展示每日一句，支持换句、收藏和打开完整句子，配色随应用设置。
- **备份与恢复**：收藏、摘抄、感想、外观、答题进度与复习记录导出为 JSON，恢复时合并去重；保留 UTF-8 收藏文本导出、复制与系统分享。
- **外观设置**：五套主题、自定义配色、随系统切换深色、纯色或柔光背景、系统选择图片背景。支持衬线与无衬线字体及 20–36 sp 基础字号。
- **本地使用**：词库随应用提供，推荐、学习和收藏无需网络；收藏、设置及进度保存于本机。

## 安装

可从仓库页面右侧 **Releases** 下载 APK，也可以按下文自行构建。APK 不放入 Git 源码历史。

最低系统要求为 Android 5.0。不同签名的 APK 无法直接覆盖安装；自行构建通常使用自己的开发签名。卸载会清除本机数据，请先在「外观 → 备份、恢复与导出」导出 JSON 完整备份。旧版纯文本收藏仍不能直接导入。

使用细节见 [使用说明](docs/USAGE.md)，本地数据与系统分享的边界见 [隐私说明](PRIVACY.md)。

## 快速构建

需要 **JDK 17**、**Android SDK Platform 35** 和 **Build-Tools 35.0.0**。项目固定使用 Android Gradle Plugin 8.9.2 与 Gradle 8.11.1；保留并使用仓库内的 Gradle Wrapper。首次构建需要联网下载工具及构建依赖。

用 Android Studio 打开本目录并完成 Gradle 同步，或者在项目根目录运行：

Windows PowerShell：

~~~powershell
.\gradlew.bat assembleDebug
~~~

macOS / Linux：

~~~sh
chmod +x gradlew
./gradlew assembleDebug
~~~

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。SDK 配置、正式签名和可选手工构建方法见 [构建说明](docs/BUILDING.md)。

## 项目结构

~~~text
ShiJu/
├── app/src/main/
│   ├── java/cn/dayline/app/   # 界面、主题、推荐、收藏与英语学习逻辑
│   ├── assets/               # quotes.db、english.json 与随包许可证
│   ├── res/                  # 图标与主题资源
│   └── AndroidManifest.xml
├── gradle/wrapper/           # Gradle Wrapper，含构建所需 JAR
├── licenses/                # 上游词库快照、来源清单、许可与重建脚本
├── tests/                   # 可独立运行的 Java 逻辑测试
├── tools/manual-build/      # 可选的官方 SDK 工具链开发构建脚本
├── docs/                    # 使用、构建、验证与 GitHub 上传说明
└── .github/                 # Issue 与 Pull Request 模板
~~~

应用 ID 为 `cn.dayline.app`，`versionCode` 为 4，编译与目标 SDK 均为 35。应用运行时没有第三方库依赖；Gradle 与 Android SDK 仍是开发构建依赖。备份单元测试使用单独的 JSON 测试依赖，不会进入 APK。

## 测试与已知限制

独立逻辑测试的运行方式见 [tests/README.md](tests/README.md)，本次整理的检查结果见 [验证记录](docs/VERIFICATION.md)。`gradlew test` 不会自动运行本项目放在根目录 `tests/` 下的测试。

目前尚未进行真机或模拟器的 UI、安装兼容性和性能复测。最低 SDK 是配置与代码设计的支持范围，不表示所有 Android 5.0 及以上设备均已实测。英语结构校验与判分逻辑测试不能代替教学内容人工审核。

## 词库来源与许可

中文词库来自 [一言开源社区 sentences-bundle](https://github.com/hitokoto-osc/sentences-bundle)，固定提交为 `aea215a356facb7b936b74727538533bb52b0836`，上游版本 1.0.1390。由 11,288 条原始记录筛选、去重为 10,489 条，并保留作者、出处和上游记录对照。

`licenses/hitokoto-source.zip` 是随仓库保留的上游源文件快照，不是构建缓存，请勿删除。Python 3.9 或以上版本可在项目根目录运行以下命令重建数据库；快照存在时无需联网：

~~~sh
python licenses/build_quote_database.py
~~~

本项目自有代码与随附英语学习内容沿用 **GNU AGPL v3**，全文见 [LICENSE](LICENSE)。第三方部分遵循各自许可，其中 Gradle Wrapper 使用 Apache 2.0。词库中原作品的权利归各自权利人，上游许可不代表所有句子均由一言社区拥有著作权。来源、处理方式及第三方许可见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 参与与反馈

欢迎通过本仓库 Issues 报告问题或提出建议，提交代码前请阅读 [贡献指南](CONTRIBUTING.md)。安全问题的报告方式见 [SECURITY.md](SECURITY.md)。

- [更新记录](CHANGELOG.md)
- [GitHub 上传与后续更新教程](docs/GITHUB_UPLOAD.md)
- [1.2.0 使用与验收说明](docs/RELEASE_NOTES_1.2.0.md)
