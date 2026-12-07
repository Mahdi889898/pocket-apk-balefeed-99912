package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BotMeta
import com.example.data.model.BotPost
import com.example.data.remote.BaleBotConfig
import com.example.ui.components.ImageZoomDialog
import com.example.ui.components.PostCard
import com.example.ui.components.PostDetailSheet
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.viewmodel.FeedTab
import com.example.ui.viewmodel.FeedViewModel
import com.example.ui.viewmodel.MediaFilter
import com.example.ui.viewmodel.SyncState
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainFeedScreen(
    viewModel: FeedViewModel,
) {
    val context = LocalContext.current

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val botMeta by viewModel.botMeta.collectAsStateWithLifecycle()
    val allPostsState by viewModel.allPostsState.collectAsStateWithLifecycle()
    val filteredPostsState by viewModel.filteredPostsState.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val selectedPost by viewModel.selectedPost.collectAsStateWithLifecycle()
    val zoomImageUrl by viewModel.zoomImageUrl.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    if (selectedTab != FeedTab.FEED) {
        BackHandler { viewModel.selectTab(FeedTab.FEED) }
    }

    val allPostsList = (allPostsState as? UiState.Success)?.data.orEmpty()
    val bookmarkedPosts = remember(allPostsList) { allPostsList.filter { it.bookmarked } }

    val copyPostText: (BotPost) -> Unit = { post ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("BalePost", post.text))
        android.widget.Toast.makeText(context, context.getString(R.string.copied_toast), android.widget.Toast.LENGTH_SHORT).show()
    }

    val sharePost: (BotPost) -> Unit = { post ->
        val mediaUrl = BaleBotConfig.fileDownloadUrl(post.mediaFilePath)
        val shareBody = buildString {
            append(post.senderName)
            if (post.text.isNotBlank()) {
                append("\n\n")
                append(post.text)
            }
            if (!mediaUrl.isNullOrBlank()) {
                append("\n\n")
                append(mediaUrl)
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareBody)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_post)))
    }

    val openMediaUrl: (String) -> Unit = { url ->
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SmartToy,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = botMeta?.botName?.ifBlank { stringResource(R.string.app_name) }
                                        ?: stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                if (!botMeta?.botUsername.isNullOrBlank()) {
                                    Text(
                                        text = "@${botMeta?.botUsername}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = PlusJakartaFontFamily),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { viewModel.syncFromBale(silent = false) },
                            enabled = syncState !is SyncState.Syncing,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("top_sync_button"),
                        ) {
                            if (syncState is SyncState.Syncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CloudSync,
                                    contentDescription = stringResource(R.string.sync_now),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == FeedTab.FEED,
                            onClick = { viewModel.selectTab(FeedTab.FEED) },
                            icon = { Icon(Icons.Rounded.DynamicFeed, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_feed)) },
                            modifier = Modifier.testTag("nav_tab_feed"),
                        )
                        NavigationBarItem(
                            selected = selectedTab == FeedTab.BOOKMARKS,
                            onClick = { viewModel.selectTab(FeedTab.BOOKMARKS) },
                            icon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_bookmarks)) },
                            modifier = Modifier.testTag("nav_tab_bookmarks"),
                        )
                        NavigationBarItem(
                            selected = selectedTab == FeedTab.BOT_INFO,
                            onClick = { viewModel.selectTab(FeedTab.BOT_INFO) },
                            icon = { Icon(Icons.Rounded.SmartToy, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_bot_info)) },
                            modifier = Modifier.testTag("nav_tab_bot_info"),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(Modifier.height(12.dp))
                        NavigationRailItem(
                            selected = selectedTab == FeedTab.FEED,
                            onClick = { viewModel.selectTab(FeedTab.FEED) },
                            icon = { Icon(Icons.Rounded.DynamicFeed, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_feed)) },
                            modifier = Modifier.testTag("rail_tab_feed"),
                        )
                        NavigationRailItem(
                            selected = selectedTab == FeedTab.BOOKMARKS,
                            onClick = { viewModel.selectTab(FeedTab.BOOKMARKS) },
                            icon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_bookmarks)) },
                            modifier = Modifier.testTag("rail_tab_bookmarks"),
                        )
                        NavigationRailItem(
                            selected = selectedTab == FeedTab.BOT_INFO,
                            onClick = { viewModel.selectTab(FeedTab.BOT_INFO) },
                            icon = { Icon(Icons.Rounded.SmartToy, contentDescription = null) },
                            label = { Text(stringResource(R.string.nav_bot_info)) },
                            modifier = Modifier.testTag("rail_tab_bot_info"),
                        )
                    }
                }

                when (selectedTab) {
                    FeedTab.FEED -> {
                        FeedContentPane(
                            botMeta = botMeta,
                            postsState = filteredPostsState,
                            totalPostsCount = allPostsList.size,
                            selectedFilter = selectedFilter,
                            searchQuery = searchQuery,
                            onSelectFilter = viewModel::selectFilter,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSyncClick = { viewModel.syncFromBale(silent = false) },
                            onOpenGuideClick = { viewModel.selectTab(FeedTab.BOT_INFO) },
                            onPostClick = viewModel::openPostDetail,
                            onImageClick = viewModel::openImageZoom,
                            onOpenMediaUrl = openMediaUrl,
                            onBookmarkClick = viewModel::toggleBookmark,
                            onCopyClick = copyPostText,
                            onShareClick = sharePost,
                            onTogglePinClick = viewModel::togglePin,
                            onDeleteClick = { post -> viewModel.deletePost(post.id) },
                        )
                    }

                    FeedTab.BOOKMARKS -> {
                        BookmarksPane(
                            bookmarkedPosts = bookmarkedPosts,
                            onPostClick = viewModel::openPostDetail,
                            onImageClick = viewModel::openImageZoom,
                            onOpenMediaUrl = openMediaUrl,
                            onRemoveBookmark = viewModel::toggleBookmark,
                            onCopyClick = copyPostText,
                            onShareClick = sharePost,
                            onTogglePinClick = viewModel::togglePin,
                            onDeleteClick = { post -> viewModel.deletePost(post.id) },
                        )
                    }

                    FeedTab.BOT_INFO -> {
                        BotInfoScreen(
                            botMeta = botMeta,
                            syncState = syncState,
                            onSyncClick = { viewModel.syncFromBale(silent = false) },
                        )
                    }
                }
            }
        }
    }

    val activePost = selectedPost
    if (activePost != null) {
        PostDetailSheet(
            post = activePost,
            isBookmarked = activePost.bookmarked,
            onDismiss = { viewModel.openPostDetail(null) },
            onImageClick = { url -> viewModel.openImageZoom(url) },
            onOpenMediaUrl = openMediaUrl,
            onBookmarkClick = { viewModel.toggleBookmark(activePost) },
            onCopyClick = { copyPostText(activePost) },
            onShareClick = { sharePost(activePost) },
        )
    }

    val activeZoomUrl = zoomImageUrl
    if (!activeZoomUrl.isNullOrBlank()) {
        ImageZoomDialog(
            imageUrl = activeZoomUrl,
            onDismiss = { viewModel.openImageZoom(null) },
        )
    }
}

