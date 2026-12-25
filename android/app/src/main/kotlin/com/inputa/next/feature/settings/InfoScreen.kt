package com.inputa.next.feature.settings

import com.inputa.next.core.design.headerOffset
import androidx.compose.foundation.lazy.rememberLazyListState
import com.inputa.next.core.design.PageHeader
import com.inputa.next.core.design.PageScaffold
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.inputa.next.core.design.LqColors
import com.inputa.next.core.design.LqSpace
import com.inputa.next.core.design.Text
import com.inputa.next.core.design.localized
import top.yukonga.miuix.kmp.basic.Card

enum class InfoKind {
    Method,
    Help,
}

private data class InfoSection(val title: String, val body: String)

private val MethodSections = listOf(
    InfoSection(
        "Input, not memorisation",
        "You learn by reading and listening to content you mostly understand. " +
            "Keep the material slightly above your level and let context do the work.",
    ),
    InfoSection(
        "Known Words and Inputas",
        "White words are known. Yellow words are Inputas you are still learning, with a level from 1 to 4. " +
            "Blue words are new: tap one to see meanings and save it as an Inputa.",
    ),
    InfoSection(
        "Move words forward",
        "Reviewing an Inputa raises its level. When it reaches the top, mark it known and keep going. " +
            "Ignoring a word hides it from your learning counts.",
    ),
    InfoSection(
        "Small steps every day",
        "A steady daily goal beats occasional long sessions. " +
            "Set a comfortable word target in Settings and let the streak build itself.",
    ),
)

private val HelpSections = listOf(
    InfoSection(
        "Reading",
        "Tap any word for meanings and controls. " +
            "Font size, line spacing and the default reading mode live under Settings.",
    ),
    InfoSection(
        "Words and review",
        "Word status is stored on this device. " +
            "Review sessions draw from your Inputas; you can limit their size or shuffle them in Review Settings.",
    ),
    InfoSection(
        "Audio and AI",
        "Word pronunciation uses LingQ audio with a system voice fallback. " +
            "The AI Tutor uses the provider, key and model you configure in the chat screen.",
    ),
    InfoSection(
        "Account and profile",
        "Sign-in uses your LingQ account. " +
            "The name and photo shown on the home screen are local customisations and do not change your LingQ profile.",
    ),
    InfoSection(
        "Reminders",
        "Daily reading reminders are scheduled on this device. " +
            "You can change the time or turn them off at any time in Settings.",
    ),
)

@Composable
fun InfoScreen(
    kind: InfoKind,
    modifier: Modifier = Modifier,
) {
    val title = if (kind == InfoKind.Method) "The LingQ Method" else "Help & Support"
    val subtitle = if (kind == InfoKind.Method) {
        "How learning works in this app"
    } else {
        "Answers to the common questions"
    }
    val sections = if (kind == InfoKind.Method) MethodSections else HelpSections

    val listState = rememberLazyListState()
    PageScaffold(
        scrollOffset = listState.headerOffset(),
        modifier = modifier.fillMaxSize(),
        containerColor = LqColors.bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PageHeader(
                title = localized(title),
                subtitle = localized(subtitle),
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = LqSpace.xl,
                end = LqSpace.xl,
                top = padding.calculateTopPadding() + LqSpace.md,
                bottom = LqSpace.xxxl,
            ),
        ) {
            items(sections.size) { index ->
                val section = sections[index]
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    insideMargin = PaddingValues(LqSpace.xl),
                ) {
                    Text(
                        text = section.title,
                        color = LqColors.textStrong,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(LqSpace.sm))
                    Text(text = section.body, color = LqColors.muted, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(LqSpace.md))
            }
        }
    }
}
