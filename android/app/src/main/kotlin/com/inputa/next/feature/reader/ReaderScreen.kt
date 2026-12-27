package com.inputa.next.feature.reader

import androidx.compose.ui.draw.clipToBounds
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import top.yukonga.miuix.kmp.basic.Switch
import com.inputa.next.core.data.JapaneseReading
import com.inputa.next.core.data.normalizeLanguage
import com.inputa.next.core.design.SecondaryButton
import com.inputa.next.core.design.LinkedWordDetails
import com.inputa.next.core.design.languageBadge
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import com.inputa.next.core.data.local.LinkedWord
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.text.style.TextGeometricTransform
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import com.inputa.next.core.data.local.WordMeaningCacheStore
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.Meaning
import com.inputa.next.core.data.WordTranslation
import com.inputa.next.core.data.ReaderSentence
import com.inputa.next.core.data.ReaderToken
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqChip
import com.inputa.next.core.design.LqErrorState
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqShimmerBox
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.FrostedBarRow
import com.inputa.next.core.design.LqType
import com.inputa.next.core.design.localized
import com.inputa.next.core.design.translate
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.media.RepeatMode
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Slider
import com.inputa.next.core.design.LqBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayListPopup

/**
 * LingQ 7 阅读器：
 * - 正文以 sentence.text 原样渲染，服务端 token 只负责词边界和状态；
 * - Page / Sentence / Scroll 三种模式；
 * - 点词弹窗、真实释义、状态写回、课程音频、完成课程。
 */
