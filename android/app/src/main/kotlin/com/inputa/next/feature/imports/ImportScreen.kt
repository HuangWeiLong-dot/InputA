package com.inputa.next.feature.imports

import com.inputa.next.core.design.headerOffset
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import com.inputa.next.core.design.localized
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.data.LessonSummary
import com.inputa.next.core.data.lessonLevelLabel
import com.inputa.next.core.design.LocalAppLanguage
import com.inputa.next.core.design.LqChip
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSectionHeader
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.SecondaryButton
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.translate
import com.inputa.next.feature.settings.SheetToggle

/**
 * 导入课程：URL、纯文本或本地文件，走 LingQ 自己的 lessons/import/。
 *
 * 成功的处理分两条：拿到可用课程就展示结果态，点「在课程页查看」落到 Lessons → Imported；
 * LingQ 还没索引完（没返回 id）也只算「等待索引」，不报错。
 */
@Composable
fun ImportScreen(
    onImported: (LessonSummary) -> Unit,
    modifier: Modifier = Modifier,
    onImportRecorded: (LessonSummary) -> Unit = {},
    onViewImported: () -> Unit = {},
    onOpenAiSettings: () -> Unit = {},
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importFromFile)
    }

    // 一拿到课程就记入导入历史：用户直接返回也能在课程页的 Imported 区找到它。
    LaunchedEffect(state.imported?.id) {
        state.imported?.let(onImportRecorded)
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopTtsPlayback() }
    }

    val scrollState = rememberScrollState()
    PageScaffold(
        scrollOffset = scrollState.headerOffset(),
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        topBar = {
            PageHeader(
                title = localized("Import Lesson"),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = LqSpace.xl)
                .padding(bottom = LqSpace.xxxl),
        ) {
            val imported = state.imported
            when {
                imported != null -> ImportSuccess(
                    lesson = imported,
                    onViewImported = onViewImported,
                    onOpenLesson = { onImported(imported) },
                    onDelete = viewModel::deleteLocalImport,
                    onAnother = viewModel::importAnother,
                )

                state.pendingIndexing -> ImportPending(
                    onViewImported = onViewImported,
                    onAnother = viewModel::importAnother,
                )

                else -> ImportForm(
                    state = state,
                    viewModel = viewModel,
                    onPickFile = { filePicker.launch(ImportFileMimeTypes) },
                    onOpenAiSettings = onOpenAiSettings,
                )
            }
        }
    }
}

