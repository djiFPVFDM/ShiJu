# 把拾句上传到 GitHub

本指南适用于随附的 `ShiJu` 源码目录，按 2026 年 11 月 28 日核对的 GitHub 官方流程整理。上传由你在自己的账号下完成。界面文字可能随客户端语言和版本略有变化。

第一次使用推荐 **GitHub Desktop**；熟悉 Git 的读者也可使用后面的命令行方法。两种方法任选一种。

## 1. 找准源码目录

如果收到的是 ZIP，请先解压。打开 `ShiJu` 文件夹后，应直接看到 `app/`、`docs/`、`gradle/`、`licenses/`、`tests/`、`tools/`、`README.md`、`LICENSE`、`.gitignore`、`build.gradle`、`gradlew` 和 `gradlew.bat`。

上传这个目录中的源码和文档，不要上传整个 Codex 工作目录、聊天附件或把 ZIP 本身当成仓库内容。`README.md` 应直接位于仓库首页，不能隔着一层 `ShiJu/` 才能看到。

请保留这些容易被误删的内容：

- `.github/`、`.gitignore` 等以点开头的文件和目录。
- `gradle/wrapper/gradle-wrapper.jar`：Gradle 启动所需。
- `app/src/main/assets/quotes.db`：应用内置离线词库。
- `licenses/hitokoto-source.zip`：固定版本的词库源数据及许可材料。

项目已设置 `.gitignore`。签名密钥、APK、构建缓存不应提交；APK 单独上传到 Releases。

## 2. 准备账号与客户端

1. 注册或登录自己的 GitHub 账号。
2. 从 GitHub Desktop 官网安装 GitHub Desktop，在客户端登录同一个账号。
3. 在客户端 Git 设置中填写自己的提交者姓名和邮箱。姓名可以使用你希望公开的署名；如果不希望公开邮箱，在 GitHub 网页 **Settings → Emails** 中启用邮箱隐私，复制页面提供的 GitHub `noreply` 邮箱。不要照抄别人的身份信息。

## 3. 将本地源码加入 GitHub Desktop

1. 打开 GitHub Desktop，点击 **File → Add local repository**。
2. 点击 **Choose**，选择第 1 步确认的 `ShiJu` 文件夹。
3. 如果提示这里不是 Git 仓库，点击提示中的 **create a repository here**，在原位置初始化。
4. 核对创建位置：最终仓库目录必须仍是已有的 `ShiJu` 文件夹。**优先保留此入口自动填入的名称和路径，不要再次选择同一个文件夹。** 若打开的是可以分别编辑 **Name** 与 **Local path** 的普通新建对话框，名称使用 `ShiJu`、父级位置使用 `ShiJu` 的父目录；若路径已锁定到原目录，则保持该路径。不要额外创建成 `ShiJu/ShiJu`。
5. 若有 **Initialize this repository with a README**，不要勾选；**Git ignore** 选择 **None**，**License** 选择 **None**。已有源码中的 README、忽略规则和许可已经备好，无需再次生成。
6. 点击 **Create repository**。如果选择目录时已识别为 Git 仓库，直接添加即可，不需要再次初始化。

## 4. 检查并提交第一版

1. 在 **Changes** 中浏览文件，确认没有 `.p12`、`.jks`、`.keystore`、密码文件、APK 或 `build` 缓存。
2. 确认 `README.md`、`LICENSE`、`.gitignore`、应用源码、Wrapper、词库与 `licenses/` 材料都已包含。
3. 如果尚有未提交文件，在左下角 **Summary** 填 `Initial open-source release`，点击 **Commit to main**。分支名不同，按钮会显示相应分支名；也可先将默认分支调整为 `main`。
4. 初始化可能已经建立首个提交。如果 **Changes** 为空且 **History** 已有初始提交，直接继续，无需重复提交。

## 5. 发布到 GitHub

1. 点击顶部 **Publish repository**。
2. **Name** 建议填 `shiju`；账号下已有同名仓库时，换一个未使用的名字。
3. **Description** 可填：`拾句：离线每日一言与英语学习 Android 应用`。
4. 要公开开源，请取消 **Keep this code private / Make code private** 的勾选。
5. 核对发布到自己的账号后，点击 **Publish repository**。上传完成后，点击 **View on GitHub**。
6. 在网页确认：首页直接显示拾句 README，`app/` 和 `licenses/` 等目录存在，仓库可见性是 **Public**。

Desktop 流程不必提前在 GitHub 网页创建同名空仓库。若提示同名仓库已存在，先确认是否曾创建过，不要为消除错误而删除已有仓库。

在仓库首页右侧 **About → 齿轮** 中，可补充简介，并添加 `android`、`java`、`offline`、`quotes`、`english-learning` 等主题标签。许可证沿用源码中的 AGPL v3，第三方文件按各自许可保留，不要另选 MIT 覆盖现有许可。

## 6. 发布可下载的 APK

先完成源码上传，再创建 Release，让源码标签与 APK 对应。

1. 打开仓库网页，进入 **Releases → Draft a new release**（首次可能显示 **Create a new release**）。
2. 在标签选项中输入 `v1.1.1`，新建标签；**Target** 选择刚上传完整源码所在的分支，通常为 `main`。如果标签已存在，先确认它对应本次源码，不要随意覆盖。
3. 标题填 `拾句 1.1.1`。
4. 打开本目录的 [1.1.1 发布说明](RELEASE_NOTES_1.1.1.md)，复制内容到发布说明框。
5. 在附件区域上传随附的 `ShiJu-1.1.1.apk`。它位于本地 `ShiJu` 源码文件夹外，与源码文件夹同处于 `outputs` 下。不要上传签名密钥。
6. 当前 APK 属于尚未实机验证的开发体验包，建议勾选 **This is a pre-release**。核对版本、源码目标和附件后，点击 **Publish release**。GitHub 会为标签提供源码 ZIP/TAR 下载；用户安装时应下载附件中的 APK。

