package cn.wzu.jwxt.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cn.wzu.jwxt.data.FeatureCatalog
import cn.wzu.jwxt.data.FeatureKind
import cn.wzu.jwxt.data.SessionStore
import cn.wzu.jwxt.data.WebDavConfigStore
import cn.wzu.jwxt.network.JwxtApi
import cn.wzu.jwxt.network.WebDavClient
import cn.wzu.jwxt.ui.screens.AccountsScreen
import cn.wzu.jwxt.ui.screens.CertificateScreen
import cn.wzu.jwxt.ui.screens.CoursePickScreen
import cn.wzu.jwxt.ui.screens.EvalScreen
import cn.wzu.jwxt.ui.screens.ExamsScreen
import cn.wzu.jwxt.ui.screens.GradesScreen
import cn.wzu.jwxt.ui.screens.LoginScreen
import cn.wzu.jwxt.ui.screens.PlanScreen
import cn.wzu.jwxt.ui.screens.ProfileScreen
import cn.wzu.jwxt.ui.screens.ScheduleScreen
import cn.wzu.jwxt.ui.screens.SettingsScreen
import cn.wzu.jwxt.ui.screens.TranscriptScreen
import cn.wzu.jwxt.ui.screens.WebFeatureScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TAB_ROUTES = setOf("schedule", "grades", "exams", "profile")

private val tabs = listOf(
    Tab("grades", "成绩", Icons.Filled.Grade),
    Tab("schedule", "课表", Icons.Filled.CalendarMonth),
    Tab("exams", "考试", Icons.Filled.Quiz),
    Tab("profile", "我的", Icons.Filled.Person),
)

private val SECONDARY_ROUTES = setOf(
    "xkmd", "xspj", "zsdy", "cjzb", "jxzxjh", "settings", "accounts",
)