@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val fontSize by viewModel.fontSize.collectAsStateWithLifecycle()
    val japanese = normalizeLanguage(viewModel.language) == "ja"
    val furigana by viewModel.furigana.collectAsStateWithLifecycle()
    val displaySentences = remember(state.sentences, furigana, japanese) {
        if (!japanese || furigana) state.sentences else state.sentences.map { it.copy(readings = emptyList()) }
    }
    val lineHeight by viewModel.lineHeight.collectAsStateWithLifecycle()
    val paragraphSpacing by viewModel.paragraphSpacing.collectAsStateWithLifecycle()
    val wordSpacing by viewModel.wordSpacing.collectAsStateWithLifecycle()
    val autoTts by viewModel.autoTts.collectAsStateWithLifecycle()
    val playback = viewModel.playerState.collectAsStateWithLifecycle()
    // 播放进度只驱动音频控件，正文只关心当前课程是否在播放队列。
    val activeLessonId by remember(playback) { derivedStateOf { playback.value.entry?.lessonId } }
    var editor by remember(state.lesson?.id) { mutableStateOf<WordEdit?>(null) }
    // 中日韩/泰文的字形几乎占满整个字身，色块要按它们量高度，否则字头会被切掉。
    val fullHeightGlyphs = remember(viewModel.language) {
        usesFullHeightGlyphs(viewModel.language)
    }
    val context = LocalContext.current
    val appLanguage = LocalAppLanguage.current
    var showSettings by remember { mutableStateOf(false) }
    var immersive by remember { mutableStateOf(false) }
    BackHandler(enabled = immersive) { immersive = false }
    // 播放前只请求一次通知权限：拒绝后不再打扰，音频照常播放，只是通知栏不展示。
    var notificationPermissionAsked by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                appLanguage.translate("Notification permission denied. Playback controls will not show in the notification shade."),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val requestNotificationPermission: () -> Unit = {
        if (!notificationPermissionAsked &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionAsked = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val listState = rememberLazyListState()
    val contentLayer = rememberGraphicsLayer()
    val blurredLayer = rememberGraphicsLayer()
    val blurRadius = with(LocalDensity.current) { 22.dp.toPx() }
    // 词锚点来自正文 Text 的 positionInRoot()；记录根 Box 的坐标原点，浮层测量与定位时再换算。
    var readerOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var readerOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    var readerSize by remember { mutableStateOf(IntSize.Zero) }
    var anchoredWord by remember { mutableStateOf<AnchoredWord?>(null) }
    var translationAnchor by remember(state.lesson?.id) { mutableStateOf<Rect?>(null) }
    val readerConfiguration = LocalConfiguration.current
    val readerWindowSize = LocalWindowInfo.current.containerSize
    val readerDensity = LocalDensity.current
    val readerLayoutDirection = LocalLayoutDirection.current
    val readerSafeDrawing = WindowInsets.safeDrawing
    // 旧锚点是按当时的视口量出来的根坐标。Manifest 由 Activity 自行处理旋转/分屏，
    // 所以尺寸、根位置、安全区或配置变化后必须让这个快照失效，不能继续套用旧 Rect。
    val readerViewport = ReaderViewport(
        rootWidth = readerSize.width,
        rootHeight = readerSize.height,
        windowWidth = readerWindowSize.width,
        windowHeight = readerWindowSize.height,
        rootX = readerOriginInRoot.x,
        rootY = readerOriginInRoot.y,
        windowX = readerOriginInWindow.x,
        windowY = readerOriginInWindow.y,
        safeLeft = readerSafeDrawing.getLeft(readerDensity, readerLayoutDirection),
        safeTop = readerSafeDrawing.getTop(readerDensity),
        safeRight = readerSafeDrawing.getRight(readerDensity, readerLayoutDirection),
        safeBottom = readerSafeDrawing.getBottom(readerDensity),
        orientation = readerConfiguration.orientation,
        screenLayout = readerConfiguration.screenLayout,
        smallestScreenWidthDp = readerConfiguration.smallestScreenWidthDp,
        densityDpi = readerConfiguration.densityDpi,
        fontScale = readerConfiguration.fontScale,
        uiMode = readerConfiguration.uiMode,
    )

    LaunchedEffect(readerViewport) {
        if (state.sentenceSheet != null) viewModel.dismissSentence()
    }

    LaunchedEffect(state.notice) {
        val message = state.notice
        if (message != null) {
            Toast.makeText(context, appLanguage.translate(message), Toast.LENGTH_SHORT).show()
            viewModel.consumeNotice()
        }
    }

    LaunchedEffect(state.lesson?.id) {
        // 换课时回到顶部，避免继承上一课的滚动位置。
        listState.scrollToItem(0)
    }

    LaunchedEffect(state.page, state.sentenceIndex, state.mode) {
        viewModel.syncProgress()
    }

    // Scroll 模式正文一开始滚动，已记录的词矩形就失效了；先关掉浮层，不能在旧位置悬着。
    LaunchedEffect(state.mode, state.selection) {
        if (state.mode == ReaderMode.Scroll && state.selection != null) {
            snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
                if (scrolling) viewModel.dismissSelection()
            }
        }
    }

    // 只有已经点开且锚点仍属于当前 selection 的浮层才受视口变化影响；初次组合 anchoredWord 为 null，
    // 无关状态重排时 readerViewport 结构相等，都不会误关。
    LaunchedEffect(readerViewport, state.selection) {
        val selection = state.selection ?: return@LaunchedEffect
        val anchored = anchoredWord ?: return@LaunchedEffect
        if (anchored.selection == selection && anchored.viewport != readerViewport) {
            anchoredWord = null
            viewModel.dismissSelection()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopSpeech() }
    }

    val scrollProgress by remember(listState) {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            when {
                total == 0 -> 0f
                !listState.canScrollForward -> 1f
                else -> listState.firstVisibleItemIndex.toFloat() / total
            }
        }
    }
    val positionCount = when (state.mode) {
        ReaderMode.Page -> viewModel.pageCount()
        else -> state.sentences.size
    }
    val progress = when (state.mode) {
        ReaderMode.Scroll -> scrollProgress
        ReaderMode.Page -> (state.page + 1f) / positionCount
        ReaderMode.Sentence -> (state.sentenceIndex + 1f) / positionCount.coerceAtLeast(1)
    }
    val audioActive = state.lesson != null && activeLessonId == state.lesson?.id
    val navigationInset = with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
    // 底栏 74dp + 上下各 10dp；播放时额外预留音量行及其下边距。
    val revision by viewModel.completionRevision.collectAsStateWithLifecycle()
    val completed = remember(state.lesson, revision) { state.lesson?.let(viewModel::completed) == true }
    val atEnd = state.sentences.isNotEmpty() && when (state.mode) {
        ReaderMode.Page -> state.pageBreaks.isNotEmpty() && state.page == state.pageBreaks.lastIndex
        ReaderMode.Sentence -> state.sentenceIndex == state.sentences.lastIndex
        ReaderMode.Scroll -> scrollProgress == 1f
    }
    // 翻页时预留固定按钮高度，避免末页按钮改变分页结果。
    val completionSpace = if (state.mode != ReaderMode.Sentence || atEnd) 56.dp else 0.dp
    val controlsHeight = navigationInset + 94.dp + completionSpace + if (audioActive) 34.dp + LqSpace.xs else 0.dp
    val lessonTerms = remember(state.sentences) {
        state.sentences.asSequence().flatMap { it.tokens.asSequence() }
            .map { it.text.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
    }
    val linkedTerms = remember(lessonTerms, state.wordStates) {
        lessonTerms.filterTo(mutableSetOf()) { state.wordStates[it] is WordState.Lingq }
    }
    var reviewTerms by remember(state.lesson?.id, viewModel.language) { mutableStateOf<Set<String>?>(null) }
    reviewTerms?.let { terms ->
        val close = {
            viewModel.refreshWordStates()
            reviewTerms = null
        }
        BackHandler(onBack = close)
        com.inputa.next.feature.review.ReviewScreen(
            onBack = close,
            lessonTerms = terms,
            viewModel = hiltViewModel(key = "lesson-review"),
        )
        return
    }

    // Miuix 的底部面板和弹出菜单都要挂在 Miuix Scaffold 的 MiuixPopupHost 下，
    // 这里只补一层宿主；阅读器自身的布局、沉浸式和分页逻辑都留在下面的 Box 里。
    PageScaffold(
        scrollOffset = 0.dp,
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        showHeader = !immersive,
        topBar = {
            ReaderTopBar(
                title = state.lesson?.title.orEmpty(),
                onNewWords = { reviewTerms = linkedTerms },
                onSettings = { showSettings = true },
                completed = completed,
                onFinish = viewModel::finishLesson,
                onOpenChat = onOpenChat,
                onFullscreen = { immersive = true },
            )
        },
    ) { padding ->
    val popupInsets = PaddingValues(
        top = padding.calculateTopPadding() + if (immersive) 0.dp else 40.dp,
        bottom = if (immersive) 0.dp else controlsHeight,
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LqColors.bg)
            .onGloballyPositioned {
                readerOriginInRoot = it.positionInRoot()
                readerOriginInWindow = it.positionInWindow()
                readerSize = it.size
            },
    ) {
        // 阅读正文先录进 layer，底栏用它做实时模糊，文字会透出来。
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
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (!immersive) {
                if (state.sentences.isNotEmpty()) {
                    key(state.lesson?.id, state.mode) {
                        ReaderSeekBar(
                            progress = progress,
                            modifier = Modifier.padding(horizontal = LqSpace.xxl),
                            touchHeight = 40.dp,
                            label = localized("Reading progress"),
                            onSeek = { fraction ->
                                val index = ((fraction * positionCount).roundToInt() - 1)
                                    .coerceIn(0, positionCount - 1)
                                when (state.mode) {
                                    ReaderMode.Page -> viewModel.setPage(index)
                                    ReaderMode.Sentence -> viewModel.seekSentence(index)
                                    ReaderMode.Scroll -> {
                                        viewModel.dismissSelection()
                                        listState.requestScrollToItem(
                                            (fraction * positionCount).roundToInt().coerceAtMost(positionCount - 1),
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.loading -> ReaderSkeleton()

                    state.error != null -> LqErrorState(
                        message = state.error.orEmpty(),
                        onRetry = viewModel::load,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    state.sentences.isEmpty() -> LqErrorState(
                        message = "This lesson has no readable text yet. If it was just imported, LingQ may still be generating it — wait a moment and retry.",
                        onRetry = viewModel::load,
                        modifier = Modifier.align(Alignment.Center),
                    )

                    else -> ReaderBody(
                        mode = state.mode,
                        sentences = displaySentences,
                        page = state.page,
                        sentenceIndex = state.sentenceIndex,
                        wordStates = state.wordStates,
                        selection = state.selection,
                        fontSize = fontSize,
                        lineHeight = lineHeight,
                        paragraphSpacing = paragraphSpacing,
                        wordSpacing = wordSpacing,
                        fullHeightGlyphs = fullHeightGlyphs,
                        listState = listState,
                        bottomPadding = if (immersive) 24.dp else controlsHeight + LqSpace.md,
                        onPrevious = viewModel::previous,
                        onNext = viewModel::next,
                        onPageSelected = viewModel::settlePage,
                        onPageBreaks = viewModel::setPageBreaks,
                        translation = state.sentenceSheet,
                        onSentenceLongPress = { index, range, anchor ->
                            translationAnchor = anchor
                            viewModel.translateSentence(index, range)
                        },
                        onToken = { sentenceIndex, tokenIndex, anchor ->
                            val token = state.sentences
                                .getOrNull(sentenceIndex)
                                ?.tokens
                                ?.getOrNull(tokenIndex)
                            anchoredWord = AnchoredWord(
                                selection = WordSelection(sentenceIndex, tokenIndex),
                                anchor = anchor,
                                viewport = readerViewport,
                            )
                            if (autoTts && token != null) viewModel.pronounce(token.text)
                            viewModel.select(sentenceIndex, tokenIndex)
                        },
                    )
                }
            }
        }
        }

        if (!immersive && state.sentences.isNotEmpty()) {
            val playerState = playback.value
            val audioPlaying = audioActive && playerState.playing
            // 音频已经加载出时长后才显示进度条；暂停时保留当前位置。
            val audioProgress = playerState.entry
                ?.takeIf { it.lessonId == state.lesson?.id && playerState.durationMs > 0 }
                ?.let { (playerState.positionMs.toFloat() / playerState.durationMs).coerceIn(0f, 1f) }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
            ) {
                if (atEnd) {
                    PrimaryButton(
                        label = if (completed) "Mark incomplete" else "Mark complete",
                        onClick = viewModel::finishLesson,
                        height = 48.dp,
                        modifier = Modifier.padding(horizontal = LqSpace.xl, vertical = 4.dp),
                    )
                }
                if (audioActive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = LqSpace.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RepeatModeMenu(
                            mode = playerState.repeatMode,
                            onSelect = viewModel::setRepeatMode,
                        )
                        Spacer(Modifier.width(LqSpace.sm))
                        if (audioProgress != null) {
                            ReaderSeekBar(
                                progress = audioProgress,
                                onSeek = viewModel::seekAudio,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.width(LqSpace.sm))
                        VolumeMenu(
                            volume = playerState.volume,
                            onVolume = viewModel::setVolume,
                        )
                    }
                }
                ReaderMediaBar(
                    playing = audioPlaying,
                    loading = audioActive && playerState.preparing,
                    audioAvailable = state.lesson?.audioUrl != null,
                    mode = state.mode,
                    lingqCount = linkedTerms.size,
                    onPlay = {
                        requestNotificationPermission()
                        viewModel.playPauseAudio()
                    },
                    onMode = viewModel::setMode,
                    onCards = { reviewTerms = linkedTerms },
                    onExpand = { immersive = true },
                    onAi = onOpenChat,
                    backdrop = blurredLayer,
                )
            }
        }

        if (immersive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(LqSpace.md),
            ) {
                IconButton(
                    onClick = { immersive = false },
                    backgroundColor = LqColors.surface.copy(alpha = 0.8f),
                    cornerRadius = 19.dp,
                    minWidth = 38.dp,
                    minHeight = 38.dp,
                ) {
                    Icon(
                        LqIcons.ChevronDown,
                        contentDescription = localized("Exit fullscreen"),
                        tint = LqColors.text,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }

        if (editor == null) state.selection?.let { selection ->
            val sentence = state.sentences.getOrNull(selection.sentenceIndex)
            val token = sentence?.tokens?.getOrNull(selection.tokenIndex)
            // 只有和当前 selection、当前视口都对得上的点击锚点才绘制；
            // 旧词留下的 Rect 或旋转/分屏前的旧坐标，都不会套在新词上。
            val anchor = anchoredWord?.takeIf {
                it.selection == selection && it.viewport == readerViewport
            }?.anchor
            if (sentence != null && token != null && anchor != null) {
                // 切换单词时重置测量高度与滚动位置，新词从卡片顶部开始看。
                key(selection.sentenceIndex, selection.tokenIndex) {
                    WordPopup(
                        anchor = anchor,
                        readerOriginInRoot = readerOriginInRoot,
                        readerOriginInWindow = readerOriginInWindow,
                        popupInsets = popupInsets,
                        token = token,
                        sentence = sentence,
                        tokenIndex = selection.tokenIndex,
                        language = viewModel.language,
                        onPhrase = { phrase ->
                            translationAnchor = anchor
                            viewModel.translateSentence(
                                selection.sentenceIndex, phrase.tokens, phrase.highlights, phrase.dictionaryForm,
                            )
                        },
                        onListen = { viewModel.pronounceSentence(sentence) },
                        onPronounce = { viewModel.pronounce(token.text) },
                        onExplain = { viewModel.explainWord(token, sentence.text) },
                        meanings = state.meanings,
                        meaningsLoading = state.meaningsLoading,
                        machine = state.machine,
                        machineLoading = state.machineLoading,
                        meaningsCachedAt = state.meaningsCachedAt,
                        target = state.target,
                        note = state.note,
                        links = state.links,
                        onTranslate = viewModel::translateWord,
                        onEdit = { editor = it },
                        currentLevel = wordLevel(token, state.wordStates),
                        onDismiss = { viewModel.dismissSelection() },
                        onState = { wordState -> viewModel.markWord(token, wordState) },
                    )
                }
            }
        }

        // 键盘会改变阅读区高度，编辑器独立于词锚点和正文分页。
        editor?.let { edit ->
            WordEditor(
                title = if (edit.target == null) localized("Word note")
                    else localized("Link meaning") + " · " + languageBadge(edit.target),
                initial = edit.initial,
                allowEmpty = edit.target == null,
                onDismiss = { editor = null },
                onSave = { text ->
                    if (edit.target == null) viewModel.saveNote(edit.source, text)
                    else viewModel.linkMeaning(edit.source, edit.target, text)
                    editor = null
                },
            )
        }

        state.sentenceSheet?.let { sheet ->
            translationAnchor?.let { anchor ->
                AnchoredReaderPopup(
                    anchor, readerOriginInRoot, readerOriginInWindow, popupInsets, viewModel::dismissSentence,
                ) {
                    TranslationContent(
                        sheet, viewModel::dismissSentence, viewModel::explainPitch, viewModel::listenToSentence,
                    )
                }
            }
        }

        if (showSettings) {
            ReaderSettingsSheet(
                furigana = if (japanese) furigana else null,
                onFurigana = viewModel::setFurigana,
                mode = state.mode,
                fontSize = fontSize,
                lineHeight = lineHeight,
                paragraphSpacing = paragraphSpacing,
                wordSpacing = wordSpacing,
                onMode = viewModel::setMode,
                onFontSize = viewModel::setFontSize,
                onLineHeight = viewModel::setLineHeight,
                onParagraphSpacing = viewModel::setParagraphSpacing,
                onWordSpacing = viewModel::setWordSpacing,
                onDismiss = { showSettings = false },
            )
        }

        state.aiWord?.let { aiState ->
            AiWordSheet(
                state = aiState,
                onSelectLanguage = viewModel::setAiOutputLanguage,
                onDefinitionOnly = viewModel::setAiDefinitionOnly,
                onRefresh = viewModel::refreshAiWord,
                onClose = viewModel::closeAiWord,
                onOpenAiSettings = {
                    viewModel.closeAiWord()
                    onOpenChat()
                },
            )
        }


    }
    }
}

@Composable
private fun ReaderSkeleton() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        visible = true
    }
    if (!visible) return
    val label = localized("Loading lesson…")
    Column(
        modifier = Modifier.fillMaxSize().padding(LqSpace.xl)
            .semantics { contentDescription = label },
        verticalArrangement = Arrangement.spacedBy(LqSpace.md),
    ) {
        LqShimmerBox(Modifier.fillMaxWidth(0.64f).height(30.dp))
        Spacer(Modifier.height(LqSpace.sm))
        repeat(12) { line ->
            LqShimmerBox(Modifier.fillMaxWidth(if (line % 4 == 3) 0.58f else 1f).height(16.dp))
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    onNewWords: () -> Unit,
    onSettings: () -> Unit,
    completed: Boolean,
    onFinish: () -> Unit,
    onOpenChat: () -> Unit,
    onFullscreen: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    PageHeader(title = title, singleLine = true) {
        Box {
            IconButton(
                onClick = { menuOpen = true },
                backgroundColor = Color.Transparent,
                cornerRadius = 20.dp,
                minWidth = 48.dp,
                minHeight = 48.dp,
            ) {
                Icon(
                    LqIcons.MoreHorizontal,
                    contentDescription = localized("More"),
                    tint = LqColors.text,
                    modifier = Modifier.size(20.dp),
                )
            }
            OverlayListPopup(
                show = menuOpen,
                alignment = PopupPositionProvider.Align.End,
                enableWindowDim = false,
                onDismissRequest = { menuOpen = false },
            ) {
                ListPopupColumn {
                    ReaderMenuItem(
                        icon = LqIcons.Settings,
                        label = "Reading settings",
                        onClick = {
                            menuOpen = false
                            onSettings()
                        },
                    )
                    ReaderMenuItem(
                        icon = LqIcons.Cards,
                        label = "Review words",
                        onClick = {
                            menuOpen = false
                            onNewWords()
                        },
                    )
                    ReaderMenuItem(
                        icon = LqIcons.Bot,
                        label = "AI Tutor",
                        onClick = {
                            menuOpen = false
                            onOpenChat()
                        },
                    )
                    ReaderMenuItem(
                        icon = LqIcons.Expand,
                        label = "Fullscreen",
                        onClick = {
                            menuOpen = false
                            onFullscreen()
                        },
                    )
                    ReaderMenuItem(
                        icon = LqIcons.Check,
                        label = if (completed) "Mark incomplete" else "Mark lesson complete",
                        tint = LqColors.green,
                        onClick = {
                            menuOpen = false
                            onFinish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = LqColors.text,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = LqSpace.lg, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(LqSpace.md))
        Text(label, color = tint, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ReaderBody(
    mode: ReaderMode,
    sentences: List<ReaderSentence>,
    page: Int,
    sentenceIndex: Int,
    wordStates: Map<String, WordState>,
    selection: WordSelection?,
    fontSize: Float,
    lineHeight: Float,
    paragraphSpacing: Float,
    wordSpacing: Float,
    fullHeightGlyphs: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPageSelected: (Int) -> Unit,
    onPageBreaks: (List<ReaderPage>) -> Unit,
    translation: SentenceSheet?,
    onSentenceLongPress: (Int, IntRange?, Rect) -> Unit,
    onToken: (Int, Int, Rect) -> Unit,
) {
    val drag = remember(mode) { floatArrayOf(0f) }
    // 段间距由设置控制，句子间距取同值，段与段再加一半留白。
    val sentenceGap = paragraphSpacing.dp
    val paragraphGap = (paragraphSpacing * 0.6f).dp
    // Page 模式交给 HorizontalPager 跟手翻页，这里只给 Sentence 模式做滑动切换。
    val swipeModifier = if (mode == ReaderMode.Sentence) {
        Modifier.pointerInput(mode) {
            detectHorizontalDragGestures(
                onDragStart = { drag[0] = 0f },
                onHorizontalDrag = { change, amount ->
                    change.consume()
                    drag[0] += amount
                },
                onDragEnd = {
                    if (drag[0] <= -80f) onNext() else if (drag[0] >= 80f) onPrevious()
                    drag[0] = 0f
                },
                onDragCancel = { drag[0] = 0f },
            )
        }
    } else {
        Modifier
    }

    Box(modifier = Modifier.fillMaxSize().then(swipeModifier)) {
    when (mode) {
        ReaderMode.Scroll -> LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = LqSpace.xxl,
                end = LqSpace.xxl,
                top = LqSpace.lg,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(sentenceGap),
        ) {
            items(sentences, key = { it.index }) { sentence ->
                SentenceText(
                    sentence = sentence,
                    wordStates = wordStates,
                    selection = selection,
                    fontSize = fontSize,
                    lineHeight = lineHeight,
                    wordSpacing = wordSpacing,
                    fullHeightGlyphs = fullHeightGlyphs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (sentence.paragraphStart) paragraphGap else 0.dp),
                    onToken = { tokenIndex, anchor -> onToken(sentence.index, tokenIndex, anchor) },
                    phraseRanges = translation?.takeIf { it.index == sentence.index }?.highlights,
                    onSentenceLongPress = { range, anchor -> onSentenceLongPress(sentence.index, range, anchor) },
                )
            }
        }

        ReaderMode.Page -> BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .padding(top = LqSpace.lg, bottom = bottomPadding),
        ) {
            val density = LocalDensity.current
            val measurer = rememberTextMeasurer()
            val textStyle = LocalTextStyle.current.copy(
                fontSize = fontSize.sp,
                lineHeight = (fontSize * lineHeight).sp,
            )
            val widthPx = constraints.maxWidth - 2 * with(density) { LqSpace.xxl.roundToPx() }
            val heightPx = constraints.maxHeight
            val adjacentGap = density.adjacentWordGap(fontSize, fullHeightGlyphs, wordSpacing)
            val spaceScale = remember(density, fontSize, wordSpacing) {
                density.spaceScale(fontSize, wordSpacing)
            }
            val gapPx = with(density) { sentenceGap.roundToPx() }
            val paragraphGapPx = with(density) { paragraphGap.roundToPx() }
            // 版面参数一变就重新量：分页结果必须和真实绘制高度一致。
            // 切页只跟排版有关；词状态只改颜色，不影响行高，别把它写进 key，
            // 否则每点一个新词都会整页重新量一遍，翻页器跟着闪。
            val breaks = remember(
                sentences, textStyle, density, paragraphSpacing, wordSpacing, adjacentGap, widthPx, heightPx,
            ) {
                measurePageBreaks(
                    sentences = sentences,
                    wordStates = wordStates,
                    measurer = measurer,
                    measurerDensity = density,
                    style = textStyle,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    gapPx = gapPx,
                    paragraphGapPx = paragraphGapPx,
                    spaceScale = spaceScale,
                    adjacentGap = adjacentGap,
                )
            }
            LaunchedEffect(breaks) {
                onPageBreaks(breaks.map { fragments ->
                    ReaderPage(
                        sentences = fragments.first().sentenceIndex..fragments.last().sentenceIndex,
                        terms = fragments.flatMapTo(mutableSetOf()) { it.terms },
                    )
                })
            }
            val pagerState = rememberPagerState(
                initialPage = page.coerceIn(0, breaks.lastIndex.coerceAtLeast(0)),
                pageCount = { breaks.size.coerceAtLeast(1) },
            )
            // 手势翻页时把当前页同步回 ViewModel；外部页码变化时滚到对应页。
            LaunchedEffect(pagerState, breaks) {
                snapshotFlow { pagerState.settledPage }.collect { index -> onPageSelected(index) }
            }
            LaunchedEffect(page, breaks) {
                val target = page.coerceIn(0, breaks.lastIndex.coerceAtLeast(0))
                if (pagerState.currentPage != target) pagerState.scrollToPage(target)
            }
            HorizontalPager(
                state = pagerState,
                // 把页边距留在翻页器的裁剪区内；相邻页之间保留两侧页边距。
                contentPadding = PaddingValues(horizontal = LqSpace.xxl),
                pageSpacing = LqSpace.xxl * 2,
                modifier = Modifier.fillMaxSize(),
            ) { currentPage ->
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(sentenceGap),
                ) {
                    breaks.getOrNull(currentPage).orEmpty().forEach { fragment ->
                        val sentence = sentences[fragment.sentenceIndex]
                        SentenceText(
                            fragment = fragment,
                            sentence = sentence,
                            wordStates = wordStates,
                            selection = selection,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            wordSpacing = wordSpacing,
                            fullHeightGlyphs = fullHeightGlyphs,
                            modifier = Modifier.fillMaxWidth()
                                .padding(top = if (fragment.lines.first == 0 && sentence.paragraphStart) paragraphGap else 0.dp),
                            onToken = { tokenIndex, anchor -> onToken(sentence.index, tokenIndex, anchor) },
                            phraseRanges = translation?.takeIf { it.index == sentence.index }?.highlights,
                            onSentenceLongPress = { range, anchor -> onSentenceLongPress(sentence.index, range, anchor) },
                        )
                    }
                }
            }
        }

        ReaderMode.Sentence -> {
            val sentence = sentences.getOrNull(sentenceIndex)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = LqSpace.xxl)
                    .padding(top = LqSpace.xxl, bottom = bottomPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (sentence != null) {
                    Text(
                        text = "${sentenceIndex + 1} / ${sentences.size}",
                        color = LqColors.faint,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = LqSpace.lg),
                    )
                    SentenceText(
                        sentence = sentence,
                        wordStates = wordStates,
                        selection = selection,
                        fontSize = fontSize + 3f,
                        lineHeight = lineHeight,
                        wordSpacing = wordSpacing,
                        fullHeightGlyphs = fullHeightGlyphs,
                        modifier = Modifier.fillMaxWidth(),
                        onToken = { tokenIndex, anchor -> onToken(sentence.index, tokenIndex, anchor) },
                        phraseRanges = translation?.takeIf { it.index == sentence.index }?.highlights,
                        onSentenceLongPress = { range, anchor -> onSentenceLongPress(sentence.index, range, anchor) },
                    )
                }
            }
        }
    }
    }
}

private class RenderedSentence(
    val text: AnnotatedString,
    val tokenRanges: List<IntRange>,
    val highlights: List<TokenHighlight>,
)

/** 词底色 / 等级标记：交给 Text 背后的 Canvas 画圆角块，避免 AnnotatedString 只能画直角。 */
private data class TokenHighlight(
    val range: IntRange,
    /** 填充色；虚线档不填色，这里为 Transparent。 */
    val color: Color,
    /** LingQ 4 档不填色，只画一条中性虚线。 */
    val dashed: Boolean = false,
)

/**
 * LingQ 7 深色词色阶，逐值取自 LingQ 7 截图：
 * - 生词 / 未收录＝深蓝底，正文始终白字；
 * - LingQ 1/2/3＝三档黄底，同样白字，熟练度越高越贴近背景；
 * - LingQ 4＝不填色，只留一条浅灰虚线；
 * - 已掌握 / 已忽略＝不画标记。
 * 正文文字一律白色，不与色块同色 —— 同色会让字和底色糊在一起。
 */
private val WordChipBlue = Color(0xFF254777)
private val WordChipYellows = listOf(
    Color(0xFF675227), // LingQ 1
    Color(0xFF4B3A1C), // LingQ 2
    Color(0xFF2F2412), // LingQ 3
)
/** LingQ 的金色：选中描边、等级按钮的数字化。 */
private val WordGold = Color(0xFFFBB718)
private val WordDashedLine = Color(0xFF9FA0A4)

/** 词的熟练度：只认本机记录，LingQ 接口不再提供词库数据。 */
private fun wordLevel(token: ReaderToken, wordStates: Map<String, WordState>): Int? {
    val local = wordStates[token.text.lowercase()]
    return (local as? WordState.Lingq)?.level?.takeIf { it in 1..4 }
}

private const val WORD_GAP_PER_SIDE_EM = 0.09f
private val WordOutlineGap = 2.dp
private val WordOutlineWidth = 2.dp

// 无空格的相邻词各留一侧间隔，再给选中框留位。测量和显示共用同一词距。
private fun androidx.compose.ui.unit.Density.adjacentWordGap(
    fontSize: Float,
    fullHeightGlyphs: Boolean,
    wordSpacing: Float,
): Float {
    if (!fullHeightGlyphs) return wordSpacing
    val padding = fontSize.sp.toDp() * (2f * WORD_GAP_PER_SIDE_EM)
    return (padding + WordOutlineGap + WordOutlineWidth + wordSpacing.sp.toDp()).toSp().value
}

// 字距会把空格的部分宽度分到下一词的字符框。直接拉宽空格，保留原文和换行机会。
private fun androidx.compose.ui.unit.Density.spaceScale(fontSize: Float, extra: Float): Float {
    if (extra <= 0f) return 1f
    val width = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = fontSize.sp.toPx() }.measureText(" ")
    return if (width > 0f) 1f + extra.sp.toPx() / width else 1f
}

/**
 * 正文渲染：逐词拼 AnnotatedString，词状态只影响颜色/圆角色块/虚线，
 * 不改变排版；tokenRanges 供点击命中与选中描边。
 */
private fun renderSentence(
    sentence: ReaderSentence,
    wordStates: Map<String, WordState>,
    spaceScale: Float,
    adjacentGap: Float,
): RenderedSentence {
    val builder = AnnotatedString.Builder()
    val tokenRanges = MutableList(sentence.tokens.size) { IntRange.EMPTY }
    val highlights = ArrayList<TokenHighlight>()
    var cursor = 0
    val spaceStyle = if (spaceScale > 1f) {
        SpanStyle(textGeometricTransform = TextGeometricTransform(scaleX = spaceScale))
    } else null
    fun appendGap(text: String) {
        val offset = builder.length
        builder.append(text)
        if (spaceStyle == null) return
        text.forEachIndexed { index, char ->
            if (char == ' ' || char == '\u00a0') {
                builder.addStyle(spaceStyle, offset + index, offset + index + 1)
            }
        }
    }
    sentence.tokens.forEachIndexed { index, token ->
        val start = token.start.coerceIn(0, sentence.text.length)
        val end = token.end.coerceIn(start, sentence.text.length)
        if (end <= start || start < cursor) return@forEachIndexed
        if (start > cursor) {
            appendGap(sentence.text.substring(cursor, start))
        } else if (cursor > 0 && adjacentGap > 0f) {
            // 无空格的相邻词用一个 em 宽的显示间隔；原文和查询始终使用原始偏移。
            builder.pushStyle(SpanStyle(fontSize = adjacentGap.sp, letterSpacing = 0.sp))
            builder.append('\u2003')
            builder.pop()
        }
        val local = wordStates[token.text.lowercase()]
        val level = (local as? WordState.Lingq)?.level?.coerceIn(1, 4)
        // 正文文字始终白：蓝/黄只出现在色块上，字与底色同色会糊成一片。
        val known = local == WordState.Known
        val ignored = local == WordState.Ignored
        val fresh = local == null
        val color = if (ignored) LqColors.faint else LqColors.text
        val chip = when {
            fresh -> WordChipBlue
            level != null && level < 4 -> WordChipYellows[level - 1]
            else -> Color.Transparent
        }
        builder.pushStyle(
            SpanStyle(
                color = color,
                fontWeight = if (fresh || level != null || known) FontWeight.Medium else FontWeight.Normal,
            ),
        )
        val startOffset = builder.length
        builder.append(sentence.text.substring(start, end))
        val annotatedEnd = builder.length
        tokenRanges[index] = startOffset until annotatedEnd
        builder.pop()
        if (annotatedEnd > startOffset) {
            when {
                chip != Color.Transparent ->
                    highlights += TokenHighlight(startOffset until annotatedEnd, chip)
                level == 4 ->
                    highlights += TokenHighlight(startOffset until annotatedEnd, Color.Transparent, dashed = true)
            }
        }
        cursor = end
    }
    if (cursor < sentence.text.length) appendGap(sentence.text.substring(cursor))
    return RenderedSentence(builder.toAnnotatedString(), tokenRanges, highlights)
}

/** 一支出色块要画的内容：颜色、是否虚线、逐行矩形。 */
private data class ChipShape(val color: Color, val dashed: Boolean, val rects: List<Rect>)

private fun RenderedSentence.characters(tokens: IntRange): IntRange? {
    val first = tokenRanges.getOrNull(tokens.first)?.takeUnless { it.isEmpty() } ?: return null
    val last = tokenRanges.getOrNull(tokens.last)?.takeUnless { it.isEmpty() } ?: return null
    return first.first..last.last
}

private fun RenderedSentence.tokenAt(layout: TextLayoutResult, point: Offset): Int {
    // 光标落在字形右半侧时可能指向下一字，优先使用手指下的真实字框。
    val caret = layout.getOffsetForPosition(point)
    val offset = if (caret > 0 && layout.getBoundingBox(caret - 1).contains(point)) caret - 1 else caret
    return tokenRanges.indexOfFirst { offset in it }
}

private fun RenderedSentence.anchor(
    layout: TextLayoutResult,
    tokens: IntRange,
    origin: Offset,
    visibleLines: IntRange?,
): Rect {
    val spans = characters(tokens)?.let { lineSpansOf(layout, it) }.orEmpty()
        .filter { visibleLines == null || it.line in visibleLines }
    if (spans.isEmpty()) return Rect(origin, origin)
    return Rect(
        left = origin.x + spans.minOf { it.left },
        top = origin.y + layout.getLineTop(spans.first().line),
        right = origin.x + spans.maxOf { it.right },
        bottom = origin.y + layout.getLineBottom(spans.last().line),
    )
}

/** 一个字符区间在某一行的横向范围。色块与选中描边共用，保证两者严丝合缝。 */
private data class LineSpan(
    val line: Int,
    val left: Float,
    val right: Float,
)

/**
 * 把字符区间拆成逐行的横向范围。跨行的词按行拆开，不会框住两行之间的空白；
 * RTL 段落从行边界补齐。
 */
private fun lineSpansOf(result: TextLayoutResult, range: IntRange): List<LineSpan> {
    if (range.isEmpty()) return emptyList()
    val first = result.getBoundingBox(range.first)
    val last = result.getBoundingBox(range.last)
    val startLine = result.getLineForOffset(range.first)
    val endLine = result.getLineForOffset(range.last)
    val spans = ArrayList<LineSpan>(endLine - startLine + 1)
    for (line in startLine..endLine) {
        val rtl = result.getParagraphDirection(result.getLineStart(line)) == ResolvedTextDirection.Rtl
        val left: Float
        val right: Float
        when {
            startLine == endLine -> {
                left = minOf(first.left, last.left)
                right = maxOf(first.right, last.right)
            }

            line == startLine -> {
                left = if (rtl) result.getLineLeft(line) else first.left
                right = if (rtl) first.right else result.getLineRight(line)
            }

            line == endLine -> {
                left = if (rtl) last.left else result.getLineLeft(line)
                right = if (rtl) result.getLineRight(line) else last.right
            }

            else -> {
                left = result.getLineLeft(line)
                right = result.getLineRight(line)
            }
        }
        spans += LineSpan(line, left, right)
    }
    return spans
}

/**
 * 每行按词的墨迹中心取中位数，避免个别下伸字母或标点带偏整行。
 * 使用全部词（包括已掌握的词），切换熟练度、选词时色块不会跳动。
 */
private fun lineChipTops(
    layout: TextLayoutResult,
    ranges: List<IntRange>,
    band: GlyphBand,
    fragment: PageFragment?,
): Map<Int, Float> {
    val text = layout.layoutInput.text.text
    val inkByLine = mutableMapOf<Int, MutableList<android.graphics.Rect>>()
    val visible = fragment?.lines ?: (0 until layout.lineCount)
    for (range in ranges) {
        if (range.isEmpty() || range.last >= text.length) continue
        val first = maxOf(visible.first, layout.getLineForOffset(range.first))
        val last = minOf(visible.last, layout.getLineForOffset(range.last))
        for (line in first..last) {
            val start = maxOf(range.first, layout.getLineStart(line))
            val end = minOf(range.last + 1, layout.getLineEnd(line, visibleEnd = true))
            if (end <= start) continue
            val ink = android.graphics.Rect()
            band.paint.getTextBounds(text, start, end, ink)
            if (!ink.isEmpty) inkByLine.getOrPut(line) { mutableListOf() }.add(ink)
        }
    }
    return inkByLine.mapValues { (line, words) ->
        words.sortBy { it.exactCenterY() }
        val center = (words[words.lastIndex / 2].exactCenterY() + words[words.size / 2].exactCenterY()) / 2f
        // 为重音、下伸部预留空间。字形过高时，按整行外沿居中。
        val upper = words.minOf { it.top }.toFloat()
        val lower = words.maxOf { it.bottom }.toFloat()
        val margin = band.paint.textSize * 0.06f
        val minTop = lower + margin - band.heightPx
        val maxTop = upper - margin
        val offset = if (minTop <= maxTop) {
            (center - band.heightPx / 2f).coerceIn(minTop, maxTop)
        } else {
            (upper + lower - band.heightPx) / 2f
        }
        (layout.getLineBaseline(line) + offset).roundToInt().toFloat()
    }
}

/** 宽度跟随排版，整行共用同一基线和高度，避免大小写和下伸字母改变色块边缘。 */
private fun chipRectsOf(
    result: TextLayoutResult,
    range: IntRange,
    fragment: PageFragment?,
    band: GlyphBand,
    tops: Map<Int, Float>,
): List<Rect> = lineSpansOf(result, range).mapNotNull { span ->
    if (fragment != null && span.line !in fragment.lines) return@mapNotNull null
    if (span.right <= span.left) return@mapNotNull null
    val top = (tops[span.line] ?: return@mapNotNull null) +
        (if (fragment == null) 0 else fragment.rubyPadding - fragment.top)
    val start = maxOf(range.first, result.getLineStart(span.line))
    val end = minOf(range.last + 1, result.getLineEnd(span.line, visibleEnd = true))
    if (end <= start) return@mapNotNull null
    val text = result.layoutInput.text.text
    val bounds = android.graphics.Rect()
    band.paint.getTextBounds(text, start, end, bounds)
    val advance = band.paint.measureText(text, start, end)
    // 只扣除首尾字形自带的横向留白。词内间距由排版决定，纵向仍整行对齐。
    val leftInset = if (bounds.isEmpty) 0f else bounds.left.toFloat()
    val rightInset = if (bounds.isEmpty) 0f else advance - bounds.right
    Rect(
        left = span.left + leftInset - band.padX,
        top = top,
        right = span.right - rightInset + band.padX,
        bottom = top + band.heightPx,
    )
}

// 以原句的排版行切页，保留词索引、字形位置和跨行振假名。
private data class PageFragment(
    val sentenceIndex: Int,
    val lines: IntRange,
    val top: Int,
    val height: Int,
    val rubyPadding: Int,
    val terms: List<String>,
)

private fun measurePageBreaks(
    sentences: List<ReaderSentence>,
    wordStates: Map<String, WordState>,
    measurer: TextMeasurer,
    measurerDensity: androidx.compose.ui.unit.Density,
    style: TextStyle,
    widthPx: Int,
    heightPx: Int,
    gapPx: Int,
    paragraphGapPx: Int,
    spaceScale: Float,
    adjacentGap: Float,
): List<List<PageFragment>> {
    if (widthPx <= 0 || heightPx <= 0) return emptyList()
    val pages = mutableListOf<List<PageFragment>>()
    var fragments = mutableListOf<PageFragment>()
    var used = 0
    sentences.forEachIndexed { index, sentence ->
        val rendered = renderSentence(sentence, wordStates, spaceScale, adjacentGap)
        val measured = measurer.measure(
            text = rendered.text,
            style = if (sentence.readings.isEmpty()) style else style.copy(lineHeight = style.lineHeight * 1.4f),
            constraints = Constraints(maxWidth = widthPx),
        )
        val rubyPadding = if (sentence.readings.isEmpty()) 0 else with(measurerDensity) {
            (style.fontSize * 0.65f).roundToPx()
        }
        var tokenIndex = 0
        var start = 0
        while (start < measured.lineCount) {
            val top = measured.getLineTop(start).roundToInt()
            val space = (if (fragments.isEmpty()) 0 else gapPx) +
                (if (start == 0 && sentence.paragraphStart) paragraphGapPx else 0) + rubyPadding
            var end = start
            while (end < measured.lineCount &&
                used + space + measured.getLineBottom(end).roundToInt() - top <= heightPx
            ) {
                end++
            }
            if (end == start && fragments.isNotEmpty()) {
                pages.add(fragments)
                fragments = mutableListOf()
                used = 0
                continue
            }
            // 极小窗口也要推进一行，避免在同一行无限循环。
            if (end == start) end++
            val height = measured.getLineBottom(end - 1).roundToInt() - top
            // 跨页词只归入最后一个字符所在的页，避免把后续正文提前记为已知。
            val terms = mutableListOf<String>()
            while (tokenIndex < rendered.tokenRanges.size) {
                val range = rendered.tokenRanges[tokenIndex]
                if (!range.isEmpty() && measured.getLineForOffset(range.last) >= end) break
                if (!range.isEmpty()) {
                    val term = sentence.tokens[tokenIndex].text.trim().lowercase()
                    if (term.any { it.isLetterOrDigit() }) terms.add(term)
                }
                tokenIndex++
            }
            fragments.add(PageFragment(index, start until end, top, height, rubyPadding, terms))
            used += space + height
            start = end
            if (start < measured.lineCount) {
                pages.add(fragments)
                fragments = mutableListOf()
                used = 0
            }
        }
    }
    if (fragments.isNotEmpty()) pages.add(fragments)
    return pages
}

// 每个字号只计算一次。统一取整高度，避免不同行的基线小数造成一像素的高差。
private class GlyphBand(fontSizePx: Float, fullHeight: Boolean) {
    val heightPx = (fontSizePx * 1.25f).roundToInt().toFloat()
    val padX = fontSizePx * if (fullHeight) WORD_GAP_PER_SIDE_EM else 0.065f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = fontSizePx
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
}

private fun usesFullHeightGlyphs(language: String): Boolean {
    val code = language.lowercase()
    return code.startsWith("yue") || code.startsWith("zh") || code.startsWith("ja") || code.startsWith("ko") || code.startsWith("th")
}

@Composable
private fun SentenceText(
    sentence: ReaderSentence,
    fragment: PageFragment? = null,
    wordStates: Map<String, WordState>,
    selection: WordSelection?,
    fontSize: Float,
    lineHeight: Float,
    wordSpacing: Float,
    fullHeightGlyphs: Boolean,
    modifier: Modifier = Modifier,
    onToken: (Int, Rect) -> Unit,
    phraseRanges: List<IntRange>?,
    onSentenceLongPress: (IntRange?, Rect) -> Unit,
) {
    // 只按句子缓存排版结果：点词会改词库状态、重建 AnnotatedString，但字形位置不变。
    // 之前把 wordStates 写进 key，点一下新词就把 layout 清成 null，色块要等下一次
    // onTextLayout 才回来 —— 这就是点击时色块闪一下的原因。
    var layout by remember(sentence) { mutableStateOf<TextLayoutResult?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val adjacentGap = density.adjacentWordGap(fontSize, fullHeightGlyphs, wordSpacing)
    val spaceScale = remember(density, fontSize, wordSpacing) {
        density.spaceScale(fontSize, wordSpacing)
    }
    val rendered = remember(sentence, wordStates, spaceScale, adjacentGap) {
        renderSentence(sentence, wordStates, spaceScale, adjacentGap)
    }
    // 色块高度跟着字号走，与行距、词距无关；圆角随色块大小一起缩放。
    val haptics = LocalHapticFeedback.current
    val fontSizePx = with(density) { fontSize.sp.toPx() }
    val band = remember(fullHeightGlyphs, fontSizePx) {
        GlyphBand(fontSizePx, fullHeightGlyphs)
    }
    val cornerPx = remember(band, density) {
        (band.heightPx * 0.20f).coerceIn(
            with(density) { 2.dp.toPx() },
            with(density) { 6.dp.toPx() },
        )
    }
    // 4 档（LingQ 4）的中性虚线。
    val dashWidthPx = with(density) { 1.dp.toPx() }
    val dashEffect = remember(density) {
        PathEffect.dashPathEffect(
            with(density) { floatArrayOf(2.dp.toPx(), 2.dp.toPx()) },
        )
    }
    val outlineGapPx = with(density) { WordOutlineGap.toPx() }
    val outlineWidthPx = with(density) { WordOutlineWidth.toPx() }
    var draggingRange by remember(sentence) { mutableStateOf<IntRange?>(null) }
    val onHold by rememberUpdatedState(onSentenceLongPress)
    val onTap by rememberUpdatedState(onToken)
    val selectedTokens = draggingRange?.let { listOf(it) } ?: phraseRanges ?: selection
        ?.takeIf { it.sentenceIndex == sentence.index }
        ?.let { listOf(it.tokenIndex..it.tokenIndex) }
    val selectedRanges = selectedTokens.orEmpty().mapNotNull { rendered.characters(it) }
    val tops = remember(layout, rendered.tokenRanges, band, fragment) {
        layout?.let { lineChipTops(it, rendered.tokenRanges, band, fragment) }.orEmpty()
    }
    // 色块几何只在排版/词库状态变化时算一次，绘制时直接画缓存。
    val chipShapes = remember(layout, rendered, fragment, band, tops) {
        val result = layout ?: return@remember emptyList<ChipShape>()
        rendered.highlights.mapNotNull { highlight ->
            val rects = chipRectsOf(
                result = result,
                range = highlight.range,
                fragment = fragment,
                band = band,
                tops = tops,
            )
            if (rects.isEmpty()) null else ChipShape(highlight.color, highlight.dashed, rects)
        }
    }
    val selectionRects = remember(layout, selectedRanges, fragment, band, tops) {
        val result = layout
        if (result == null) {
            emptyList()
        } else {
            selectedRanges.flatMap { range -> chipRectsOf(
                result = result,
                range = range,
                fragment = fragment,
                band = band,
                tops = tops,
            ) }
        }
    }

    val rubyTop = if (fragment == null && sentence.readings.isNotEmpty()) {
        with(density) { (fontSize.sp * 0.65f).toDp() }
    } else 0.dp
    val viewport = if (fragment == null) Modifier else {
        // 完整句子只排版一次，视口只展示本页分配到的行。文字、底色、点击坐标使用同一偏移。
        Modifier.clipToBounds().layout { measurable, constraints ->
            val text = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            val height = (fragment.height + fragment.rubyPadding).coerceAtMost(constraints.maxHeight)
            layout(text.width, height) {
                text.place(0, fragment.rubyPadding - fragment.top)
            }
        }
    }
    Text(
        text = rendered.text,
        color = LqColors.text,
        fontSize = fontSize.sp,
        lineHeight = (fontSize * lineHeight * if (sentence.readings.isEmpty()) 1f else 1.4f).sp,
        onTextLayout = { layout = it },
        modifier = modifier
            .padding(top = rubyTop)
            // 仅裁剪正文和振假名，当前页的底色和外框可延伸到页边距。
            .drawBehind {
                val radius = CornerRadius(cornerPx)
                chipShapes.forEach { chip ->
                    chip.rects.forEach { rect ->
                        if (chip.dashed) {
                            // 虚线画在色块的下缘：g/y/p 的下伸部也包含在色块里，不会被划掉。
                            drawLine(
                                color = WordDashedLine,
                                start = Offset(rect.left, rect.bottom),
                                end = Offset(rect.right, rect.bottom),
                                strokeWidth = dashWidthPx,
                                pathEffect = dashEffect,
                            )
                        } else {
                            drawRoundRect(
                                color = chip.color,
                                topLeft = rect.topLeft,
                                size = rect.size,
                                cornerRadius = radius,
                            )
                        }
                    }
                }
                // 选中词的实线边框：与色块同源几何，向外让出 2dp 空隙、描 2dp 金色线。
                if (selectionRects.isNotEmpty()) {
                    val inset = outlineGapPx + outlineWidthPx / 2f
                    val grow = Size(inset * 2, inset * 2)
                    selectionRects.forEach { rect ->
                        drawRoundRect(
                            color = WordGold,
                            topLeft = rect.topLeft - Offset(inset, inset),
                            size = Size(rect.width + grow.width, rect.height + grow.height),
                            cornerRadius = CornerRadius(cornerPx + inset),
                            style = Stroke(width = outlineWidthPx),
                        )
                    }
                }
            }
            .then(viewport)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind {
                val result = layout
                if (result != null && sentence.readings.isNotEmpty()) {
                    drawIntoCanvas { canvas ->
                        drawReadings(canvas.nativeCanvas, result, sentence, rendered, fontSizePx, tops)
                    }
                }
            }
            .pointerInput(rendered.text, sentence.index, fragment) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val result = layout ?: return@awaitEachGesture
                    if (result.layoutInput.text.text != rendered.text.text) return@awaitEachGesture
                    if (fragment != null && result.getLineForVerticalPosition(down.position.y) !in fragment.lines) {
                        return@awaitEachGesture
                    }
                    val first = rendered.tokenAt(result, down.position)
                    down.consume()
                    val completed = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        val up = waitForUpOrCancellation()
                        if (up != null && first >= 0) {
                            up.consume()
                            onTap(first, rendered.anchor(result, first..first, origin, fragment?.lines))
                        }
                        true
                    }
                    if (completed != null) return@awaitEachGesture
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    val initial = if (first >= 0) first..first else null
                    draggingRange = initial
                    try {
                        val released = drag(down.id) { change ->
                            change.consume()
                            if (fragment != null && result.getLineForVerticalPosition(change.position.y) !in fragment.lines) {
                                return@drag
                            }
                            val last = rendered.tokenAt(result, change.position)
                            if (first >= 0 && last >= 0) {
                                draggingRange = minOf(first, last)..maxOf(first, last)
                            }
                        }
                        if (released) {
                            val range = draggingRange?.takeIf { it.first != it.last }
                            val anchor = if (initial == null) {
                                val point = origin + down.position
                                Rect(point, point)
                            } else rendered.anchor(result, range ?: initial, origin, fragment?.lines)
                            onHold(range, anchor)
                        }
                    } finally {
                        draggingRange = null
                    }
                }
            },
    )
}

/**
 * 循环模式按钮：关闭 / 单曲循环 / 列表循环，弹出菜单选择。
 * 图标随模式切换，当前项高亮。
 */
@Composable
private fun RepeatModeMenu(
    mode: RepeatMode,
    onSelect: (RepeatMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            backgroundColor = LqColors.surfaceHigh,
            cornerRadius = 17.dp,
            minWidth = 34.dp,
            minHeight = 34.dp,
        ) {
            Icon(
                imageVector = when (mode) {
                    RepeatMode.Off -> LqIcons.RepeatOff
                    RepeatMode.One -> LqIcons.RepeatOne
                    RepeatMode.All -> LqIcons.Repeat
                },
                contentDescription = when (mode) {
                    RepeatMode.Off -> localized("Loop off")
                    RepeatMode.One -> localized("Repeat one")
                    RepeatMode.All -> localized("Repeat all")
                },
                tint = if (mode == RepeatMode.Off) LqColors.muted else LqColors.blue,
                modifier = Modifier.size(17.dp),
            )
        }
        OverlayListPopup(
            show = expanded,
            enableWindowDim = false,
            onDismissRequest = { expanded = false },
        ) {
            ListPopupColumn {
                RepeatModeMenuItem(
                    icon = LqIcons.RepeatOff,
                    label = "Loop off",
                    selected = mode == RepeatMode.Off,
                ) {
                    expanded = false
                    onSelect(RepeatMode.Off)
                }
                RepeatModeMenuItem(
                    icon = LqIcons.RepeatOne,
                    label = "Repeat one",
                    selected = mode == RepeatMode.One,
                ) {
                    expanded = false
                    onSelect(RepeatMode.One)
                }
                RepeatModeMenuItem(
                    icon = LqIcons.Repeat,
                    label = "Repeat all",
                    selected = mode == RepeatMode.All,
                ) {
                    expanded = false
                    onSelect(RepeatMode.All)
                }
            }
        }
    }
}

@Composable
private fun RepeatModeMenuItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = LqSpace.lg, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) LqColors.blue else LqColors.text,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(LqSpace.md))
        Text(
            text = label,
            color = if (selected) LqColors.blue else LqColors.text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(LqIcons.Check, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(15.dp))
        }
    }
}