附件是已有 **1.1.1 开发签名体验包**，不是本次重新构建的正式签名版本；此前通过编译、逻辑测试和签名检查，尚未进行真机或模拟器验证。发布说明中应保留这些范围说明。

正式长期发布应使用由你保管的发布密钥，并先完成设备验证。更换签名后的 APK 不能直接覆盖不同证书的旧安装；卸载前先导出收藏，卸载也会清除设置与英语答题进度。私钥不包含在源码中，也不要通过 GitHub 公开。

## 7. 以后怎样更新

修改本地 `ShiJu` 文件 → 在 Desktop 查看 **Changes** → 填写修改摘要 → **Commit** → **Push origin**。

发布新安装包时，同步修改 `app/build.gradle` 的 `versionName` 和递增的 `versionCode`，确认测试与 APK 对应，再为新提交创建新的版本标签和 Release。仅修改 README 等文档，不需要增加应用版本。

## 可选：使用 Git 命令行

此方法与 Desktop 二选一，不要在已经发布好的仓库上重复初始化或添加远端。

### A. 在 GitHub 创建空仓库

在 GitHub 点击 **New repository**，填写名称 `shiju`，选择 **Public**。**不要**勾选生成 README、`.gitignore` 或 License，然后点击 **Create repository**。复制页面显示的 HTTPS 仓库地址。

### B. 在本地创建提交

在资源管理器打开 `ShiJu`，在地址栏输入 `powershell` 并回车，确保终端位于源码根目录。依次执行：

```powershell
git --version
git init
```

若尚未配置提交身份，执行下面两条，将引号内文字替换为自己的信息。邮箱建议从 GitHub **Settings → Emails** 复制实际提供的 `noreply` 地址：

```powershell
git config user.name "你的公开署名"
git config user.email "从 GitHub 设置复制的 noreply 邮箱"
```

然后执行：

```powershell
git add .
git diff --cached --stat
git status --short
```

检查待提交清单，确认没有密钥或缓存。若误加入文件，先将它从暂存区移除并修正忽略规则，再继续。清单无误后执行：

```powershell
git commit -m "Initial open-source release"
git branch -M main
```

### C. 连接空仓库并推送

先把下一条命令的示例地址替换为 A 步复制的**你自己的实际仓库地址**：

```powershell
git remote add origin https://github.com/YOUR_USERNAME/shiju.git
git push -u origin main
```

按提示完成浏览器授权。GitHub 的 HTTPS Git 操作不使用账号密码；如果环境没有浏览器凭证管理器并要求口令，应使用有该仓库写入权限的个人访问令牌。不要把令牌写进远端 URL、命令示例或项目文件。

以后在本地依次执行 `git add .`、检查清单、`git commit -m "本次修改说明"`、`git push` 即可。APK 发布仍按前面的 Releases 步骤操作。

## 常见问题

- **首页看不到 README**：可能选到了 `ShiJu` 的父目录，导致多套一层目录。应让 `app/` 和 `README.md` 直接出现在仓库根目录。
- **`git` 不是可识别的命令**：先安装 Git for Windows，重新打开终端，或直接使用 GitHub Desktop。
- **`remote origin already exists`**：执行 `git remote -v` 查看现有地址；确认地址错误后才用 `git remote set-url origin 你的实际仓库地址` 修改，不要重复添加。
- **推送被拒绝，提示远端有本地没有的提交**：可能在网页提前生成了 README 或许可。先检查并整合远端已有内容，不要直接强制推送。首次上传创建未初始化的空仓库最省事。
- **签名密钥已经提交**：`.gitignore` 不能抹掉已有历史。暂停发布，处理泄露密钥并清理历史，仅删除当前文件不够。
- **APK 无法覆盖安装**：核对 Android 是否至少 5.0，以及旧安装与新 APK 的签名是否相同。不要为覆盖安装公开私钥。

## 官方参考

以下流程依据 GitHub 官方文档核对；核对日期：2026 年 11 月 28 日。

- [下载 GitHub Desktop](https://desktop.github.com/)
- [使用 GitHub Desktop 创建第一个仓库](https://docs.github.com/en/desktop/overview/creating-your-first-repository-using-github-desktop)
- [把本地仓库加入 GitHub Desktop](https://docs.github.com/en/desktop/adding-and-cloning-repositories/adding-a-repository-from-your-local-computer-to-github-desktop)
- [使用 GitHub Desktop 上传已有项目](https://docs.github.com/en/desktop/adding-and-cloning-repositories/adding-an-existing-project-to-github-using-github-desktop)
- [用命令行上传本地代码](https://docs.github.com/en/migrations/importing-source-code/using-the-command-line-to-import-source-code/adding-locally-hosted-code-to-github)
- [创建和管理 Releases](https://docs.github.com/en/repositories/releasing-projects-on-github/managing-releases-in-a-repository)
- [设置提交邮箱](https://docs.github.com/en/account-and-profile/setting-up-and-managing-your-personal-account-on-github/managing-email-preferences/setting-your-commit-email-address)
- [关于向 GitHub 身份验证](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/about-authentication-to-github)
