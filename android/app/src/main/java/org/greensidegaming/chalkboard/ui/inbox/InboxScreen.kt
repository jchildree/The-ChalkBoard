package org.greensidegaming.chalkboard.ui.inbox

import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.ui.cookbook.shrinkPhoto
import androidx.compose.runtime.rememberCoroutineScope
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.LaunchFlags
import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import androidx.compose.foundation.Image
import androidx.compose.ui.text.style.TextAlign
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import org.greensidegaming.chalkboard.R
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import org.greensidegaming.chalkboard.data.inbox.ocr.OcrLineItem
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.inbox.PaperKind
import org.greensidegaming.chalkboard.data.inbox.RequestEntity
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget

// Large enough to read small print; small enough to fit under 1 MiB once encoded.
private const val RECEIPT_MAX_PX = 2000
private const val RECEIPT_MAX_BYTES = 700_000

@Composable
fun InboxScreen(
    onOpenProjects: () -> Unit,
    onOpenChores: () -> Unit,
    onOpenShopping: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenDocument: (String) -> Unit,
    onNewDocument: () -> Unit,
    onOpenChalky: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: InboxViewModel = viewModel(factory = InboxViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    val askChalky by (LocalContext.current.applicationContext as ChalkboardApp)
        .settingsPrefs.askChalky.collectAsState(initial = true)
    val scanDraft by viewModel.scanDraft.collectAsState()
    val scanning by viewModel.scanning.collectAsState()
    val scanError by viewModel.scanError.collectAsState()
    val scanLimitMessage by viewModel.scanLimitMessage.collectAsState()
    val canDecide by viewModel.canDecide.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = shrinkPhoto(context, uri, RECEIPT_MAX_PX, RECEIPT_MAX_BYTES)
                if (bytes != null) viewModel.scanReceipt(bytes, "image/jpeg")
            }
        }
    }
    var showAddRequest by remember { mutableStateOf(false) }

    if (showAddRequest) {
        AddRequestDialog(
            onDismiss = { showAddRequest = false },
            onAdd = { text, requestedBy ->
                viewModel.addRequest(text, requestedBy)
                showAddRequest = false
            },
        )
    }

    scanDraft?.let { draft ->
        OcrConfirmDialog(
            items = draft,
            onConfirm = { viewModel.restockFromDraft() },
            onDismiss = { viewModel.clearScanDraft() },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (scanError) {
            LaunchedEffect(Unit) {
                delay(3000)
                viewModel.clearScanError()
            }
            Text(
                text = "Could not reach server. Try again.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        scanLimitMessage?.let { msg ->
            LaunchedEffect(msg) {
                delay(5000)
                viewModel.clearScanLimit()
            }
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        ChalkTopBar(
            title = "Family",
            onOpenChalky = onOpenChalky,
            onOpenSettings = onOpenSettings,
            onLogout = onLogout,
        )

        ProjectCard(state.projectNames, onClick = onOpenProjects)

        if (askChalky) ChalkyCard(onClick = onOpenChalky)

        ShoppingCard(onClick = onOpenShopping)

        ArtCard(
            title = "CHORES",
            headline = "Family checklist",
            hint = "Tap to add, assign, and tick off chores",
            art = R.drawable.card_art_chores,
            onClick = onOpenChores,
        )

        SectionLabel("PAPER PILE - ${state.drafts.size} DRAFTS TO CONFIRM")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val half = Modifier.weight(1f)
            if (LaunchFlags.RECEIPT_SCAN) {
                ChalkChipButton(text = "Scan", enabled = !scanning, onClick = { pickImage.launch("image/*") }, icon = Icons.Outlined.PhotoCamera, modifier = half, large = true)
            }
            ChalkChipButton(text = "Add", onClick = onNewDocument, icon = Icons.Outlined.Add, modifier = half, large = true)
            if (scanning) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
        if (state.drafts.isEmpty()) {
            EmptyLane(if (LaunchFlags.RECEIPT_SCAN) "Scan a receipt or document. Chalky drafts it, you confirm." else "Nothing waiting to be confirmed.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.drafts.forEach { paper ->
                    PaperRow(paper = paper, onOpen = { onOpenDocument(paper.id) }, onConfirm = { viewModel.confirmPaper(paper) })
                }
            }
        }

        ChalkChipButton(text = "All documents and history", onClick = onOpenDocuments, modifier = Modifier.fillMaxWidth(), large = true)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("FAMILY REQUESTS - ${state.requests.size} WAITING")
            ChalkChipButton(text = "Ask", onClick = { showAddRequest = true }, icon = Icons.Outlined.Add)
        }
        if (state.requests.isEmpty()) {
            EmptyLane("No requests yet. Family adds here; an adult approves to the grocery list.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.requests.forEach { request ->
                    RequestRow(
                        request = request,
                        canDecide = canDecide,
                        onApprove = { viewModel.approveRequest(request) },
                        onDecline = { viewModel.declineRequest(request) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ShoppingCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    ArtCard(
        title = "SHOPPING LIST",
        headline = "What the house needs",
        hint = "Tap to open the list",
        art = R.drawable.card_art_shopping,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
private fun ProjectCard(names: List<String>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ArtCard(
        title = "FAMILY PROJECTS",
        headline = projectHeadline(names),
        hint = if (names.isEmpty()) "Tap to start one" else "Tap to open steps, supplies, and budget",
        art = R.drawable.card_art_project,
        onClick = onClick,
        modifier = modifier,
    )
}

internal fun projectHeadline(names: List<String>): String = when {
    names.isEmpty() -> "Plan a project or trip"
    names.size <= 2 -> names.joinToString(", ")
    else -> names.take(2).joinToString(", ") + " +${names.size - 2} more"
}

@Composable
private fun ArtCard(
    title: String,
    headline: String,
    hint: String,
    @DrawableRes art: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onClick)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                    ),
                    color = ChalkPurple,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                    textAlign = TextAlign.Center,
                )
            }
            Image(
                painter = painterResource(art),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 104.dp, height = 92.dp)
                    .clip(RoundedCornerShape(50)),
            )
        }
    }
}

