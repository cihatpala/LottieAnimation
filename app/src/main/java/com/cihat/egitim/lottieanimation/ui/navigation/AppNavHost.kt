package com.cihat.egitim.lottieanimation.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.cihat.egitim.lottieanimation.di.AppContainer
import com.cihat.egitim.lottieanimation.domain.model.Post
import com.cihat.egitim.lottieanimation.domain.model.PostType
import com.cihat.egitim.lottieanimation.ui.auth.AuthScreen
import com.cihat.egitim.lottieanimation.ui.auth.AuthViewModel
import com.cihat.egitim.lottieanimation.ui.categories.CategoriesActions
import com.cihat.egitim.lottieanimation.ui.categories.CategoriesScreen
import com.cihat.egitim.lottieanimation.ui.categories.CategoriesViewModel
import com.cihat.egitim.lottieanimation.ui.common.Messages
import com.cihat.egitim.lottieanimation.ui.common.PostChanges
import com.cihat.egitim.lottieanimation.ui.components.PostActions
import com.cihat.egitim.lottieanimation.ui.explore.ExploreScreen
import com.cihat.egitim.lottieanimation.ui.explore.ExploreViewModel
import com.cihat.egitim.lottieanimation.ui.library.LibraryActions
import com.cihat.egitim.lottieanimation.ui.library.LibraryScreen
import com.cihat.egitim.lottieanimation.ui.library.LibraryViewModel
import com.cihat.egitim.lottieanimation.ui.post.PostScreen
import com.cihat.egitim.lottieanimation.ui.post.PostScreenActions
import com.cihat.egitim.lottieanimation.ui.post.PostViewModel
import com.cihat.egitim.lottieanimation.ui.profile.ProfileActions
import com.cihat.egitim.lottieanimation.ui.profile.ProfileScreen
import com.cihat.egitim.lottieanimation.ui.profile.ProfileViewModel
import com.cihat.egitim.lottieanimation.ui.questions.QuestionEditorScreen
import com.cihat.egitim.lottieanimation.ui.questions.QuestionEditorViewModel
import com.cihat.egitim.lottieanimation.ui.questions.QuestionListScreen
import com.cihat.egitim.lottieanimation.ui.questions.QuestionListViewModel
import com.cihat.egitim.lottieanimation.ui.settings.BlockedUsersScreen
import com.cihat.egitim.lottieanimation.ui.settings.BlockedUsersViewModel
import com.cihat.egitim.lottieanimation.ui.settings.SettingsActions
import com.cihat.egitim.lottieanimation.ui.settings.SettingsScreen
import com.cihat.egitim.lottieanimation.ui.settings.SettingsViewModel
import com.cihat.egitim.lottieanimation.ui.share.ShareScreen
import com.cihat.egitim.lottieanimation.ui.share.ShareViewModel
import com.cihat.egitim.lottieanimation.ui.study.StudyActions
import com.cihat.egitim.lottieanimation.ui.study.StudyScreen
import com.cihat.egitim.lottieanimation.ui.study.StudyViewModel