/** 应用内音量控制：弹出横向滑条，0–100%，与系统媒体音量独立。 */
@Composable
private fun VolumeMenu(
    volume: Float,
    onVolume: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            backgroundColor = LqColors.surfaceHigh,
            cornerRadius = 17.dp,
            minWidth = 34.dp,
            minHeight = 34.dp,
        ) {
            Icon(
                imageVector = LqIcons.Volume,
                contentDescription = localized("Volume"),
                tint = if (volume > 0f) LqColors.text else LqColors.muted,
                modifier = Modifier.size(17.dp),
            )
        }
        OverlayListPopup(
            show = expanded,
            enableWindowDim = false,
            onDismissRequest = { expanded = false },
        ) {
            ListPopupColumn {
                Column(modifier = Modifier.padding(horizontal = LqSpace.lg, vertical = LqSpace.md)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Volume",
                            color = LqColors.text,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${(volume * 100).roundToInt()}%",
                            color = LqColors.muted,
                            fontSize = 12.sp,
                        )
                    }
                    Slider(
                        value = volume,
                        onValueChange = onVolume,
                        valueRange = 0f..1f,
                    )
                }
            }
        }
    }
}

/**
 * 可交互的音频进度条：点击跳转，左右拖动连续 seek。
 * 拖动时显示本地进度，避免被播放器 500ms 一次的 ticker 拉回去。
 */
