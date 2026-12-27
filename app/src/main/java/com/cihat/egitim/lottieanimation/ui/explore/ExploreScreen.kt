package com.cihat.egitim.lottieanimation.ui.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.cihat.egitim.lottieanimation.domain.model.FeedSort
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.cihat.egitim.lottieanimation.ui.common.FeedState
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.PostChanges
import com.cihat.egitim.lottieanimation.ui.common.PostFeed
import com.cihat.egitim.lottieanimation.ui.common.userMessage
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.components.PostActions
import com.cihat.egitim.lottieanimation.ui.components.postItems
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExploreState(
    val sort: FeedSort = FeedSort.NEWEST,
    val query: String = "",
    val feed: FeedState = FeedState(isLoading = true)
)

class ExploreViewModel(
    auth: AuthRepository,
    social: SocialRepository,
    messages: Messages,
    changes: PostChanges
) : ViewModel() {
    private val sort = MutableStateFlow(FeedSort.NEWEST)
    private val query = MutableStateFlow("")
    private val feed = PostFeed(viewModelScope, social, messages, changes) { cursor -> social.feed(sort.value, query.value, cursor) }
    private var searchJob: Job? = null

    val state: StateFlow<ExploreState> = combine(sort, query, feed.state, ::ExploreState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExploreState())

    init {
        // Likes, follows and blocks depend on who is signed in.
        viewModelScope.launch {
            auth.user.map { it?.uid }.distinctUntilChanged().collect { feed.refresh(clear = true) }
        }
    }

    fun setSort(value: FeedSort) {
        if (sort.value == value) return
        sort.value = value
        feed.refresh(clear = true)
    }

    fun setQuery(value: String) {
        query.value = value
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(400)
            feed.refresh(clear = true)
        }
    }

    fun refresh() = feed.refresh()
    fun loadMore() = feed.loadMore()
    fun toggleLike(post: Post) = feed.toggleLike(post)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    state: ExploreState,
    actions: PostActions,
    onMenu: () -> Unit,
    onSort: (FeedSort) -> Unit,
    onQuery: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSignIn: () -> Unit
) {
    val focus = LocalFocusManager.current
    AppScaffold(title = "Keşfet", onMenu = onMenu) {
        Column(Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = state.sort.ordinal) {
                FeedSort.entries.forEach { sort ->
                    Tab(
                        selected = state.sort == sort,
                        onClick = { onSort(sort) },
                        text = {
                            Text(
                                when (sort) {
                                    FeedSort.NEWEST -> "Yeni"
                                    FeedSort.POPULAR -> "Popüler"
                                    FeedSort.FOLLOWING -> "Takip"
                                }
                            )
                        }
                    )
                }
            }
            if (state.sort != FeedSort.FOLLOWING) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    placeholder = { Text("Konu veya kişi ara") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQuery("") }) { Icon(Icons.Default.Close, contentDescription = "Temizle") }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            val feed = state.feed
            if (feed.isLoading && feed.posts.isEmpty()) {
                LoadingBox()
            } else {
                PullToRefreshBox(isRefreshing = feed.isLoading, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
                    if (feed.posts.isEmpty()) {
                        EmptyFeed(state, onRefresh, onSignIn)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) { postItems(feed, actions, onLoadMore) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFeed(state: ExploreState, onRefresh: () -> Unit, onSignIn: () -> Unit) {
    val error = state.feed.error
    when {
        error is AppError.NotSignedIn -> EmptyState(
            Icons.Default.Explore, "Takip ettiklerin burada",
            "Giriş yapınca takip ettiğin kişilerin paylaşımlarını burada görürsün.",
            actionLabel = "Giriş yap", onAction = onSignIn
        )
        error != null -> EmptyState(
            Icons.Default.CloudOff, "Paylaşımlar yüklenemedi", error.userMessage(),
            actionLabel = "Tekrar dene", onAction = onRefresh
        )
        state.sort == FeedSort.FOLLOWING -> EmptyState(
            Icons.Default.Explore, "Henüz paylaşım yok", "Beğendiğin kişileri profillerinden takip et, yeni paylaşımları burada çıksın."
        )
        state.query.isNotBlank() -> EmptyState(Icons.Default.Search, "Sonuç yok", "Başka bir kelimeyle dene.")
        else -> EmptyState(
            Icons.Default.Explore, "İlk paylaşımı sen yap",
            "Quizlerim sayfasında bir quizi sağa kaydır ve paylaş düğmesine dokun."
        )
    }
}
