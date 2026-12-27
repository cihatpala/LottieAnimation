package com.cihat.egitim.lottieanimation.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cihat.egitim.lottieanimation.domain.model.QuizSource
import com.cihat.egitim.lottieanimation.domain.model.QuizSummary
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.ui.components.ActionTone
import com.cihat.egitim.lottieanimation.ui.components.Avatar
import com.cihat.egitim.lottieanimation.ui.components.NO_CATEGORY
import com.cihat.egitim.lottieanimation.ui.components.SwipeAction
import com.cihat.egitim.lottieanimation.ui.components.SwipeActions
import com.cihat.egitim.lottieanimation.ui.components.SwipeGroup

@Composable
fun QuizCard(
    summary: QuizSummary,
    owner: UserAccount?,
    categoryPath: List<String>,
    group: SwipeGroup,
    onStart: () -> Unit,
    onOpenBox: (Int) -> Unit,
    onAdd: () -> Unit,
    onShare: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAuthor: (String) -> Unit
) {
    val quiz = summary.quiz
    var expanded by rememberSaveable(quiz.id) { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (owner != null || quiz.source != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    owner?.let {
                        Avatar(it.name, it.photoUrl, 28.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(it.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                quiz.source?.let { SourceBadge(it, onAuthor) }
            }
        }
        SwipeActions(
            key = quiz.id,
            group = group,
            startActions = listOf(
                SwipeAction(Icons.Default.Add, "Soru ekle", onClick = onAdd),
                SwipeAction(Icons.Default.Share, "Paylaş", onClick = onShare)
            ),
            endActions = listOf(
                SwipeAction(Icons.Default.Edit, "Düzenle", ActionTone.TERTIARY, onEdit),
                SwipeAction(Icons.Default.Delete, "Sil", ActionTone.ERROR, onDelete)
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        categoryPath.joinToString(" › ").ifEmpty { NO_CATEGORY },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(quiz.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (summary.dueCount > 0) "${summary.questionCount} soru · ${summary.dueCount} tekrar" else "${summary.questionCount} soru",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                FilledIconButton(onClick = { expanded = !expanded }) {
                    Icon(Icons.Default.Description, contentDescription = if (expanded) "Kutuları gizle" else "Kutuları göster")
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    FilledIconButton(onClick = onStart) { Icon(Icons.Default.PlayArrow, contentDescription = "Başlat") }
                    if (summary.questionCount == 0) {
                        Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.error, CircleShape).align(Alignment.TopEnd))
                    }
                }
            }
        }
        if (expanded) BoxGrid(summary.boxSizes, onOpenBox)
    }
}

@Composable
private fun SourceBadge(source: QuizSource, onAuthor: (String) -> Unit) {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp))
            .clickable(enabled = source.authorId != null) { source.authorId?.let(onAuthor) }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Default.Download, contentDescription = "Alındığı kişi", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
        Avatar(source.authorName, source.authorPhotoUrl, 20.dp)
        Text(source.authorName, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

@Composable
private fun BoxGrid(sizes: List<Int>, onOpenBox: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sizes.withIndex().chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (index, size) ->
                    Card(
                        onClick = { onOpenBox(index) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Kutu ${index + 1}", style = MaterialTheme.typography.titleSmall)
                            Text("$size soru")
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
