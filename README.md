# GitRed

**把 GitHub 刷成小红书。** 用 Jetpack Compose 原生写的 Android 客户端：仓库 = 笔记，Star = 点赞，README = 正文。

> 每次打开 GitHub 都像在逛文档，于是给它套了一层信息流：双列瀑布流、封面大图、作者头像、双击爱心收藏、关注作者看动态。数据全部走 GitHub 公开 REST API，没有任何自建后端。

| 瀑布流 | 笔记详情 | 我的 |
| --- | --- | --- |
| 5 个频道 + 语言筛选 + 双击爱心 | README 图集、作者其他项目、话题可点、本机笔记 | 收藏/关注/笔记计数、兴趣画像、Token、深色模式 |

## v1.4.0 新增

- **已读去重（持久化布隆过滤器）**：刷到过的仓库会被记进一张 512 KB 的位图（`2^22` bit、3 次哈希、FNV-1a + avalanche 稳定哈希），重启、杀进程、清缓存后依然生效；再次刷新时先过一遍过滤器，见过的直接不进瀑布流。2 万条规模下实测 5 万次判定误判 0 次。
- **翻页游标**：每个频道 × 每种语言单独记「翻到第几页」，**「换一批」是往后翻一页**，不是把第一页重新拿一遍；GitHub 搜索上限 33 页（1000 条），翻到底自动绕回第 1 页。
- **整页刷过自动补页**：一页 30 条如果全被过滤器挡掉，会自动继续往后翻，最多补 4 页，不会停在空白页。
- **可清空**：「我的 → 已读去重」显示已记录条数，一键清空（连翻页游标一起重置）。
- 落盘是原子写（先写 `.tmp` 再 rename），断电最多丢最近一批，不会写出半张位图。

为什么不选布谷鸟：这里只判「见过 / 没见过」，从不删单条，布隆在同样内存下误判率更低；布谷鸟要多一套搬移逻辑和指纹表，代码量和内存都更大。

## v1.3.0 新增

- **README 摘要进正文**：跳过徽章、图片、标题和套话，抽 README 开头几段真正介绍项目的文字，直接放在详情页正文里，不用往下翻。
- **正文翻译**：摘要和简介可一键译成中文（MyMemory 免 Key 公共接口），按 400 字节分段，译文缓存在本机；可在「我的」里开自动翻译或清缓存。翻译失败保留原文并提示，不伪造译文。
- **访问加速**：「我的 → 访问加速」可选直连 / gh-proxy.com / gh-proxy.org / v6 节点，也能填自定义前缀；GitHub API 和 GitHub 系图片先走镜像，失败自动回退直连。内置节点都实测过（ghproxy.net、akams 实测不通，未内置）。

## v1.2.0 新增

- **详情页照「小Git书」重排**：顶部作者头像 + 红色「关注作者」+ 分享；README 图集大图轮播；蓝色话题标签；GitHub Star 卡片；「浏览源码与动态」入口；底部固定操作条（说点什么 / 收藏 / 笔记 / 评论 / 分享）。
- **本地评论区**：详情页可以写评论，只存本机，重启仍在；截图里「共 N 条评论 / 还没有评论，来聊聊吧」的交互照搬，但不伪造别人的评论。
- **源码与动态**：详情页拉最近 3 次提交 + 最近 1 个 Release（GitHub 公开 REST），点一条直接跳浏览器。
- **火花社区**：底部导航加「社区」页——火花话题（本机兴趣画像生成）、发现小组（按兴趣分组）、小组动态（关注作者的新仓库 + 本机评论/笔记合流），支持全部/讨论/笔记/仓库动态筛选和最火/最新切换。数据不上传，不接第三方后端。
- 标题优先取 README 里带中文的一级标题，没有就退回仓库名。

## v1.1.0 新增

- **关注频道**：详情页一键关注作者，回到首页「关注」就是 TA 们最近 push 的仓库合流，按更新时间倒序（最多 12 位作者 × 6 个仓库，过滤归档仓库）。
- **README 图集**：详情页把 README 里前 6 张 `![](…)` / `<img src>` 抽出来做横滑轮播，没图就退回 OpenGraph 封面。
- **兴趣画像**：本机记录你看过的话题和语言，推荐页用 `ln(stars) + 0.5 × 命中话题数` 重排——不联网、不上传、可在「我的」里一键清除。
- **作者其他项目**：详情页底部横向展示同一作者的另外 3 个仓库，点了直接换笔记。
- **话题可点**：`#compose` 之类的标签点一下就去搜索，形成「笔记 → 话题 → 更多笔记」的探索闭环。
- **本机笔记**：给笔记写一句「为什么收藏它」，只存本机，加密不算、上传不会。
- **语言筛选**：全部 / Kotlin / Python / TypeScript / JavaScript / Go / Rust / C++。
- **搜索历史**：最近 6 条关键词一键复搜。
- **系统分享**：把仓库分享成一段带链接的文本。
- **阅读位置保持**：从详情页返回瀑布流不跳回顶部；只有换频道/换语言才回顶。
- 频道从 4 个变 5 个：**关注 / 推荐 / 趋势 / 新星 / 收藏**。

## 和「小Git书」们的区别

