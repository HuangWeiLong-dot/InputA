package com.inputa.next

import com.inputa.next.feature.explore.ExploreViewModel
import com.inputa.next.feature.explore.ShelfScreen
import android.os.Build
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import com.inputa.next.feature.lessons.LessonEditorViewModel
import com.inputa.next.feature.review.ReviewViewModel
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import com.inputa.next.core.design.HeaderProfile
import com.inputa.next.core.design.LocalHeaderProfile
import com.inputa.next.feature.common.ProfileSheet
import com.inputa.next.feature.home.HomeViewModel
import com.inputa.next.feature.settings.SettingsViewModel
import top.yukonga.miuix.kmp.basic.Scaffold
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.CurrentCourse
import com.inputa.next.core.data.CurrentLesson
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.SessionStore
import com.inputa.next.core.data.local.ImportHistoryStore
import com.inputa.next.core.data.local.LastLessonStore
import com.inputa.next.core.data.local.SettingsStore
import com.inputa.next.core.design.AppLanguage
import com.inputa.next.core.design.FrostedBottomBar
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.NextTab
import com.inputa.next.core.design.NextTheme
import com.inputa.next.core.design.translate
import com.inputa.next.core.notify.ReadingReminder
import com.inputa.next.feature.auth.LoginScreen
import com.inputa.next.feature.auth.LoginViewModel
import com.inputa.next.feature.chat.ChatScreen
import com.inputa.next.feature.course.CourseScreen
import com.inputa.next.feature.explore.ExploreScreen
import com.inputa.next.feature.home.HomeScreen
import com.inputa.next.feature.imports.ImportScreen
import com.inputa.next.feature.imports.ImportViewModel
import com.inputa.next.feature.languages.LanguagePickerScreen
import com.inputa.next.feature.lesson.LessonPreviewScreen
import com.inputa.next.feature.lessons.LessonEditorScreen
import com.inputa.next.feature.playlist.PlaylistScreen
import com.inputa.next.feature.reader.ReaderScreen
import com.inputa.next.feature.review.ReviewScreen
import com.inputa.next.feature.settings.InfoKind
import com.inputa.next.feature.settings.InfoScreen
import com.inputa.next.feature.settings.SettingsScreen
import com.inputa.next.feature.stats.StatsScreen
import com.inputa.next.feature.vocabulary.VocabFilter
import com.inputa.next.feature.vocabulary.VocabularyScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * 单 Activity：登录 → 四 tab 壳 → 课程预览 / 阅读器 / 统计 / 设置。
 * 登录态只来自本机 [SessionStore]；没有自建后端。
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var session: SessionStore

    @Inject
    lateinit var lastLessonStore: LastLessonStore

    @Inject
    lateinit var importHistory: ImportHistoryStore

    @Inject
    lateinit var settingsStore: SettingsStore

    @Inject
    lateinit var currentLesson: CurrentLesson

    @Inject
    lateinit var currentCourse: CurrentCourse

    @Inject
    lateinit var reminder: ReadingReminder

    override fun onCreate(savedInstanceState: Bundle?) {
        // 系统状态栏/导航栏都保持全透明，页面内容真正铺满底部。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.statusBarColor = android.graphics.Color.TRANSPARENT
        }
        super.onCreate(savedInstanceState)
        val alreadyLoggedIn = session.isLoggedIn() || session.isGuest
        // 每次启动恢复每日提醒（系统重启后 AlarmManager 会丢），并建好通知渠道。
        reminder.createChannel()
        reminder.scheduleNext()

        setContent {
            NextTheme {
                val appLanguage by settingsStore.appLanguage.collectAsStateWithLifecycle()
                CompositionLocalProvider(
                    LocalAppLanguage provides AppLanguage.fromCode(appLanguage),
                ) {
                val login: LoginViewModel = hiltViewModel()
                val loginState by login.state.collectAsStateWithLifecycle()
                var loggedIn by rememberSaveable { mutableStateOf(alreadyLoggedIn) }
                var tab by rememberSaveable { mutableStateOf(NextTab.Home) }
                var stack by remember { mutableStateOf(listOf<Screen>(Screen.Tab)) }
                fun navigate(target: Screen) {
                    val index = stack.indexOf(target)
                    stack = if (index < 0) stack + target else stack.take(index + 1)
                }
                var lastOpenedLesson by remember { mutableStateOf<Pair<String, Long>?>(null) }

                LaunchedEffect(loginState.loggedIn) {
                    if (loginState.loggedIn) loggedIn = true
                }

                Surface(color = LqColors.bg, modifier = Modifier.fillMaxSize()) {
                    if (!loggedIn) {
                        LoginScreen(
                            state = loginState,
                            onUsername = login::setUsername,
                            onPassword = login::setPassword,
                            onToken = login::setToken,
                            onTokenMode = login::setTokenMode,
                            onSubmit = login::submit,
                            onRecent = login::signInRecent,
                            onForget = login::forgetAccount,
                            onGuest = login::enterGuest,
                        )
                    } else {
                        Shell(
                            guest = session.isGuest,
                            tab = tab,
                            screen = stack.last(),
                            depth = stack.size,
                            back = { if (stack.size > 1) stack = stack.dropLast(1) },
                            onTab = {
                                tab = it
                                navigate(Screen.Tab)
                            },
                            onScreen = ::navigate,
                            onOpenLesson = { lesson ->
                                // 同一课程 600ms 内的重复点击忽略；不同课程仍然立即打开。
                                val now = System.currentTimeMillis()
                                val last = lastOpenedLesson
                                if (last == null || last.first != lesson.displayKey || now - last.second > 600) {
                                    lastOpenedLesson = lesson.displayKey to now
                                    if (lesson.isCourse) {
                                        currentCourse.select(lesson)
                                        navigate(Screen.Course)
                                    } else {
                                        currentLesson.select(lesson)
                                        lastLessonStore.save(session.language(), lesson)
                                        navigate(Screen.Lesson)
                                    }
                                }
                            },
                            onOpenCustomLesson = { lesson ->
                                // 本机自定义课程：直接进阅读器，不经过 LingQ 课程预览。
                                currentLesson.select(lesson)
                                navigate(Screen.Reader)
                            },
                            onImportRecorded = { lesson ->
                                importHistory.add(session.language(), lesson)
                            },
                            onSignedOut = {
                                currentLesson.clear()
                                currentCourse.clear()
                                tab = NextTab.Home
                                navigate(Screen.Tab)
                                login.reset()
                                loggedIn = false
                            },
                        )
                    }
                }
                }
            }
        }
    }
}

