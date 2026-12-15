package com.inputa.next.feature.common

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inputa.next.core.design.AvatarImage
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqIcons
import com.inputa.next.core.design.LqRadius
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.PrimaryButton
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 点击头像打开的编辑面板：本机改名 + 从相册选头像（Miuix OverlayBottomSheet）。 */
@Composable
fun ProfileSheet(
    username: String,
    avatarPath: String?,
    onPickAvatar: (Uri) -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable(username) { mutableStateOf(username) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPickAvatar)
    }

    OverlayBottomSheet(
        show = true,
        title = localized("Edit Profile"),
        backgroundColor = LqColors.surface,
        onDismissRequest = onDismiss,
        endAction = {
            IconButton(
                onClick = onDismiss,
                backgroundColor = Color.Transparent,
                cornerRadius = 16.dp,
                minWidth = 32.dp,
                minHeight = 32.dp,
            ) {
                Icon(
                    LqIcons.X,
                    contentDescription = "Close",
                    tint = LqColors.muted,
                    modifier = Modifier.size(15.dp),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "Shown on your home screen",
                color = LqColors.muted,
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(LqSpace.xl))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clickable {
                            picker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(LqColors.surfaceHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        AvatarImage(
                            path = avatarPath,
                            fallback = name,
                            modifier = Modifier.fillMaxSize(),
                            fontSize = 34.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(2.dp)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(LqColors.blueStrong)
                            .border(2.dp, LqColors.surface, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            LqIcons.Camera,
                            contentDescription = "Change photo",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(LqSpace.sm))
            Text(
                text = "Tap the photo to choose a new one",
                color = LqColors.muted,
                fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(LqSpace.xl))
            Text(text = "Display name", color = LqColors.muted, fontSize = 12.sp)
            Spacer(Modifier.height(LqSpace.sm))
            TextField(
                value = name,
                onValueChange = { name = it.take(24) },
                modifier = Modifier.fillMaxWidth(),
                label = localized("Your name"),
                useLabelAsPlaceholder = true,
                singleLine = true,
                cornerRadius = LqRadius.control,
                textStyle = MiuixTheme.textStyles.main,
                colors = TextFieldDefaults.textFieldColors(
                    backgroundColor = LqColors.bg,
                    labelColor = LqColors.muted,
                    borderColor = LqColors.blue,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(LqSpace.xl))
            PrimaryButton(
                label = "Save",
                onClick = { onSave(name) },
                enabled = name.isNotBlank(),
            )
        }
    }
}
