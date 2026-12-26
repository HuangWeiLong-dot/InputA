package com.inputa.next.core.design

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.inputa.next.core.data.local.LinkedWord

internal fun languageBadge(code: String) = if (code == "zh") "CN" else code.uppercase()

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
