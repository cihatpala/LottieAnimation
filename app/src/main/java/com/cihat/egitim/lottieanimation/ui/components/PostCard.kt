package com.cihat.egitim.lottieanimation.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.PostType
import com.cihat.egitim.lottieanimation.ui.common.FeedState

data class PostActions(
    val onOpen: (Post) -> Unit,
    val onAuthor: (String) -> Unit,
    val onLike: (Post) -> Unit
)

fun LazyListScope.postItems(state: FeedState, actions: PostActions, onLoadMore: () -> Unit) {
    items(state.posts, key = { it.id }) { post -> PostCard(post, post.id in state.likedIds, actions) }
    if (state.hasMore) {
        item(key = "more") {
            LaunchedEffect(state.posts.size) { onLoadMore() }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(Modifier.size(24.dp))
            }
        }
    }
}

@Composable
fun PostCard(post: Post, liked: Boolean, actions: PostActions) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { actions.onOpen(post) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
            PostHeader(post, onAuthor = { actions.onAuthor(post.authorId) })
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 12.dp)
            ) {
                Icon(post.type.icon(), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (post.description.isNotBlank()) {
                Text(
                    post.description,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                post.sizeText(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LikeButton(liked, post.likeCount) { actions.onLike(post) }
                Spacer(Modifier.width(16.dp))
                Counter(Icons.AutoMirrored.Filled.Comment, post.commentCount, "yorum")
                Spacer(Modifier.weight(1f))
                Counter(Icons.Default.Download, post.importCount, "kez alındı")
            }
        }
    }
}

@Composable
fun PostHeader(post: Post, onAuthor: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Profili aç", onClick = onAuthor)
    ) {
        Avatar(post.authorName, post.authorPhotoUrl, 40.dp)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(post.authorName, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                relativeTime(post.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun LikeButton(liked: Boolean, count: Int, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClick) {
            Icon(
                if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (liked) "Beğeniyi geri al" else "Beğen",
                tint = if (liked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text("$count")
    }
}

@Composable
private fun Counter(icon: ImageVector, count: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text("$count")
    }
}

fun PostType.icon(): ImageVector = if (this == PostType.CATEGORY) Icons.Default.Folder else Icons.Default.Quiz

fun Post.sizeText(): String =
    if (type == PostType.CATEGORY) "Kategori · $quizCount quiz · $questionCount soru" else "Quiz · $questionCount soru"