GitHub 上已有同类玩具（[bigww41/xiaogit](https://github.com/bigww41/xiaogit) 的网页版 + 插件、[WangShen007/xiaogitbook](https://github.com/WangShen007/xiaogitbook) 的 WebView 外壳），这版参考了它们的产品结构，但实现路线不同：

| | 小Git书（网页/WebView） | GitRed |
| --- | --- | --- |
| 形态 | 网页页面 / WebView 包壳 | **纯 Kotlin + Jetpack Compose 原生**，无 WebView |
| 内容来源 | 24 个精选仓库快照 + 人工写的中文标题 | 全站实时检索（`stars` / `created` / `pushed` 组合查询），无人工挑选 |
| 阅读体验 | 网页滚动 | 原生瀑布流、`LazyStaggeredGrid` 复用、阅读位置保持、系统分享 |
| 个性化 | 兴趣画像 + 可选 AI 解读 | 本机兴趣画像重排推荐页；**不接任何第三方 AI**，不产生额外数据外传 |
| 依赖 | 本地 Node 服务 / 部署站点 | 单 APK，装完即用，只依赖 GitHub 公开 API |

取舍很清楚：不追求「精选编辑」，而是把 GitHub 搜索当成推荐引擎；不用 WebView，是为了瀑布流的手感和动效。

## 功能全表

- **瀑布流信息流**：双列错落，卡片高度由仓库名哈希决定，滑起来有节奏。
- **封面**：直接取 `https://opengraph.githubassets.com/gitred-v1/{owner}/{repo}`，加载失败退回渐变色 + 首字母。
- **详情页**：README 图集轮播 / 封面、语言标签（官方语言色）、Star/Fork/Issue、话题、README 正文清洗（可长按选择，超 600 字折叠）、License + 体积、去 GitHub Star。
- **双击收藏**：双击任意卡片，白色爱心放大回落，收藏后红心常驻，纯本地。
- **搜索**：仓库 / 作者 / 话题，带历史。
- **Token 可选**：不登录 60 次/小时；填带 `read:user` 的 PAT 升到 5000 次/小时，并显示自己的头像和仓库数。
- **深色 / 浅色主题**，默认深色。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.0.21 |
| UI | Jetpack Compose（BOM 2024.10.01）+ Material 3 |
| 图片 | Coil 2.7 |
| 网络 | OkHttp 4.12 + `org.json` 手写解析 |
| 架构 | 单 Activity + ViewModel + StateFlow，无第三方 DI |
| 构建 | AGP 8.7.3 / Gradle 8.13 / minSdk 24 / compileSdk 35 |

12 个 Kotlin 文件，没有 Room、没有 Hilt、没有 Navigation——页面切换就是几个状态位：

```kotlin
when {
    detail != null -> DetailScreen(...)
    tab == 3 -> ProfileScreen(...)
    tab == 1 -> SearchScreen(...)
    else -> FeedScreen(...)
}
```

本地状态用 `SharedPreferences` + 内存 `StateFlow`（收藏、关注、笔记、兴趣画像、搜索历史各一个），改完立刻反映到 UI。

## 构建

```bash
git clone <本仓库地址>
cd GitRed
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :app:assembleDebug
```

Release 签名复用一个本地 keystore（`app/build.gradle.kts` 里读 `%USERPROFILE%\keystores\debug.keystore`，不存在就退回 debug 签名）。

## 目录

```
app/src/main/java/io/gitred/app/
├── MainActivity.kt          # Graph 容器 / 主题 / 底部导航 / 页面切换 / 瀑布流位置
├── data/
│   ├── Repo.kt              # 仓库模型（= 一条笔记）+ OpenGraph 封面地址
│   ├── GithubApi.kt         # 搜索、单仓库、README、当前用户、作者仓库、限流
│   ├── Prefs.kt             # Token、主题、收藏、关注、笔记、评论、兴趣画像、搜索历史
│   ├── FavStore.kt          # FavStore / FollowStore / NoteStore / TopicStore
│   ├── CommentStore.kt      # 本机评论（只存这台设备）
│   ├── Mirror.kt            # GitHub API / 图片镜像与回退
│   ├── Translator.kt        # MyMemory 分段翻译
│   └── SeenFilter.kt        # 已读去重：持久化布隆过滤器（512 KB 位图）
└── ui/
    ├── FeedScreen.kt        # 5 频道 + 语言筛选 + 瀑布流 + 笔记卡片（双击爱心）
    ├── CommunityScreen.kt   # 火花社区：话题 / 小组 / 动态
    ├── DetailScreen.kt      # 小Git书式详情：图集、Star 卡片、动态、评论、笔记
    ├── SearchScreen.kt      # 搜索 + 历史
    ├── ProfileScreen.kt     # 计数、兴趣画像、Token、主题
    ├── FeedViewModel.kt     # 频道分派、分页、兴趣重排
    ├── Common.kt            # 格式化、语言配色、Markdown 清洗/取图、系统分享
    └── theme/Theme.kt       # 小红书红 + 深色配色
```

## 版本

| 版本 | 内容 |
| --- | --- |
| v1.0.0 | 瀑布流、4 频道、详情、搜索、收藏、Token、深色 |
| v1.1.0 | 关注频道、README 图集、兴趣画像、作者其他项目、话题跳转、本机笔记、语言筛选、搜索历史、系统分享、位置保持 |
| v1.2.0 | 小Git书式详情页与评论区、本地评论、源码与动态、火花社区页 |
| v1.3.0 | README 摘要进正文、正文翻译与缓存、GitHub 镜像加速与自动回退 |
| v1.3.1 | 包名脱敏为 `io.gitred.app`、关于页改为中性链接 |
| v1.4.0 | 已读去重（持久化布隆过滤器）、翻页游标、整页刷过自动补页 |

## 说明

- 面向 GitHub 公开 API，未做认证代理，限流就是限流，请自备 Token。
- 封面与头像直接来自 GitHub 域名，离线时展示占位。
- 致敬性质的小玩具，和 GitHub、小红书官方都没有关系。

## License

MIT
