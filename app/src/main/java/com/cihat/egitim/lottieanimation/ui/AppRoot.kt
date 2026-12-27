package com.cihat.egitim.lottieanimation.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cihat.egitim.lottieanimation.di.AppContainer
import com.cihat.egitim.lottieanimation.ui.common.asAppError
import com.cihat.egitim.lottieanimation.ui.components.AppDrawer
import com.cihat.egitim.lottieanimation.ui.navigation.AppNavHost
import com.cihat.egitim.lottieanimation.ui.navigation.Routes
import com.cihat.egitim.lottieanimation.ui.settings.SignOutDialog
import kotlinx.coroutines.launch

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    EXPLORE(Routes.EXPLORE, "Keşfet", Icons.Default.Search),
    LIBRARY(Routes.LIBRARY, "Quizlerim", Icons.Default.Quiz),
    PROFILE(Routes.PROFILE, "Profil", Icons.Default.Person)
}

/** The frame around every screen: drawer, bottom tabs and snackbars. */
@Composable
fun AppRoot(container: AppContainer) {
    val navController = rememberNavController()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val messages = container.messages
    val user by container.auth.user.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tab = Tab.entries.find { it.route == route }
    var confirmSignOut by remember { mutableStateOf(false) }

    LaunchedEffect(messages) { messages.flow.collect { snackbar.showSnackbar(it) } }
    LifecycleStartEffect(container) {
        val job = scope.launch { container.account.syncNow() }
        onStopOrDispose { job.cancel() }
    }

    fun fromDrawer(action: () -> Unit): () -> Unit = {
        scope.launch { drawer.close() }
        action()
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        drawerContent = {
            AppDrawer(
                isLoggedIn = user != null,
                onClose = fromDrawer {},
                onProfile = fromDrawer { navController.openTab(Routes.PROFILE) },
                onAuth = fromDrawer { navController.navigate(Routes.AUTH) },
                onSettings = fromDrawer { navController.navigate(Routes.SETTINGS) },
                onCategories = fromDrawer { navController.navigate(Routes.CATEGORIES) },
                onRate = fromDrawer { context.openStorePage() },
                onLogout = fromDrawer { confirmSignOut = true }
            )
        }
    ) {
        BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (tab != null) {
                    NavigationBar {
                        Tab.entries.forEach { item ->
                            NavigationBarItem(
                                selected = item == tab,
                                onClick = { navController.openTab(item.route) },
                                icon = { Icon(item.icon, contentDescription = null) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            AppNavHost(
                navController = navController,
                container = container,
                messages = messages,
                changes = container.postChanges,
                openDrawer = { scope.launch { drawer.open() } },
                modifier = Modifier.padding(padding).consumeWindowInsets(padding)
            )
        }
    }

    if (confirmSignOut) {
        SignOutDialog(
            onSignOut = {
                scope.launch {
                    runCatching { container.account.signOut() }.onFailure { messages.show(it.asAppError()) }
                }
            },
            onDismiss = { confirmSignOut = false }
        )
    }
}

private fun NavController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun Context.openStorePage() {
    val page = "details?id=$packageName"
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://$page")))
    } catch (_: ActivityNotFoundException) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/$page")))
        } catch (_: ActivityNotFoundException) {
            // A device without a store and without a browser has nowhere to go.
        }
    }
}
