package dev.community.dionative.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.community.dionative.core.AppContainer
import dev.community.dionative.ui.auth.AuthLoginScreen
import dev.community.dionative.ui.coursedetail.CourseDetailScreen
import dev.community.dionative.ui.coursedetail.CourseDetailViewModel
import dev.community.dionative.ui.courses.CoursesScreen
import dev.community.dionative.ui.courses.CoursesViewModel
import dev.community.dionative.ui.home.HomeScreen
import dev.community.dionative.ui.home.HomeViewModel
import dev.community.dionative.ui.inspector.ApiInspectorScreen
import dev.community.dionative.ui.lesson.LessonScreen
import dev.community.dionative.ui.lesson.LessonViewModel
import dev.community.dionative.ui.notes.NotesScreen
import dev.community.dionative.ui.notes.NotesViewModel
import dev.community.dionative.ui.profile.AboutScreen
import dev.community.dionative.ui.profile.ProfileScreen
import dev.community.dionative.ui.profile.ProfileViewModel
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

private sealed class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Home : BottomTab("tab_home", "Início", Icons.Rounded.Home)
    data object Courses : BottomTab("tab_courses", "Cursos", Icons.Rounded.School)
    data object Notes : BottomTab("tab_notes", "Anotações", Icons.Rounded.EditNote)
    data object Profile : BottomTab("tab_profile", "Perfil", Icons.Rounded.Person)
}

private object Routes {
    const val COURSE_DETAIL = "course/{trackId}"
    const val LESSON = "lesson/{trackId}/{lessonId}"
    const val AUTH_LOGIN = "auth_login"
    const val API_INSPECTOR = "api_inspector"
    const val ABOUT = "about"

    fun courseDetail(trackId: String): String = "course/${Uri.encode(trackId)}"
    fun lesson(trackId: String, lessonId: String): String =
        "lesson/${Uri.encode(trackId)}/${Uri.encode(lessonId)}"
}

