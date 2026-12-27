package com.cihat.egitim.lottieanimation.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.cihat.egitim.lottieanimation.domain.model.Category
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.model.QuizSummary
import com.cihat.egitim.lottieanimation.ui.components.CategoryPicker
import kotlin.math.roundToInt

/** Creates a quiz, or edits one when [fixedBoxCount] is given. */
@Composable
fun QuizDialog(
    title: String,
    categories: List<Category>,
    initialName: String = "",
    initialCategoryId: String? = null,
    fixedBoxCount: Int? = null,
    onConfirm: (name: String, boxCount: Int, categoryId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var categoryId by rememberSaveable { mutableStateOf(initialCategoryId) }
    var boxes by rememberSaveable { mutableIntStateOf(fixedBoxCount ?: 4) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(Limits.NAME) },
                    label = { Text("Ad") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryPicker(categories, categoryId) { categoryId = it }
                if (fixedBoxCount == null) {
                    Column {
                        Text("$boxes kutu")
                        Slider(
                            value = boxes.toFloat(),
                            onValueChange = { boxes = it.roundToInt() },
                            valueRange = 2f..Limits.BOXES.toFloat(),
                            steps = Limits.BOXES - 3
                        )
                        Text(
                            "Bildiğin soru bir sonraki kutuya geçer ve daha seyrek sorulur. Bilemediğin ilk kutuya döner.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onDismiss(); onConfirm(name, boxes, categoryId) }) {
                Text(if (fixedBoxCount == null) "Oluştur" else "Kaydet")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}

/** Chooses one box or all of them. */
@Composable
fun StartDialog(summary: QuizSummary, onStart: (box: Int?, reversed: Boolean) -> Unit, onDismiss: () -> Unit) {
    var reversed by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kutuyu seç") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                summary.boxSizes.withIndex().chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (index, size) ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                BoxCircle(index, size) { onStart(index, reversed) }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tersten sor")
                        Text(
                            "Kartlarda cevabı gösterir, soruyu sen hatırlarsın",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = reversed, onCheckedChange = { reversed = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onStart(null, reversed) }) { Text("Hepsini sor") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Kapat") } }
    )
}

@Composable
private fun BoxCircle(index: Int, size: Int, onClick: () -> Unit) {
    Box(Modifier.alpha(if (size == 0) 0.4f else 1f), contentAlignment = Alignment.TopCenter) {
        Box(
            modifier = Modifier
                .padding(top = 12.dp)
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable(enabled = size > 0, onClickLabel = "Kutu ${index + 1} ile başla", onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Text("$size soru", color = MaterialTheme.colorScheme.onSecondaryContainer) }
        Box(
            modifier = Modifier.size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("${index + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}
