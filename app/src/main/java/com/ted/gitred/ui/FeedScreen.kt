package com.ted.gitred.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.ted.gitred.data.FavStore
import com.ted.gitred.data.Repo
import kotlinx.coroutines.delay

@Composable
fun FeedScreen(
    vm: FeedViewModel,
    gridState: LazyStaggeredGridState,
    onOpen: (Repo) -> Unit,
    onSearch: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val favorites by FavStore.favorites.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        FeedHeader(onSearch = onSearch, onRefresh = { vm.refresh() })
        FeedTabs(selected = state.tab, onSelect = { vm.selectTab(it) })
        if (state.tab != FeedViewModel.SAVED_TAB && state.tab != FeedViewModel.FOLLOW_TAB) {
            LanguageChips(selected = state.language, onSelect = { vm.setLanguage(it) })
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                state.loading && state.items.isEmpty() -> LoadingBlock("正在刷 GitHub…")
                state.items.isEmpty() && state.tab == FeedViewModel.FOLLOW_TAB ->
                    EmptyBlock("还没有关注的作者\n在详情页点「关注」，TA 的新仓库就会出现在这里")
                state.error != null && state.items.isEmpty() -> ErrorBlock(state.error!!) { vm.refresh() }
                state.items.isEmpty() -> EmptyBlock(
                    if (state.tab == FeedViewModel.SAVED_TAB) "还没有收藏的笔记\n双击任意卡片就能收藏" else "这里空空的"
                )
                else -> FeedGrid(
                    state = state,
                    gridState = gridState,
                    favorites = favorites,
                    onOpen = onOpen,
                    onToggleFav = { FavStore.toggle(it.fullName) },
                    onLoadMore = { vm.loadMore() }
                )
            }
        }
    }
}

@Composable
private fun FeedHeader(onSearch: () -> Unit, onRefresh: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "GitRed",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.width(6.dp))
                Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape) {
                    Text(
                        "·",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            Text(
                text = "刷 GitHub，像刷小红书",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onRefresh) {
            Icon(Icons.Filled.Refresh, contentDescription = "换一批", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onSearch) {
            Icon(Icons.Filled.Search, contentDescription = "搜索", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FeedTabs(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FeedViewModel.TABS.forEachIndexed { index, label ->
            val active = selected == index
            Surface(
                onClick = { onSelect(index) },
                shape = RoundedCornerShape(50),
                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LanguageChips(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FeedViewModel.LANGUAGES.forEach { lang ->
            val active = selected.equals(lang, ignoreCase = true)
            Surface(
                onClick = { onSelect(lang) },
                shape = RoundedCornerShape(8.dp),
                color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent
            ) {
                Text(
                    text = if (lang.isBlank()) "全部语言" else lang,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedGrid(
    state: FeedState,
    gridState: LazyStaggeredGridState,
    favorites: Set<String>,
    onOpen: (Repo) -> Unit,
    onToggleFav: (Repo) -> Unit,
    onLoadMore: () -> Unit
) {
    LaunchedEffect(gridState, state.items.size) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                if (last >= state.items.size - 4) onLoadMore()
            }
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalItemSpacing = 9.dp
    ) {
        items(items = state.items, key = { it.id }) { repo ->
            NoteCard(
                repo = repo,
                favorited = favorites.contains(repo.fullName),
                onOpen = { onOpen(repo) },
                onToggleFav = { onToggleFav(repo) }
            )
        }
        if (state.loadingMore) {
            item(span = StaggeredGridItemSpan.FullLine) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    repo: Repo,
    favorited: Boolean,
    onOpen: () -> Unit,
    onToggleFav: () -> Unit
) {
    val heartScale = remember { Animatable(0f) }

    LaunchedEffect(favorited) {
        if (favorited) {
            heartScale.snapTo(0.4f)
            heartScale.animateTo(1.15f, tween(160))
            heartScale.animateTo(1f, tween(90))
            delay(420)
            heartScale.animateTo(0f, tween(180))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onOpen, onDoubleClick = onToggleFav)
    ) {
        Box {
            RepoCover(
                repo = repo,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f / repo.ratio)
            )
            if (repo.language.isNotBlank()) {
                LanguageChip(
                    language = repo.language,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                )
            }
            if (heartScale.value > 0.01f) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(52.dp)
                        .graphicsLayer {
                            scaleX = heartScale.value
                            scaleY = heartScale.value
                            alpha = heartScale.value.coerceIn(0f, 1f)
                        }
                )
            }
            if (favorited) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(
                text = repo.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (repo.description.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = repo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(url = repo.avatarUrl, fallback = repo.owner, size = 17)
                Spacer(Modifier.width(5.dp))
                Text(
                    text = repo.owner,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (favorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(2.dp))
                Text(
                    text = formatCount(repo.stars),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private val gradientPalette = listOf(
    Color(0xFF2B1B3D), Color(0xFF12263A), Color(0xFF3A1B22),
    Color(0xFF1B2B22), Color(0xFF33261A), Color(0xFF1A1A2E)
)

@Composable
fun RepoCover(repo: Repo, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val base = gradientPalette[repo.seed % gradientPalette.size]
    Box(modifier = modifier.background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.55f))))) {
        Text(
            text = initialOf(repo.name),
            fontSize = 44.sp,
            fontWeight = FontWeight.Black,
            color = Color.White.copy(alpha = 0.10f),
            modifier = Modifier.align(Alignment.Center)
        )
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(repo.coverUrl)
                .crossfade(true)
                .build(),
            contentDescription = repo.fullName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun Avatar(url: String, fallback: String, size: Int) {
    val dimension = size.dp
    Box(
        modifier = Modifier
            .size(dimension)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.outline),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initialOf(fallback),
            fontSize = (size * 0.5f).sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (url.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).build(),
                contentDescription = fallback,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun LanguageChip(language: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color.Black.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(languageColor(language))
            )
            Spacer(Modifier.width(4.dp))
            Text(text = language, fontSize = 9.5.sp, color = Color.White)
        }
    }
}

@Composable
fun LoadingBlock(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(10.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ErrorBlock(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 32.dp),
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onRetry) { Text("再来一次") }
        }
    }
}

@Composable
fun EmptyBlock(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