private sealed interface Screen {
    data object Tab : Screen
    data object Lesson : Screen
    data object Reader : Screen
    data object Stats : Screen
    data object Settings : Screen
    data object Review : Screen
    data object Import : Screen
    data object Chat : Screen
    data object Languages : Screen
    data object Course : Screen
    data object Shelf : Screen
    data object Method : Screen
    data object Help : Screen
    data object LessonEditor : Screen
}

@Composable
private fun Shell(
    guest: Boolean,
    tab: NextTab,
    screen: Screen,
    depth: Int,
    back: () -> Unit,
    onTab: (NextTab) -> Unit,
    onScreen: (Screen) -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
    onOpenCustomLesson: (LessonSummary) -> Unit,
    onImportRecorded: (LessonSummary) -> Unit,
    onSignedOut: () -> Unit,
) {
    var chatOpenSetup by remember { mutableStateOf(false) }
    val editor: LessonEditorViewModel = hiltViewModel()
    val review: ReviewViewModel = hiltViewModel()
    fun openReview() {
        onScreen(Screen.Review)
    }
    // 统计页下钻到词库时携带的筛选条件；从底栏直接进词库时清空，沿用词库自己的筛选。
    var vocabularyFilter by remember { mutableStateOf<VocabFilter?>(null) }
    val importViewModel: ImportViewModel = hiltViewModel()
    val profile: SettingsViewModel = hiltViewModel()
    val home: HomeViewModel = hiltViewModel()
    val explore: ExploreViewModel = hiltViewModel()
    val homeState by home.state.collectAsStateWithLifecycle()
    val name by profile.displayName.collectAsStateWithLifecycle()
    val avatar by profile.avatarPath.collectAsStateWithLifecycle()
    var editingProfile by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { profile.refreshProfile() }
    BackHandler(enabled = screen != Screen.Tab) {
        if (screen == Screen.Chat) chatOpenSetup = false
        back()
    }

    val contentLayer = rememberGraphicsLayer()
    val blurredLayer = rememberGraphicsLayer()
    // 单 Activity 手动路由会把上一页从组合里移除，rememberScrollState 之类的页面状态
    // 默认随之丢失（典型表现：从设置子页返回后列表滚回顶部）。按页面 key 保存即可复原。
    val screenStates = rememberSaveableStateHolder()
    val blurRadius = with(LocalDensity.current) { 22.dp.toPx() }

    Box(modifier = Modifier.fillMaxSize()) {
        // 页面内容先录进 layer：底栏拿它做实时模糊背景，内容可以直接透出来。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (screen != Screen.Tab) {
                        drawContent()
                        return@drawWithContent
                    }
                    contentLayer.record { this@drawWithContent.drawContent() }
                    blurredLayer.record { drawLayer(contentLayer) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        blurredLayer.renderEffect = BlurEffect(blurRadius, blurRadius, TileMode.Decal)
                    }
                    drawLayer(contentLayer)
                },
        ) {
            AnimatedContent(
                targetState = Route(screen, tab, depth),
                contentKey = { it.key },
                transitionSpec = {
                    val tabs = initialState.screen == Screen.Tab && targetState.screen == Screen.Tab
                    val forward = targetState.depth > initialState.depth
                    val direction = if (forward) 1 else -1
                    if (tabs) {
                        fadeIn(tween(160)) togetherWith fadeOut(tween(140))
                    } else {
                        (fadeIn(tween(210)) + slideInHorizontally(tween(230)) { direction * it / 12 }) togetherWith
                            (fadeOut(tween(160)) + slideOutHorizontally(tween(190)) { -direction * it / 18 })
                    }
                },
                label = "page",
            ) { route ->
                // 退场页面仍会短暂参与绘制，禁止它再次接收导航点击。
                val active = route.screen == screen && route.tab == tab
                val header = HeaderProfile(
                    name = name,
                    avatar = avatar,
                    language = homeState.languageCode,
                    level = homeState.languageLevel,
                    edit = { editingProfile = true },
                    languages = { onScreen(Screen.Languages) },
                    settings = if (route.screen == Screen.Settings) null else ({ onScreen(Screen.Settings) }),
                )
                CompositionLocalProvider(LocalHeaderProfile provides header) {
                    screenStates.SaveableStateProvider(route.key) {
                        when (route.screen) {
                            Screen.Tab -> Box(modifier = Modifier.fillMaxSize()) {
                                when (route.tab) {
                                    NextTab.Home -> HomeScreen(
                                        onOpenLesson = onOpenLesson,
                                        onOpenStats = {
                                            onScreen(Screen.Stats)
                                        },
                                        onExplore = { onTab(NextTab.Explore) },
                                        onImport = { onScreen(Screen.Import) },
                                        onLibrary = { onTab(NextTab.Playlist) },
                                    )

                                    NextTab.Explore, NextTab.Playlist -> if (route.tab == NextTab.Explore && !guest) ExploreScreen(
                                        onOpenLesson = onOpenLesson,
                                        onOpenShelf = { onScreen(Screen.Shelf) },
                                        viewModel = explore,
                                    ) else PlaylistScreen(
                                        searchLocal = route.tab == NextTab.Explore,
                                        onExplore = { onTab(NextTab.Explore) },
                                        onOpenLesson = onOpenLesson,
                                        onOpenCustom = { lesson ->
                                            onOpenCustomLesson(lesson)
                                        },
                                        onEditCustom = { id ->
                                            editor.open(id)
                                            onScreen(Screen.LessonEditor)
                                        },
                                        onCreateCustom = {
                                            editor.open(null)
                                            onScreen(Screen.LessonEditor)
                                        },
                                    )
                                    NextTab.Vocabulary -> VocabularyScreen(
                                        onOpenReview = ::openReview,
                                        initialFilter = vocabularyFilter,
                                    )
                                }
                            }

                            Screen.Lesson -> LessonPreviewScreen(
                                onStart = { onScreen(Screen.Reader) },
                                onOpenCourse = onOpenLesson,
                                onOpenReview = ::openReview,
                                onOpenChat = {
                                    chatOpenSetup = true
                                    onScreen(Screen.Chat)
                                },
                            )

                            Screen.Shelf -> ShelfScreen(viewModel = explore, onOpenLesson = onOpenLesson)

                            Screen.Course -> CourseScreen(
                                onOpenLesson = onOpenLesson,
                            )

                            Screen.Reader -> ReaderScreen(
                                onBack = back,
                                onOpenChat = {
                                    chatOpenSetup = true
                                    onScreen(Screen.Chat)
                                },
                            )

                            Screen.Stats -> StatsScreen(
                                // 概览数字下钻：带着筛选条件直接进词库明细。
                                onOpenWordLibrary = { filter ->
                                    vocabularyFilter = filter
                                    onTab(NextTab.Vocabulary)
                                },
                            )

                            Screen.Review -> ReviewScreen(onBack = back, viewModel = review)

                            Screen.Languages -> LanguagePickerScreen(onChanged = { onTab(NextTab.Home) })

                            Screen.Import -> ImportScreen(
                                onImported = { lesson ->
                                    if (lesson.id < 0) onOpenCustomLesson(lesson) else onOpenLesson(lesson)
                                },
                                // 导入成功即记入导入历史（页面负责调用一次），课程页的 Imported 区才有入口。
                                onImportRecorded = { if (it.id > 0) onImportRecorded(it) },
                                // 结果态的主操作：落到底栏 Lessons 的 Imported 区。
                                onViewImported = { onTab(NextTab.Playlist) },
                                onOpenAiSettings = {
                                    // 导入页的 AI 清洗和设置页共用同一个 AI 配置入口。
                                    chatOpenSetup = true
                                    onScreen(Screen.Chat)
                                },
                                viewModel = importViewModel,
                            )

                            Screen.LessonEditor -> LessonEditorScreen(
                                viewModel = editor,
                                onDone = back,
                            )

                            Screen.Chat -> ChatScreen(
                                openSetup = chatOpenSetup,
                            )

                            Screen.Settings -> SettingsScreen(
                                onSignedOut = {
                                    importViewModel.importAnother()
                                    onSignedOut()
                                },
                                onOpenChat = {
                                    chatOpenSetup = true
                                    onScreen(Screen.Chat)
                                },
                                onOpenLanguages = {
                                    onScreen(Screen.Languages)
                                },
                                onOpenMethod = { onScreen(Screen.Method) },
                                onOpenHelp = { onScreen(Screen.Help) },
                            )

                            Screen.Method -> InfoScreen(kind = InfoKind.Method)

                            Screen.Help -> InfoScreen(kind = InfoKind.Help)
                        }
                    }
                    if (!active) {
                        Box(Modifier.fillMaxSize().pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        })
                    }
                }
            }
        }

        if (screen == Screen.Tab) {
            FrostedBottomBar(
                tab = tab,
                onTab = {
                    // 用户自己点底栏：清掉下钻带来的词库筛选。
                    vocabularyFilter = null
                    onTab(it)
                },
                onCreate = {
                    importViewModel.consumeImported()
                    onScreen(Screen.Import)
                },
                createContentDescription = LocalAppLanguage.current.translate("Import Lesson"),
                backdrop = blurredLayer,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // 独立宿主覆盖底栏，所有页面共用同一份资料。
        if (editingProfile) {
            Scaffold(modifier = Modifier.fillMaxSize(), containerColor = androidx.compose.ui.graphics.Color.Transparent) {
                ProfileSheet(
                    username = name,
                    avatarPath = avatar,
                    onSave = { updated, photo ->
                        photo?.let(profile::saveAvatar)
                        profile.saveDisplayName(updated)
                        editingProfile = false
                    },
                    onDismiss = { editingProfile = false },
                )
            }
        }
    }
}

private data class Route(val screen: Screen, val tab: NextTab, val depth: Int) {
    val key = if (screen == Screen.Tab) "tab-${tab.name}" else screen.toString()
}
