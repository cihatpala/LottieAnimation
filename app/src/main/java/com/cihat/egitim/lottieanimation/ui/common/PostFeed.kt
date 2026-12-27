package com.cihat.egitim.lottieanimation.ui.common

import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.repository.PostPage
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

sealed interface PostChange {
    data class Updated(val post: Post, val liked: Boolean) : PostChange
    data class Removed(val postId: String) : PostChange
}

/** Keeps every open list in step when a post changes on another screen. */
class PostChanges {
    val flow = MutableSharedFlow<PostChange>(extraBufferCapacity = 16)
}

data class FeedState(
    val posts: List<Post> = emptyList(),
    val likedIds: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: AppError? = null
)

/** A paged list of posts with likes, used by Explore and by profiles. */
class PostFeed(
    private val scope: CoroutineScope,
    private val social: SocialRepository,
    private val messages: Messages,
    private val changes: PostChanges,
    private val load: suspend (cursor: Any?) -> PostPage
) {
    private val _state = MutableStateFlow(FeedState())
    val state: StateFlow<FeedState> = _state
    private var cursor: Any? = null
    private var job: Job? = null
    private val likesInFlight = mutableSetOf<String>()

    init {
        scope.launch {
            changes.flow.collect { change ->
                _state.update { s ->
                    when (change) {
                        is PostChange.Updated -> s.copy(
                            posts = s.posts.map { if (it.id == change.post.id) change.post else it },
                            likedIds = if (change.liked) s.likedIds + change.post.id else s.likedIds - change.post.id
                        )
                        is PostChange.Removed -> s.copy(posts = s.posts.filter { it.id != change.postId })
                    }
                }
            }
        }
    }

    fun refresh(clear: Boolean = false) {
        job?.cancel()
        cursor = null
        _state.update { (if (clear) FeedState() else it).copy(isLoading = true, isLoadingMore = false, error = null) }
        job = scope.launch { fetch(reset = true) }
    }

    fun loadMore() {
        val s = _state.value
        if (s.isLoading || s.isLoadingMore || !s.hasMore) return
        _state.update { it.copy(isLoadingMore = true) }
        job = scope.launch { fetch(reset = false) }
    }

    private suspend fun fetch(reset: Boolean) {
        try {
            var page = load(cursor)
            // Filters can empty a page although more posts follow.
            var tries = 0
            while (page.posts.isEmpty() && page.cursor != null && tries++ < 5) page = load(page.cursor)
            val liked = social.likedPostIds(page.posts.map { it.id })
            cursor = page.cursor
            _state.update { s ->
                val old = if (reset) emptyList() else s.posts
                val known = old.mapTo(HashSet()) { it.id }
                s.copy(
                    posts = old + page.posts.filter { it.id !in known },
                    likedIds = if (reset) liked else s.likedIds + liked,
                    isLoading = false,
                    isLoadingMore = false,
                    hasMore = page.cursor != null,
                    error = null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = e.asAppError()
            _state.update { it.copy(isLoading = false, isLoadingMore = false, hasMore = false, error = error) }
            if (_state.value.posts.isNotEmpty()) messages.show(error)
        }
    }

    fun toggleLike(post: Post) {
        // A second tap while the first is on its way would undo the wrong state.
        if (!likesInFlight.add(post.id)) return
        val liked = post.id !in _state.value.likedIds
        val changed = post.withLike(liked)
        changes.flow.tryEmit(PostChange.Updated(changed, liked))
        scope.launch {
            try {
                social.setLiked(post.id, liked)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                changes.flow.tryEmit(PostChange.Updated(post, !liked))
                messages.show(e.asAppError())
            } finally {
                likesInFlight -= post.id
            }
        }
    }
}

fun Post.withLike(liked: Boolean) = copy(likeCount = (likeCount + if (liked) 1 else -1).coerceAtLeast(0))