@Composable
fun AppNav(
    api: JwxtApi,
    sessionStore: SessionStore,
    webDavConfigStore: WebDavConfigStore,
    webDavClient: WebDavClient,
) {
    val vm: AppViewModel = viewModel(
        factory = AppViewModel.factory(api, sessionStore, webDavConfigStore, webDavClient),
    )
    val ui by vm.ui.collectAsState()
    val stored by sessionStore.session.collectAsState(
        initial = cn.wzu.jwxt.data.StoredSession(),
    )

    LaunchedEffect(Unit) {
        if (stored.jsessionId.isNotBlank()) {
            api.setCookies(stored.jsessionId, stored.javajw)
        }
        if (!vm.ui.value.loggedIn) {
            vm.onSessionRestored()
        }
    }

    if (!ui.loggedIn) {
        // 添加账号：空表单；否则预填当前/上次账号，并展示已保存列表
        val blank = ui.addingAccount
        LoginScreen(
            loading = ui.loading,
            error = ui.error,
            initialUsername = if (blank) "" else stored.username,
            initialPassword = if (blank) "" else stored.password,
            initialRemember = true,
            blankForm = blank,
            savedAccounts = if (blank) emptyList() else (ui.accounts.ifEmpty { stored.accounts }),
            onPasswordLogin = { u, p, r -> vm.loginWithPassword(u, p, r) },
            onQuickLogin = { acc -> vm.switchAccount(acc) },
            onCancelAdd = if (blank) ({ vm.cancelAddAccount() }) else null,
        )
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val routeBase = currentRoute?.substringBefore("?")?.let { r ->
        if (r.startsWith("web/")) "web" else r
    }
    // 二级页也保留底栏，避免 hide 时整页高度突变「抖一下」
    val onMainTab = currentRoute in TAB_ROUTES

    fun switchTab(route: String) {
        if (route !in TAB_ROUTES) return
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = false
            }
            launchSingleTop = true
            restoreState = false
        }
    }

    /** 先跳转，再后台静默拉数，避免当前页 loading 闪一下 */
    fun openSecondary(route: String, after: (() -> Unit)? = null) {
        if (currentRoute == route) {
            after?.invoke()
            return
        }
        if (currentRoute?.startsWith("web/") == true && route.startsWith("web/")) {
            navController.navigate(route) {
                launchSingleTop = true
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = false
                }
            }
            after?.invoke()
            return
        }
        navController.navigate(route) {
            launchSingleTop = true
        }
        after?.invoke()
    }

    fun openFeature(id: String) {
        val feature = FeatureCatalog.byId(id) ?: return
        when (feature.kind) {
            FeatureKind.NATIVE -> when (feature.nativeRoute) {
                "exams" -> switchTab("exams")
                "schedule" -> switchTab("schedule")
                "grades" -> switchTab("grades")
                "profile" -> switchTab("profile")
                "xkmd" -> openSecondary("xkmd") { vm.refreshCourseList(silent = true) }
                "xspj" -> openSecondary("xspj") { vm.refreshEvaluations(silent = true) }
                "zsdy" -> openSecondary("zsdy") { vm.refreshCertificate(silent = true) }
                "cjzb" -> openSecondary("cjzb") {
                    vm.refreshTranscript(silent = true)
                    vm.refreshGrades(silent = true)
                }
                "jxzxjh" -> openSecondary("jxzxjh") { vm.refreshPlans(silent = true) }
                else -> openSecondary("web/$id")
            }
            FeatureKind.WEB -> openSecondary("web/$id")
        }
    }

    fun safePop() {
        if (!navController.popBackStack()) {
            switchTab("grades")
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = onMainTab && currentRoute == tab.route,
                        onClick = {
                            // 二级页点底栏：直接回对应 Tab 根
                            switchTab(tab.route)
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "grades",
            modifier = Modifier.padding(padding),
        ) {
            composable("schedule") {
                ScheduleScreen(
                    courses = ui.schedule,
                    terms = ui.terms,
                    selected = ui.selectedTerm,
                    selectedWeek = ui.selectedWeek,
                    loading = ui.loading,
                    error = ui.error,
                    onTermSelected = vm::selectTermAndReloadSchedule,
                    onWeekSelected = vm::selectWeek,
                    onRefresh = vm::refreshSchedule,
                )
            }
            composable("grades") {
                GradesScreen(
                    grades = ui.grades,
                    terms = ui.terms,
                    gradeFilter = ui.gradeFilterTerm,
                    loading = ui.loading,
                    error = ui.error,
                    onRefresh = vm::refreshGrades,
                    onFilterTerm = vm::selectGradeFilter,
                )
            }
            composable("exams") {
                ExamsScreen(
                    exams = ui.exams,
                    terms = ui.terms,
                    selected = ui.selectedTerm,
                    loading = ui.loading,
                    error = ui.error,
                    onTermSelected = vm::selectTermAndReloadExams,
                    onRefresh = vm::refreshExams,
                    onBack = null,
                )
            }
            composable("profile") {
                ProfileScreen(
                    profile = ui.profile,
                    academic = ui.academic,
                    gpa = ui.gpa,
                    loading = ui.loading,
                    error = ui.error,
                    onRefresh = {
                        vm.refreshProfile()
                        vm.refreshGrades()
                    },
                    onOpenSettings = { openSecondary("settings") },
                    onOpenAccounts = {
                        vm.refreshAccountList()
                        openSecondary("accounts")
                    },
                    onLogout = vm::logout,
                    onOpenFeature = { openFeature(it.id) },
                )
            }
            composable("accounts") {
                AccountsScreen(
                    accounts = ui.accounts,
                    activeId = ui.activeAccountId,
                    loading = ui.loading,
                    error = ui.error,
                    backupHint = ui.backupHint,
                    webDav = ui.webDav,
                    onBack = { safePop() },
                    onSwitch = { vm.switchAccount(it) },
                    onDelete = { vm.deleteAccount(it) },
                    onAdd = { vm.addAccount() },
                    onSaveWebDav = vm::saveWebDavConfig,
                    onBackup = vm::backupToWebDav,
                    onRestore = vm::restoreFromWebDav,
                )
            }
            composable("settings") {
                SettingsScreen(
                    profile = ui.profile,
                    featureCount = FeatureCatalog.mobileShortcuts.size,
                    onLogout = vm::logout,
                    onRefreshAll = vm::refreshCore,
                    onBack = { safePop() },
                )
            }
            composable("xkmd") {
                CoursePickScreen(
                    title = "选课名单",
                    items = ui.courseList,
                    terms = ui.terms,
                    selected = ui.selectedTerm,
                    loading = ui.loading,
                    error = ui.error,
                    onBack = { safePop() },
                    onRefresh = vm::refreshCourseList,
                    onTerm = vm::selectTermAndReloadCourseList,
                )
            }
            composable("xspj") {
                EvalScreen(
                    items = ui.evaluations,
                    loading = ui.loading,
                    error = ui.error,
                    onBack = { safePop() },
                    onRefresh = vm::refreshEvaluations,
                )
            }
            composable("zsdy") {
                CertificateScreen(
                    info = ui.certificate,
                    loading = ui.loading,
                    error = ui.error,
                    onBack = { safePop() },
                    onRefresh = vm::refreshCertificate,
                )
            }
            composable("cjzb") {
                TranscriptScreen(
                    info = ui.transcript,
                    grades = ui.grades,
                    gpa = ui.gpa,
                    loading = ui.loading,
                    error = ui.error,
                    onBack = { safePop() },
                    onRefresh = {
                        vm.refreshTranscript()
                        vm.refreshGrades()
                    },
                    onOpenOfficialPrint = { openSecondary("web/cjzb") },
                )
            }
            composable("jxzxjh") {
                PlanScreen(
                    items = ui.plans,
                    loading = ui.loading,
                    error = ui.error,
                    onBack = { safePop() },
                    onRefresh = vm::refreshPlans,
                )
            }
            composable(
                route = "web/{featureId}",
                arguments = listOf(navArgument("featureId") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("featureId").orEmpty()
                val feature = FeatureCatalog.byId(id)
                if (feature == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("未知功能")
                    }
                } else {
                    WebFeatureScreen(
                        title = feature.title,
                        url = FeatureCatalog.webUrl(feature),
                        cookieHeader = api.cookieHeader(),
                        onBack = { safePop() },
                        onSessionExpired = vm::markSessionMaybeExpired,
                    )
                }
            }
        }
    }
}