@Composable
private fun FeedContentPane(
    botMeta: BotMeta?,
    postsState: UiState<List<BotPost>>,
    totalPostsCount: Int,
    selectedFilter: MediaFilter,
    searchQuery: String,
    onSelectFilter: (MediaFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onSyncClick: () -> Unit,
    onOpenGuideClick: () -> Unit,
    onPostClick: (BotPost) -> Unit,
    onImageClick: (String) -> Unit,
    onOpenMediaUrl: (String) -> Unit,
    onBookmarkClick: (BotPost) -> Unit,
    onCopyClick: (BotPost) -> Unit,
    onShareClick: (BotPost) -> Unit,
    onTogglePinClick: (BotPost) -> Unit,
    onDeleteClick: (BotPost) -> Unit,
) {
    val isTokenConfigured = remember { BaleBotConfig.isTokenConfigured() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
        ) {
            item(key = "hero_header") {
                HeroBotBanner(
                    botMeta = botMeta,
                    totalPostsCount = totalPostsCount,
                    isTokenConfigured = isTokenConfigured,
                    onSyncClick = onSyncClick,
                    onOpenGuideClick = onOpenGuideClick,
                )
            }

            item(key = "search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.large,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_input"),
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(MediaFilter.entries, key = { it.name }) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(filter.labelResName) },
                                modifier = Modifier.testTag("filter_chip_${filter.name}"),
                            )
                        }
                    }
                }
            }

            when (postsState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error") {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(20.dp),
                            ) {
                                Text(
                                    text = postsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = onSyncClick) {
                                    Text(stringResource(R.string.retry))
                                }
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    if (postsState.data.isEmpty()) {
                        item(key = "empty") {
                            EmptyFeedCard(
                                title = stringResource(R.string.empty_feed_title),
                                subtitle = stringResource(R.string.empty_feed_subtitle),
                                actionLabel = if (isTokenConfigured) {
                                    stringResource(R.string.sync_now)
                                } else {
                                    stringResource(R.string.bot_token_guide_title)
                                },
                                onActionClick = if (isTokenConfigured) onSyncClick else onOpenGuideClick,
                            )
                        }
                    } else {
                        items(postsState.data, key = { it.id }) { post ->
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(),
                            ) {
                                PostCard(
                                    post = post,
                                    isBookmarked = post.bookmarked,
                                    onCardClick = { onPostClick(post) },
                                    onImageClick = onImageClick,
                                    onOpenMediaUrl = onOpenMediaUrl,
                                    onBookmarkClick = { onBookmarkClick(post) },
                                    onCopyClick = { onCopyClick(post) },
                                    onShareClick = { onShareClick(post) },
                                    onTogglePinClick = { onTogglePinClick(post) },
                                    onDeleteClick = { onDeleteClick(post) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBotBanner(
    botMeta: BotMeta?,
    totalPostsCount: Int,
    isTokenConfigured: Boolean,
    onSyncClick: () -> Unit,
    onOpenGuideClick: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_bale_1796680093275),
                contentDescription = stringResource(R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            )
                        )
                    )
            )
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f),
                    ) {
                        Text(
                            text = if (isTokenConfigured) {
                                stringResource(R.string.bot_connected)
                            } else {
                                stringResource(R.string.bot_waiting_token)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    ) {
                        Text(
                            text = stringResource(R.string.post_count_label, totalPostsCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = botMeta?.botName?.ifBlank { "کانال ربات بله" } ?: "کانال ربات بله",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Text(
                            text = stringResource(R.string.app_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = if (isTokenConfigured) onSyncClick else onOpenGuideClick,
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.testTag("hero_action_button"),
                    ) {
                        Text(
                            text = if (isTokenConfigured) "بروزرسانی" else "راهنما",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarksPane(
    bookmarkedPosts: List<BotPost>,
    onPostClick: (BotPost) -> Unit,
    onImageClick: (String) -> Unit,
    onOpenMediaUrl: (String) -> Unit,
    onRemoveBookmark: (BotPost) -> Unit,
    onCopyClick: (BotPost) -> Unit,
    onShareClick: (BotPost) -> Unit,
    onTogglePinClick: (BotPost) -> Unit,
    onDeleteClick: (BotPost) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
        ) {
            if (bookmarkedPosts.isEmpty()) {
                item(key = "empty_bookmarks") {
                    EmptyFeedCard(
                        title = stringResource(R.string.empty_bookmarks_title),
                        subtitle = stringResource(R.string.empty_bookmarks_subtitle),
                        actionLabel = null,
                        onActionClick = {},
                    )
                }
            } else {
                items(bookmarkedPosts, key = { it.id }) { post ->
                    PostCard(
                        post = post,
                        isBookmarked = true,
                        onCardClick = { onPostClick(post) },
                        onImageClick = onImageClick,
                        onOpenMediaUrl = onOpenMediaUrl,
                        onBookmarkClick = { onRemoveBookmark(post) },
                        onCopyClick = { onCopyClick(post) },
                        onShareClick = { onShareClick(post) },
                        onTogglePinClick = { onTogglePinClick(post) },
                        onDeleteClick = { onDeleteClick(post) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyFeedCard(
    title: String,
    subtitle: String,
    actionLabel: String?,
    onActionClick: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_bale_1796680094685),
                contentDescription = stringResource(R.string.cd_empty_illustration),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(160.dp)
                    .clip(MaterialTheme.shapes.extraLarge),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (!actionLabel.isNullOrBlank()) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onActionClick,
                    modifier = Modifier.testTag("empty_state_action_button"),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