@Composable
fun DioNativeNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val appScope = rememberCoroutineScope()
    val tabs = listOf(BottomTab.Home, BottomTab.Courses, BottomTab.Notes, BottomTab.Profile)
    val tabRoutes = tabs.map { it.route }.toSet()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = currentRoute in tabRoutes

    Scaffold(
        containerColor = DioBackground,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = DioSurface) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DioTextPrimary,
                                selectedTextColor = DioTextPrimary,
                                indicatorColor = DioViolet.copy(alpha = 0.28f),
                                unselectedIconColor = DioTextSecondary,
                                unselectedTextColor = DioTextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomTab.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomTab.Home.route) {
                val vm: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(
                        dioRepository = container.dioRepository,
                        preferencesStorage = container.preferencesStorage,
                        sessionStorage = container.sessionStorage
                    )
                )
                HomeScreen(
                    viewModel = vm,
                    onOpenTrack = { trackId -> navController.navigate(Routes.courseDetail(trackId)) },
                    onOpenLesson = { trackId, lessonId ->
                        navController.navigate(Routes.lesson(trackId, lessonId))
                    },
                    onOpenLogin = { navController.navigate(Routes.AUTH_LOGIN) },
                    onOpenInspector = { navController.navigate(Routes.API_INSPECTOR) }
                )
            }

            composable(BottomTab.Courses.route) {
                val vm: CoursesViewModel = viewModel(
                    factory = CoursesViewModel.Factory(container.dioRepository)
                )
                CoursesScreen(
                    viewModel = vm,
                    onOpenTrack = { trackId -> navController.navigate(Routes.courseDetail(trackId)) }
                )
            }

            composable(BottomTab.Notes.route) {
                val vm: NotesViewModel = viewModel(
                    factory = NotesViewModel.Factory(container.noteRepository)
                )
                NotesScreen(
                    viewModel = vm,
                    onOpenLesson = { trackId, lessonId ->
                        navController.navigate(Routes.lesson(trackId, lessonId))
                    }
                )
            }

            composable(BottomTab.Profile.route) {
                val vm: ProfileViewModel = viewModel(
                    factory = ProfileViewModel.Factory(
                        sessionStorage = container.sessionStorage,
                        preferencesStorage = container.preferencesStorage
                    )
                )
                ProfileScreen(
                    viewModel = vm,
                    onOpenLogin = { navController.navigate(Routes.AUTH_LOGIN) },
                    onOpenInspector = { navController.navigate(Routes.API_INSPECTOR) },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) }
                )
            }

            composable(
                route = Routes.COURSE_DETAIL,
                arguments = listOf(navArgument("trackId") { type = NavType.StringType })
            ) { entry ->
                val trackId = Uri.decode(entry.arguments?.getString("trackId").orEmpty())
                val vm: CourseDetailViewModel = viewModel(
                    key = "detail-$trackId",
                    factory = CourseDetailViewModel.Factory(
                        trackId = trackId,
                        dioRepository = container.dioRepository,
                        onEnsureModulesLoaded = { id ->
                            container.remoteDioRepository.ensureTrackModulesLoaded(id)
                        }
                    )
                )
                CourseDetailScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onOpenLesson = { tid, lid -> navController.navigate(Routes.lesson(tid, lid)) }
                )
            }

            composable(
                route = Routes.LESSON,
                arguments = listOf(
                    navArgument("trackId") { type = NavType.StringType },
                    navArgument("lessonId") { type = NavType.StringType }
                )
            ) { entry ->
                val context = LocalContext.current
                val syncMsg by container.remoteDioRepository.lastCompletionSyncMessage.collectAsState()
                LaunchedEffect(syncMsg) {
                    val message = syncMsg
                    if (!message.isNullOrBlank()) {
                        Toast.makeText(
                            context,
                            message,
                            Toast.LENGTH_LONG
                        ).show()
                        container.remoteDioRepository.clearCompletionSyncMessage()
                    }
                }
                val trackId = Uri.decode(entry.arguments?.getString("trackId").orEmpty())
                val lessonId = Uri.decode(entry.arguments?.getString("lessonId").orEmpty())
                val vm: LessonViewModel = viewModel(
                    key = "lesson-$trackId-$lessonId",
                    factory = LessonViewModel.Factory(
                        trackId = trackId,
                        lessonId = lessonId,
                        dioRepository = container.dioRepository,
                        noteRepository = container.noteRepository,
                        preferencesStorage = container.preferencesStorage
                    )
                )
                LessonScreen(
                    viewModel = vm,
                    sessionCookies = container.sessionStorage.currentSession().cookies,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.AUTH_LOGIN) {
                AuthLoginScreen(
                    sessionStorage = container.sessionStorage,
                    onLoginCompleted = { rawScrapeJson ->
                        appScope.launch {
                            container.preferencesStorage.setDataSourceMode(
                                dev.community.dionative.domain.model.DataSourceMode.REAL
                            )
                            val scraped = container.headlessDomScraper.parseScrapeJson(rawScrapeJson)
                            if (scraped != null) {
                                container.apiInspectorBus.recordScrapedSnapshot(scraped)
                                container.remoteDioRepository.ingestScrapedSnapshot(scraped)
                            } else {
                                container.remoteDioRepository.refreshTracks()
                            }
                        }
                        navController.popBackStack()
                    },
                    onBack = { navController.popBackStack() },
                    onApiCaptured = { method, url, status, body, source ->
                        container.apiInspectorBus.recordApiCall(
                            method = method,
                            url = url,
                            statusCode = status,
                            responseBody = body,
                            source = source
                        )
                        container.remoteDioRepository.ingestRawApiJson(body, url)
                    }
                )
            }

            composable(Routes.API_INSPECTOR) {
                ApiInspectorScreen(
                    apiInspectorBus = container.apiInspectorBus,
                    sessionStorage = container.sessionStorage,
                    preferencesStorage = container.preferencesStorage,
                    headlessDomScraper = container.headlessDomScraper,
                    remoteDioRepository = container.remoteDioRepository,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.ABOUT) {
                AboutScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
