package com.ted.gitred.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ted.gitred.Graph
import com.ted.gitred.data.CommentStore
import com.ted.gitred.data.FavStore
import com.ted.gitred.data.FollowStore
import com.ted.gitred.data.NoteStore
import com.ted.gitred.data.Repo
import com.ted.gitred.data.RepoUpdate
import com.ted.gitred.data.TopicStore
import com.ted.gitred.data.Translator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LinkBlue = Color(0xFF3B82F6)

@Composable
fun DetailScreen(
    repo: Repo,
    onBack: () -> Unit,
    onOpenRepo: (Repo) -> Unit,
    onTopic: (String) -> Unit
) {
    val context = LocalContext.current
    val favorites by FavStore.favorites.collectAsStateWithLifecycle()
    val following by FollowStore.following.collectAsStateWithLifecycle()
    val notes by NoteStore.notes.collectAsStateWithLifecycle()
    val commentsStore by CommentStore.comments.collectAsStateWithLifecycle()
    val favorited = favorites.contains(repo.fullName)
    val isFollowed = following.any { it.equals(repo.owner, ignoreCase = true) }
    val myNote = notes[repo.fullName].orEmpty()
    val comments = commentsStore[repo.fullName].orEmpty()

    var rawReadme by remember(repo.fullName) { mutableStateOf("") }
    var readme by remember(repo.fullName) { mutableStateOf<String?>(null) }
    var images by remember(repo.fullName) { mutableStateOf<List<String>>(emptyList()) }
    var updates by remember(repo.fullName) { mutableStateOf<List<RepoUpdate>>(emptyList()) }
    var expanded by remember(repo.fullName) { mutableStateOf(false) }
    var showNote by remember(repo.fullName) { mutableStateOf(false) }
    var showComment by remember(repo.fullName) { mutableStateOf(false) }
    var commentDraft by remember(repo.fullName) { mutableStateOf("") }
    var authorRepos by remember(repo.owner) { mutableStateOf<List<Repo>>(emptyList()) }
    var translatedIntro by remember(repo.fullName) { mutableStateOf<String?>(null) }
    var translatedSummary by remember(repo.fullName) { mutableStateOf<String?>(null) }
    var showTranslation by remember(repo.fullName) { mutableStateOf(false) }
    var translating by remember(repo.fullName) { mutableStateOf(false) }
    var translateError by remember(repo.fullName) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    val autoTranslate = remember { Graph.prefs.autoTranslate }

    BackHandler { onBack() }

    LaunchedEffect(repo.fullName) {
        val raw = withContext(Dispatchers.IO) {
            runCatching { Graph.api.getReadme(repo.fullName) }.getOrNull().orEmpty()
        }
        rawReadme = raw
        images = markdownImages(raw, 6)
        readme = cleanMarkdown(raw)
        TopicStore.bump(repo.topics + repo.language)
        updates = withContext(Dispatchers.IO) {
            runCatching { Graph.api.recentUpdates(repo.fullName) }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(repo.owner) {
        authorRepos = withContext(Dispatchers.IO) {
            runCatching { Graph.api.userRepos(repo.owner, 6) }
                .getOrDefault(emptyList())
                .filter { it.fullName != repo.fullName }
                .take(3)
        }
    }

    val intro = repo.description.ifBlank {
        readme?.lineSequence()?.firstOrNull { it.isNotBlank() }.orEmpty()
    }
    val rawSummary = readmeSummary(rawReadme, repo)
    val summary = if (intro.isNotBlank() && rawSummary.startsWith(intro.take(24)))
        rawSummary.removePrefix(intro).trim() else rawSummary
    val displayIntro = if (showTranslation) translatedIntro ?: intro else intro
    val displaySummary = if (showTranslation) translatedSummary ?: summary else summary

    val translateBody: () -> Unit = {
        if (intro.isNotBlank() || summary.isNotBlank()) {
            val allDone = translatedIntro != null && translatedSummary != null
            if (allDone) {
                showTranslation = !showTranslation
            } else {
                translating = true
                translateError = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val ti = if (intro.isBlank()) "" else translatedIntro ?: translateCached(intro)
                            val ts = if (summary.isBlank()) "" else translatedSummary ?: translateCached(summary)
                            ti to ts
                        }
                    }
                    result.onSuccess { (ti, ts) ->
                        translatedIntro = ti
                        translatedSummary = ts
                        showTranslation = true
                    }.onFailure { e ->
                        translateError = "翻译失败：${e.message ?: "网络不通"}，下面显示原文"
                    }
                    translating = false
                }
            }
        }
    }

    LaunchedEffect(repo.fullName, rawReadme, autoTranslate) {
        if (autoTranslate && (intro.isNotBlank() || summary.isNotBlank()) &&
            !Translator.isMostlyChinese(intro + summary)
        ) {
            if ((translatedIntro == null || translatedSummary == null) &&
                translateError == null && !translating
            ) translateBody()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部：作者 + 标题 + 红色关注 + 分享（小Git书同款）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "返回", tint = MaterialTheme.colorScheme.onSurface)
            }
            Avatar(url = repo.avatarUrl, fallback = repo.owner, size = 26)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repo.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "项目详情",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                onClick = {
                    val added = FollowStore.toggle(repo.owner)
                    Toast.makeText(
                        context,
                        if (added) "已关注 ${repo.owner}" else "已取消关注",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                shape = RoundedCornerShape(50),
                color = if (isFollowed) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 2.dp)
            ) {
                Text(
                    text = if (isFollowed) "已关注" else "关注作者",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFollowed) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            IconButton(onClick = {
                shareText(
                    context,
                    "${repo.fullName} · ${repo.description}\n${repo.htmlUrl}\n\n来自 GitRed（把 GitHub 刷成小红书）",
                    repo.fullName
                )
            }) {
                Icon(Icons.Filled.Share, contentDescription = "分享", tint = MaterialTheme.colorScheme.onSurface)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll)
        ) {
            // 大图 / README 图集
            if (images.isNotEmpty()) {
                val pagerState = rememberPagerState(pageCount = { images.size })
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    ) { page ->
                        MirrorImage(
                            url = images[page],
                            contentDescription = "配图 ${page + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.5f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1}/${images.size}",
                            color = Color.White,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    RepoCover(
                        repo = repo,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                // 中文标题优先取 README 里带中文的一级标题
                Text(
                    text = headlineOf(rawReadme, repo),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${repo.owner}/${repo.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (displayIntro.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = displayIntro,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NonLazyTag("#${repo.language.ifBlank { "开源" }}", onTopic)
                    if (repo.license.isNotBlank() && repo.license != "NOASSERTION") {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Text(
                                text = repo.license,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                if (repo.topics.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        repo.topics.take(10).forEach { tag -> NonLazyTag("#$tag", onTopic) }
                    }
                }

                if (displaySummary.isNotBlank()) {
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(13.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "README 摘要",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LinkBlue
                                )
                                Spacer(Modifier.weight(1f))
                                if (translating) {
                                    CircularProgressIndicator(
                                        strokeWidth = 1.5.dp,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text("翻译中", style = MaterialTheme.typography.labelSmall, color = LinkBlue)
                                } else {
                                    Text(
                                        text = if (showTranslation) "看原文" else "翻译成中文",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LinkBlue,
                                        modifier = Modifier.clickable { translateBody() }
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = displaySummary,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 21.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (showTranslation) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "机器翻译 · MyMemory · 结果只存本机",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (translateError != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    translateError!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(14.dp))

                // GitHub Star 卡片
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openUrl(context, repo.htmlUrl) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(url = repo.avatarUrl, fallback = repo.owner, size = 24)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("GitHub Star", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "在 GitHub 上给 ${repo.name} 点个星",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            tint = Color(0xFFF5A623),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(formatCount(repo.stars), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(22.dp))
                Text("浏览源码与动态", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { openUrl(context, repo.htmlUrl) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("</>", fontSize = 11.sp, color = LinkBlue, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("查看 GitHub 仓库", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = "${repo.fullName} · 更新于 ${repo.updatedAt.ifBlank { "—" }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (updates.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    updates.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable { openUrl(context, item.url) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(shape = RoundedCornerShape(50), color = LinkBlue.copy(alpha = 0.14f)) {
                                    Text(
                                        item.kind,
                                        fontSize = 10.sp,
                                        color = LinkBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    item.date,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showNote = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (myNote.isBlank()) "＋ 写私人笔记（只存在本机）" else "📝 $myNote",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (myNote.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text("›", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (authorRepos.isNotEmpty()) {
                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = "${repo.owner} 的其他项目",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(authorRepos) { other ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .width(150.dp)
                                    .clickable { onOpenRepo(other) }
                            ) {
                                Column {
                                    RepoCover(
                                        repo = other,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(78.dp)
                                    )
                                    Column(modifier = Modifier.padding(9.dp)) {
                                        Text(
                                            other.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "★ ${formatCount(other.stars)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(16.dp))

                // 评论区（本机）
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("共 ${comments.size} 条评论", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        Toast.makeText(context, "评论只存在这台设备上", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "刷新评论",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (comments.isEmpty()) {
                    Text(
                        text = "还没有评论，来聊聊吧",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    comments.reversed().forEach { c ->
                        Row(modifier = Modifier.padding(vertical = 8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("我", fontSize = 11.sp, color = LinkBlue, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.author, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        c.time,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(c.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("README", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    if ((readme?.length ?: 0) > 600) {
                        Text(
                            text = if (expanded) "收起" else "展开全文",
                            style = MaterialTheme.typography.bodySmall,
                            color = LinkBlue,
                            modifier = Modifier.clickable { expanded = !expanded }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        when {
                            readme == null -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("正在读 README…", style = MaterialTheme.typography.bodySmall)
                            }
                            readme!!.isBlank() -> Text(
                                text = "这个仓库没写 README，去 GitHub 上看看吧。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            else -> SelectionContainer {
                                Text(
                                    text = if (expanded) readme!!.take(16000) else readme!!.take(600) + if (readme!!.length > 600) "…" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    lineHeight = 22.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "${repo.license} · ${repo.sizeKb / 1024} MB · Star ${formatCount(repo.stars)} · Fork ${formatCount(repo.forks)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(18.dp))
            }
        }

        // 底部固定操作条
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showComment = true }
                ) {
                    Text(
                        "说点什么...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = {
                    val added = FavStore.toggle(repo.fullName)
                    Toast.makeText(context, if (added) "已收藏" else "取消收藏", Toast.LENGTH_SHORT).show()
                }) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "收藏",
                        tint = if (favorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showNote = true }) {
                    Icon(
                        Icons.Filled.Create,
                        contentDescription = "写笔记",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showComment = true }) {
                    Icon(
                        Icons.Filled.Email,
                        contentDescription = "评论",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    shareText(context, "${repo.fullName}\n${repo.htmlUrl}", repo.fullName)
                }) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = "分享",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showNote) {
        var draft by remember { mutableStateOf(myNote) }
        AlertDialog(
            onDismissRequest = { showNote = false },
            title = { Text("写私人笔记") },
            text = {
                Column {
                    Text(
                        "为什么收藏它、准备怎么用——只保存在这台设备上。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text("例如：把它的瀑布流实现扒下来抄一遍") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    NoteStore.set(repo.fullName, draft)
                    showNote = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showNote = false }) { Text("取消") }
            }
        )
    }

    if (showComment) {
        AlertDialog(
            onDismissRequest = { showComment = false },
            title = { Text("说点什么吧") },
            text = {
                Column {
                    Text(
                        "评论保存在本机，刷新或重启都还在；不会发给 GitHub 或其他人。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text("聊聊这个项目能拿来干嘛…") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (commentDraft.isNotBlank()) CommentStore.add(repo.fullName, commentDraft)
                    commentDraft = ""
                    showComment = false
                }) { Text("发布") }
            },
            dismissButton = {
                TextButton(onClick = { showComment = false }) { Text("取消") }
            }
        )
    }
}

/** 先读本机缓存，没缓存才请求翻译服务，并把结果写回缓存。 */
private fun translateCached(text: String): String {
    val key = Translator.cacheKey(text)
    return Graph.prefs.translationOf(key).ifBlank {
        Translator.translate(text).also { Graph.prefs.setTranslation(key, it) }
    }
}

/** README 的一级标题里若有中文，拿它当「小红书标题」，否则退回仓库名。 */
private fun headlineOf(raw: String, repo: Repo): String {
    val withCjk = Regex("(?m)^#{1,3}\\s+(.+)").findAll(raw)
        .map { it.groupValues[1].trim() }
        .firstOrNull { it.any { c -> c.code in 0x4E00..0x9FFF } }
    return withCjk?.take(48)?.ifBlank { repo.name } ?: repo.name
}

@Composable
private fun NonLazyTag(text: String, onClick: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = LinkBlue.copy(alpha = 0.10f),
        modifier = Modifier.clickable { onClick(text.removePrefix("#")) }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = LinkBlue,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
