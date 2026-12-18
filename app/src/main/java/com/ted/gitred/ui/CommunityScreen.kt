package com.ted.gitred.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ted.gitred.Graph
import com.ted.gitred.data.Comment
import com.ted.gitred.data.CommentStore
import com.ted.gitred.data.FollowStore
import com.ted.gitred.data.NoteStore
import com.ted.gitred.data.Repo
import com.ted.gitred.data.TopicStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface CommunityItem {
    data class Talk(val comment: Comment) : CommunityItem
    data class Note(val repo: String, val text: String) : CommunityItem
    data class RepoFeed(val repo: Repo) : CommunityItem
}

/**
 * 火花工坊式的社区页：话题 / 小组 / 动态。
 * 没有自建后端——话题和小组从本机兴趣画像长出来，动态来自关注作者和本机讨论。
 */
@Composable
fun CommunityScreen(
    onOpenRepo: (Repo) -> Unit,
    onOpenByName: (String) -> Unit,
    onTopic: (String) -> Unit,
    onFindRepo: () -> Unit
) {
    val context = LocalContext.current
    val topics by TopicStore.topics.collectAsStateWithLifecycle()
    val following by FollowStore.following.collectAsStateWithLifecycle()
    val comments by CommentStore.comments.collectAsStateWithLifecycle()
    val notes by NoteStore.notes.collectAsStateWithLifecycle()

    var refreshKey by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var items by remember { mutableStateOf<List<CommunityItem>>(emptyList()) }
    var filter by remember { mutableIntStateOf(0) }
    var hot by remember { mutableStateOf(false) }
    var topicPage by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        loading = true
        val names = FollowStore.following.value.take(6)
        val repos = withContext(Dispatchers.IO) {
            names.flatMap { login ->
                runCatching { Graph.api.userRepos(login, 5) }.getOrDefault(emptyList())
            }
                .filter { !it.archived }
                .distinctBy { it.id }
                .take(12)
        }
        val merged = ArrayList<CommunityItem>()
        CommentStore.recent(12).forEach { merged.add(CommunityItem.Talk(it)) }
        NoteStore.notes.value.toList().asReversed().take(6).forEach { (repo, text) ->
            merged.add(CommunityItem.Note(repo, text))
        }
        repos.forEach { merged.add(CommunityItem.RepoFeed(it)) }
        items = merged
        loading = false
    }

    val visible = items.filter { item ->
        when (filter) {
            1 -> item is CommunityItem.Talk
            2 -> item is CommunityItem.Note
            3 -> item is CommunityItem.RepoFeed
            else -> true
        }
    }.let { list -> if (hot) list.sortedByDescending { if (it is CommunityItem.RepoFeed) it.repo.stars else 0 } else list }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("火花社区", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(
                    "话题、小组、动态 · 来自你的 GitHub 和这台设备",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { refreshKey++ }) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "换一批动态",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        SectionHead("火花话题", "大家正在聊的事", "换一批") { topicPage++ }
        Spacer(Modifier.height(8.dp))
        val allTags = (topics.keys.toList() + listOf("ai", "compose", "kotlin", "rust", "android", "web", "python"))
            .distinct()
        val shownTags = if (allTags.isEmpty()) emptyList() else
            (0 until minOf(8, allTags.size)).map { allTags[(it + topicPage * 3) % allTags.size] }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            shownTags.forEach { tag ->
                val count = topics[tag] ?: 0
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { onTopic(tag) }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Text("#$tag", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF3B82F6))
                        Text(
                            if (count > 0) "$count 次阅读 · 聊起来" else "点击逛逛",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        SectionHead("发现小组", "按你的兴趣生成，不上传", null) {}
        Spacer(Modifier.height(8.dp))
        val groupNames = (topics.keys.take(2) + listOf("AI 工具", "Android", "前端", "开源碎片")).take(4)
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            groupNames.forEachIndexed { index, name ->
                val count = topics[name] ?: (comments.size + notes.size)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTopic(name) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    listOf(
                                        Color(0xFF3B82F6), Color(0xFFFF2E4D),
                                        Color(0xFF8B5CF6), Color(0xFF10B981)
                                    )[index % 4].copy(alpha = 0.18f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                name.take(1).uppercase(),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = listOf(
                                    Color(0xFF3B82F6), Color(0xFFFF2E4D),
                                    Color(0xFF8B5CF6), Color(0xFF10B981)
                                )[index % 4]
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$name 小组", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                "$count 条本机动态 · 点进去找同好仓库",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("小组动态", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "真实使用、提问和经验，评论直接展开给你看",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable(onClick = onFindRepo)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("发起讨论", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("全部", "讨论", "笔记", "仓库动态").forEachIndexed { index, label ->
                val active = filter == index
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { filter = index }
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                if (hot) "最火" else "最新",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF3B82F6),
                modifier = Modifier.clickable { hot = !hot }
            )
        }
        Spacer(Modifier.height(8.dp))

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            }
        } else if (visible.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("这里还没热闹起来", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    "去详情页关注作者、写一条评论，动态就会出现在你这台设备上。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visible.forEach { item ->
                    when (item) {
                        is CommunityItem.Talk -> {
                            val c = item.comment
                            CommunityCard(
                                tag = "讨论",
                                title = c.repo.substringAfterLast('/') + " · 一条本机讨论",
                                text = c.text,
                                meta = "${c.author} · ${c.time}",
                                onClick = { onOpenByName(c.repo) }
                            )
                        }
                        is CommunityItem.Note -> {
                            CommunityCard(
                                tag = "笔记",
                                title = item.repo.substringAfterLast('/') + " · 私人笔记",
                                text = item.text,
                                meta = "只在这台设备上",
                                onClick = { onOpenByName(item.repo) }
                            )
                        }
                        is CommunityItem.RepoFeed -> {
                            val repo = item.repo
                            CommunityCard(
                                tag = "仓库动态",
                                title = repo.fullName,
                                text = repo.description.ifBlank { "${repo.language} · 最近有更新" },
                                meta = "更新于 ${repo.updatedAt} · ★ ${formatCount(repo.stars)}",
                                onClick = { onOpenRepo(repo) }
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SectionHead(title: String, subtitle: String? = null, action: String?, onAction: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        if (action != null) {
            Text(
                action,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF3B82F6),
                modifier = Modifier.clickable(onClick = onAction)
            )
        }
    }
    if (subtitle != null) {
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun CommunityCard(tag: String, title: String, text: String, meta: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(50), color = Color(0xFF3B82F6).copy(alpha = 0.14f)) {
                    Text(
                        tag,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF3B82F6),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (tag == "仓库动态") Icons.Filled.Star else Icons.Filled.Email,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    meta + " · 参与讨论 ›",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
