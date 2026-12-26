package com.inputa.next.core.design

import com.inputa.next.core.data.nativeNameForLanguage
import com.inputa.next.core.data.normalizeLanguage
import java.util.Locale
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.inputa.next.core.data.local.LinkedWord

@Composable
internal fun languageBadge(code: String): String {
    val language = normalizeLanguage(code)
    val locale = Locale.forLanguageTag(LocalAppLanguage.current.code)
    val name = Locale.forLanguageTag(language).getDisplayLanguage(locale)
    return name.ifBlank { nativeNameForLanguage(language) ?: code }
}

@Composable
internal fun LinkedWordDetails(note: String, links: List<LinkedWord>) {
    if (links.isNotEmpty()) {
        Spacer(Modifier.height(LqSpace.md))
        Text("Linked meanings", color = LqColors.muted, fontSize = LqType.caption)
        links.forEach { word ->
            RawText(
                languageBadge(word.language) + "  " + word.term,
                color = LqColors.text, fontSize = LqType.body,
                modifier = Modifier.padding(top = LqSpace.xs),
            )
        }
    }
    if (note.isNotBlank()) {
        Spacer(Modifier.height(LqSpace.md))
        Text("Word note", color = LqColors.muted, fontSize = LqType.caption)
        RawText(note, color = LqColors.text, fontSize = LqType.body)
    }
}
