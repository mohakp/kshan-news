package app.kshan.news.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.heightIn
import app.kshan.news.data.ALL_SOURCES
import app.kshan.news.data.Speech
import android.widget.Toast
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.kshan.news.alert.MorningAlert
import app.kshan.news.data.AlertTime
import app.kshan.news.data.Article
import app.kshan.news.data.Category
import app.kshan.news.data.Cities
import app.kshan.news.data.City
import app.kshan.news.data.LocationFinder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsScreen(viewModel: NewsViewModel = viewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val locationPrompt = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
        viewModel::onLocationPermission,
    )
    val useLocation = {
        if (LocationFinder.hasPermission(context)) viewModel.onLocationPermission(true)
        else locationPrompt.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    // Ask once, on first launch, so Top can include news from the reader's city.
    LaunchedEffect(Unit) {
        if (!viewModel.askedForLocation && !LocationFinder.hasPermission(context)) {
            viewModel.markAskedForLocation()
            locationPrompt.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    // Listen mode: the phone reads each card aloud and moves on to the next.
    var listening by rememberSaveable { mutableStateOf(false) }
    val settings = remember { app.kshan.news.data.Settings(context) }
    val narrator = remember { lazy { Narrator(context) { marathi -> settings.voice(marathi) } } }
    var showVoices by rememberSaveable { mutableStateOf(false) }
    if (showVoices) {
        VoiceDialog(narrator = narrator.value, settings = settings, onClose = { showVoices = false })
    }
    DisposableEffect(Unit) {
        onDispose { if (narrator.isInitialized()) narrator.value.shutdown() }
    }
    // Keep the screen on while reading aloud, so the cards keep moving.
    val view = LocalView.current
    DisposableEffect(listening) {
        view.keepScreenOn = listening
        onDispose { view.keepScreenOn = false }
    }
    val listen = Listen(
        on = listening,
        narrator = { narrator.value },
        onChange = { listening = it },
        onProblem = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() },
        onVoice = {
            // Samples would talk over the card being read, so reading stops while picking.
            listening = false
            showVoices = true
        },
    )

    // While the app is on screen, check quietly for newer stories every few minutes.
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose {
            viewModel.onPause()
            // Leaving the app (or opening a story) stops reading aloud.
            listening = false
        }
    }

    var showAlertDialog by rememberSaveable { mutableStateOf(false) }
    var showSources by rememberSaveable { mutableStateOf(false) }
    if (showSources) {
        SourcesDialog(
            hidden = state.hiddenSources,
            onToggle = viewModel::setSourceHidden,
            onClose = { showSources = false },
        )
    }
    if (showAlertDialog) {
        AlertDialogContent(
            current = state.alertMinutes,
            onPick = viewModel::setAlert,
            onClose = { showAlertDialog = false },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                if (state.searchQuery != null) {
                    SearchBar(
                        query = state.searchQuery.orEmpty(),
                        onQuery = viewModel::setSearchQuery,
                        onClose = viewModel::closeSearch,
                    )
                    if (state.searchLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                TopAppBar(
                    title = {
                        Text(
                            "Kshan",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    actions = {
                        IconButton(onClick = viewModel::openSearch) {
                            Icon(Icons.Filled.Search, contentDescription = "Search stories")
                        }
                        if (state.category == Category.LOCAL && state.city != null) {
                            IconButton(onClick = viewModel::showCityPicker) {
                                Icon(Icons.Filled.LocationOn, contentDescription = "Change city")
                            }
                        }
                        IconButton(onClick = { showAlertDialog = true }) {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = "Morning headlines alert",
                                tint = if (state.alertMinutes != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { showSources = true }) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "Choose sources",
                                tint = if (state.hiddenSources.isNotEmpty()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.category != Category.SAVED) {
                            IconButton(onClick = viewModel::refresh, enabled = !state.isRefreshing) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
                CategoryRow(
                    selected = state.category,
                    localLabel = state.city?.name ?: Category.LOCAL.label,
                    onSelect = viewModel::selectCategory,
                )
                if (state.isRefreshing && state.articles.isNotEmpty()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (state.isOffline && state.category != Category.SAVED) {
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
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val query = state.searchQuery
            when {
                query != null -> when {
                    query.isBlank() -> EmptyState(
                        message = "Search headlines in every tab and your saved stories.",
                        onRetry = {},
                        buttonLabel = null,
                        modifier = Modifier.align(Alignment.Center),
                    )
                    state.searchResults.isNotEmpty() -> StoryPager(
                        articles = state.searchResults,
                        pagerKey = "search:$query",
                        onShown = {},
                        onOpen = { openArticle(context, it.link) },
                        onShare = { shareArticle(context, it) },
                        savedIds = state.savedIds,
                        onToggleSave = viewModel::toggleSaved,
                        endMessage = if (state.searchResults.size == 1) "That's the only match." else "That's all ${state.searchResults.size} matches.",
                        scrollToTop = 0,
                        newStories = 0,
                        onPageChanged = {},
                        onJumpToTop = {},
                        onRefresh = {},
                        listen = listen,
                    )
                    state.searchLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    else -> EmptyState(
                        message = "No stories match \u201c${query.trim()}\u201d.",
                        onRetry = {},
                        buttonLabel = null,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                state.pickingCity -> CityPicker(
                    current = state.city,
                    note = state.locationNote,
                    isLocating = state.isLocating,
                    onUseLocation = useLocation,
                    onPick = viewModel::chooseCity,
                    onType = viewModel::chooseTypedPlace,
                    onClose = viewModel::hideCityPicker,
                )
                state.articles.isNotEmpty() -> StoryPager(
                    articles = state.articles,
                    pagerKey = state.category,
                    onShown = viewModel::onArticleShown,
                    onOpen = { openArticle(context, it.link) },
                    onShare = { shareArticle(context, it) },
                    savedIds = state.savedIds,
                    onToggleSave = viewModel::toggleSaved,
                    endMessage = if (state.category == Category.SAVED) "That's all your saved stories." else null,
                    scrollToTop = state.scrollToTop,
                    newStories = state.newStories,
                    onPageChanged = viewModel::onPageChanged,
                    onJumpToTop = viewModel::jumpToTop,
                    onRefresh = viewModel::refresh,
                    listen = listen,
                )
                state.isLoading || state.isRefreshing -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> EmptyState(
                    message = state.error ?: "No stories yet.",
                    onRetry = viewModel::refresh,
                    modifier = Modifier.align(Alignment.Center),
                    buttonLabel = if (state.category == Category.SAVED) null else "Try again",
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(selected: Category, localLabel: String, onSelect: (Category) -> Unit) {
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
                label = { Text(if (category == Category.LOCAL) localLabel else category.label) },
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
    pagerKey: Any,
    onShown: (Article) -> Unit,
    onOpen: (Article) -> Unit,
    onShare: (Article) -> Unit,
    savedIds: Set<String>,
    onToggleSave: (Article) -> Unit,
    endMessage: String?,
    scrollToTop: Int,
    newStories: Int,
    onPageChanged: (Int) -> Unit,
    onJumpToTop: () -> Unit,
    onRefresh: () -> Unit,
    listen: Listen,
) {
    // One extra page at the end says you're all caught up.
    val pagerState = rememberPagerState(pageCount = { articles.size + 1 })

    // Listen mode: read the card on screen, then move to the next. A swipe starts the new card.
    // It follows the page the pager has settled on, not the one it's passing: the current page
    // changes halfway through the move to the next card, and restarting then would stop the
    // move there, leaving two half cards on screen.
    val onCard = articles.getOrNull(pagerState.currentPage)
    val page = pagerState.settledPage
    val reading = articles.getOrNull(page)
    LaunchedEffect(listen.on, page, reading?.id) {
        if (!listen.on) return@LaunchedEffect
        if (reading == null) {
            listen.onChange(false)
            return@LaunchedEffect
        }
        val narrator = listen.narrator()
        if (!narrator.say(Speech.parts(reading), Speech.isMarathi(reading.title))) {
            narrator.problem?.let(listen.onProblem)
            listen.onChange(false)
            return@LaunchedEffect
        }
        delay(LISTEN_GAP_MS)
        if (page + 1 < articles.size) pagerState.animateScrollToPage(page + 1) else listen.onChange(false)
    }

    // Going to a new category starts at the top.
    LaunchedEffect(pagerKey) { pagerState.scrollToPage(0) }

    // After a refresh, or a tap on the pill, go back to the first story.
    // Seen once per value, so coming back to this screen doesn't jump again.
    var handledTop by rememberSaveable { mutableIntStateOf(scrollToTop) }
    LaunchedEffect(scrollToTop) {
        if (scrollToTop == handledTop) return@LaunchedEffect
        handledTop = scrollToTop
        if (pagerState.currentPage > 3) pagerState.scrollToPage(3)
        pagerState.animateScrollToPage(0)
    }

    // Fill in pictures for the card on screen and the next one.
    LaunchedEffect(articles, pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            onPageChanged(page)
            articles.getOrNull(page)?.let(onShown)
            articles.getOrNull(page + 1)?.let(onShown)
        }
    }

    Box(Modifier.fillMaxSize()) {
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { page -> articles.getOrNull(page)?.id ?: "end" },
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val article = articles.getOrNull(page)
            if (article == null) {
                EmptyState(
                    message = endMessage ?: "You're all caught up.",
                    buttonLabel = if (endMessage == null) "Check for new stories" else null,
                    onRetry = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                NewsCard(
                    article = article,
                    onOpen = { onOpen(article) },
                    onShare = { onShare(article) },
                    isSaved = article.id in savedIds,
                    onToggleSave = { onToggleSave(article) },
                    showSwipeHint = page == 0,
                )
            }
        }
        NewStoriesPill(
            count = newStories,
            onClick = onJumpToTop,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
        )
        if (onCard != null || listen.on) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 12.dp),
            ) {
                VoiceButton(onClick = listen.onVoice)
                Spacer(Modifier.width(8.dp))
                ListenButton(on = listen.on, onClick = { listen.onChange(!listen.on) })
            }
        }
    }
}

/** Listen mode's state, handed to whichever list of stories is showing. */
private class Listen(
    val on: Boolean,
    val narrator: () -> Narrator,
    val onChange: (Boolean) -> Unit,
    val onProblem: (String) -> Unit,
    val onVoice: () -> Unit,
)

/** A short pause between cards, so one story doesn't run into the next. */
private const val LISTEN_GAP_MS = 300L

/** "Voice", beside Listen: opens the voice picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        color = Color.Black.copy(alpha = 0.55f),
        contentColor = Color.White,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Text(
            text = "Voice",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

/**
 * Lets the reader pick the voice for English cards and for Marathi cards. Tapping a voice
 * picks it and reads a short sample, since phones don't say which voices are male or female.
 */
@Composable
private fun VoiceDialog(narrator: Narrator, settings: app.kshan.news.data.Settings, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val english by produceState<List<Narrator.Choice>?>(null) { value = narrator.choices(marathi = false) }
    val marathi by produceState<List<Narrator.Choice>?>(null) { value = narrator.choices(marathi = true) }
    var chosenEnglish by remember { mutableStateOf(settings.voice(false)) }
    var chosenMarathi by remember { mutableStateOf(settings.voice(true)) }
    var sampling by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    DisposableEffect(Unit) { onDispose { narrator.stop() } }

    fun pick(isMarathi: Boolean, name: String?) {
        settings.setVoice(isMarathi, name)
        if (isMarathi) chosenMarathi = name else chosenEnglish = name
        sampling?.cancel()
        sampling = scope.launch { narrator.sample(isMarathi) }
    }

    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
        title = { Text("Voice") },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 440.dp)) {
                item {
                    Text(
                        "Tap a voice to hear it. Most phones don't say which voices are male or female, so pick by ear. " +
                            "More voices: phone Settings, Text-to-speech, Install voice data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                voiceSection("English", english, chosenEnglish) { pick(false, it) }
                voiceSection("मराठी", marathi, chosenMarathi) { pick(true, it) }
            }
        },
    )
}

private fun androidx.compose.foundation.lazy.LazyListScope.voiceSection(
    title: String,
    choices: List<Narrator.Choice>?,
    chosen: String?,
    onPick: (String?) -> Unit,
) {
    item {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
        )
    }
    when {
        choices == null -> item { Text("Loading voices\u2026", style = MaterialTheme.typography.bodyMedium) }
        choices.isEmpty() -> item {
            Text("No voices for this language on your phone.", style = MaterialTheme.typography.bodyMedium)
        }
        else -> {
            // A voice chosen earlier that's gone now counts as automatic.
            val current = chosen?.takeIf { name -> choices.any { it.name == name } }
            item { VoiceRow("Automatic (most natural)", current == null) { onPick(null) } }
            items(choices, key = { title + it.name }) { choice ->
                VoiceRow(choice.label, current == choice.name) { onPick(choice.name) }
            }
        }
    }
}

@Composable
private fun VoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** "Listen" over the picture; while reading aloud it becomes "Stop". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenButton(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        color = if (on) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f),
        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else Color.White,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        ) {
            Icon(
                painterResource(if (on) app.kshan.news.R.drawable.ic_stop else app.kshan.news.R.drawable.ic_headphones),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (on) "Stop" else "Listen",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** The search box that takes the place of the title bar while searching. */
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler(onBack = onClose)
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close search")
        }
        TextField(
            value = query,
            onValueChange = onQuery,
            placeholder = { Text("Search stories") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
            ),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focus),
        )
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQuery("") }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search")
            }
        }
    }
}

/** A small "new stories" button over the cards, like the one in social apps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewStoriesPill(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = count > 0,
        enter = fadeIn() + slideInVertically { -it },
        exit = fadeOut() + slideOutVertically { -it },
        modifier = modifier,
    ) {
        Surface(
            onClick = onClick,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(50),
            shadowElevation = 6.dp,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            ) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (count == 1) "1 new story" else "$count new stories",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** Lets the reader use their location or pick a city for Near you. */
@Composable
private fun CityPicker(
    current: City?,
    note: String?,
    isLocating: Boolean,
    onUseLocation: () -> Unit,
    onPick: (City) -> Unit,
    onType: (String) -> Unit,
    onClose: () -> Unit,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val submit = { if (typed.isNotBlank()) onType(typed) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 140.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "News from your city",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = note ?: "Kshan uses your approximate location only to name the town you're in. Only the town's name is used to search for news.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                if (isLocating) {
                    CircularProgressIndicator()
                } else {
                    Button(onClick = onUseLocation) { Text("Use my location") }
                }
                if (current != null) {
                    TextButton(onClick = onClose) { Text("Keep ${current.name}") }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it.take(60) },
                        label = { Text("Or type a town or city") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { submit() }),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = submit, enabled = typed.isNotBlank()) { Text("Show") }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Or pick a city",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(Cities.all.sortedBy { it.name }, key = { it.name }) { city ->
            if (city == current) {
                Button(onClick = { onPick(city) }) { Text(city.name, maxLines = 1) }
            } else {
                OutlinedButton(onClick = { onPick(city) }) { Text(city.name, maxLines = 1) }
            }
        }
    }
}

@Composable
private fun EmptyState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    buttonLabel: String? = "Try again",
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
        if (buttonLabel != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry) { Text(buttonLabel) }
        }
    }
}