@Composable
private fun ReaderSeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    touchHeight: Dp = 24.dp,
    label: String = localized("Audio progress"),
) {
    val seek by rememberUpdatedState(onSeek)
    var widthPx by remember { mutableStateOf(1f) }
    var dragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableStateOf(progress) }
    val shown = if (dragging) dragProgress else progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(touchHeight)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                setProgress {
                    seek(it.coerceIn(0f, 1f))
                    true
                }
            }
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    seek((offset.x / widthPx).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragProgress = (offset.x / widthPx).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragProgress = (change.position.x / widthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        dragging = false
                        seek(dragProgress)
                    },
                    onDragCancel = { dragging = false },
                )
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val trackHeight = 3.dp.toPx()
            val centerY = size.height / 2f
            val radius = CornerRadius(trackHeight / 2f)
            drawRoundRect(
                color = LqColors.surfaceHigh,
                topLeft = Offset(0f, centerY - trackHeight / 2f),
                size = Size(size.width, trackHeight),
                cornerRadius = radius,
            )
            val fillWidth = (size.width * shown).coerceIn(0f, size.width)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = LqColors.green,
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(fillWidth.coerceAtLeast(trackHeight), trackHeight),
                    cornerRadius = radius,
                )
            }
            drawCircle(
                color = Color.White,
                radius = (if (dragging) 7.dp else 5.dp).toPx(),
                center = Offset(fillWidth, centerY),
            )
        }
    }
}

