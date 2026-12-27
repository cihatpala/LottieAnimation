package com.cihat.egitim.lottieanimation.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.CategoryNode
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import com.cihat.egitim.lottieanimation.ui.components.ActionTone
import com.cihat.egitim.lottieanimation.ui.components.AppScaffold
import com.cihat.egitim.lottieanimation.ui.components.ConfirmDialog
import com.cihat.egitim.lottieanimation.ui.components.EmptyState
import com.cihat.egitim.lottieanimation.ui.components.LoadingBox
import com.cihat.egitim.lottieanimation.ui.components.NameDialog
import com.cihat.egitim.lottieanimation.ui.components.SwipeAction
import com.cihat.egitim.lottieanimation.ui.components.SwipeActions
import com.cihat.egitim.lottieanimation.ui.components.SwipeGroup
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CategoriesState(
    val isLoading: Boolean = true,
    val tree: List<CategoryNode> = emptyList(),
    /** Quizzes directly inside each category. */
    val quizCounts: Map<String?, Int> = emptyMap()
)

class CategoriesViewModel(
    private val library: LibraryRepository,
    private val messages: Messages
) : ViewModel() {
    val state: StateFlow<CategoriesState> = combine(library.categories, library.quizzes) { categories, quizzes ->
        CategoriesState(false, CategoryTree.build(categories), quizzes.groupingBy { it.quiz.categoryId }.eachCount())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoriesState())

    fun create(name: String, parentId: String?) = launchWithMessages(messages) { library.createCategory(name, parentId) }
    fun rename(id: String, name: String) = launchWithMessages(messages) { library.renameCategory(id, name) }
    fun delete(id: String) = launchWithMessages(messages) { library.deleteCategory(id) }
}

data class CategoriesActions(
    val onBack: () -> Unit,
    val onCreate: (name: String, parentId: String?) -> Unit,
    val onRename: (id: String, name: String) -> Unit,
    val onDelete: (String) -> Unit,
    val onShare: (String) -> Unit,
    val onShowQuizzes: (String) -> Unit
)

@Composable
fun CategoriesScreen(state: CategoriesState, actions: CategoriesActions) {
    var expandedIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var creatingRoot by remember { mutableStateOf(false) }
    var addingTo by remember { mutableStateOf<CategoryNode?>(null) }
    var renaming by remember { mutableStateOf<CategoryNode?>(null) }
    var deleting by remember { mutableStateOf<CategoryNode?>(null) }
    val group = remember { SwipeGroup() }

    AppScaffold(
        title = "Kategorilerim",
        onBack = actions.onBack,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creatingRoot = true },
                icon = { Icon(Icons.Default.Add, contentDescription = "Kategori ekle") },
                text = { Text("Kategori ekle") }
            )
        }
    ) {
        when {
            state.isLoading -> LoadingBox()
            state.tree.isEmpty() -> EmptyState(
                icon = Icons.Default.Folder,
                title = "Henüz kategorin yok",
                text = "Quizlerini konularına göre ayır, içine istediğin kadar alt kategori ekle. Örneğin İngilizce › Fiiller.",
                actionLabel = "Kategori oluştur",
                onAction = { creatingRoot = true }
            )
            else -> {
                fun rows(nodes: List<CategoryNode>, depth: Int): List<Pair<CategoryNode, Int>> = nodes.flatMap {
                    listOf(it to depth) + if (it.id in expandedIds) rows(it.children, depth + 1) else emptyList()
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows(state.tree, 0), key = { it.first.id }) { (node, depth) ->
                        CategoryRow(
                            node = node,
                            depth = depth,
                            quizCount = totalQuizzes(node, state.quizCounts),
                            expanded = node.id in expandedIds,
                            group = group,
                            modifier = Modifier.animateItem(),
                            onToggle = {
                                expandedIds = if (node.id in expandedIds) expandedIds - node.id else expandedIds + node.id
                            },
                            onShowQuizzes = { actions.onShowQuizzes(node.id) },
                            onAddChild = { addingTo = node },
                            onShare = { actions.onShare(node.id) },
                            onRename = { renaming = node },
                            onDelete = { deleting = node }
                        )
                    }
                }
            }
        }
    }

    if (creatingRoot) {
        NameDialog("Kategori oluştur", confirmLabel = "Oluştur", onConfirm = { actions.onCreate(it, null) }, onDismiss = { creatingRoot = false })
    }
    addingTo?.let { node ->
        NameDialog(
            title = "\"${node.name}\" altına ekle",
            confirmLabel = "Ekle",
            onConfirm = {
                actions.onCreate(it, node.id)
                if (node.id !in expandedIds) expandedIds = expandedIds + node.id
            },
            onDismiss = { addingTo = null }
        )
    }
    renaming?.let { node ->
        NameDialog("Kategoriyi düzenle", node.name, onConfirm = { actions.onRename(node.id, it) }, onDismiss = { renaming = null })
    }
    deleting?.let { node ->
        ConfirmDialog(
            title = "Kategoriyi sil",
            text = "\"${node.name}\" ve alt kategorileri silinecek. İçindeki quizler silinmez, Kategorisiz olarak kalır.",
            confirmLabel = "Sil",
            onConfirm = { actions.onDelete(node.id) },
            onDismiss = { deleting = null }
        )
    }
}

private fun totalQuizzes(node: CategoryNode, counts: Map<String?, Int>): Int =
    (counts[node.id] ?: 0) + node.children.sumOf { totalQuizzes(it, counts) }

@Composable
private fun CategoryRow(
    node: CategoryNode,
    depth: Int,
    quizCount: Int,
    expanded: Boolean,
    group: SwipeGroup,
    modifier: Modifier,
    onToggle: () -> Unit,
    onShowQuizzes: () -> Unit,
    onAddChild: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(start = (depth.coerceAtMost(6) * 16).dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (depth == 0) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        SwipeActions(
            key = node.id,
            group = group,
            startActions = listOf(
                SwipeAction(Icons.Default.CreateNewFolder, "Alt kategori ekle", onClick = onAddChild),
                SwipeAction(Icons.Default.Share, "Paylaş", onClick = onShare)
            ),
            endActions = listOf(
                SwipeAction(Icons.Default.Edit, "Düzenle", ActionTone.TERTIARY, onRename),
                SwipeAction(Icons.Default.Delete, "Sil", ActionTone.ERROR, onDelete)
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onToggle).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Kapat" else "Aç",
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(node.name, modifier = Modifier.weight(1f))
                Text("$quizCount quiz", style = MaterialTheme.typography.bodySmall)
                IconButton(onClick = onShowQuizzes) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Quizleri göster")
                }
            }
        }
        if (expanded && node.children.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onAddChild).padding(start = 44.dp, top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Alt kategori ekle", color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}
