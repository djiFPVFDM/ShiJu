# 第三方组件、词库与许可

拾句的离线词库来自 **一言开源社区（Hitokoto Open Source Community）** 维护的官方 `hitokoto-osc/sentences-bundle` 数据仓库。

- 上游项目：https://github.com/hitokoto-osc/sentences-bundle
- 固定提交：`aea215a356facb7b936b74727538533bb52b0836`
- 上游词库版本：`1.0.1390`
- 本地整理日期：2026 年 11 月 26 日
- 上游原始记录：11,288 条
- 实际内置记录：**10,489 条，12 个分类**
- 词库与本项目自有部分沿用 GNU Affero General Public License version 3（AGPL-3.0）；Gradle Wrapper 另见下文，完整文本见项目根目录 `LICENSE` 与 `licenses/AGPL-3.0.txt`。

## 原作者权利与署名

词库中的句子来自文学、诗词、动画、漫画、游戏、影视、网络及用户原创等多种来源。**这些句子的著作权并非全部归一言开源社区所有。** 上游的 AGPL 许可不应被理解为一言社区拥有所有原作品的著作权，亦不代替对原作品权利的尊重。

本项目保留上游提供的作品出处（`from`）和作者字段（`from_who`），未提供作者时留空，不杜撰作者。作者及出处为上游记录，未经逐条独立考证。每条内置句子与上游原始记录的 ID、UUID 对照保存在数据库 `provenance` 表中。上游原始使用须知完整保存在 `licenses/UPSTREAM_README.md`。

如有权利、署名或收录问题，请参考上游使用须知所载的反馈渠道：`i@loli.online`。继续分发本应用或词库时，请一并保留这些通知、许可文本、署名与可用的对应源文件。

## 本地整理过程

本项目仅对离线展示所需的数据进行格式转换和基础筛选：

1. 合并空白并去掉首尾空格，保留句子正文和真实的上游归属字段。
2. 保留长度为 5–180 个 Unicode 字符的句子。
3. 按忽略空白、常见标点及大小写后的正文去重。
4. 排除明显网址、少量广告或粗俗关键词，不声称完成了逐句内容审核。
5. 将保留内容转换为 SQLite 数据库，并保留原始记录对照。

本次排除 776 条重复记录、21 条长度不合要求记录、2 条基础关键词筛选记录。分类名及实际收录数量如下：

| 键 | 分类 | 条数 |
| --- | --- | ---: |
| a | 动画 | 1,419 |
| b | 漫画 | 103 |
| c | 游戏 | 1,181 |
| d | 文学 | 1,957 |
| e | 原创 | 1,486 |
| f | 网络 | 1,382 |
| g | 其他 | 1,516 |
| h | 影视 | 197 |
| i | 诗词 | 716 |
| j | 网易云 | 139 |
| k | 哲学 | 302 |
| l | 抖机灵 | 91 |

## 对应源文件与可重建性

- `licenses/hitokoto-source.zip`：固定提交下、未修改的十二类 JSON、分类清单、版本文件、上游 README 与许可原文。
- `licenses/build_quote_database.py`：本项目的筛选与转换脚本。
- `licenses/corpus-manifest.json`：条数、分类、筛选统计以及原始文件、源数据压缩包和最终数据库的 SHA-256。
- `app/src/main/assets/quotes.db`：实际打包进入应用的离线 SQLite 数据库。

使用 Python 3 在项目根目录执行 `python licenses/build_quote_database.py` 即可重建数据库。源数据压缩包已随源码提供，重建时不需要联网。

## Gradle Wrapper

`gradlew`、`gradlew.bat` 与 `gradle/wrapper/gradle-wrapper.jar` 来自 Gradle 项目，按 Apache License 2.0 提供，不受本项目自有部分的 AGPL 声明替代。启动脚本中的原始版权与许可头保持不变。

- 项目：https://github.com/gradle/gradle
- 使用的 Gradle 分发版本：8.11.1，配置见 `gradle/wrapper/gradle-wrapper.properties`。
- 完整 Apache 2.0 许可见 `licenses/Apache-2.0.txt`，从随附 Wrapper JAR 内的 `META-INF/LICENSE` 原样保存；JAR 内许可亦保留。

Android SDK、JDK、Android Gradle Plugin 与 Gradle 分发包由开发者的工具环境提供或在构建时下载，不作为本仓库中的第三方 Android 运行库打包。
