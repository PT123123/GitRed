package io.gitred.app.ui

import android.widget.Toast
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.gitred.app.Graph
import io.gitred.app.data.FavStore
import io.gitred.app.data.FollowStore
import io.gitred.app.data.Mirror
import io.gitred.app.data.NoteStore
import io.gitred.app.data.SeenFilter
import io.gitred.app.data.TopicStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun ProfileScreen(dark: Boolean, onToggleDark: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = Graph.prefs
    var token by remember { mutableStateOf(prefs.token) }
    var seenCount by remember { mutableStateOf(SeenFilter.get().size()) }
    var me by remember { mutableStateOf<JSONObject?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var rate by remember { mutableStateOf(-1) }
    var autoTranslate by remember { mutableStateOf(prefs.autoTranslate) }
    var mirrorDraft by remember { mutableStateOf(prefs.mirrorPrefix) }
    val favorites by FavStore.favorites.collectAsStateWithLifecycle()
    val following by FollowStore.following.collectAsStateWithLifecycle()
    val notes by NoteStore.notes.collectAsStateWithLifecycle()
    val topics by TopicStore.topics.collectAsStateWithLifecycle()

    LaunchedEffect(token) {
        loadError = null
        if (token.isBlank()) {
            me = null
            rate = withContext(Dispatchers.IO) { Graph.api.rateLimit() }
            return@LaunchedEffect
        }
        runCatching { withContext(Dispatchers.IO) { Graph.api.getMe() } }
            .onSuccess {
                me = it
                rate = withContext(Dispatchers.IO) { Graph.api.rateLimit() }
            }
            .onFailure {
                loadError = it.message
                me = null
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Text("我的", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (me != null) {
                Avatar(url = me!!.optString("avatar_url"), fallback = me!!.optString("login"), size = 60)
            } else {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, Color(0xFFFF7A8C))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Git", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = me?.optString("name")?.ifBlank { me?.optString("login") } ?: "未登录 GitHub",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = me?.let {
                        "@${it.optString("login")} · 公开仓库 ${it.optInt("public_repos")} · 粉丝 ${formatCount(it.optInt("followers"))}"
                    } ?: "游客模式：只看公开仓库，每小时 60 次额度",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (loadError != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Token 读不到资料：$loadError",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            MetricCard("收藏", favorites.size.toString(), Modifier.weight(1f))
            MetricCard("关注", following.size.toString(), Modifier.weight(1f))
            MetricCard("笔记", notes.size.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "今日剩余额度：${if (rate >= 0) "$rate 次" else "—"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp)
        )

        Spacer(Modifier.height(22.dp))
        SectionTitle("兴趣画像")
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (topics.isEmpty()) {
                    Text(
                        text = "随便点开几篇笔记，这里就会攒出你的口味，推荐页会按它重排。全部在本机计算。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        topics.entries.sortedByDescending { it.value }.take(10).forEach { (topic, count) ->
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)) {
                                Text(
                                    text = "#$topic · $count",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "清除画像",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { TopicStore.clear() }
                    )
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionTitle("已读去重")
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "布隆过滤器记着 $seenCount 个刷到过的仓库，刷新只给没见过的。512 KB 位图存在本机，重启、杀进程都不丢。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "清除已读记录（会连翻页游标一起重置）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        SeenFilter.get().clear()
                        Graph.prefs.clearCursors()
                        seenCount = 0
                        Toast.makeText(context, "已读记录已清空", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionTitle("访问加速")
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "GitHub API 与图片先走镜像，失败自动回直连。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Mirror.presets.forEach { (label, prefix) ->
                        val active = mirrorDraft.equals(prefix, ignoreCase = true)
                        Surface(
                            onClick = {
                                mirrorDraft = prefix
                                prefs.mirrorPrefix = prefix
                                Mirror.install(prefs)
                            },
                            shape = RoundedCornerShape(50),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = mirrorDraft,
                    onValueChange = {
                        mirrorDraft = it
                        val normalized = Mirror.normalize(it)
                        prefs.mirrorPrefix = normalized
                        Mirror.install(prefs)
                    },
                    singleLine = true,
                    placeholder = { Text("自定义前缀，如 https://gh-proxy.com/") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "留空就是直连；自定义请填完整 https:// 前缀并以 / 结尾。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionTitle("翻译")
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("自动翻译正文", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "打开详情页自动译成中文；默认关闭，手动点「翻译」更省额度",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = autoTranslate, onCheckedChange = {
                        autoTranslate = it
                        prefs.autoTranslate = it
                    })
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            prefs.clearTranslations()
                            Toast.makeText(context, "翻译缓存已清除", Toast.LENGTH_SHORT).show()
                        }
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("清除翻译缓存", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionTitle("设置")
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("深色模式", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "深夜刷仓库不刺眼",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = dark, onCheckedChange = onToggleDark)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDialog = true }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (token.isBlank()) "填入 GitHub Token" else "更换 GitHub Token",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            "额度 60 → 5000 次/小时，还能看到自己的资料",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (token.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                Graph.updateToken("")
                                token = ""
                                me = null
                            }
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "退出登录",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))
        SectionTitle("关于")
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    "GitRed · 把 GitHub 刷成小红书",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "瀑布流里的每张卡片都是一个真实仓库，封面是 GitHub 官方 OpenGraph 图，双击是收藏，长得好看的项目可以关注作者。数据全部来自 GitHub 公开 API，没有自建后端。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "MIT · 源码在 GitHub 上搜「GitRed」",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        openUrl(context, "https://github.com/search?q=GitRed&type=repositories")
                    }
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "版本 1.4.0 · Jetpack Compose 原生实现",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(30.dp))
    }

    if (showDialog) {
        var draft by remember { mutableStateOf(token) }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("GitHub Token") },
            text = {
                Column {
                    Text(
                        "在 GitHub → Settings → Developer settings → Personal access tokens 里生成一个（勾 read:user 即可），只存在本机。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        singleLine = true,
                        placeholder = { Text("ghp_… / github_pat_…") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    TextButton(onClick = {
                        openUrl(
                            context,
                            "https://github.com/settings/tokens/new?scopes=read:user&description=GitRed"
                        )
                    }) { Text("去生成 Token") }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    Graph.updateToken(draft)
                    token = draft.trim()
                    showDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
