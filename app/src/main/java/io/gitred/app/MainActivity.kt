package io.gitred.app

import android.app.Application
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.gitred.app.data.CommentStore
import io.gitred.app.data.FavStore
import io.gitred.app.data.FollowStore
import io.gitred.app.data.GithubApi
import io.gitred.app.data.Mirror
import io.gitred.app.data.NoteStore
import io.gitred.app.data.Prefs
import io.gitred.app.data.Repo
import io.gitred.app.data.SeenFilter
import io.gitred.app.data.TopicStore
import io.gitred.app.ui.CommunityScreen
import io.gitred.app.ui.DetailScreen
import io.gitred.app.ui.FeedScreen
import io.gitred.app.ui.FeedViewModel
import io.gitred.app.ui.ProfileScreen
import io.gitred.app.ui.SearchScreen
import io.gitred.app.ui.theme.GitRedTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GitRedApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.install(this)
    }
}

/** 极简依赖容器：一份本地偏好 + 一个 API 客户端 + 四个内存仓库。 */
object Graph {
    lateinit var prefs: Prefs
        private set
    lateinit var api: GithubApi
        private set

    fun install(app: Application) {
        if (this::prefs.isInitialized) return
        prefs = Prefs(app)
        Mirror.install(prefs)
        api = GithubApi().also { it.token = prefs.token }
        FavStore.install(prefs)
        FollowStore.install(prefs)
        NoteStore.install(prefs)
        TopicStore.install(prefs)
        CommentStore.install(prefs)
        SeenFilter.install(app)
    }

    fun updateToken(value: String) {
        prefs.token = value.trim()
        api.token = value.trim()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Graph.install(application)
        setContent { GitRedApp() }
    }
}

@Composable
fun GitRedApp() {
    val prefs = Graph.prefs
    var dark by remember { mutableStateOf(prefs.darkTheme) }
    val vm: FeedViewModel = viewModel()
    val feedState by vm.state.collectAsStateWithLifecycle()
    val gridState = rememberLazyStaggeredGridState()
    var detail by remember { mutableStateOf<Repo?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var searchSeed by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    // 换频道 / 换语言才回到顶部；从详情页返回时不动，保留阅读位置
    LaunchedEffect(feedState.tab, feedState.language) {
        gridState.scrollToItem(0)
    }

    val view = LocalView.current
    SideEffect {
        val activity = view.context as? ComponentActivity
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = !dark
        controller?.isAppearanceLightNavigationBars = !dark
    }

    GitRedTheme(darkTheme = dark) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (detail == null && tab != 1) {
                    BottomBar(
                        selected = when {
                            tab == 4 -> 2
                            tab == 3 -> 4
                            feedState.tab == FeedViewModel.SAVED_TAB -> 3
                            else -> 0
                        },
                        onSelect = { index ->
                            when (index) {
                                0 -> {
                                    tab = 0
                                    if (feedState.tab == FeedViewModel.SAVED_TAB) {
                                        vm.selectTab(FeedViewModel.HOME_TAB)
                                    }
                                }
                                1 -> {
                                    searchSeed = ""
                                    tab = 1
                                }
                                2 -> tab = 4
                                3 -> {
                                    tab = 0
                                    vm.selectTab(FeedViewModel.SAVED_TAB)
                                }
                                else -> tab = 3
                            }
                        }
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when {
                    detail != null -> DetailScreen(
                        repo = detail!!,
                        onBack = { detail = null },
                        onOpenRepo = { detail = it },
                        onTopic = { tag ->
                            detail = null
                            searchSeed = tag
                            tab = 1
                        }
                    )
                    tab == 4 -> CommunityScreen(
                        onOpenRepo = { detail = it },
                        onOpenByName = { name ->
                            scope.launch {
                                val found = withContext(Dispatchers.IO) {
                                    runCatching { Graph.api.getRepo(name) }.getOrNull()
                                }
                                if (found != null) detail = found else
                                    Toast.makeText(view.context, "打不开 $name，检查网络或 Token", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onTopic = { tag ->
                            searchSeed = tag
                            tab = 1
                        },
                        onFindRepo = {
                            searchSeed = ""
                            tab = 1
                        }
                    )
                    tab == 3 -> ProfileScreen(dark = dark) { value ->
                        dark = value
                        prefs.darkTheme = value
                    }
                    tab == 1 -> SearchScreen(
                        initialQuery = searchSeed,
                        onOpen = { detail = it },
                        onBack = {
                            tab = 0
                            searchSeed = ""
                        }
                    )
                    else -> FeedScreen(
                        vm = vm,
                        gridState = gridState,
                        onOpen = { detail = it },
                        onSearch = {
                            searchSeed = ""
                            tab = 1
                        }
                    )
                }
            }
        }
    }
}

private data class NavItem(val label: String, val icon: ImageVector)

@Composable
private fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        NavItem("首页", Icons.Filled.Home),
        NavItem("发现", Icons.Filled.Search),
        NavItem("社区", Icons.Filled.Email),
        NavItem("收藏", Icons.Filled.Favorite),
        NavItem("我的", Icons.Filled.Person)
    )
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 10.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(54.dp)
        ) {
            items.forEachIndexed { index, item ->
                val active = selected == index
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.label,
                        tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