/** Lets the reader pick when the morning headlines arrive, or turn them off. */
@Composable
private fun AlertDialogContent(current: Int?, onPick: (Int?) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    // Bumped after the permission prompt so the note below is worked out again.
    var permissionAnswers by remember { mutableIntStateOf(0) }
    val notificationPrompt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionAnswers++
    }
    val blocked = remember(current, permissionAnswers) { current != null && !MorningAlert.canNotify(context) }

    val pick = { minutes: Int? ->
        onPick(minutes)
        if (minutes != null && Build.VERSION.SDK_INT >= 33 && !MorningAlert.canNotify(context)) {
            notificationPrompt.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionAnswers++
    }

    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
        title = { Text("Morning headlines") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Get the top three stories as a notification each day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                (listOf<Int?>(null) + AlertTime.choices).forEach { minutes ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pick(minutes) },
                    ) {
                        RadioButton(selected = current == minutes, onClick = { pick(minutes) })
                        Text(if (minutes == null) "Off" else AlertTime.label(minutes))
                    }
                }
                if (blocked) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Notifications are off for Kshan, so the alert can't show. Turn them on in your phone's settings for Kshan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
    )
}

/** Lets the reader switch any paper on or off. Changes show straight away. */
@Composable
private fun SourcesDialog(hidden: Set<String>, onToggle: (String, Boolean) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
        dismissButton = {
            if (hidden.isNotEmpty()) {
                TextButton(onClick = { hidden.forEach { onToggle(it, false) } }) { Text("Turn all on") }
            }
        },
        title = { Text("Sources") },
        text = {
            Column {
                Text(
                    text = "Switch off a paper to hide its stories everywhere, the widget and morning alert included. Saved stories stay.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(ALL_SOURCES, key = { it.name }) { source ->
                        val on = source.name !in hidden
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(source.name, on) }
                                .padding(vertical = 4.dp),
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(source.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    source.tabs.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = on, onCheckedChange = { onToggle(source.name, !it) })
                        }
                    }
                }
            }
        },
    )
}
