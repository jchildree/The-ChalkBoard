package com.chalkboard.app.ui.inbox

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.data.inbox.PantryItemEntity
import com.chalkboard.app.data.inbox.PaperEntity
import com.chalkboard.app.data.inbox.RequestEntity
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun InboxScreen(modifier: Modifier = Modifier) {
    val viewModel: InboxViewModel = viewModel(factory = InboxViewModel.Factory)
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text(
                text = "Inbox",
                style = MaterialTheme.typography.headlineMedium,
                color = ChalkInk,
            )
            Text(
                text = "The paper pile, sorted.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
        }

        SectionLabel("PANTRY - ${state.pantry.size} ITEMS")
        if (state.pantry.isEmpty()) {
            EmptyLane("Nothing tracked yet. Add a pantry item to start the replenish loop.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.pantry.forEach { PantryRow(it) }
            }
        }

        SectionLabel("PAPER PILE - ${state.drafts.size} DRAFTS TO CONFIRM")
        if (state.drafts.isEmpty()) {
            EmptyLane("Scan a receipt or document. Chalky drafts it, you confirm.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.drafts.forEach { PaperRow(it) }
            }
        }

        SectionLabel("KID REQUESTS - ${state.requests.size} WAITING")
        if (state.requests.isEmpty()) {
            EmptyLane("No requests yet. Kids add here; an adult approves to the grocery list.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.requests.forEach { RequestRow(it) }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
        ),
        color = ChalkInk,
    )
}

@Composable
private fun EmptyLane(text: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkPurpleText,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun LaneRow(title: String, subtitle: String, trailing: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
            Text(text = trailing, color = ChalkPurple, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun PantryRow(item: PantryItemEntity) {
    LaneRow(item.name, item.category, "x${item.quantity}")
}

@Composable
private fun PaperRow(paper: PaperEntity) {
    LaneRow(paper.title, paper.kind.name.lowercase(), "Confirm")
}

@Composable
private fun RequestRow(request: RequestEntity) {
    LaneRow(request.text, "from ${request.requestedBy}", "Review")
}