@Composable
fun AppNavHost(
    navController: NavHostController,
    container: AppContainer,
    messages: Messages,
    changes: PostChanges,
    openDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val library = container.library
    val auth = container.auth
    val social = container.social
    val back: () -> Unit = { navController.popBackStack() }
    val signIn: () -> Unit = { navController.navigate(Routes.AUTH) }
    fun go(route: String) = navController.navigate(route) { launchSingleTop = true }

    fun postActions(onLike: (Post) -> Unit) = PostActions(
        onOpen = { go(Routes.post(it.id)) },
        onAuthor = { go(Routes.user(it)) },
        onLike = { if (auth.user.value == null) signIn() else onLike(it) }
    )

    NavHost(navController, startDestination = Routes.LIBRARY, modifier = modifier) {
        composable(Routes.LIBRARY) {
            val vm = viewModel { LibraryViewModel(library, auth, messages, createSavedStateHandle()) }
            val state by vm.state.collectAsStateWithLifecycle()
            LibraryScreen(
                state,
                LibraryActions(
                    onMenu = openDrawer,
                    onSelectCategory = vm::selectCategory,
                    onCreateQuiz = { name, boxes, category -> vm.createQuiz(name, boxes, category) },
                    onUpdateQuiz = { id, name, category -> vm.updateQuiz(id, name, category) },
                    onDeleteQuiz = { vm.deleteQuiz(it) },
                    onReorder = { vm.reorder(it) },
                    onStudy = { id, box, reversed -> go(Routes.study(id, box, reversed)) },
                    onStudyDue = { go(Routes.studyDue()) },
                    onOpenBox = { id, box -> go(Routes.questions(id, box)) },
                    onAddQuestion = { go(Routes.newQuestion(it)) },
                    onShare = { go(Routes.share(PostType.QUIZ, it)) },
                    onAuthor = { go(Routes.user(it)) }
                )
            )
        }
        composable(Routes.CATEGORIES) {
            val vm = viewModel { CategoriesViewModel(library, messages) }
            val state by vm.state.collectAsStateWithLifecycle()
            // The library screen is always below this one, so its filter can be set directly.
            val libraryEntry = remember(it) { navController.getBackStackEntry(Routes.LIBRARY) }
            val libraryVm = viewModel(libraryEntry) { LibraryViewModel(library, auth, messages, createSavedStateHandle()) }
            CategoriesScreen(
                state,
                CategoriesActions(
                    onBack = back,
                    onCreate = { name, parent -> vm.create(name, parent) },
                    onRename = { id, name -> vm.rename(id, name) },
                    onDelete = { id -> vm.delete(id) },
                    onShare = { id -> go(Routes.share(PostType.CATEGORY, id)) },
                    onShowQuizzes = { id ->
                        libraryVm.selectCategory(id)
                        navController.popBackStack(Routes.LIBRARY, inclusive = false)
                    }
                )
            )
        }
        composable(
            Routes.QUESTIONS,
            arguments = listOf(navArgument(Routes.BOX) { type = NavType.IntType })
        ) { entry ->
            val quizId = entry.string(Routes.QUIZ_ID).orEmpty()
            val box = entry.arguments?.getInt(Routes.BOX) ?: 0
            val vm = viewModel { QuestionListViewModel(library, messages, quizId, box) }
            val state by vm.state.collectAsStateWithLifecycle()
            QuestionListScreen(
                state,
                onBack = back,
                onAdd = { go(Routes.newQuestion(quizId, box)) },
                onEdit = { go(Routes.editQuestion(quizId, it)) },
                onDelete = { vm.delete(it) }
            )
        }
        composable(
            Routes.EDITOR,
            arguments = listOf(
                navArgument(Routes.QUESTION_ID) { type = NavType.StringType; nullable = true },
                navArgument(Routes.BOX) { type = NavType.IntType; defaultValue = 0 }
            )
        ) { entry ->
            val vm = viewModel {
                QuestionEditorViewModel(
                    library, messages, entry.string(Routes.QUIZ_ID).orEmpty(),
                    entry.string(Routes.QUESTION_ID), entry.arguments?.getInt(Routes.BOX) ?: 0
                )
            }
            val state by vm.state.collectAsStateWithLifecycle()
            QuestionEditorScreen(
                state,
                onEdit = vm::edit,
                onRemoveOption = vm::removeOption,
                onSave = { vm.save(onDone = back) },
                onSaveAndNext = { vm.save(onDone = null) },
                onBack = back
            )
        }
        composable(
            Routes.STUDY,
            arguments = listOf(
                navArgument(Routes.QUIZ_ID) { type = NavType.StringType; nullable = true },
                navArgument(Routes.BOX) { type = NavType.IntType; defaultValue = Routes.ALL_BOXES },
                navArgument(Routes.REVERSED) { type = NavType.BoolType; defaultValue = false }
            )
        ) { entry ->
            val vm = viewModel {
                StudyViewModel(
                    library, messages, createSavedStateHandle(),
                    quizId = entry.string(Routes.QUIZ_ID),
                    box = entry.arguments?.getInt(Routes.BOX)?.takeIf { it != Routes.ALL_BOXES },
                    reversed = entry.arguments?.getBoolean(Routes.REVERSED) ?: false
                )
            }
            val state by vm.state.collectAsStateWithLifecycle()
            StudyScreen(
                state,
                StudyActions(
                    onReveal = vm::reveal,
                    onAnswerCard = vm::answerCard,
                    onChooseOption = vm::chooseOption,
                    onNext = { vm.next() },
                    onRetryWrong = { vm.retryWrong() },
                    onQuit = back
                )
            )
        }
        composable(Routes.SHARE) { entry ->
            val type = PostType.valueOf(entry.string(Routes.TYPE) ?: PostType.QUIZ.name)
            val vm = viewModel { ShareViewModel(library, social, messages, type, entry.string(Routes.ID).orEmpty()) }
            val state by vm.state.collectAsStateWithLifecycle()
            val user by auth.user.collectAsStateWithLifecycle()
            ShareScreen(
                state,
                isSignedIn = user != null,
                onTitle = vm::setTitle,
                onDescription = vm::setDescription,
                onPublish = {
                    vm.publish { id ->
                        navController.navigate(Routes.post(id)) { popUpTo(Routes.SHARE) { inclusive = true } }
                    }
                },
                onSignIn = signIn,
                onBack = back
            )
        }
        composable(Routes.EXPLORE) {
            val vm = viewModel { ExploreViewModel(auth, social, messages, changes) }
            val state by vm.state.collectAsStateWithLifecycle()
            ExploreScreen(
                state,
                actions = postActions(vm::toggleLike),
                onMenu = openDrawer,
                onSort = vm::setSort,
                onQuery = vm::setQuery,
                onRefresh = vm::refresh,
                onLoadMore = vm::loadMore,
                onSignIn = signIn
            )
        }
        composable(Routes.POST) { entry ->
            val vm = viewModel { PostViewModel(auth, social, library, messages, changes, entry.string(Routes.POST_ID).orEmpty()) }
            val state by vm.state.collectAsStateWithLifecycle()
            PostScreen(
                state,
                PostScreenActions(
                    onBack = back,
                    onRetry = { vm.load() },
                    onAuthor = { go(Routes.user(it)) },
                    onLike = vm::toggleLike,
                    onImport = vm::import,
                    onComment = vm::addComment,
                    onDeleteComment = { vm.deleteComment(it) },
                    onDeletePost = { vm.deletePost(back) },
                    onReport = { target, id, reason -> vm.report(target, id, reason) },
                    onSignIn = signIn
                )
            )
        }
        composable(Routes.PROFILE) { Profile(container, messages, changes, null, null, openDrawer, signIn) { postActions(it) } }
        composable(Routes.USER) { entry ->
            Profile(container, messages, changes, entry.string(Routes.UID), back, null, signIn) { postActions(it) }
        }
        composable(Routes.AUTH) {
            val vm = viewModel { AuthViewModel(auth, messages) }
            val state by vm.state.collectAsStateWithLifecycle()
            val context = LocalContext.current
            AuthScreen(
                state,
                onEdit = vm::edit,
                onGoogle = { vm.signInWithGoogle(context, back) },
                onSubmit = { vm.submit(back) },
                onBack = back
            )
        }
        composable(Routes.SETTINGS) {
            val vm = viewModel { SettingsViewModel(auth, container.settings, container.account, messages) }
            val state by vm.state.collectAsStateWithLifecycle()
            SettingsScreen(
                state,
                SettingsActions(
                    onBack = back,
                    onTheme = { vm.setTheme(it) },
                    onSync = { vm.sync() },
                    onBlockedUsers = { go(Routes.BLOCKED) },
                    onSignOut = vm::signOut,
                    onDeleteAccount = vm::deleteAccount
                )
            )
        }
        composable(Routes.BLOCKED) {
            val vm = viewModel { BlockedUsersViewModel(social, messages) }
            val users by vm.users.collectAsStateWithLifecycle()
            BlockedUsersScreen(users, onUnblock = { vm.unblock(it) }, onBack = back)
        }
    }
}

@Composable
private fun Profile(
    container: AppContainer,
    messages: Messages,
    changes: PostChanges,
    uid: String?,
    onBack: (() -> Unit)?,
    onMenu: (() -> Unit)?,
    onSignIn: () -> Unit,
    postActions: ((Post) -> Unit) -> PostActions
) {
    val vm = viewModel { ProfileViewModel(container.auth, container.library, container.social, messages, changes, uid) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.me?.uid) { vm.load() }
    ProfileScreen(
        state,
        posts = postActions(vm::toggleLike),
        actions = ProfileActions(
            onBack = onBack,
            onMenu = onMenu,
            onSignIn = onSignIn,
            onRetry = vm::load,
            onFollow = vm::toggleFollow,
            onBlock = vm::setBlocked,
            onReport = vm::report,
            onSave = { name, bio -> vm.save(name, bio) },
            onLoadMore = vm::loadMore
        )
    )
}

private fun NavBackStackEntry.string(key: String): String? = arguments?.getString(key)
