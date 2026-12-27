package com.cihat.egitim.lottieanimation.ui.post

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cihat.egitim.lottieanimation.domain.model.CategoryNode
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.model.Comment
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.ReportTarget
import com.cihat.egitim.lottieanimation.domain.model.SharedContent
import com.cihat.egitim.lottieanimation.domain.model.SharedQuiz
import com.cihat.egitim.lottieanimation.ui.common.userMessage
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.Avatar
import com.cihat.egitim.lottieanimation.ui.components.ConfirmDialog
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LikeButton
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.components.OverflowMenu
import com.cihat.egitim.lottieanimation.ui.components.PostHeader
import com.cihat.egitim.lottieanimation.ui.components.ReportDialog
import com.cihat.egitim.lottieanimation.ui.components.relativeTime
import com.cihat.egitim.lottieanimation.ui.components.sizeText

data class PostScreenActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onAuthor: (String) -> Unit,
    val onLike: () -> Unit,
    val onImport: () -> Unit,
    val onComment: (String, () -> Unit) -> Unit,
    val onDeleteComment: (String) -> Unit,
    val onDeletePost: () -> Unit,
    val onReport: (ReportTarget, String, String) -> Unit,
    val onSignIn: () -> Unit
)

@Composable
fun PostScreen(state: PostState, actions: PostScreenActions) {
    var confirmDelete by remember { mutableStateOf(false) }
    var deletingComment by remember { mutableStateOf<Comment?>(null) }
    var reporting by remember { mutableStateOf<Pair<ReportTarget, String>?>(null) }
    val post = state.post

    AppScaffold(
        title = "Paylaşım",
        onBack = actions.onBack,
        actions = {
            if (post != null && state.isMine) {
                OverflowMenu(listOf("Paylaşımı sil" to { confirmDelete = true }))
            } else if (post != null && state.myId != null) {
                OverflowMenu(listOf("Bildir" to { reporting = ReportTarget.POST to post.id }))
            }
        }
    ) {
        when {
            post == null && state.error != null -> EmptyState(
                Icons.Default.CloudOff, "Paylaşım açılamadı", state.error.userMessage(),
                actionLabel = "Tekrar dene", onAction = actions.onRetry
            )
            post == null -> LoadingBox()
            else -> Column(Modifier.fillMaxSize().imePadding()) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "header") { Header(post, state, actions) }
                    state.content?.let { contentItems(it) }
                    item(key = "comments") {
                        HorizontalDivider()
                        Text("Yorumlar (${post.commentCount})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                    }
                    if (state.comments.isEmpty()) {
                        item(key = "no-comments") { Text("İlk yorumu sen yaz.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(state.comments, key = { it.id }) { comment ->
                        CommentRow(
                            comment = comment,
                            canDelete = state.isMine || comment.authorId == state.myId,
                            canReport = state.myId != null && comment.authorId != state.myId,
                            onAuthor = { actions.onAuthor(comment.authorId) },
                            onDelete = { deletingComment = comment },
                            onReport = { reporting = ReportTarget.COMMENT to "${post.id}/${comment.id}" }
                        )
                    }
                }
                CommentInput(state, actions)
            }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            "Paylaşımı sil", "Keşfet'ten kaldırılır. Daha önce alanların kopyası onlarda kalır.", "Sil",
            onConfirm = actions.onDeletePost, onDismiss = { confirmDelete = false }
        )
    }
    deletingComment?.let { comment ->
        ConfirmDialog(
            "Yorumu sil", comment.text, "Sil",
            onConfirm = { actions.onDeleteComment(comment.id) }, onDismiss = { deletingComment = null }
        )
    }
    reporting?.let { (target, id) ->
        ReportDialog(onReport = { actions.onReport(target, id, it) }, onDismiss = { reporting = null })
    }
}

@Composable
private fun Header(post: Post, state: PostState, actions: PostScreenActions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PostHeader(post) { actions.onAuthor(post.authorId) }
        Text(post.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(post.sizeText(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        post.originalAuthorName?.let { Text("Asıl hazırlayan: $it", style = MaterialTheme.typography.bodySmall) }
        if (post.description.isNotBlank()) Text(post.description)
        Row(verticalAlignment = Alignment.CenterVertically) {
            LikeButton(state.liked, post.likeCount) { if (state.myId == null) actions.onSignIn() else actions.onLike() }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = actions.onImport,
                enabled = state.content != null && !state.isImporting && !state.isImported
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (state.isImported) "Eklendi" else "Quizlerime ekle")
            }
        }
    }
}

private fun LazyListScope.contentItems(content: SharedContent) {
    val rows = contentRows(content)
    item(key = "content-title") { Text("İçindekiler", style = MaterialTheme.typography.titleMedium) }
    items(rows, key = { it.key }) { row ->
        Row(Modifier.fillMaxWidth().padding(start = (row.depth.coerceAtMost(6) * 16).dp)) {
            when (row) {
                is ContentRow.Folder -> IconLine(Icons.Default.Folder, row.node.name)
                is ContentRow.QuizRow -> QuizPreview(row.quiz)
            }
        }
    }
}

private sealed interface ContentRow {
    val key: String
    val depth: Int

    data class Folder(val node: CategoryNode, override val depth: Int) : ContentRow {
        override val key = "category-${node.id}"
    }

    data class QuizRow(val quiz: SharedQuiz, override val depth: Int) : ContentRow {
        override val key = "quiz-${quiz.id}"
    }
}

private fun contentRows(content: SharedContent): List<ContentRow> {
    val ids = content.categories.mapTo(HashSet()) { it.id }
    val byCategory = content.quizzes.groupBy { q -> q.categoryId?.takeIf { it in ids } }
    val folders = CategoryTree.flatten(CategoryTree.build(content.categories)).flatMap { (node, depth) ->
        listOf(ContentRow.Folder(node, depth)) + byCategory[node.id].orEmpty().map { ContentRow.QuizRow(it, depth + 1) }
    }
    return folders + byCategory[null].orEmpty().map { ContentRow.QuizRow(it, 0) }
}

@Composable
private fun IconLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(text, fontWeight = FontWeight.Medium)
    }
}

