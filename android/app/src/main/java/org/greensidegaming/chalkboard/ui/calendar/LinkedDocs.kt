package org.greensidegaming.chalkboard.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.inbox.PaperStatus
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

private val idsJson = Json

fun parseDocumentIds(raw: String): List<String> =
    runCatching { idsJson.decodeFromString(ListSerializer(String.serializer()), raw) }.getOrDefault(emptyList())

fun encodeDocumentIds(ids: List<String>): String =
    idsJson.encodeToString(ListSerializer(String.serializer()), ids.distinct())

/** Linked documents that still exist, in link order. Dangling ids (deleted or never synced here) are dropped. */
fun visibleLinkedDocs(ids: List<String>, documents: List<PaperEntity>): List<PaperEntity> {
    val byId = documents.filter { !it.deleted }.associateBy { it.id }
    return ids.mapNotNull { byId[it] }
}

@Composable
fun LinkedDocuments(
    linkedIds: List<String>,
    documents: List<PaperEntity>,
    onChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val linked = visibleLinkedDocs(linkedIds, documents)
    val linkedSet = linked.map { it.id }.toSet()
    val candidates = documents.filter { it.status == PaperStatus.CONFIRMED && !it.deleted && it.id !in linkedSet }
    var picking by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "DOCUMENTS",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp),
            color = ChalkPurpleText,
        )
        if (linked.isEmpty()) {
            Text("-", style = MaterialTheme.typography.bodyMedium, color = ChalkInk)
        }
        linked.forEach { doc ->
            DocRow(doc, actionLabel = "Remove") { onChange(linked.map { it.id } - doc.id) }
        }
        if (picking) {
            if (candidates.isEmpty()) {
                Text("No confirmed inbox documents to add.", style = MaterialTheme.typography.bodySmall, color = ChalkInk)
            }
            candidates.forEach { doc ->
                DocRow(doc, actionLabel = "Add") {
                    onChange(linked.map { it.id } + doc.id)
                    picking = false
                }
            }
        }
        ChalkChipButton(
            text = if (picking) "Done" else "Add document",
            onClick = { picking = !picking },
            compact = true,
        )
    }
}

@Composable
private fun DocRow(doc: PaperEntity, actionLabel: String, onAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = doc.title,
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = doc.kind.name.lowercase(),
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurpleText,
            )
        }
        ChalkChipButton(text = actionLabel, onClick = onAction, compact = true)
    }
}
