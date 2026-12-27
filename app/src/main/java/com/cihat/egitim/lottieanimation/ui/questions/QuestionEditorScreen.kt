package com.cihat.egitim.lottieanimation.ui.questions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cihat.egitim.lottieanimation.domain.model.Limits
import com.cihat.egitim.lottieanimation.domain.study.BulkCardParser
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionEditorScreen(
    state: EditorState,
    onEdit: ((EditorState) -> EditorState) -> Unit,
    onRemoveOption: (Int) -> Unit,
    onSave: () -> Unit,
    onSaveAndNext: () -> Unit,
    onBack: () -> Unit
) {
    AppScaffold(title = if (state.isNew) "Soru ekle" else "Soruyu düzenle", onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(state.quizName, style = MaterialTheme.typography.titleMedium)
            val modes = if (state.isNew) EditorMode.entries else EditorMode.entries - EditorMode.BULK
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = state.mode == mode,
                        onClick = { onEdit { it.copy(mode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        icon = {}
                    ) {
                        Text(
                            when (mode) {
                                EditorMode.CARD -> "Kart"
                                EditorMode.MULTIPLE_CHOICE -> "Çoktan seçmeli"
                                EditorMode.BULK -> "Toplu"
                            },
                            maxLines = 1
                        )
                    }
                }
            }

            when (state.mode) {
                EditorMode.CARD -> {
                    Field("Ön yüz (soru, kelime)", state.text) { v -> onEdit { it.copy(text = v) } }
                    Field("Arka yüz (cevap, anlam)", state.answer) { v -> onEdit { it.copy(answer = v) } }
                    Field("Açıklama (isteğe bağlı)", state.explanation) { v -> onEdit { it.copy(explanation = v) } }
                }
                EditorMode.MULTIPLE_CHOICE -> {
                    Field("Soru", state.text) { v -> onEdit { it.copy(text = v) } }
                    OptionFields(state, onEdit, onRemoveOption)
                    Field("Açıklama (isteğe bağlı)", state.explanation) { v -> onEdit { it.copy(explanation = v) } }
                }
                EditorMode.BULK -> BulkField(state, onEdit)
            }

            OutlinedTextField(
                value = state.topic,
                onValueChange = { v -> onEdit { it.copy(topic = v.take(Limits.NAME)) } },
                label = { Text("Konu (isteğe bağlı)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (state.topicSuggestions.isNotEmpty()) {
                ChipRow {
                    state.topicSuggestions.forEach { topic ->
                        SuggestionChip(onClick = { onEdit { it.copy(topic = topic) } }, label = { Text(topic) })
                    }
                }
            }
            if (state.isNew) {
                Text("Kutu", style = MaterialTheme.typography.labelLarge)
                ChipRow {
                    repeat(state.boxCount) { i ->
                        FilterChip(selected = state.box == i, onClick = { onEdit { it.copy(box = i) } }, label = { Text("${i + 1}") })
                    }
                }
            }
            if (!state.hasRoom) {
                Text("Bir quizde en fazla ${Limits.QUESTIONS_PER_QUIZ} soru olabilir.", color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.isNew) {
                    OutlinedButton(onClick = onSaveAndNext, enabled = state.canSave, modifier = Modifier.weight(1f)) {
                        Text("Kaydet, yeni ekle", maxLines = 1)
                    }
                }
                Button(onClick = onSave, enabled = state.canSave, modifier = Modifier.weight(1f)) { Text("Kaydet") }
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(Limits.TEXT)) },
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun OptionFields(
    state: EditorState,
    onEdit: ((EditorState) -> EditorState) -> Unit,
    onRemoveOption: (Int) -> Unit
) {
    Text("Seçenekler (doğru olanı işaretle)", style = MaterialTheme.typography.labelLarge)
    state.options.forEachIndexed { i, option ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(
                selected = state.correctOption == i,
                onClick = { onEdit { it.copy(correctOption = i) } },
                modifier = Modifier.semantics { contentDescription = "${optionLetter(i)} doğru cevap" }
            )
            OutlinedTextField(
                value = option,
                onValueChange = { v ->
                    onEdit { s -> s.copy(options = s.options.mapIndexed { j, o -> if (j == i) v.take(Limits.TEXT) else o }) }
                },
                label = { Text("${optionLetter(i)}") },
                modifier = Modifier.weight(1f)
            )
            if (state.options.size > 2) {
                IconButton(onClick = { onRemoveOption(i) }) { Icon(Icons.Default.Close, contentDescription = "Seçeneği sil") }
            }
        }
    }
    if (state.options.size < Limits.OPTIONS) {
        TextButton(onClick = { onEdit { it.copy(options = it.options + "") } }) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Seçenek ekle")
        }
    }
}

@Composable
private fun BulkField(state: EditorState, onEdit: ((EditorState) -> EditorState) -> Unit) {
    val result = remember(state.bulkText) { BulkCardParser.parse(state.bulkText) }
    Text("Her satıra bir kart yaz. Ön ve arka yüzü tire, noktalı virgül ya da eşittir ile ayır.")
    OutlinedTextField(
        value = state.bulkText,
        onValueChange = { v -> onEdit { it.copy(bulkText = v) } },
        placeholder = { Text("apple - elma\nbook - kitap") },
        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp)
    )
    if (state.bulkText.isNotBlank()) {
        Text("${result.cards.size} kart hazır")
        if (result.rejectedLines.isNotEmpty()) {
            Text(
                "Anlaşılamayan satırlar: ${result.rejectedLines.take(10).joinToString()}. Bunlar eklenmez.",
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        content()
    }
}