/** Enough questions to judge the quality, not the whole quiz. */
@Composable
private fun QuizPreview(quiz: SharedQuiz) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            IconLine(Icons.Default.Quiz, quiz.name)
            quiz.questions.take(PREVIEW).forEach {
                Text("• ${it.text}", maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            }
            val rest = quiz.questions.size - PREVIEW
            if (rest > 0) {
                Text("ve $rest soru daha", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private const val PREVIEW = 3

@Composable
private fun CommentRow(
    comment: Comment,
    canDelete: Boolean,
    canReport: Boolean,
    onAuthor: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit
) {
    Row {
        IconButton(onClick = onAuthor) { Avatar(comment.authorName, comment.authorPhotoUrl, 36.dp) }
        Column(Modifier.weight(1f).padding(start = 4.dp, top = 4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(comment.authorName, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Text(relativeTime(comment.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(comment.text)
        }
        val items = buildList {
            if (canDelete) add("Sil" to onDelete)
            if (canReport) add("Bildir" to onReport)
        }
        if (items.isNotEmpty()) OverflowMenu(items)
    }
}

@Composable
private fun CommentInput(state: PostState, actions: PostScreenActions) {
    if (state.myId == null) {
        TextButton(onClick = actions.onSignIn, modifier = Modifier.fillMaxWidth()) { Text("Yorum yazmak için giriş yap") }
        return
    }
    var text by rememberSaveable { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(Limits.COMMENT) },
            placeholder = { Text("Yorum yaz") },
            maxLines = 4,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = { actions.onComment(text) { text = "" } }, enabled = text.isNotBlank() && !state.isSending) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gönder")
        }
    }
}
