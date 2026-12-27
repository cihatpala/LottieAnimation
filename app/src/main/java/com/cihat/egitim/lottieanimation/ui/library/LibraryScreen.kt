package com.cihat.egitim.lottieanimation.ui.library

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.model.QuizSummary
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.ConfirmDialog
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.components.PrimaryAlert
import com.cihat.egitim.lottieanimation.ui.components.SwipeGroup
import kotlin.math.roundToInt

data class LibraryActions(
    val onMenu: () -> Unit,
    val onSelectCategory: (String?) -> Unit,
    val onCreateQuiz: (String, Int, String?) -> Unit,
    val onUpdateQuiz: (String, String, String?) -> Unit,
    val onDeleteQuiz: (String) -> Unit,
    val onReorder: (List<String>) -> Unit,
    val onStudy: (quizId: String, box: Int?, reversed: Boolean) -> Unit,
    val onStudyDue: () -> Unit,
    val onOpenBox: (quizId: String, box: Int) -> Unit,
    val onAddQuestion: (String) -> Unit,
    val onShare: (String) -> Unit,
    val onAuthor: (String) -> Unit
)

@Composable
fun LibraryScreen(state: LibraryState, actions: LibraryActions) {
    var showCreate by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<QuizSummary?>(null) }
    var deleting by remember { mutableStateOf<QuizSummary?>(null) }
    var starting by remember { mutableStateOf<QuizSummary?>(null) }
    var emptyQuiz by remember { mutableStateOf<QuizSummary?>(null) }

    Box {
        AppScaffold(
            title = "Quizlerim",
            onMenu = actions.onMenu,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showCreate = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Quiz ekle") },
                    text = { Text("Quiz ekle") }
                )
            }
        ) {
            when {
                state.isLoading -> LoadingBox()
                state.totalQuizzes == 0 && state.categories.isEmpty() -> EmptyState(
                    icon = Icons.Default.Quiz,
                    title = "Henüz quizin yok",
                    text = "Ezberlemek istediğin her şeyi ekleyebilirsin: İngilizce kelimeler, tarihler, formüller.",
                    actionLabel = "İlk quizini oluştur",
                    onAction = { showCreate = true }
                )
                else -> Column(Modifier.fillMaxSize()) {
                    CategoryChips(state, actions.onSelectCategory)
                    QuizList(
                        state = state,
                        actions = actions,
                        onStart = { if (it.questionCount == 0) emptyQuiz = it else starting = it },
                        onEdit = { editing = it },
                        onDelete = { deleting = it }
                    )
                }
            }
        }
        emptyQuiz?.let { quiz ->
            PrimaryAlert(
                title = "Uyarı",
                message = "Bu quizde henüz soru yok",
                onDismiss = { emptyQuiz = null },
                confirmText = "Soru ekle",
                onConfirm = { emptyQuiz = null; actions.onAddQuestion(quiz.quiz.id) }
            )
        }
    }

    if (showCreate) {
        QuizDialog(
            title = "Quiz oluştur",
            categories = state.categories,
            initialCategoryId = state.categoryId,
            onConfirm = actions.onCreateQuiz,
            onDismiss = { showCreate = false }
        )
    }
    editing?.let { item ->
        QuizDialog(
            title = "Quizi düzenle",
            categories = state.categories,
            initialName = item.quiz.name,
            initialCategoryId = item.quiz.categoryId,
            fixedBoxCount = item.quiz.boxCount,
            onConfirm = { name, _, categoryId -> actions.onUpdateQuiz(item.quiz.id, name, categoryId) },
            onDismiss = { editing = null }
        )
    }
    deleting?.let { item ->
        ConfirmDialog(
            title = "Quizi sil",
            text = "\"${item.quiz.name}\" ve içindeki ${item.questionCount} soru silinecek.",
            confirmLabel = "Sil",
            onConfirm = { actions.onDeleteQuiz(item.quiz.id) },
            onDismiss = { deleting = null }
        )
    }
    starting?.let { item ->
        StartDialog(
            summary = item,
            onStart = { box, reversed -> starting = null; actions.onStudy(item.quiz.id, box, reversed) },
            onDismiss = { starting = null }
        )
    }
}

