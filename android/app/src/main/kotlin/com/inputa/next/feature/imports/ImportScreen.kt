package com.inputa.next.feature.imports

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
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.inputa.next.core.design.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.RawText
import com.inputa.next.core.design.SecondaryButton
import com.inputa.next.core.design.translate
import com.inputa.next.feature.settings.SheetToggle

/** 导入课程：URL、纯文本或本地文件，走 LingQ 自己的 lessons/import/。 */
@Composable
fun ImportScreen(
    onBack: () -> Unit,
    onImported: (LessonSummary) -> Unit,
    modifier: Modifier = Modifier,
    onOpenAiSettings: () -> Unit = {},
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importFromFile)
    }

    LaunchedEffect(state.imported) {
        state.imported?.let {
            onImported(it)
            viewModel.consumeImported()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopTtsPlayback() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LqColors.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LqSpace.xl, vertical = LqSpace.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(LqColors.surface)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(LqIcons.ArrowLeft, contentDescription = "Back", tint = LqColors.text, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(LqSpace.md))
            Text("Import Lesson", color = LqColors.textStrong, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        Column(modifier = Modifier.padding(horizontal = LqSpace.xl)) {
            Text(
                text = "Paste a URL or text, or import a file (PDF, EPUB, DOCX, TXT, HTML). LingQ splits and stores the lesson on your account.",
                color = LqColors.muted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(LqSpace.xl))

            ImportLabel("Title")
            ImportField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                placeholder = "Lesson title",
            )
            Spacer(Modifier.height(LqSpace.lg))

            ImportLabel("Source URL (optional)")
            ImportField(
                value = state.url,
                onValueChange = viewModel::setUrl,
                placeholder = "https://example.com/article",
            )
            Spacer(Modifier.height(LqSpace.lg))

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
                onClick = { filePicker.launch(ImportFileMimeTypes) },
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
                label = "Read-aloud preview (MiMo TTS)",
                description = "Turn the text into speech and listen before importing.",
                checked = state.ttsEnabled,
                onToggle = { viewModel.setTtsEnabled(!state.ttsEnabled) },
            )
            if (state.ttsEnabled) {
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

            state.error?.let {
                Spacer(Modifier.height(LqSpace.md))
                Text(it, color = LqColors.red, fontSize = 12.sp)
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
                onClick = viewModel::submit,
                loading = state.loading,
                enabled = !state.loading && !state.aiLoading && !state.ttsLoading && !state.fileReading,
            )
            Spacer(Modifier.height(LqSpace.xxxl))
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
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(LqRadius.control))
            .background(LqColors.surface)
            .border(1.dp, LqColors.border, RoundedCornerShape(LqRadius.control))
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
