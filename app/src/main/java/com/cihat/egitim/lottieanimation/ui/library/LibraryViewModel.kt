package com.cihat.egitim.lottieanimation.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cihat.egitim.lottieanimation.domain.model.Category
import com.cihat.egitim.lottieanimation.domain.model.CategoryTree
import com.cihat.egitim.lottieanimation.domain.model.QuizSummary
import com.cihat.egitim.lottieanimation.domain.model.UserAccount
import com.cihat.egitim.lottieanimation.domain.repository.AuthRepository
import com.cihat.egitim.lottieanimation.domain.repository.LibraryRepository
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.launchWithMessages
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class LibraryState(
    val isLoading: Boolean = true,
    val user: UserAccount? = null,
    val categories: List<Category> = emptyList(),
    /** Quizzes of the chosen category and everything below it. */
    val quizzes: List<QuizSummary> = emptyList(),
    val totalQuizzes: Int = 0,
    val categoryId: String? = null,
    val dueCount: Int = 0
)

class LibraryViewModel(
    private val library: LibraryRepository,
    auth: AuthRepository,
    private val messages: Messages,
    private val saved: SavedStateHandle
) : ViewModel() {

    private val filter = saved.getStateFlow<String?>(FILTER, null)

    val state: StateFlow<LibraryState> = combine(
        library.quizzes, library.categories, filter, auth.user
    ) { quizzes, categories, chosen, user ->
        val categoryId = chosen?.takeIf { id -> categories.any { it.id == id } }
        val visible = categoryId?.let { CategoryTree.subtreeIds(categories, it) }
        LibraryState(
            isLoading = false,
            user = user,
            categories = categories,
            quizzes = if (visible == null) quizzes else quizzes.filter { it.quiz.categoryId in visible },
            totalQuizzes = quizzes.size,
            categoryId = categoryId,
            dueCount = quizzes.sumOf { it.dueCount }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState())

    fun selectCategory(id: String?) {
        saved[FILTER] = id
    }

    fun createQuiz(name: String, boxCount: Int, categoryId: String?) = launchWithMessages(messages) {
        library.createQuiz(name, boxCount, categoryId)
    }

    fun updateQuiz(id: String, name: String, categoryId: String?) = launchWithMessages(messages) {
        library.updateQuiz(id, name, categoryId)
    }

    fun deleteQuiz(id: String) = launchWithMessages(messages) { library.deleteQuiz(id) }

    fun reorder(ids: List<String>) = launchWithMessages(messages) { library.reorderQuizzes(ids) }

    private companion object {
        const val FILTER = "categoryFilter"
    }
}