@Composable
private fun ChalkyCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onClick)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.chalky_avatar),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(50)),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ASK CHALKY",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = ChalkPurpleText,
                )
                Text(
                    text = if (LaunchFlags.PLUS) "Chat with your family assistant" else "Ask about your household",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = "Tap to ask about meals, tasks, and the calendar",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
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
private fun PaperRow(paper: PaperEntity, onOpen: () -> Unit, onConfirm: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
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
                    text = paper.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = paper.kind.name.lowercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
            ChalkTextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = MinTapTarget)) {
                Text("Confirm", color = ChalkPurple)
            }
        }
    }
}

@Composable
private fun RequestRow(
    request: RequestEntity,
    canDecide: Boolean,
    onApprove: () -> Unit,
    onDecline: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = request.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            Text(
                text = "from ${request.requestedBy}",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurpleText,
            )
            if (!canDecide) {
                Text(
                    text = "Waiting for a grown-up",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            } else Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChalkChipButton(text = "Decline", onClick = onDecline, modifier = Modifier.weight(1f), large = true)
                ChalkChipButton(text = "Approve", onClick = onApprove, modifier = Modifier.weight(1f), large = true)
            }
        }
    }
}

@Composable
private fun AddRequestDialog(
    onDismiss: () -> Unit,
    onAdd: (text: String, requestedBy: String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var requestedBy by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ask for something") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("What do you want?") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = requestedBy,
                    onValueChange = { requestedBy = it },
                    label = { Text("Your name") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            ChalkTextButton(
                onClick = { onAdd(text, requestedBy) },
                enabled = text.isNotBlank(),
            ) { Text("Ask") }
        },
        dismissButton = {
            ChalkTextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun OcrConfirmDialog(
    items: List<OcrLineItem>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm receipt items") },
        text = {
            if (items.isEmpty()) {
                Text("Chalky could not read any items from that image.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEach { item ->
                        val qty = "${item.quantity}${if (item.unit.isNotBlank()) " ${item.unit}" else ""}"
                        Text("$qty  ${item.name}", color = ChalkInk)
                    }
                }
            }
        },
        confirmButton = {
            ChalkTextButton(enabled = items.isNotEmpty(), onClick = onConfirm) {
                Text("Add to pantry", color = ChalkPurple)
            }
        },
        dismissButton = {
            ChalkTextButton(onClick = onDismiss) { Text("Cancel", color = ChalkPurpleText) }
        },
    )
}
