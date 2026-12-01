package org.greensidegaming.chalkboard.ui.documents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.inbox.PaperStatus
import org.greensidegaming.chalkboard.data.inbox.parseAttachments
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextField
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import java.text.DateFormat
import java.util.Date

/** Every document and receipt: drafts first, then the confirmed history, newest first. */
@Composable
fun DocumentsScreen(onBack: () -> Unit, onOpen: (String) -> Unit, onNew: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: DocumentsViewModel = viewModel(factory = DocumentsViewModel.Factory)
    val all by viewModel.documents.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val shown = all.orEmpty().filter {
        query.isBlank() || it.title.contains(query.trim(), true) || it.description.contains(query.trim(), true)
    }
    val (drafts, history) = shown.partition { it.status == PaperStatus.DRAFT }

    // ponytail: plain scrolling column; switch to LazyColumn if a household ever has hundreds.
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChalkChipButton(text = "Back", onClick = onBack, icon = Icons.AutoMirrored.Filled.ArrowBack)
        Text(text = "Documents", style = MaterialTheme.typography.headlineMedium, color = ChalkInk)
        ChalkChipButton(text = "New document", onClick = onNew, icon = Icons.Outlined.Add, modifier = Modifier.fillMaxWidth(), large = true)
        ChalkTextField(value = query, onValueChange = { query = it }, label = "Search title or description")

        if (all != null && shown.isEmpty()) {
            Text(
                text = if (query.isBlank()) "No documents yet." else "Nothing matches.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        }
        if (drafts.isNotEmpty()) Heading("DRAFTS TO CONFIRM")
        drafts.forEach { DocumentRow(it, onOpen) }
        if (history.isNotEmpty()) Heading("HISTORY")
        history.forEach { DocumentRow(it, onOpen) }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text = text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = ChalkInk)
}

@Composable
private fun DocumentRow(paper: PaperEntity, onOpen: (String) -> Unit) {
    val count = parseAttachments(paper.files).size
    val details = listOfNotNull(
        paper.kind.name.lowercase(),
        DateFormat.getDateInstance().format(Date(paper.capturedAt)),
        if (count == 0) null else if (count == 1) "1 file" else "$count files",
    ).joinToString(" - ")
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth().clickable { onOpen(paper.id) },
    ) {
        Column(modifier = Modifier.heightIn(min = MinTapTarget).padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = paper.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = ChalkInk)
            if (paper.description.isNotBlank()) {
                Text(text = paper.description, style = MaterialTheme.typography.bodyMedium, color = ChalkInk, maxLines = 2)
            }
            Text(text = details, style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText)
        }
    }
}
