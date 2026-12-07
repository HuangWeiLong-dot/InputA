package com.inputa.next.feature.lessons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
            Text(
                text = if (state.lessonId == null) "New lesson" else "Edit lesson",
                color = LqColors.textStrong,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(modifier = Modifier.padding(horizontal = LqSpace.xl)) {
            EditorLabel("Title")
            EditorField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                placeholder = "Lesson title",
            )
            Spacer(Modifier.height(LqSpace.lg))

            EditorLabel("Text")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp)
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
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            containerColor = LqColors.surface,
            title = {
                Text("Delete this lesson?", color = LqColors.textStrong, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            },
            confirmButton = {
                Text(
                    "Delete",
                    color = LqColors.red,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(LqRadius.pill))
                        .clickable(onClick = viewModel::delete)
                        .padding(horizontal = LqSpace.md, vertical = LqSpace.sm),
                )
            },
            dismissButton = {
                Text(
                    "Cancel",
                    color = LqColors.muted,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(LqRadius.pill))
                        .clickable(onClick = viewModel::cancelDelete)
                        .padding(horizontal = LqSpace.md, vertical = LqSpace.sm),
                )
            },
        )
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

@Composable
private fun EditorField(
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
