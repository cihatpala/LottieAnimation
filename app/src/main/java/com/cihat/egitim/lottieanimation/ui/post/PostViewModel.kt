package com.cihat.egitim.lottieanimation.ui.post

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.cihat.egitim.lottieanimation.domain.model.Comment
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.ReportTarget
import com.cihat.egitim.lottieanimation.domain.model.SharedContent
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.PostChange
import com.cihat.egitim.lottieanimation.ui.common.PostChanges
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import com.cihat.egitim.lottieanimation.ui.common.withLike
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostState(
    val post: Post? = null,
    val content: SharedContent? = null,
    val comments: List<Comment> = emptyList(),
    val liked: Boolean = false,
    val myId: String? = null,
    val error: AppError? = null,
    val isImporting: Boolean = false,
    val isImported: Boolean = false,
    val isSending: Boolean = false
) {
    val isMine: Boolean get() = post != null && post.authorId == myId
}

class PostViewModel(
    private val auth: AuthRepository,
    private val social: SocialRepository,
    private val library: LibraryRepository,
    private val messages: Messages,
    private val changes: PostChanges,
    private val postId: String
) : ViewModel() {
    private val _state = MutableStateFlow(PostState())
    val state: StateFlow<PostState> = _state
    private var likeInFlight = false

    init {
        viewModelScope.launch {
            auth.user.collect { user ->
                _state.update { it.copy(myId = user?.uid) }
                load()
            }
        }
    }

    fun load() = launchWithMessages(messages, onError = { e -> _state.update { it.copy(error = e) } }) {
        _state.update { it.copy(error = null) }
        val post = social.post(postId)
        val liked = postId in social.likedPostIds(listOf(postId))
        _state.update { it.copy(post = post, liked = liked) }
        val content = social.content(post)
        val comments = social.comments(postId)
        _state.update { it.copy(content = content, comments = comments) }
    }

    fun toggleLike() {
        val before = _state.value
        val post = before.post ?: return
        if (likeInFlight) return
        likeInFlight = true
        val liked = !before.liked
        update(post.withLike(liked), liked)
        launchWithMessages(messages, onError = { update(post, before.liked); likeInFlight = false }) {
            social.setLiked(postId, liked)
            likeInFlight = false
        }
    }

    private fun update(post: Post, liked: Boolean) {
        _state.update { it.copy(post = post, liked = liked) }
        changes.flow.tryEmit(PostChange.Updated(post, liked))
    }

    /** Works without an account too; the counter is only for signed in people. */
    fun import() {
        val current = _state.value
        val post = current.post ?: return
        val content = current.content ?: return
        if (current.isImporting || current.isImported) return
        _state.update { it.copy(isImporting = true) }
        launchWithMessages(messages, onError = { _state.update { it.copy(isImporting = false) } }) {
            library.importContent(post, content)
            _state.update { it.copy(isImporting = false, isImported = true) }
            messages.show("Quizlerine eklendi")
            if (current.myId != null && !current.isMine) {
                try {
                    social.markImported(postId)
                } catch (_: AppError) {
                    // The copy is already on the phone, a missing count is not worth an error.
                }
            }
        }
    }

    fun addComment(text: String, onSent: () -> Unit) {
        if (text.isBlank() || _state.value.isSending) return
        _state.update { it.copy(isSending = true) }
        launchWithMessages(messages, onError = { _state.update { it.copy(isSending = false) } }) {
            val comment = social.addComment(postId, text)
            _state.update { it.copy(comments = listOf(comment) + it.comments, isSending = false) }
            changeCommentCount(1)
            onSent()
        }
    }

    fun deleteComment(id: String) = launchWithMessages(messages) {
        social.deleteComment(postId, id)
        _state.update { s -> s.copy(comments = s.comments.filter { it.id != id }) }
        changeCommentCount(-1)
    }

    private fun changeCommentCount(by: Int) {
        val s = _state.value
        s.post?.let { update(it.copy(commentCount = (it.commentCount + by).coerceAtLeast(0)), s.liked) }
    }

    fun deletePost(onDeleted: () -> Unit) = launchWithMessages(messages) {
        social.deletePost(postId)
        changes.flow.tryEmit(PostChange.Removed(postId))
        messages.show("Paylaşım silindi")
        onDeleted()
    }

    fun report(target: ReportTarget, id: String, reason: String) = launchWithMessages(messages) {
        social.report(target, id, reason)
        messages.show("Bildirimin alındı, teşekkürler")
    }
}
