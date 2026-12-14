package com.inputa.next.feature.lessons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.SecondaryButton
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 自定义课程编辑器：本机新建 / 编辑 / 删除，保存后返回课程页。 */
@Composable
fun LessonEditorScreen(
    lessonId: Int?,
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LessonEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(lessonId) { viewModel.open(lessonId) }
    LaunchedEffect(state.done) {
        if (state.done) onDone()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SmallTopAppBar(
                title = localized(if (state.lessonId == null) "New lesson" else "Edit lesson"),
                color = LqColors.bg,
                titleColor = LqColors.textStrong,
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        backgroundColor = Color.Transparent,
                        cornerRadius = 20.dp,
                        minWidth = 40.dp,
                        minHeight = 40.dp,
                    ) {
                        Icon(
                            LqIcons.ArrowLeft,
                            contentDescription = localized("Back"),
                            tint = LqColors.text,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = LqSpace.xl),
        ) {
            EditorLabel("Title")
            TextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                modifier = Modifier.fillMaxWidth(),
                label = localized("Lesson title"),
                useLabelAsPlaceholder = true,
                singleLine = true,
                cornerRadius = LqRadius.control,
                textStyle = MiuixTheme.textStyles.main,
                colors = TextFieldDefaults.textFieldColors(
                    backgroundColor = LqColors.surface,
                    labelColor = LqColors.faint,
                    borderColor = LqColors.blue,
                ),
            )
            Spacer(Modifier.height(LqSpace.lg))

            EditorLabel("Text")
            TextField(
                value = state.text,
                onValueChange = viewModel::setText,
                modifier = Modifier.fillMaxWidth(),
                label = localized("Paste the article or any text you want to read…"),
                useLabelAsPlaceholder = true,
                singleLine = false,
                minLines = 8,
                cornerRadius = LqRadius.control,
                textStyle = MiuixTheme.textStyles.main.copy(lineHeight = 21.sp),
                colors = TextFieldDefaults.textFieldColors(
                    backgroundColor = LqColors.surface,
                    labelColor = LqColors.faint,
                    borderColor = LqColors.blue,
                ),
            )
            Spacer(Modifier.height(LqSpace.xl))

            state.error?.let {
                Text(it, color = LqColors.red, fontSize = 12.sp)
                Spacer(Modifier.height(LqSpace.md))
            }

            PrimaryButton(
                label = "Save",
                onClick = viewModel::save,
                loading = state.saving,
                enabled = !state.saving && !state.deleting,
            )

            if (state.lessonId != null) {
                Spacer(Modifier.height(LqSpace.lg))
                SecondaryButton(
                    label = "Delete",
                    onClick = viewModel::askDelete,
                    enabled = !state.saving && !state.deleting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(LqSpace.xxxl))
        }
    }

    if (state.confirmDelete) {
        OverlayDialog(
            show = true,
            title = localized("Delete this lesson?"),
            backgroundColor = LqColors.surface,
            titleColor = LqColors.textStrong,
            onDismissRequest = viewModel::cancelDelete,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    text = localized("Cancel"),
                    onClick = viewModel::cancelDelete,
                )
                Spacer(Modifier.size(LqSpace.sm))
                TextButton(
                    text = localized("Delete"),
                    onClick = viewModel::delete,
                    colors = ButtonDefaults.textButtonColors(
                        textColor = LqColors.red,
                    ),
                )
            }
        }
    }
}

@Composable
private fun EditorLabel(text: String) {
    Text(
        text = text,
        color = LqColors.muted,
        fontSize = 12.sp,
        modifier = Modifier.padding(bottom = LqSpace.sm),
    )
}
