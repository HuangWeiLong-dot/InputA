package com.inputa.next

import android.os.Build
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
import com.inputa.next.feature.player.FloatingPlayerBar
import com.inputa.next.feature.player.FloatingPlayerViewModel
import com.inputa.next.feature.playlist.PlaylistScreen
import com.inputa.next.feature.reader.ReaderScreen
import com.inputa.next.feature.review.ReviewScreen
import com.inputa.next.feature.saved.SavedScreen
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
        val alreadyLoggedIn = session.isLoggedIn()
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
                var screen by remember { mutableStateOf<Screen>(Screen.Tab) }
                var lastOpenedLesson by remember { mutableStateOf<Pair<Int, Long>?>(null) }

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
                        )
                    } else {
                        Shell(
                            tab = tab,
                            screen = screen,
                            onTab = {
                                tab = it
                                screen = Screen.Tab
                            },
                            onScreen = { screen = it },
                            onOpenLesson = { lesson ->
                                // 同一课程 600ms 内的重复点击忽略；不同课程仍然立即打开。
                                val now = System.currentTimeMillis()
                                val last = lastOpenedLesson
                                if (last == null || last.first != lesson.id || now - last.second > 600) {
                                    lastOpenedLesson = lesson.id to now
                                    if (lesson.isCourse) {
                                        currentCourse.select(lesson)
                                        screen = Screen.Course
                                    } else {
                                        currentLesson.select(lesson)
                                        lastLessonStore.save(session.language(), lesson)
                                        screen = Screen.Lesson
                                    }
                                }
                            },
                            onOpenCustomLesson = { lesson ->
                                // 本机自定义课程：直接进阅读器，不经过 LingQ 课程预览。
                                currentLesson.select(lesson)
                                screen = Screen.Reader
                            },
                            onImportRecorded = { lesson ->
                                importHistory.add(session.language(), lesson)
                            },
                            onSignedOut = {
                                currentLesson.clear()
                                currentCourse.clear()
                                tab = NextTab.Home
                                screen = Screen.Tab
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
    data object Method : Screen
    data object Help : Screen
    data object Saved : Screen
    /** 自定义课程编辑器；editingLessonId 为 null 表示新建。 */
    data object LessonEditor : Screen
}

@Composable
private fun Shell(
    tab: NextTab,
    screen: Screen,
    onTab: (NextTab) -> Unit,
    onScreen: (Screen) -> Unit,
    onOpenLesson: (LessonSummary) -> Unit,
    onOpenCustomLesson: (LessonSummary) -> Unit,
    onImportRecorded: (LessonSummary) -> Unit,
    onSignedOut: () -> Unit,
) {
    var chatReturn by remember { mutableStateOf<Screen>(Screen.Tab) }
    // 从「AI 设置」一类入口进聊天页时直接展开配置面板，否则只是普通对话。
    var chatOpenSetup by remember { mutableStateOf(false) }
    // 统计页既可能从首页大卡进来，也可能从设置进来，返回要回到来的地方。
    var statsReturn by remember { mutableStateOf<Screen>(Screen.Tab) }
    var languagesReturn by remember { mutableStateOf<Screen>(Screen.Tab) }
    var reviewReturn by remember { mutableStateOf<Screen>(Screen.Tab) }
    var importReturn by remember { mutableStateOf<Screen>(Screen.Tab) }
    var editingLessonId by remember { mutableStateOf<Int?>(null) }
    // 统计页下钻到词库时携带的筛选条件；从底栏直接进词库时清空，沿用词库自己的筛选。
    var vocabularyFilter by remember { mutableStateOf<VocabFilter?>(null) }
    // 阅读器返回目标：LingQ 课回预览，本机自定义课回课程页。
    var readerReturn by remember { mutableStateOf<Screen>(Screen.Lesson) }
    val importViewModel: ImportViewModel = hiltViewModel()
    val floatingPlayer: FloatingPlayerViewModel = hiltViewModel()
    val floatingState by floatingPlayer.state.collectAsStateWithLifecycle()

    fun openLingqLesson(lesson: LessonSummary) {
        readerReturn = Screen.Lesson
        onOpenLesson(lesson)
    }

    fun openImport(returnTo: Screen) {
        importViewModel.consumeImported()
        importReturn = returnTo
        onScreen(Screen.Import)
    }

    BackHandler(enabled = screen != Screen.Tab) {
        onScreen(
            when (screen) {
                Screen.Reader -> readerReturn
                Screen.Chat -> chatReturn
                Screen.Languages -> languagesReturn
                Screen.Review -> reviewReturn
                Screen.Import -> importReturn
                Screen.Stats -> statsReturn
                Screen.Method, Screen.Help -> Screen.Settings
                else -> Screen.Tab
            },
        )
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
                    contentLayer.record { this@drawWithContent.drawContent() }
                    blurredLayer.record { drawLayer(contentLayer) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        blurredLayer.renderEffect = BlurEffect(blurRadius, blurRadius, TileMode.Decal)
                    }
                    drawLayer(contentLayer)
                },
        ) {
        screenStates.SaveableStateProvider(if (screen == Screen.Tab) "tab-${tab.name}" else screen.toString()) {
        when (screen) {
            Screen.Tab -> Box(modifier = Modifier.fillMaxSize()) {
                when (tab) {
                    NextTab.Home -> HomeScreen(
                        onOpenLesson = ::openLingqLesson,
                        onOpenStats = {
                            statsReturn = Screen.Tab
                            onScreen(Screen.Stats)
                        },
                        onOpenSettings = { onScreen(Screen.Settings) },
                        onExplore = { onTab(NextTab.Explore) },
                        onOpenVocabulary = { onTab(NextTab.Vocabulary) },
                        onOpenLanguages = {
                            languagesReturn = Screen.Tab
                            onScreen(Screen.Languages)
                        },
                        onOpenSaved = { onScreen(Screen.Saved) },
                    )

                    NextTab.Explore -> ExploreScreen(onOpenLesson = ::openLingqLesson)
                    NextTab.Playlist -> PlaylistScreen(
                        onExplore = { onTab(NextTab.Explore) },
                        onOpenLesson = ::openLingqLesson,
                        onOpenCustom = { lesson ->
                            readerReturn = Screen.Tab
                            onOpenCustomLesson(lesson)
                        },
                        onEditCustom = { id ->
                            editingLessonId = id
                            onScreen(Screen.LessonEditor)
                        },
                        onCreateCustom = {
                            editingLessonId = null
                            onScreen(Screen.LessonEditor)
                        },
                    )
                    NextTab.Vocabulary -> VocabularyScreen(
                        onOpenReview = {
                            reviewReturn = Screen.Tab
                            onScreen(Screen.Review)
                        },
                        initialFilter = vocabularyFilter,
                    )
                }
            }

            Screen.Lesson -> LessonPreviewScreen(
                onBack = { onScreen(Screen.Tab) },
                onStart = { onScreen(Screen.Reader) },
                onOpenReview = {
                    reviewReturn = Screen.Lesson
                    onScreen(Screen.Review)
                },
                onOpenChat = {
                    chatReturn = Screen.Lesson
                    chatOpenSetup = true
                    onScreen(Screen.Chat)
                },
            )

            Screen.Course -> CourseScreen(
                onBack = { onScreen(Screen.Tab) },
                onOpenLesson = ::openLingqLesson,
            )

            Screen.Reader -> ReaderScreen(
                onBack = { onScreen(Screen.Lesson) },
                onOpenVocabulary = { onTab(NextTab.Vocabulary) },
                onOpenChat = {
                    chatReturn = Screen.Reader
                    chatOpenSetup = true
                    onScreen(Screen.Chat)
                },
                onOpenReview = {
                    reviewReturn = Screen.Reader
                    onScreen(Screen.Review)
                },
            )

            Screen.Stats -> StatsScreen(
                onBack = { onScreen(statsReturn) },
                // 概览数字下钻：带着筛选条件直接进词库明细。
                onOpenWordLibrary = { filter ->
                    vocabularyFilter = filter
                    onTab(NextTab.Vocabulary)
                },
            )

            Screen.Review -> ReviewScreen(onBack = { onScreen(reviewReturn) })

            Screen.Saved -> SavedScreen(
                onBack = { onScreen(Screen.Tab) },
                onOpenLesson = ::openLingqLesson,
            )

            Screen.Languages -> LanguagePickerScreen(onBack = { onScreen(languagesReturn) })

            Screen.Import -> ImportScreen(
                onBack = { onScreen(importReturn) },
                onImported = { lesson -> openLingqLesson(lesson) },
                // 导入成功即记入导入历史（页面负责调用一次），课程页的 Imported 区才有入口。
                onImportRecorded = onImportRecorded,
                // 结果态的主操作：落到底栏 Lessons 的 Imported 区。
                onViewImported = { onTab(NextTab.Playlist) },
                onOpenAiSettings = {
                    // 导入页的 AI 清洗和设置页共用同一个 AI 配置入口。
                    chatReturn = Screen.Import
                    chatOpenSetup = true
                    onScreen(Screen.Chat)
                },
                viewModel = importViewModel,
            )

            Screen.LessonEditor -> LessonEditorScreen(
                lessonId = editingLessonId,
                onBack = { onScreen(Screen.Tab) },
                onDone = { onScreen(Screen.Tab) },
            )

            Screen.Chat -> ChatScreen(
                onBack = {
                    chatOpenSetup = false
                    onScreen(chatReturn)
                },
                openSetup = chatOpenSetup,
            )

            Screen.Settings -> SettingsScreen(
                onBack = { onScreen(Screen.Tab) },
                onSignedOut = onSignedOut,
                onOpenChat = {
                    chatReturn = Screen.Settings
                    chatOpenSetup = true
                    onScreen(Screen.Chat)
                },
                onOpenLanguages = {
                    languagesReturn = Screen.Settings
                    onScreen(Screen.Languages)
                },
                onOpenMethod = { onScreen(Screen.Method) },
                onOpenHelp = { onScreen(Screen.Help) },
            )

            Screen.Method -> InfoScreen(kind = InfoKind.Method, onBack = { onScreen(Screen.Settings) })

            Screen.Help -> InfoScreen(kind = InfoKind.Help, onBack = { onScreen(Screen.Settings) })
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
                onCreate = { openImport(Screen.Tab) },
                createContentDescription = LocalAppLanguage.current.translate("Import Lesson"),
                backdrop = blurredLayer,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // 悬浮播放条：退出课程不再停播，其余页面靠它继续控制（阅读器内已有控件）；
        // 底部有固定按钮的页面（Start Lesson、Import Lesson）抬到按钮上方避免遮挡。
        if (screen != Screen.Reader && floatingState.entry != null) {
            FloatingPlayerBar(
                state = floatingState,
                bottomGap = when (screen) {
                    Screen.Tab -> 104.dp
                    Screen.Lesson, Screen.Import -> 96.dp
                    else -> 16.dp
                },
                onToggle = floatingPlayer::toggle,
                onStop = floatingPlayer::stop,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