/** 结果态：课程已经进资料库，主操作落到 Imported 列表，次操作直接打开课程。 */
@Composable
private fun ImportSuccess(
    lesson: LessonSummary,
    onViewImported: () -> Unit,
    onOpenLesson: () -> Unit,
    onDelete: () -> Unit,
    onAnother: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LqSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(LqColors.greenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LqIcons.Check, contentDescription = null, tint = LqColors.green, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(LqSpace.lg))
        Text("Lesson imported", color = LqColors.textStrong, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(LqSpace.sm))
        RawText(
            text = lesson.title,
            color = LqColors.text,
            fontSize = 15.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(LqSpace.md))
        Text(
            text = if (lesson.id < 0) "Saved on this device under Lessons → Custom lessons."
                else "It now appears under Lessons → Imported.",
            color = LqColors.muted,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
    Spacer(Modifier.height(LqSpace.xl))
    PrimaryButton(label = "View in Lessons", onClick = onViewImported)
    Spacer(Modifier.height(LqSpace.sm))
    SecondaryButton(
        label = "Open lesson now",
        onClick = onOpenLesson,
        icon = LqIcons.Play,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(LqSpace.sm))
    SecondaryButton(
        label = "Import another lesson",
        onClick = onAnother,
        icon = LqIcons.Plus,
        modifier = Modifier.fillMaxWidth(),
    )
    if (lesson.id < 0) {
        var confirm by androidx.compose.runtime.saveable.rememberSaveable(lesson.id) {
            androidx.compose.runtime.mutableStateOf(false)
        }
        Spacer(Modifier.height(LqSpace.sm))
        SecondaryButton(
            label = "Delete",
            onClick = { confirm = true },
            icon = LqIcons.Trash,
            modifier = Modifier.fillMaxWidth(),
        )
        if (confirm) {
            com.inputa.next.feature.lessons.DeleteLessonDialog(
                title = lesson.title,
                onDismiss = { confirm = false },
                onDelete = {
                    confirm = false
                    onDelete()
                },
            )
        }
    }
}

/** LingQ 收下了导入但还没返回课程：给出等待索引的说明，而不是红色错误。 */
@Composable
private fun ImportPending(onViewImported: () -> Unit, onAnother: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = LqSpace.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(LqColors.yellowSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(LqIcons.Clock, contentDescription = null, tint = LqColors.yellow, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(LqSpace.lg))
        Text(
            text = "LingQ is still building this lesson",
            color = LqColors.textStrong,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(LqSpace.sm))
        Text(
            text = "It will appear under Lessons → Imported once LingQ finishes. You don't need to import it again.",
            color = LqColors.muted,
            fontSize = 13.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
    Spacer(Modifier.height(LqSpace.xl))
    PrimaryButton(label = "Back to Lessons", onClick = onViewImported)
    Spacer(Modifier.height(LqSpace.sm))
    SecondaryButton(
        label = "Import another lesson",
        onClick = onAnother,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ImportForm(
    state: ImportViewModel.State,
    viewModel: ImportViewModel,
    onPickFile: () -> Unit,
    onOpenAiSettings: () -> Unit,
) {
    Text(
        text = if (viewModel.isGuest) "Paste text or import a file. Your lesson is saved and split into words on this device."
            else "Paste a URL or text, or import a file (PDF, EPUB, DOCX, TXT, HTML). LingQ splits and stores the lesson on your account.",
        color = LqColors.muted,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        modifier = Modifier.padding(top = LqSpace.md),
    )
    Spacer(Modifier.height(LqSpace.xl))

    ImportLabel("Title")
    ImportField(
        value = state.title,
        onValueChange = viewModel::setTitle,
        placeholder = "Lesson title",
    )
    Spacer(Modifier.height(LqSpace.lg))

    if (!viewModel.isGuest) {
        ImportLabel("Source URL (optional)")
        ImportField(
            value = state.url,
            onValueChange = viewModel::setUrl,
            placeholder = "https://example.com/article",
            isError = state.urlError != null,
        )
        state.urlError?.let {
            Spacer(Modifier.height(LqSpace.sm))
            Text(it, color = LqColors.red, fontSize = 12.sp)
        }
        Spacer(Modifier.height(LqSpace.lg))

    }
    ImportLabel("Text")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 170.dp)
            .clip(RoundedCornerShape(LqRadius.control))
            .background(LqColors.surface)
            .border(1.dp, LqColors.border, RoundedCornerShape(LqRadius.control))
            .padding(LqSpace.md),
    ) {
        BasicTextField(
            value = state.text,
            onValueChange = viewModel::setText,
            textStyle = TextStyle(color = LqColors.text, fontSize = 14.sp, lineHeight = 21.sp),
            cursorBrush = SolidColor(LqColors.blue),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (state.text.isEmpty()) {
                    Text(
                        "Paste the article or any text you want to read…",
                        color = LqColors.faint,
                        fontSize = 14.sp,
                    )
                }
                inner()
            },
        )
    }
    Spacer(Modifier.height(LqSpace.lg))

    if (state.fileLoaded) {
        FileLoadedChip(
            name = state.fileName.orEmpty(),
            characters = state.fileText?.length ?: 0,
            onClear = viewModel::clearFile,
        )
        Spacer(Modifier.height(LqSpace.lg))
    }

    SecondaryButton(
        label = "Import from file",
        onClick = onPickFile,
        icon = LqIcons.FileText,
        enabled = state.idle,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.fileReading) {
        Spacer(Modifier.height(LqSpace.sm))
        Text(
            "Reading file…",
            color = LqColors.blue,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(LqSpace.sm))
        if (state.fileProgress < 0f) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = LqColors.blue,
                trackColor = LqColors.surfaceHigh,
            )
        } else {
            LinearProgressIndicator(
                progress = { state.fileProgress },
                modifier = Modifier.fillMaxWidth(),
                color = LqColors.blue,
                trackColor = LqColors.surfaceHigh,
            )
        }
        Spacer(Modifier.height(LqSpace.sm))
        SecondaryButton(
            label = "Cancel file read",
            onClick = viewModel::cancelFileRead,
            icon = LqIcons.X,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Spacer(Modifier.height(LqSpace.lg))

    if (state.aiLoading) {
        Text(
            "Cleaning with AI…",
            color = LqColors.blue,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(LqSpace.sm))
    } else if (state.aiProcessed) {
        Text(
            "AI cleaned the text. Review it, then import.",
            color = LqColors.blue,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(LqSpace.sm))
    }
    SecondaryButton(
        label = if (state.aiLoading) {
            "Cancel AI processing"
        } else {
            "Clean text with AI"
        },
        onClick = viewModel::toggleAi,
        icon = LqIcons.Bot,
        enabled = !state.loading && !state.ttsLoading && !state.fileReading,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(LqSpace.lg))

    SheetToggle(
        label = "Read-aloud preview",
        description = "Turn the text into speech and listen before importing. Pick the engine in Settings → Speech synthesis.",
        checked = state.ttsEnabled,
        onToggle = { viewModel.setTtsEnabled(!state.ttsEnabled) },
    )
    if (state.ttsEnabled) {
        Spacer(Modifier.height(LqSpace.sm))
        Text(
            text = "Engine: ${state.speechEngine.label()}",
            color = LqColors.muted,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(LqSpace.sm))
        when {
            state.ttsLoading -> Text(
                "Generating audio…",
                color = LqColors.blue,
                fontSize = 12.sp,
            )

            state.ttsReady -> Text(
                "Preview ready. Play it before importing.",
                color = LqColors.blue,
                fontSize = 12.sp,
            )
        }
        if (state.ttsLoading || state.ttsReady) {
            Spacer(Modifier.height(LqSpace.sm))
        }
        SecondaryButton(
            label = if (state.ttsLoading) {
                "Cancel audio generation"
            } else {
                "Generate preview audio"
            },
            onClick = viewModel::toggleTts,
            icon = LqIcons.Sparkles,
            enabled = !state.loading && !state.aiLoading && !state.fileReading,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.ttsReady && !state.ttsLoading) {
            Spacer(Modifier.height(LqSpace.sm))
            val previewActive = state.ttsPlaying || state.ttsPreparing
            SecondaryButton(
                label = if (previewActive) "Stop preview" else "Play preview",
                onClick = {
                    if (previewActive) {
                        viewModel.stopTtsPlayback()
                    } else {
                        viewModel.toggleTtsPlayback()
                    }
                },
                icon = if (previewActive) LqIcons.Pause else LqIcons.Play,
                enabled = !state.ttsLoading,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    Spacer(Modifier.height(LqSpace.lg))

    if (!viewModel.isGuest) {
        ImportLabel("Collection (optional)")
        ImportField(
            value = state.collection,
            onValueChange = viewModel::setCollection,
            placeholder = "Collection title",
        )
        Spacer(Modifier.height(LqSpace.lg))

        ImportLabel("Level")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(LqSpace.sm),
            contentPadding = PaddingValues(vertical = LqSpace.xs),
        ) {
            items((1..6).toList()) { level ->
                LqChip(
                    label = lessonLevelLabel(level),
                    selected = state.level == level,
                    onClick = { viewModel.setLevel(level) },
                )
            }
        }

    }
    // 提交前把要发出去的东西摆出来：标题、字数、内容来源。
    val hasContent = state.title.isNotBlank() || state.effectiveText.isNotBlank() || state.url.isNotBlank()
    if (hasContent) {
        Spacer(Modifier.height(LqSpace.lg))
        LqSectionHeader(title = if (viewModel.isGuest) "Lesson preview" else "What will be sent")
        Spacer(Modifier.height(LqSpace.sm))
        ImportSummary(
            title = state.title,
            characters = state.characters,
            source = when {
                state.fileLoaded -> state.fileName.orEmpty()
                state.text.isNotBlank() && state.url.isNotBlank() -> "Pasted text and URL"
                state.text.isNotBlank() -> "Pasted text"
                else -> "URL"
            },
            sourceIsRaw = state.fileLoaded,
        )
    }

    state.duplicateTitle?.let { previous ->
        Spacer(Modifier.height(LqSpace.md))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LqRadius.control))
                .background(LqColors.yellowSoft)
                .padding(LqSpace.md),
        ) {
            Text("Already imported", color = LqColors.yellow, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(LqSpace.xs))
            RawText(
                text = previous,
                color = LqColors.text,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(LqSpace.xs))
            Text(
                "You already imported this text. Importing again creates a second copy in your library.",
                color = LqColors.muted,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
        Spacer(Modifier.height(LqSpace.sm))
        SecondaryButton(
            label = "Import anyway",
            onClick = { viewModel.submit(force = true) },
            icon = LqIcons.Plus,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    state.error?.let {
        Spacer(Modifier.height(LqSpace.md))
        Text(it, color = LqColors.red, fontSize = 12.sp)
        state.errorDetail?.let { detail ->
            Spacer(Modifier.height(LqSpace.xs))
            RawText(detail, color = LqColors.faint, fontSize = 11.sp)
        }
        // #37：AI 未配置时不再让用户自己找设置，直接深链到唯一的 AI 入口。
        if (it == "AI is not configured") {
            Spacer(Modifier.height(LqSpace.sm))
            SecondaryButton(
                label = "Open AI settings",
                onClick = onOpenAiSettings,
                icon = LqIcons.Bot,
            )
        }
    }

    Spacer(Modifier.height(LqSpace.xl))
    PrimaryButton(
        label = if (state.loading) "Importing…" else "Import Lesson",
        onClick = { viewModel.submit() },
        loading = state.loading,
        enabled = !state.loading && !state.aiLoading && !state.ttsLoading && !state.fileReading,
    )
    if (state.loading) {
        Spacer(Modifier.height(LqSpace.sm))
        SecondaryButton(
            label = "Cancel import",
            onClick = viewModel::cancelImport,
            icon = LqIcons.X,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Spacer(Modifier.height(LqSpace.xl))
}

/** 提交摘要：标题 / 字数 / 来源（粘贴、链接或文件名）。 */
@Composable
private fun ImportSummary(title: String, characters: Int, source: String, sourceIsRaw: Boolean) {
    val shape = RoundedCornerShape(LqRadius.control)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LqColors.surface)
            .border(1.dp, LqColors.border, shape)
            .padding(horizontal = LqSpace.md, vertical = LqSpace.sm),
    ) {
        SummaryLine(label = "Title", value = title.ifBlank { "—" }, raw = true)
        if (characters > 0) {
            SummaryLine(
                label = "Characters",
                value = "%,d".format(characters),
                raw = true,
            )
        }
        SummaryLine(label = "Source", value = source, raw = sourceIsRaw)
    }
}

@Composable
private fun SummaryLine(label: String, value: String, raw: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = LqColors.muted, fontSize = 12.sp)
        Spacer(Modifier.width(LqSpace.md))
        if (raw) {
            RawText(
                text = value,
                color = LqColors.text,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        } else {
            Text(
                text = value,
                color = LqColors.text,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }
    }
}

/** 个别文件管理器会把 epub/md 报成 octet-stream，一并放行，最终由扩展名再过滤。 */
private val ImportFileMimeTypes = arrayOf(
    "application/pdf",
    "application/epub+zip",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "text/plain",
    "text/markdown",
    "text/html",
    "application/zip",
    "application/octet-stream",
)

/** 已导入文件的凭据条：只展示文件名与字数，正文留在 fileText、不进粘贴区。 */
@Composable
private fun FileLoadedChip(name: String, characters: Int, onClear: () -> Unit) {
    val shape = RoundedCornerShape(LqRadius.control)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LqColors.surface)
            .border(1.dp, LqColors.border, shape)
            .padding(horizontal = LqSpace.md, vertical = LqSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            LqIcons.FileText,
            contentDescription = null,
            tint = LqColors.blue,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(LqSpace.sm))
        RawText(
            text = name,
            color = LqColors.text,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(LqSpace.sm))
        Text(
            text = "%,d %s".format(characters, LocalAppLanguage.current.translate("characters")),
            color = LqColors.faint,
            fontSize = 12.sp,
        )
        Spacer(Modifier.width(LqSpace.sm))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(LqColors.surfaceHigh)
                .clickable(onClick = onClear),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                LqIcons.X,
                contentDescription = LocalAppLanguage.current.translate("Clear"),
                tint = LqColors.muted,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}

@Composable
private fun ImportLabel(text: String) {
    Text(
        text = text,
        color = LqColors.muted,
        fontSize = 12.sp,
        modifier = Modifier.padding(bottom = LqSpace.sm),
    )
}

@Composable
private fun ImportField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean = false,
) {
    val borderColor = if (isError) LqColors.red else LqColors.border
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(LqRadius.control))
            .background(LqColors.surface)
            .border(1.dp, borderColor, RoundedCornerShape(LqRadius.control))
            .padding(horizontal = LqSpace.md),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = LqColors.text, fontSize = 14.sp),
            cursorBrush = SolidColor(LqColors.blue),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, color = LqColors.faint, fontSize = 14.sp)
                }
                inner()
            },
        )
    }
}