@Composable
private fun ReaderMediaBar(
    playing: Boolean,
    loading: Boolean,
    /** 没有音频的课程（本机自定义课程、无音频的 LingQ 课）禁用播放键，避免点了只报错。 */
    audioAvailable: Boolean,
    mode: ReaderMode,
    lingqCount: Int,
    onPlay: () -> Unit,
    onMode: (ReaderMode) -> Unit,
    onCards: () -> Unit,
    onExpand: () -> Unit,
    onAi: () -> Unit,
    backdrop: GraphicsLayer? = null,
    modifier: Modifier = Modifier,
) {
    var modeMenuOpen by remember { mutableStateOf(false) }
    FrostedBarRow(backdrop, modifier) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            MediaBarButton(
                icon = when (mode) {
                    ReaderMode.Page -> LqIcons.Grid
                    ReaderMode.Sentence -> LqIcons.List
                    ReaderMode.Scroll -> LqIcons.Layers
                },
                description = mode.label,
                tint = LqColors.blue,
                onClick = { modeMenuOpen = true },
            )
            OverlayListPopup(
                show = modeMenuOpen,
                enableWindowDim = false,
                onDismissRequest = { modeMenuOpen = false },
            ) {
                ListPopupColumn {
                    ModeMenuItem(LqIcons.Grid, "Page Mode", mode == ReaderMode.Page) {
                        modeMenuOpen = false
                        onMode(ReaderMode.Page)
                    }
                    ModeMenuItem(LqIcons.List, "Sentence Mode", mode == ReaderMode.Sentence) {
                        modeMenuOpen = false
                        onMode(ReaderMode.Sentence)
                    }
                    ModeMenuItem(LqIcons.Layers, "Scroll Mode", mode == ReaderMode.Scroll) {
                        modeMenuOpen = false
                        onMode(ReaderMode.Scroll)
                    }
                }
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            MediaBarButton(
                icon = LqIcons.Cards,
                description = "Review",
                learningCount = lingqCount,
                onClick = onCards,
            )
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            IconButton(
                onClick = onPlay,
                enabled = audioAvailable && !loading,
                modifier = Modifier.size(48.dp).border(
                    width = 1.5.dp,
                    color = Color.White.copy(alpha = if (audioAvailable) 0.45f else 0.14f),
                    shape = CircleShape,
                ),
                backgroundColor = Color.Transparent,
                cornerRadius = 24.dp,
                minWidth = 48.dp,
                minHeight = 48.dp,
            ) {
                if (loading) {
                    val loadingLabel = localized("Loading audio…")
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp).semantics { contentDescription = loadingLabel },
                        color = LqColors.textStrong,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = if (playing) LqIcons.Pause else LqIcons.Play,
                        contentDescription = localized(if (playing) "Pause" else "Play"),
                        tint = if (audioAvailable) LqColors.textStrong else LqColors.faint,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            MediaBarButton(icon = LqIcons.Bot, description = "AI Tutor", onClick = onAi)
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            MediaBarButton(icon = LqIcons.Expand, description = "Fullscreen", onClick = onExpand)
        }
    }
}

