package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BotMeta
import com.example.data.model.BotPost
import com.example.data.model.MediaType
import com.example.data.remote.BaleBotConfig
import com.example.data.repository.BaleFeedRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class FeedTab {
    FEED,
    BOOKMARKS,
    BOT_INFO,
}

enum class MediaFilter(val labelResName: String) {
    ALL("همه"),
    TEXT("متن"),
    PHOTO("تصویر"),
    VIDEO("ویدیو"),
    DOCUMENT("فایل"),
    AUDIO("صدا"),
}

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Success(val message: String) : SyncState
    data class Error(val message: String) : SyncState
}

class FeedViewModel(
    private val repository: BaleFeedRepository,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(FeedTab.FEED)
    val selectedTab: StateFlow<FeedTab> = _selectedTab.asStateFlow()

    private val _selectedFilter = MutableStateFlow(MediaFilter.ALL)
    val selectedFilter: StateFlow<MediaFilter> = _selectedFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _selectedPost = MutableStateFlow<BotPost?>(null)
    val selectedPost: StateFlow<BotPost?> = _selectedPost.asStateFlow()

    private val _zoomImageUrl = MutableStateFlow<String?>(null)
    val zoomImageUrl: StateFlow<String?> = _zoomImageUrl.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val botMeta: StateFlow<BotMeta?> = repository.observeBotMeta()
        .catch { emit(null) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    val allPostsState: StateFlow<UiState<List<BotPost>>> = repository.observePosts()
        .map<List<BotPost>, UiState<List<BotPost>>> { UiState.Success(it) }
        .catch { error ->
            emit(UiState.Error(error.localizedMessage ?: "خطا در بارگذاری پیام‌ها"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val filteredPostsState: StateFlow<UiState<List<BotPost>>> = combine(
        allPostsState,
        _selectedFilter,
        _searchQuery,
    ) { state, filter, query ->
        when (state) {
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.data.filter { post ->
                    val matchesType = when (filter) {
                        MediaFilter.ALL -> true
                        MediaFilter.TEXT -> post.parsedMediaType() == MediaType.TEXT
                        MediaFilter.PHOTO -> post.parsedMediaType() == MediaType.PHOTO
                        MediaFilter.VIDEO -> post.parsedMediaType() == MediaType.VIDEO
                        MediaFilter.DOCUMENT -> post.parsedMediaType() == MediaType.DOCUMENT
                        MediaFilter.AUDIO -> post.parsedMediaType() == MediaType.AUDIO ||
                            post.parsedMediaType() == MediaType.VOICE
                    }
                    val matchesQuery = q.isEmpty() ||
                        post.text.lowercase().contains(q) ||
                        post.senderName.lowercase().contains(q) ||
                        (post.chatTitle?.lowercase()?.contains(q) == true) ||
                        (post.mediaFileName?.lowercase()?.contains(q) == true)
                    matchesType && matchesQuery
                }
                UiState.Success(filtered)
            }
            else -> state
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
    )

    init {
        if (BaleBotConfig.isTokenConfigured()) {
            viewModelScope.launch {
                while (isActive) {
                    syncFromBale(silent = true)
                    delay(POLL_INTERVAL_MS)
                }
            }
        }
    }

    fun selectTab(tab: FeedTab) {
        _selectedTab.value = tab
    }

    fun selectFilter(filter: MediaFilter) {
        _selectedFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openPostDetail(post: BotPost?) {
        _selectedPost.value = post
    }

    fun openImageZoom(url: String?) {
        _zoomImageUrl.value = url
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun syncFromBale(silent: Boolean = false) {
        if (_syncState.value is SyncState.Syncing) return
        viewModelScope.launch {
            if (!silent) {
                _syncState.value = SyncState.Syncing
            }
            val result = repository.syncFromBaleBot()
            result.onSuccess { summary ->
                if (!silent) {
                    val msg = if (summary.newPostsCount > 0) {
                        "${summary.newPostsCount} پیام جدید از ${summary.botName} دریافت شد"
                    } else {
                        "همه پیام‌های ${summary.botName} بروز هستند"
                    }
                    _syncState.value = SyncState.Success(msg)
                    _toastMessage.value = msg
                } else {
                    _syncState.value = SyncState.Idle
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "خطا در ارتباط با ربات بله"
                if (!silent) {
                    _syncState.value = SyncState.Error(msg)
                    _toastMessage.value = msg
                } else {
                    _syncState.value = SyncState.Idle
                }
            }
        }
    }

    fun toggleBookmark(post: BotPost) {
        viewModelScope.launch {
            repository.toggleBookmark(post)
            val updated = !post.bookmarked
            if (_selectedPost.value?.id == post.id) {
                _selectedPost.value = post.copy(bookmarked = updated)
            }
            _toastMessage.value = if (updated) "در نشان‌شده‌ها ذخیره شد" else "از نشان‌شده‌ها حذف شد"
        }
    }

    fun togglePin(post: BotPost) {
        viewModelScope.launch {
            repository.togglePin(post)
            _toastMessage.value = if (post.pinned) "سنجاق پیام برداشته شد" else "پیام در بالای لیست سنجاق شد"
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deleteLocally(postId)
            if (_selectedPost.value?.id == postId) {
                _selectedPost.value = null
            }
            _toastMessage.value = "پست از این دستگاه حذف شد"
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val POLL_INTERVAL_MS = 15000L
    }
}
