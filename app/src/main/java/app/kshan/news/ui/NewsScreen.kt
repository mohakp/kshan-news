package app.kshan.news.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.kshan.news.data.Article
import app.kshan.news.data.Category
import app.kshan.news.data.TextUtils
import app.kshan.news.ui.theme.Ink

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(viewModel: NewsViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            "Kshan",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    actions = {
                        IconButton(onClick = viewModel::refresh, enabled = !state.isRefreshing) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
                CategoryRow(selected = state.category, onSelect = viewModel::selectCategory)
                if (state.isRefreshing && state.articles.isNotEmpty()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (state.isOffline) {
                    Text(
                        text = "You're offline. Showing saved stories.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(vertical = 6.dp),
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                state.articles.isNotEmpty() -> StoryPager(
                    articles = state.articles,
                    pagerKey = state.category,
                    onShown = viewModel::onArticleShown,
                    onOpen = { openArticle(context, it.link) },
                    onShare = { shareArticle(context, it) },
                    onRefresh = viewModel::refresh,
                )
                state.isLoading || state.isRefreshing -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> EmptyState(
                    message = state.error ?: "No stories yet.",
                    onRetry = viewModel::refresh,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(selected: Category, onSelect: (Category) -> Unit) {
    val listState = rememberLazyListState()
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
    ) {
        items(Category.entries, key = { it.name }) { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(category.label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

@Composable
private fun StoryPager(
    articles: List<Article>,
    pagerKey: Category,
    onShown: (Article) -> Unit,
    onOpen: (Article) -> Unit,
    onShare: (Article) -> Unit,
    onRefresh: () -> Unit,
) {
    // One extra page at the end says you're all caught up.
    val pagerState = rememberPagerState(pageCount = { articles.size + 1 })

    // Going to a new category starts at the top.
    LaunchedEffect(pagerKey) { pagerState.scrollToPage(0) }

    // Fill in pictures for the card on screen and the next one.
    LaunchedEffect(articles, pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            articles.getOrNull(page)?.let(onShown)
            articles.getOrNull(page + 1)?.let(onShown)
        }
    }

    VerticalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        key = { page -> articles.getOrNull(page)?.id ?: "end" },
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        val article = articles.getOrNull(page)
        if (article == null) {
            EmptyState(
                message = "You're all caught up.",
                buttonLabel = "Check for new stories",
                onRetry = onRefresh,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            NewsCard(
                article = article,
                onOpen = { onOpen(article) },
                onShare = { onShare(article) },
                showSwipeHint = page == 0,
            )
        }
    }
}

@Composable
private fun EmptyState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    buttonLabel: String = "Try again",
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(32.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text(buttonLabel) }
    }
}

private fun openArticle(context: Context, url: String) {
    // Only ever open plain web pages, never app links or local files a feed might slip in.
    val uri = TextUtils.safeWebUrl(url)?.toUri() ?: return
    try {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setDefaultColorSchemeParams(
                CustomTabColorSchemeParams.Builder().setToolbarColor(Ink.toArgb()).build()
            )
            .build()
            .launchUrl(context, uri)
    } catch (e: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
}

private fun shareArticle(context: Context, article: Article) {
    if (TextUtils.safeWebUrl(article.link) == null) return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, article.title)
        putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.link}")
    }
    context.startActivity(Intent.createChooser(send, "Share story"))
}