@Composable
private fun MediaBarButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = LqColors.textStrong,
    learningCount: Int? = null,
) {
    val badgeFontSize = with(LocalDensity.current) { 10.dp.toSp() }
    val badgeLineHeight = with(LocalDensity.current) { 13.dp.toSp() }
    val label = localized(description)
    val badge = learningCount?.takeIf { it > 0 }
    val spokenLabel = if (learningCount == null) label else {
        "$label. " + localized("$learningCount words being learned")
    }
    Box(
        modifier = Modifier.width(48.dp).height(if (learningCount == null) 48.dp else 64.dp),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.fillMaxSize().semantics { contentDescription = spokenLabel },
            backgroundColor = Color.Transparent,
            cornerRadius = 24.dp,
            minWidth = 48.dp,
            minHeight = 48.dp,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        // 角标放在按钮外层，避免被按钮的圆角裁剪。
        if (badge != null) {
            Text(
                text = if (badge > 99) "99+" else badge.toString(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 2.dp)
                    .clearAndSetSemantics {}
                    .clip(RoundedCornerShape(LqRadius.pill))
                    .background(LqColors.blueSoft)
                    .padding(horizontal = 5.dp),
                color = LqColors.blue,
                fontSize = badgeFontSize,
                lineHeight = badgeLineHeight,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ModeMenuItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = LqSpace.lg, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) LqColors.blue else LqColors.text,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(LqSpace.md))
        Text(
            text = label,
            color = if (selected) LqColors.blue else LqColors.text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(LqIcons.Check, contentDescription = null, tint = LqColors.blue, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun ReaderSettingsSheet(
    furigana: Boolean?,
    onFurigana: (Boolean) -> Unit,
    mode: ReaderMode,
    fontSize: Float,
    lineHeight: Float,
    paragraphSpacing: Float,
    wordSpacing: Float,
    onMode: (ReaderMode) -> Unit,
    onFontSize: (Float) -> Unit,
    onLineHeight: (Float) -> Unit,
    onParagraphSpacing: (Float) -> Unit,
    onWordSpacing: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val language = LocalAppLanguage.current
    LqBottomSheet(title = language.translate("Reading Settings"), onDismiss = onDismiss) {
        if (furigana != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Furigana", modifier = Modifier.weight(1f), color = LqColors.text, fontSize = LqType.body)
                Switch(checked = furigana, onCheckedChange = onFurigana)
            }
            Spacer(Modifier.height(LqSpace.lg))
        }
        Text("Reading mode", color = LqColors.muted, fontSize = 12.sp)
        Spacer(Modifier.height(LqSpace.sm))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
        ) {
            LqChip(
                label = "Page Mode",
                selected = mode == ReaderMode.Page,
                onClick = { onMode(ReaderMode.Page) },
            )
            LqChip(
                label = "Sentence Mode",
                selected = mode == ReaderMode.Sentence,
                onClick = { onMode(ReaderMode.Sentence) },
            )
            LqChip(
                label = "Scroll Mode",
                selected = mode == ReaderMode.Scroll,
                onClick = { onMode(ReaderMode.Scroll) },
            )
        }
        Spacer(Modifier.height(LqSpace.lg))
        StepperLine(
            label = "Font Size",
            value = fontSize.toInt().toString(),
            onMinus = { onFontSize(fontSize - 1f) },
            onPlus = { onFontSize(fontSize + 1f) },
        )
        Spacer(Modifier.height(LqSpace.sm))
        StepperLine(
            label = "Line Spacing",
            value = String.format("%.1fx", lineHeight),
            onMinus = { onLineHeight(lineHeight - 0.1f) },
            onPlus = { onLineHeight(lineHeight + 0.1f) },
        )
        Spacer(Modifier.height(LqSpace.sm))
        StepperLine(
            label = "Paragraph Spacing",
            value = "${paragraphSpacing.toInt()}dp",
            minusLabel = "−",
            plusLabel = "+",
            onMinus = { onParagraphSpacing(paragraphSpacing - 2f) },
            onPlus = { onParagraphSpacing(paragraphSpacing + 2f) },
        )
        Spacer(Modifier.height(LqSpace.sm))
        StepperLine(
            label = "Word Spacing",
            value = String.format("%.1f", wordSpacing),
            minusLabel = "−",
            plusLabel = "+",
            onMinus = { onWordSpacing(wordSpacing - 0.5f) },
            onPlus = { onWordSpacing(wordSpacing + 0.5f) },
        )
        Spacer(Modifier.height(LqSpace.lg))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LqRadius.control))
                .background(LqColors.bgSoft)
                .padding(LqSpace.md),
        ) {
            Text(
                text = "The quick brown fox jumps over the lazy dog.",
                color = LqColors.text,
                fontSize = fontSize.sp,
                lineHeight = (fontSize * lineHeight).sp,
            )
        }
        Spacer(Modifier.height(LqSpace.lg))
        PrimaryButton(label = "Done", onClick = onDismiss)
    }
}

