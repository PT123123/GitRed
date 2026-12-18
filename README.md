# GitRed

**把 GitHub 刷成小红书。** 一个用 Jetpack Compose 原生写的 Android 客户端：仓库 = 笔记，Star = 点赞，README = 正文。

> 每次打开 GitHub 都像在逛文档，于是我给它套了一层信息流：双列瀑布流、封面大图、作者头像、双击收藏。数据全部走 GitHub 公开 REST API，没有任何自建后端。

## 长什么样

| 首页瀑布流 | 笔记详情 | 我的 |
| --- | --- | --- |
| 双列错落卡片，封面用 GitHub 官方 OpenGraph 图 | 大图 + 简介 + Star/Fork/Issue + README 正文 | 本地收藏、Token 额度、深色模式 |

## 功能

- **瀑布流信息流**：`LazyVerticalStaggeredGrid` 双列错落，卡片高度由仓库名哈希决定，滑起来有节奏。
- **笔记封面**：直接取 `https://opengraph.githubassets.com/1/{owner}/{repo}`，每个仓库自带一张官方社交卡片，加载失败时退回渐变色 + 首字母占位。
- **四个频道**：推荐（高星且近期活跃）、趋势（近 5 个月冒头）、新星（近 1 个月的新仓库）、收藏（本地）。
- **详情页**：封面大图、语言标签（带官方语言色）、Star / Fork / Issue 数据、话题标签、README（Markdown 清洗成正文，可长按选择）。
- **双击收藏**：双击任意卡片即收藏，红色爱心角标，纯本地存储，不需要登录。
- **搜索**：按仓库名、作者、话题搜，等价于 GitHub 搜索语法的简化版。
- **Token 可选**：不登录也能用（60 次/小时）；在「我的」里填一个带 `read:user` 的 Personal Access Token，额度升到 5000 次/小时，还能显示自己的头像和仓库数。
- **深色 / 浅色主题**，默认深色。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.0.21 |
| UI | Jetpack Compose（BOM 2024.10.01）+ Material 3 |
| 图片 | Coil 2.7 |
| 网络 | OkHttp 4.12 + `org.json` 手写解析 |
| 架构 | 单 Activity + ViewModel + StateFlow，无第三方 DI |
| 构建 | AGP 8.7.3 / Gradle 8.13 / JDK 17 / minSdk 24 / targetSdk 35 |

整个 App 只有 11 个文件，没有 Room、没有 Hilt、没有 Navigation 库——页面切换就是三个状态位：

```kotlin
when {
    detail != null -> DetailScreen(...)
    tab == 3 -> ProfileScreen(...)
    tab == 1 -> SearchScreen(...)
    else -> FeedScreen(...)
}
```

## 构建

```bash
git clone https://github.com/PT123123/GitRed.git
cd GitRed
# 指向你的 Android SDK
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew :app:assembleDebug
```

APK 产物：`app/build/outputs/apk/debug/app-debug.apk`

## 目录

```
app/src/main/java/com/ted/gitred/
├── MainActivity.kt          # Graph 容器 / 主题 / 底部导航 / 页面切换
├── data/
│   ├── Repo.kt              # 仓库模型（= 一条笔记）+ OpenGraph 封面地址
│   ├── GithubApi.kt         # 搜索、单仓库、README、当前用户、限流查询
│   ├── Prefs.kt             # Token、主题、收藏集合
│   └── FavStore.kt          # 收藏的全局 StateFlow
└── ui/
    ├── FeedScreen.kt        # 瀑布流 + 笔记卡片 + 封面组件
    ├── DetailScreen.kt      # 笔记详情 + README 渲染
    ├── SearchScreen.kt      # 搜索
    ├── ProfileScreen.kt     # 我的 / Token / 主题
    ├── FeedViewModel.kt     # 频道与分页
    ├── Common.kt            # 数字格式化、语言配色、Markdown 清洗
    └── theme/Theme.kt       # 小红书红 + 深色配色
```

## 说明

- 面向 GitHub 公开 API，未做认证代理，限流就是限流，请自备 Token。
- 封面与头像直接来自 GitHub 域名，离线时展示占位。
- 这是个致敬性质的小玩具，和 GitHub、小红书官方都没有关系。

## License

MIT
