package com.cihat.egitim.lottieanimation.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.AppError
import com.cihat.egitim.lottieanimation.domain.model.LibraryStats
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.Profile
import com.cihat.egitim.lottieanimation.domain.model.ReportTarget
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.domain.repository.SocialRepository
import com.cihat.egitim.lottieanimation.ui.common.FeedState
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.PostChanges
import com.cihat.egitim.lottieanimation.ui.common.PostFeed
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ProfileDetails(
    val profile: Profile? = null,
    val isFollowing: Boolean = false,
    val isBlocked: Boolean = false,
    val isBusy: Boolean = false,
    val error: AppError? = null
)

data class ProfileState(
    val me: UserAccount? = null,
    val isMine: Boolean = false,
    val details: ProfileDetails = ProfileDetails(),
    val stats: LibraryStats = LibraryStats(),
    val feed: FeedState = FeedState()
)

/** @param uid whose profile to show, or null for the signed in person */
class ProfileViewModel(
    private val auth: AuthRepository,
    library: LibraryRepository,
    private val social: SocialRepository,
    private val messages: Messages,
    changes: PostChanges,
    private val uid: String?
) : ViewModel() {
    private val details = MutableStateFlow(ProfileDetails())
    private val feed = PostFeed(viewModelScope, social, messages, changes) { cursor ->
        social.postsBy(targetId() ?: throw AppError.NotSignedIn(), cursor)
    }

    val state: StateFlow<ProfileState> = combine(auth.user, details, library.stats, feed.state) { me, d, stats, posts ->
        ProfileState(me, isMine = uid == null || uid == me?.uid, d, stats, posts)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileState(me = auth.user.value, isMine = uid == null))

    private fun targetId(): String? = uid ?: auth.user.value?.uid

    /** Called each time the screen is shown, since counters change on other screens. */
    fun load() {
        val target = targetId() ?: return
        launchWithMessages(messages, onError = { e -> details.update { it.copy(error = e) } }) {
            details.update { it.copy(error = null, profile = it.profile?.takeIf { p -> p.uid == target }) }
            val me = auth.user.value
            if (me != null && target == me.uid) social.ensureProfile(me)
            val profile = social.profile(target)
            val other = me != null && target != me.uid
            val following = other && social.isFollowing(target)
            val blocked = other && social.blockedUsers().any { it.uid == target }
            details.value = ProfileDetails(profile, following, blocked)
        }
        feed.refresh()
    }

    fun toggleFollow() {
        val current = details.value
        val profile = current.profile ?: return
        if (current.isBusy) return
        val follow = !current.isFollowing
        details.update { it.copy(isBusy = true) }
        launchWithMessages(messages, onError = { details.update { it.copy(isBusy = false) } }) {
            social.setFollowing(profile.uid, follow)
            val count = (profile.followerCount + if (follow) 1 else -1).coerceAtLeast(0)
            details.update { it.copy(profile = profile.copy(followerCount = count), isFollowing = follow, isBusy = false) }
        }
    }

    fun setBlocked(blocked: Boolean) {
        val target = uid ?: return
        launchWithMessages(messages) {
            social.setBlocked(target, blocked)
            messages.show(if (blocked) "Kişi engellendi" else "Engel kaldırıldı")
            load()
        }
    }

    fun report(reason: String) {
        val target = uid ?: return
        launchWithMessages(messages) {
            social.report(ReportTarget.PROFILE, target, reason)
            messages.show("Bildirimin alındı, teşekkürler")
        }
    }

    fun save(name: String, bio: String) = launchWithMessages(messages) {
        social.updateProfile(name, bio)
        auth.updateName(name)
        load()
    }

    fun toggleLike(post: Post) = feed.toggleLike(post)
    fun loadMore() = feed.loadMore()
}