/** 底部面板右上角的关闭键，与设置页的面板保持一致。 */
@Composable
private fun SheetCloseButton(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        backgroundColor = Color.Transparent,
        cornerRadius = 16.dp,
        minWidth = 48.dp,
        minHeight = 48.dp,
    ) {
        Icon(LqIcons.X, contentDescription = localized("Close"), tint = LqColors.muted, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun StepperLine(
    label: String,
    value: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusLabel: String = "A-",
    plusLabel: String = "A+",
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = LqColors.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        StepButton(minusLabel, onMinus)
        Text(
            text = value,
            color = LqColors.muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(54.dp),
        )
        StepButton(plusLabel, onPlus)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        backgroundColor = LqColors.surfaceHigh,
        cornerRadius = 17.dp,
        minWidth = 34.dp,
        minHeight = 34.dp,
    ) {
        Text(label, color = LqColors.text, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

/** 点词时视口与安全区的快照；配置改变由 Activity 接管时，用它识别已经失效的根坐标锚点。 */
private data class ReaderViewport(
    val rootWidth: Int,
    val rootHeight: Int,
    val windowWidth: Int,
    val windowHeight: Int,
    val rootX: Float,
    val rootY: Float,
    val windowX: Float,
    val windowY: Float,
    val safeLeft: Int,
    val safeTop: Int,
    val safeRight: Int,
    val safeBottom: Int,
    val orientation: Int,
    val screenLayout: Int,
    val smallestScreenWidthDp: Int,
    val densityDpi: Int,
    val fontScale: Float,
    val uiMode: Int,
)

/** 一次点词同时记下词身份、命中的 Rect 与视口快照；三者必须成对更新，旧锚点才不会套到新词上。 */
private data class AnchoredWord(
    val selection: WordSelection,
    val anchor: Rect,
    val viewport: ReaderViewport,
)

@Composable
private fun WordPopup(
    anchor: Rect,
    readerOriginInRoot: Offset,
    readerOriginInWindow: Offset,
    popupInsets: PaddingValues,
    token: ReaderToken,
    sentence: ReaderSentence,
    tokenIndex: Int,
    language: String,
    onPhrase: (ContextualPhrase) -> Unit,
    onListen: () -> Unit,
    onPronounce: () -> Unit,
    onExplain: () -> Unit,
    meanings: List<Meaning>,
    meaningsLoading: Boolean,
    machine: WordTranslation?,
    machineLoading: Boolean,
    meaningsCachedAt: Long?,
    target: String?,
    note: String,
    links: List<LinkedWord>,
    onTranslate: (String) -> Unit,
    onEdit: (WordEdit) -> Unit,
    currentLevel: Int?,
    onDismiss: () -> Unit,
    onState: (WordState) -> Unit,
) {
    val source = LinkedWord(language, token.text)
    AnchoredReaderPopup(anchor, readerOriginInRoot, readerOriginInWindow, popupInsets, onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (currentLevel != null) {
                ProficiencyBadge(currentLevel, size = 22.dp)
                Spacer(Modifier.width(8.dp))
            }
            RawText(
                text = token.text,
                modifier = Modifier.weight(1f),
                color = LqColors.textStrong,
                fontSize = 19.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(LqSpace.sm))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
            ) {
                IconButton(
                    onClick = onExplain,
                    backgroundColor = Color.Transparent,
                    cornerRadius = 24.dp,
                    minWidth = 48.dp,
                    minHeight = 48.dp,
                ) {
                    Icon(
                        LqIcons.Bot,
                        contentDescription = localized("AI"),
                        tint = LqColors.blue,
                        modifier = Modifier.size(17.dp),
                    )
                }
                IconButton(
                    onClick = onPronounce,
                    backgroundColor = Color.Transparent,
                    cornerRadius = 24.dp,
                    minWidth = 48.dp,
                    minHeight = 48.dp,
                ) {
                    Icon(
                        LqIcons.Volume,
                        contentDescription = localized("Pronounce"),
                        tint = LqColors.text,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(LqSpace.md))
        token.transliteration?.takeIf { it.isNotBlank() }?.let {
            RawText(it, color = LqColors.muted, fontSize = 12.sp)
            Spacer(Modifier.height(LqSpace.sm))
        }
        val phrase = remember(sentence, language, tokenIndex) { sentence.phraseAt(language, tokenIndex) }
        if (phrase != null) {
            Spacer(Modifier.height(LqSpace.md))
            Text("Phrases in this sentence", color = LqColors.muted, fontSize = LqType.caption)
            Button(
                onClick = { onPhrase(phrase) },
                minHeight = 48.dp,
                cornerRadius = LqRadius.pill,
                insideMargin = PaddingValues(horizontal = LqSpace.md),
                colors = ButtonDefaults.buttonColors(color = LqColors.blueSoft),
            ) {
                Column {
                    RawText(phrase.display, color = LqColors.blue, fontSize = LqType.body)
                    if (phrase.dictionaryForm != phrase.display) {
                        RawText(phrase.dictionaryForm, color = LqColors.muted, fontSize = LqType.caption)
                    }
                }
            }
        }
        Spacer(Modifier.height(LqSpace.sm))
        MeaningList(
            meanings = meanings,
            loading = meaningsLoading,
            inline = if (target == null) token.translation else null,
        )
        Spacer(Modifier.height(LqSpace.md))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
        ) {
            translationTargets.filterNot { it == normalizeLanguage(language) }.forEach { code ->
                val selected = target == code
                LqChip(
                    label = languageBadge(code),
                    selected = selected,
                    onClick = { onTranslate(code) },
                    leading = if (selected) {
                        { Icon(LqIcons.Check, null, tint = LqColors.bg, modifier = Modifier.size(16.dp)) }
                    } else null,
                )
            }
        }
        val lingqFallback = meanings.firstOrNull { it.locale?.substringBefore('-') == target }?.text
        if (target != null) {
            Spacer(Modifier.height(LqSpace.sm))
            Column(
                Modifier.fillMaxWidth().background(LqColors.surface, RoundedCornerShape(LqRadius.card))
                    .padding(LqSpace.md),
            ) {
                val translations = when {
                    machine == null && lingqFallback != null -> listOf("LingQ" to lingqFallback)
                    machine == null -> emptyList()
                    !machine.hasSource -> listOf(localized("Cached translation") to machine.text)
                    machine.youdao == machine.bing -> listOf(localized("Youdao") + " · Bing" to machine.text)
                    else -> listOfNotNull(
                        machine.youdao?.let { localized("Youdao") to it },
                        machine.bing?.let { "Bing" to it },
                    )
                }
                if (translations.isEmpty()) {
                    Text(if (machineLoading) "Looking up…" else "No translation available", color = LqColors.muted)
                }
                translations.forEachIndexed { index, (provider, value) ->
                    if (index > 0) Spacer(Modifier.height(LqSpace.md))
                    RawText("$provider · ${languageBadge(target)}", color = LqColors.blue, fontSize = LqType.caption)
                    Spacer(Modifier.height(LqSpace.xs))
                    RawText(value, color = LqColors.textStrong, fontSize = LqType.body, fontWeight = FontWeight.Medium)
                }
            }
        }
        LinkedWordDetails(note, links)
        Spacer(Modifier.height(LqSpace.md))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            if (target != null) {
                WordAction("Link meaning", LqIcons.Link, Modifier.weight(1f)) {
                    val initial = machine?.youdao ?: machine?.bing ?: machine?.text ?: lingqFallback
                    onEdit(WordEdit(source, target, initial.orEmpty()))
                }
            }
            WordAction(if (note.isBlank()) "Add note" else "Edit note", LqIcons.Edit, Modifier.weight(1f)) {
                onEdit(WordEdit(source, null, note))
            }
        }
        if (meaningsCachedAt != null && meanings.isNotEmpty()) {
            Spacer(Modifier.height(LqSpace.xs))
            Text(
                text = WordMeaningCacheStore.ageLabel(meaningsCachedAt),
                color = LqColors.faint,
                fontSize = 10.sp,
            )
        }
        Spacer(Modifier.height(LqSpace.lg))
        Button(
            onClick = onListen,
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = LqRadius.pill,
            minWidth = 0.dp,
            minHeight = 48.dp,
            colors = ButtonDefaults.buttonColors(
                color = LqColors.surfaceHigh,
                contentColor = LqColors.text,
            ),
            insideMargin = PaddingValues(0.dp),
        ) {
            Icon(
                LqIcons.Play,
                contentDescription = null,
                tint = LqColors.text,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(LqSpace.sm))
            Text("Play from here", color = LqColors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(LqSpace.lg))
        ProficiencyControls(currentLevel) { status ->
            onState(when (status) {
                -1 -> WordState.Ignored
                0 -> WordState.Known
                else -> WordState.Lingq(status)
            })
        }
    }
}

private data class WordEdit(val source: LinkedWord, val target: String?, val initial: String)

@Composable
private fun WordAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier,
        minWidth = 0.dp,
        minHeight = 46.dp,
        cornerRadius = LqRadius.card,
        insideMargin = PaddingValues(horizontal = LqSpace.sm, vertical = LqSpace.sm),
        colors = ButtonDefaults.buttonColors(color = LqColors.blueSoft),
    ) {
        Icon(icon, null, tint = LqColors.blue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(LqSpace.sm))
        Text(label, color = LqColors.blue, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

private val translationTargets = listOf("en", "zh", "es", "ja", "ko", "fr", "de", "it", "pt", "ru")

@Composable
private fun WordEditor(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    allowEmpty: Boolean = true,
) {
    var draft by rememberSaveable { mutableStateOf(initial) }
    LqBottomSheet(title = title, onDismiss = onDismiss) {
        TextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            label = localized(if (allowEmpty) "Word note" else "Meaning"),
            singleLine = !allowEmpty,
        )
        Spacer(Modifier.height(LqSpace.md))
        PrimaryButton(label = "Save", enabled = allowEmpty || draft.isNotBlank(), onClick = { onSave(draft) })
    }
}

@Composable
private fun AnchoredReaderPopup(
    anchor: Rect,
    readerOriginInRoot: Offset,
    readerOriginInWindow: Offset,
    popupInsets: PaddingValues,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    // 浮层挂在阅读器自己的全屏根 Box 内：返回键由这里拦下，外点关闭由透明点击层处理。
    BackHandler(onBack = onDismiss)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val windowSize = LocalWindowInfo.current.containerSize
    val windowWidthPx = windowSize.width.toFloat()
    val windowHeightPx = windowSize.height.toFloat()
    val shape = RoundedCornerShape(LqRadius.card)
    // onToken 给的是 positionInRoot() 坐标；先换到阅读器根 Box 的本地坐标，再与窗口安全区比较。
    val localAnchor = Rect(
        left = anchor.left - readerOriginInRoot.x,
        top = anchor.top - readerOriginInRoot.y,
        right = anchor.right - readerOriginInRoot.x,
        bottom = anchor.bottom - readerOriginInRoot.y,
    )
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val containerWidthPx = constraints.maxWidth.toFloat()
        val containerHeightPx = constraints.maxHeight.toFloat()
        val horizontalMarginPx = with(density) { 12.dp.toPx() }
        val verticalMarginPx = with(density) { 10.dp.toPx() }
        val gapPx = with(density) { 10.dp.toPx() }
        val maxCardHeightPx = with(density) { 460.dp.toPx() }
        // safeDrawing 四边都基于窗口坐标，根 Box 若不在窗口原点也要先平移，再夹进本地容器。
        val safeLeftInWindowPx = WindowInsets.safeDrawing.getLeft(density, layoutDirection).toFloat()
        val safeRightInWindowPx = WindowInsets.safeDrawing.getRight(density, layoutDirection).toFloat()
        val safeTopInWindowPx = WindowInsets.safeDrawing.getTop(density).toFloat()
        val safeBottomInWindowPx = maxOf(
            WindowInsets.safeDrawing.getBottom(density).toFloat(),
            // 与现有底部面板一致：手势导航可能上报 0 内边距，仍保留 30dp 底部安全留白。
            with(density) { LqSpace.xxxl.toPx() },
        )
        val safeLeftPx = (safeLeftInWindowPx - readerOriginInWindow.x)
            .coerceIn(0f, containerWidthPx)
        val safeRightPx = (windowWidthPx - safeRightInWindowPx - readerOriginInWindow.x)
            .coerceIn(0f, containerWidthPx)
        val safeTopPx = (safeTopInWindowPx - readerOriginInWindow.y)
            .coerceIn(0f, containerHeightPx)
        val safeBottomPx = (windowHeightPx - safeBottomInWindowPx - readerOriginInWindow.y)
            .coerceIn(0f, containerHeightPx)
        val leftLimitPx = safeLeftPx + horizontalMarginPx
        val rightLimitPx = safeRightPx - horizontalMarginPx
        // 标题和进度条占用的高度来自页面实际布局，底部也要避开播放和翻页控件。
        val topLimitPx = maxOf(safeTopPx, with(density) { popupInsets.calculateTopPadding().toPx() }) + verticalMarginPx
        val bottomLimitPx = minOf(
            safeBottomPx,
            containerHeightPx - with(density) { popupInsets.calculateBottomPadding().toPx() },
        ) - verticalMarginPx
        if (bottomLimitPx <= topLimitPx) return@BoxWithConstraints
        val aboveEdge = (localAnchor.top - gapPx).coerceIn(topLimitPx, bottomLimitPx)
        val belowEdge = (localAnchor.bottom + gapPx).coerceIn(topLimitPx, bottomLimitPx)
        val aboveSpacePx = aboveEdge - topLimitPx
        val belowSpacePx = bottomLimitPx - belowEdge

        // 只由锚点和可用空间选边；异步释义变长时固定靠词的一侧，不再跨过正文跳位。
        val placeAbove = aboveSpacePx >= belowSpacePx
        val available = maxOf(aboveSpacePx, belowSpacePx)
        val fallback = available < with(density) { 96.dp.toPx() }
        val maxHeightPx = minOf(maxCardHeightPx, if (fallback) bottomLimitPx - topLimitPx else available)
            .coerceAtLeast(0f)

        // 水平方向以词中心为目标，并夹在左右安全区各内缩 12dp 的范围内；最宽 380dp，窄屏随可用宽度收缩。
        val maxCardWidthPx = with(density) { 380.dp.toPx() }
        val availableWidthPx = (rightLimitPx - leftLimitPx).coerceAtLeast(0f)
        val cardWidthPx = minOf(
            maxCardWidthPx,
            availableWidthPx,
        )
        val maxLeftPx = (rightLimitPx - cardWidthPx).coerceAtLeast(leftLimitPx)
        val tokenCenterX = (localAnchor.left + localAnchor.right) / 2f
        val cardLeftPx = (tokenCenterX - cardWidthPx / 2f).coerceIn(leftLimitPx, maxLeftPx)
        val cardTopPx = when {
            fallback -> topLimitPx
            placeAbove -> aboveEdge - maxHeightPx
            else -> belowEdge
        }
        val cardWidthDp = with(density) { cardWidthPx.toDp() }
        val maxHeightDp = with(density) { maxHeightPx.toDp() }

        // 浮层是模态的：父级 Box 不挂手势；透明 dismiss 层和卡片是同级兄弟，前者在下、后者在上。
        // 命中测试只会落到最上层可交互子树：卡片内由滚动/按钮处理，外点才会命中底层 dismiss 层。
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        detectTapGestures { currentOnDismiss() }
                    },
            )
            Column(
                modifier = Modifier
                    .offset { IntOffset(cardLeftPx.roundToInt(), cardTopPx.roundToInt()) }
                    .width(cardWidthDp)
                    .height(maxHeightDp)
                    .clipToBounds()
                    .wrapContentHeight(if (placeAbove) Alignment.Bottom else Alignment.Top)
                    .shadow(
                        elevation = 16.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.28f),
                        spotColor = Color.Black.copy(alpha = 0.36f),
                    )
                    .clip(shape)
                    .background(LqColors.bgSoft)
                    .border(1.dp, LqColors.border, shape),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = LqSpace.lg, vertical = LqSpace.lg),
                ) {
                    content()
                }
            }
        }
    }
}