/** The path to the chosen category followed by its sub categories. */
@Composable
private fun CategoryChips(state: LibraryState, onSelect: (String?) -> Unit) {
    if (state.categories.isEmpty()) return
    val byId = remember(state.categories) { state.categories.associateBy { it.id } }
    val tree = remember(state.categories) { CategoryTree.build(state.categories) }
    val path = generateSequence(state.categoryId?.let(byId::get)) { c -> c.parentId?.let(byId::get) }
        .take(MAX_DEPTH).toList().asReversed()
    val children = if (state.categoryId == null) tree
    else CategoryTree.flatten(tree).firstOrNull { it.first.id == state.categoryId }?.first?.children.orEmpty()

    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(selected = state.categoryId == null, onClick = { onSelect(null) }, label = { Text("Tümü") })
        path.forEach { c -> FilterChip(selected = true, onClick = { onSelect(c.id) }, label = { Text(c.name) }) }
        children.forEach { c -> FilterChip(selected = false, onClick = { onSelect(c.id) }, label = { Text(c.name) }) }
    }
}

private const val MAX_DEPTH = 50

@Composable
private fun QuizList(
    state: LibraryState,
    actions: LibraryActions,
    onStart: (QuizSummary) -> Unit,
    onEdit: (QuizSummary) -> Unit,
    onDelete: (QuizSummary) -> Unit
) {
    // The list follows the finger at once; the new order is saved when the quiz is dropped.
    var items by remember { mutableStateOf(state.quizzes) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.quizzes) { if (draggedId == null) items = state.quizzes }

    val listState = rememberLazyListState()
    val group = remember { SwipeGroup() }
    LaunchedEffect(listState.isScrollInProgress) { if (listState.isScrollInProgress) group.openKey = null }
    val currentActions by rememberUpdatedState(actions)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.dueCount > 0 && state.categoryId == null) {
            item(key = "due") { DueCard(state.dueCount, actions.onStudyDue) }
        }
        if (items.isEmpty()) {
            item(key = "empty") {
                Text("Bu kategoride quiz yok.", modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp))
            }
        }
        items(items, key = { it.quiz.id }) { summary ->
            val id = summary.quiz.id
            val dragging = draggedId == id
            Box(
                modifier = Modifier
                    .then(if (dragging) Modifier else Modifier.animateItem())
                    .zIndex(if (dragging) 1f else 0f)
                    .offset { IntOffset(0, if (dragging) dragOffset.roundToInt() else 0) }
                    .pointerInput(id) {
                        fun finish() {
                            draggedId = null
                            dragOffset = 0f
                            currentActions.onReorder(items.map { it.quiz.id })
                        }
                        detectDragGesturesAfterLongPress(
                            onDragStart = { draggedId = id; dragOffset = 0f; group.openKey = null },
                            onDragEnd = { finish() },
                            onDragCancel = { finish() }
                        ) { change, amount ->
                            change.consume()
                            dragOffset += amount.y
                            val visible = listState.layoutInfo.visibleItemsInfo
                            val own = visible.find { it.key == id } ?: return@detectDragGesturesAfterLongPress
                            val center = own.offset + dragOffset + own.size / 2f
                            val target = visible.find { other ->
                                other.key != id && center > other.offset && center < other.offset + other.size &&
                                    items.any { it.quiz.id == other.key }
                            } ?: return@detectDragGesturesAfterLongPress
                            // Swap only past the middle, otherwise items of different height flicker.
                            val middle = target.offset + target.size / 2f
                            val movingDown = target.offset > own.offset
                            if (if (movingDown) center < middle else center > middle) return@detectDragGesturesAfterLongPress
                            val from = items.indexOfFirst { it.quiz.id == id }
                            val to = items.indexOfFirst { it.quiz.id == target.key }
                            items = items.toMutableList().apply { add(to, removeAt(from)) }
                            dragOffset -= if (movingDown) (target.offset + target.size - own.size - own.offset) else (target.offset - own.offset)
                        }
                    }
            ) {
                QuizCard(
                    summary = summary,
                    owner = state.user,
                    categoryPath = CategoryTree.path(state.categories, summary.quiz.categoryId),
                    group = group,
                    onStart = { onStart(summary) },
                    onOpenBox = { actions.onOpenBox(id, it) },
                    onAdd = { actions.onAddQuestion(id) },
                    onShare = { actions.onShare(id) },
                    onEdit = { onEdit(summary) },
                    onDelete = { onDelete(summary) },
                    onAuthor = actions.onAuthor
                )
            }
        }
    }
}

@Composable
private fun DueCard(count: Int, onStart: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Bugün tekrar et", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("$count soru seni bekliyor")
            }
            FilledIconButton(onClick = onStart) { Icon(Icons.Default.PlayArrow, contentDescription = "Tekrara başla") }
        }
    }
}
