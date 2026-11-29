# 拾句网站与交互预览

纯 HTML、CSS 和 JavaScript 网站，无 npm 依赖。介绍 Android 应用，并提供每日一言、英语学习、收藏和外观的浏览器体验；它是网页重现，不是 Android 模拟器，也不能代替手机上的运行验证。

## 本地打开

安装 Node.js 后，在仓库根目录运行：

```sh
node website/server.mjs
```

在同一台电脑的浏览器打开 `http://127.0.0.1:4173/`。终端保持运行，按 `Ctrl+C` 停止。服务仅监听本机地址；本地预览不会将网站发布到互联网。网页、题库和照片均随本目录提供，本地启动后无需访问第三方图片或字体服务。

## 内容与数据

- 中文预览使用从实际词库选出的 **48 条真实样本**，来源对照见 `data/quotes-provenance.json`；Android 应用包含 10,489 条句子、12 个分类。
- 英语使用完整的 **96 个例句、24 篇阅读、48 道题**，内容来自应用的固定题库；语序、主句时态、从句类型同时筛选，阅读独立选篇。提交题目后显示固定答案、原文证据和解析。
- 网页收藏、外观与答题进度保存在当前浏览器的本地存储，与 Android 应用数据不互通。更换浏览器、切换网站地址或清除站点数据后，原数据不会随之迁移；浏览器禁用存储时也无法保证保存。收藏文本暂不支持导入。
- 每日推荐以浏览器本地日期为依据，与 Android 当日结果可能不同。复制、分享、文件下载和图片选择受浏览器权限与能力影响，操作方式与 Android 系统入口不同。

Android 体验包从 [GitHub Release](https://github.com/djiFPVFDM/ShiJu/releases/download/v1.1.1/ShiJu-1.1.1.apk) 下载；[GitHub 仓库源码 ZIP](https://github.com/djiFPVFDM/ShiJu/archive/refs/heads/main.zip) 始终对应 main 分支。downloads/ 仅保留网站所需的许可和来源说明。APK 使用开发签名，尚未完成真机或模拟器验证；自行构建或更换签名的包通常不能直接覆盖安装已有体验包，切换签名前先导出收藏。网页可交互不代表 Android 已通过设备测试。

## 手动发布到 GitHub Pages

仓库提供 [pages.yml](../.github/workflows/pages.yml)，网站或工作流推送到 main 后会自动发布，也可在 Actions 页面手动运行。首次部署前，需在 **Settings → Pages → Build and deployment → Source** 选择 **GitHub Actions**。

1. 将 `website/` 与 `.github/workflows/pages.yml` 提交并推送到 GitHub 仓库的默认分支（本项目本地为 `main`）。
2. 打开仓库 **Settings → Pages**，在 **Build and deployment → Source** 选择 **GitHub Actions**。
3. 打开 **Actions → Deploy ShiJu website → Run workflow**，选择 `main`，点击 **Run workflow**。若按钮未出现，先确认工作流已在默认分支，且仓库已允许 Actions 运行。
4. 等待任务成功，再从运行记录中的 **github-pages** 部署链接，或 **Settings → Pages** 查看实际网址。本项目没有预设或虚构已上线地址。
5. 修改网站后提交并推送到 main，工作流会自动重新发布；也可在 Actions 页面手动运行。

工作流直接将 website/ 目录作为静态站点发布，无需 npm 安装或构建。在线地址为 [https://djifpvfdm.github.io/ShiJu/](https://djifpvfdm.github.io/ShiJu/)；首次部署完成后以 GitHub Pages 设置和 Actions 日志显示的地址为准。

## 素材与许可

网站原创代码与项目文档适用仓库的 [GNU AGPL v3](../LICENSE)。中文词库保留上游许可、来源和原作品权利说明，见 [第三方通知](../THIRD_PARTY_NOTICES.md)。

山水与森林照片是独立的第三方作品，依据 **Unsplash License** 使用和分发，不因随网站发布而变为 AGPL。摄影师、官方作品页面、本地文件和校验值见 [ASSET_NOTICES.md](ASSET_NOTICES.md)。复制或重新发布网站时请保留这些来源与许可材料。

部署步骤参考 [GitHub Pages 自定义工作流官方说明](https://docs.github.com/en/pages/getting-started-with-github-pages/using-custom-workflows-with-github-pages)。