/** 单词弹窗与词库共用熟练度标记，第四档只保留数字和轮廓。 */
@Composable
internal fun ProficiencyBadge(level: Int, size: androidx.compose.ui.unit.Dp) {
    val fill = WordChipYellows.getOrNull(level - 1) ?: Color.Transparent
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(fill)
            .border(1.dp, WordGold, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(level.toString(), color = WordGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MeaningList(meanings: List<Meaning>, loading: Boolean, inline: String?) {
    val extra = inline?.takeIf { it.isNotBlank() }?.let { Meaning(it, null) }
    // 有最后一行译文时给它留一个位置，避免被 4 条上限挤掉。
    val room = if (extra != null) 3 else 4
    val entries = buildList {
        addAll(meanings.take(room))
        if (extra != null && none { it.text == extra.text }) add(extra)
    }.take(4)
    var expanded by remember { mutableStateOf(false) }
    when {
        loading && entries.isEmpty() -> MeaningBox(localized("Looking up…"))
        entries.isEmpty() -> Unit
        else -> Column(verticalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            val canExpand = entries.size > 1
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(LqRadius.control))
                    .clickable(enabled = canExpand) { expanded = !expanded }
                    .padding(vertical = LqSpace.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RawText("LingQ", color = LqColors.blue, fontSize = LqType.caption, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                if (canExpand) {
                    val action = if (expanded) localized("Collapse") else localized("Show all meanings")
                    RawText("$action (${entries.size})", color = LqColors.muted, fontSize = LqType.caption)
                    Spacer(Modifier.width(LqSpace.xs))
                    Icon(
                        if (expanded) LqIcons.ChevronUp else LqIcons.ChevronDown,
                        contentDescription = null,
                        tint = LqColors.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            val visible = if (expanded) entries else entries.take(1)
            visible.forEach { meaning ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(LqRadius.control))
                        .background(LqColors.surfaceHigh)
                        .padding(horizontal = LqSpace.md, vertical = LqSpace.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    meaning.locale?.takeIf { it.isNotBlank() }?.let { locale ->
                        Text(
                            text = languageBadge(locale.substringBefore("-").lowercase()),
                            color = LqColors.faint,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(LqSpace.sm))
                    }
                    RawText(meaning.text, modifier = Modifier.weight(1f), color = LqColors.text, fontSize = 14.sp, lineHeight = 19.sp)
                }
            }
        }
    }
}

@Composable
private fun MeaningBox(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LqRadius.control))
            .background(LqColors.surfaceHigh)
            .padding(LqSpace.md),
    ) {
        RawText(text, color = LqColors.faint, fontSize = 14.sp)
    }
}

/**
 * LingQ 7 的等级圆钮：1/2/3 档的圆底就是正文色块的黄阶，
 * 4 档没有圆底（正文里它本来就不填色），选中用金色圆框标出。
 */
@Composable
internal fun ProficiencyControls(
    currentLevel: Int?,
    allowIgnore: Boolean = true,
    onStatus: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (allowIgnore) StatusIcon(LqIcons.EyeOff, LqColors.muted, "Ignore") { onStatus(-1) }
        Spacer(Modifier.weight(1f))
        (1..4).forEachIndexed { index, level ->
            if (index > 0) Spacer(Modifier.width(LqSpace.xs))
            StatusCircle(level, selected = currentLevel == level) {
                onStatus(level)
            }
        }
        Spacer(Modifier.weight(1f))
        StatusIcon(LqIcons.Check, LqColors.green, "Done") { onStatus(0) }
    }
}

@Composable
private fun StatusCircle(level: Int, selected: Boolean, onClick: () -> Unit) {
    val fill = WordChipYellows.getOrNull(level - 1) ?: Color.Transparent
    Button(
        onClick = onClick,
        modifier = Modifier
            .size(38.dp)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) WordGold else Color.Transparent,
                shape = CircleShape,
            ),
        cornerRadius = 19.dp,
        minWidth = 38.dp,
        minHeight = 38.dp,
        colors = ButtonDefaults.buttonColors(
            color = fill,
            disabledColor = fill,
            contentColor = WordGold,
            disabledContentColor = WordGold,
        ),
        insideMargin = PaddingValues(0.dp),
    ) {
        Text(
            text = level.toString(),
            color = WordGold,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun StatusIcon(
    icon: ImageVector,
    tint: Color,
    description: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        backgroundColor = LqColors.surfaceHigh,
        cornerRadius = 19.dp,
        minWidth = 38.dp,
        minHeight = 38.dp,
    ) {
        Icon(icon, contentDescription = localized(description), tint = tint, modifier = Modifier.size(18.dp))
    }
}

/** 长按句子后的底部面板：原文 + 整句译文。 */
@Composable
private fun TranslationContent(
    sheet: SentenceSheet,
    onDismiss: () -> Unit,
    onPitch: () -> Unit,
    onListen: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (sheet.tokens == null) "Sentence" else "Phrase",
            modifier = Modifier.weight(1f),
            fontSize = LqType.title,
            color = LqColors.textStrong,
            fontWeight = FontWeight.SemiBold,
        )
        SheetCloseButton(onDismiss)
    }
    RawText(sheet.original, color = LqColors.muted, fontSize = 14.sp, lineHeight = 21.sp)
    Spacer(Modifier.height(LqSpace.md))
    when {
        sheet.disabled -> Text("Translation is off", color = LqColors.faint, fontSize = 15.sp)
        sheet.tooLong -> Text("Text is too long to translate", color = LqColors.faint, fontSize = 15.sp)
        sheet.loading -> Text("Translating…", color = LqColors.faint, fontSize = 15.sp)
        sheet.translation.isNullOrBlank() -> Text("No translation available", color = LqColors.faint, fontSize = 15.sp)
        else -> RawText(sheet.translation, color = LqColors.text, fontSize = 17.sp, lineHeight = 25.sp)
    }
    if (sheet.japanese) {
        val context = LocalContext.current
        val browserError = localized("No browser available. The sentence was copied.")
        Spacer(Modifier.height(LqSpace.lg))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(LqSpace.sm)) {
            WordAction(sheet.audioStatus ?: "Listen", LqIcons.Volume, Modifier.weight(1f), onListen)
            WordAction("Pitch accent", LqIcons.Bot, Modifier.weight(1f), onPitch)
        }
        Spacer(Modifier.height(LqSpace.sm))
        when {
            sheet.pitchLoading -> Text("Looking up…", color = LqColors.muted)
            sheet.pitchError != null -> Text(sheet.pitchError, color = LqColors.text, fontSize = LqType.body)
            sheet.pitch != null -> {
                Text("AI pitch estimate", color = LqColors.blue, fontSize = LqType.caption)
                RawText(sheet.pitch, color = LqColors.text, fontSize = LqType.body)
            }
        }
        SecondaryButton(
            label = "Copy and open OJAD",
            modifier = Modifier.fillMaxWidth(),
            icon = LqIcons.Globe,
            onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Japanese", sheet.original))
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://gavo.t.u-tokyo.ac.jp/ojad/eng/phrasing/index"))
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, browserError, Toast.LENGTH_LONG).show()
                }
            },
        )
    }
}

// 读音使用原文偏移，映射到含词距的显示文本，保持点击范围和查询原文不变。
private fun drawReadings(
    canvas: android.graphics.Canvas,
    layout: TextLayoutResult,
    sentence: ReaderSentence,
    rendered: RenderedSentence,
    fontSize: Float,
    tops: Map<Int, Float>,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = LqColors.text.toArgb()
        textAlign = Paint.Align.CENTER
    }
    fun offset(index: Int): Int {
        val token = sentence.tokens.indexOfLast { it.start <= index }
        if (token < 0) return index
        val range = rendered.tokenRanges[token]
        return if (range.isEmpty()) index else range.first + index - sentence.tokens[token].start
    }
    for (reading in sentence.readings) {
        val first = offset(reading.start)
        val last = offset(reading.end - 1)
        if (first < 0 || last < first || last >= layout.layoutInput.text.length) continue
        val startLine = layout.getLineForOffset(first)
        val endLine = layout.getLineForOffset(last)
        for (line in startLine..endLine) {
            val start = maxOf(first, layout.getLineStart(line))
            val end = minOf(last + 1, layout.getLineEnd(line))
            if (start >= end) continue
            val left = layout.getBoundingBox(start).left
            val right = layout.getBoundingBox(end - 1).right
            val from = (start - first) * reading.kana.length / (last - first + 1)
            val to = (end - first) * reading.kana.length / (last - first + 1)
            val kana = reading.kana.substring(from, to)
            if (kana.isEmpty() || right <= left) continue
            paint.textSize = fontSize * 0.46f
            paint.textScaleX = 1f
            paint.textScaleX = minOf(1f, (right - left) / paint.measureText(kana))
            val top = tops[line] ?: continue
            val baseline = top - fontSize * 0.1f
            canvas.drawText(kana, (left + right) / 2, baseline, paint)
        }
    }
}
