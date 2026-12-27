package com.cihat.egitim.lottieanimation.ui.study

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.cihat.egitim.lottieanimation.R
import com.cihat.egitim.lottieanimation.domain.model.Question
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.questions.optionLetter

data class StudyActions(
    val onReveal: () -> Unit,
    val onAnswerCard: (Boolean) -> Unit,
    val onChooseOption: (Int) -> Unit,
    val onNext: () -> Unit,
    val onRetryWrong: () -> Unit,
    val onQuit: () -> Unit
)

@Composable
fun StudyScreen(state: StudyState, actions: StudyActions) {
    AppScaffold(title = "Çalış", onBack = actions.onQuit) {
        when {
            state.isFinished -> Result(state, actions)
            state.isLoading || state.question == null -> LoadingBox()
            else -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                Text("${(state.position + 1)} / ${state.total}", style = MaterialTheme.typography.labelLarge)
                LinearProgressIndicator(
                    progress = { state.position / state.total.toFloat() },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
                key(state.question.id, state.position) {
                    if (state.question.isMultipleChoice) MultipleChoice(state, state.question, actions)
                    else FlashCard(state, state.question, actions)
                }
            }
        }
    }
}

/** The closed box moves gently until it is tapped, then opens over the answer. */
@Composable
private fun FlashCard(state: StudyState, question: Question, actions: StudyActions) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.animation_box_no_circle))
    val waiting by rememberInfiniteTransition(label = "box").animateFloat(
        initialValue = CLOSED,
        targetValue = 0.345f,
        animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
        label = "box"
    )
    val opening by animateLottieCompositionAsState(composition, isPlaying = state.isAnswerVisible)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (question.topic.isNotBlank()) Text(question.topic, style = MaterialTheme.typography.labelMedium)
        Text(state.prompt, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Box(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .aspectRatio(1.1f)
                .clickable(enabled = !state.isAnswerVisible, onClickLabel = "Cevabı göster", onClick = actions.onReveal),
            contentAlignment = Alignment.Center
        ) {
            LottieAnimation(
                composition = composition,
                progress = { if (state.isAnswerVisible) CLOSED + opening * (1f - CLOSED) else waiting },
                modifier = Modifier.fillMaxSize()
            )
        }
        if (state.isAnswerVisible) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.solution, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    if (question.explanation.isNotBlank()) {
                        Text(question.explanation, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { actions.onAnswerCard(false) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Close, contentDescription = null)
                    Text("Yanlış")
                }
                Button(onClick = { actions.onAnswerCard(true) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Text("Doğru")
                }
            }
        } else {
            Button(onClick = actions.onReveal) { Text("Cevabı göster") }
        }
    }
}

private const val CLOSED = 0.23f

@Composable
private fun MultipleChoice(state: StudyState, question: Question, actions: StudyActions) {
    val answered = state.chosenOption != null
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (question.topic.isNotBlank()) Text(question.topic, style = MaterialTheme.typography.labelMedium)
        Text(question.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        question.options.forEachIndexed { i, option ->
            val isCorrect = answered && i == question.correctOption
            val isWrong = i == state.chosenOption && i != question.correctOption
            val scheme = MaterialTheme.colorScheme
            Card(
                onClick = { actions.onChooseOption(i) },
                enabled = !answered,
                modifier = Modifier.fillMaxWidth(),
                border = when {
                    isCorrect -> BorderStroke(2.dp, scheme.primary)
                    isWrong -> BorderStroke(2.dp, scheme.error)
                    else -> null
                },
                colors = CardDefaults.cardColors(
                    containerColor = scheme.surfaceVariant,
                    disabledContainerColor = when {
                        isCorrect -> scheme.primaryContainer
                        isWrong -> scheme.errorContainer
                        else -> scheme.surfaceVariant
                    },
                    disabledContentColor = when {
                        isCorrect -> scheme.onPrimaryContainer
                        isWrong -> scheme.onErrorContainer
                        else -> scheme.onSurfaceVariant
                    }
                )
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${optionLetter(i)})", fontWeight = FontWeight.Bold)
                    Text(option, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    if (isCorrect) Icon(Icons.Default.Check, contentDescription = "Doğru cevap")
                    if (isWrong) Icon(Icons.Default.Close, contentDescription = "Yanlış cevap")
                }
            }
        }
        if (answered) {
            if (question.explanation.isNotBlank()) Text(question.explanation)
            Button(onClick = actions.onNext, modifier = Modifier.fillMaxWidth()) { Text("Devam") }
        }
    }
}

@Composable
private fun Result(state: StudyState, actions: StudyActions) {
    if (state.total == 0) {
        EmptyState(
            icon = Icons.Default.EmojiEvents,
            title = "Burada çalışılacak soru yok",
            text = "Başka bir kutu seçebilir veya yeni soru ekleyebilirsin.",
            actionLabel = "Geri dön",
            onAction = actions.onQuit
        )
        return
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Default.EmojiEvents,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.height(72.dp).aspectRatio(1f)
        )
        Text("Tamamlandı", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("${state.total} sorudan ${state.correct} doğru, ${state.wrong} yanlış", style = MaterialTheme.typography.titleMedium)
        if (state.wrong > 0) {
            Button(onClick = actions.onRetryWrong, modifier = Modifier.fillMaxWidth()) { Text("Yanlışları tekrar et") }
        }
        OutlinedButton(onClick = actions.onQuit, modifier = Modifier.fillMaxWidth()) { Text("Bitir") }
    }
}
