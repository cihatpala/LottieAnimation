package com.cihat.egitim.lottieanimation.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

private val reasons = listOf("Spam veya reklam", "Uygunsuz içerik", "Taciz veya hakaret", "Yanlış bilgi", "Telif hakkı ihlali")

@Composable
fun ReportDialog(onReport: (String) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Neden bildiriyorsun?") },
        text = {
            Column {
                reasons.forEach { reason ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(selected = chosen == reason, role = Role.RadioButton) { chosen = reason },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = chosen == reason, onClick = { chosen = reason })
                        Text(reason)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = chosen != null, onClick = { onDismiss(); chosen?.let(onReport) }) { Text("Bildir") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } }
    )
}
