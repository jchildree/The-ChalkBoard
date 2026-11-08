package com.chalkboard.app.ui.inbox

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.chalkboard.app.R
import com.chalkboard.app.ui.components.ChalkChipButton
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
import com.chalkboard.app.data.inbox.ocr.OcrLineItem
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.data.inbox.PantryItemEntity
import com.chalkboard.app.data.inbox.PaperEntity
import com.chalkboard.app.data.inbox.PaperKind
import com.chalkboard.app.data.inbox.RequestEntity
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.components.ChalkTopBar
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun InboxScreen(
    onOpenProjects: () -> Unit,
    onOpenChalky: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: InboxViewModel = viewModel(factory = InboxViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    val scanDraft by viewModel.scanDraft.collectAsState()
    val scanning by viewModel.scanning.collectAsState()
    val priceLabels by viewModel.priceLabels.collectAsState()
    val scanError by viewModel.scanError.collectAsState()
    val scanLimitMessage by viewModel.scanLimitMessage.collectAsState()
    val canDecide by viewModel.canDecide.collectAsState()
    val context = LocalContext.current
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            val mediaType = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (bytes != null) viewModel.scanReceipt(bytes, mediaType)
        }
    }
    var showAddPantry by remember { mutableStateOf(false) }
    var showAddPaper by remember { mutableStateOf(false) }
    var showAddRequest by remember { mutableStateOf(false) }

    if (showAddPantry) {
        AddPantryDialog(
            onDismiss = { showAddPantry = false },
            onAdd = { name, category, quantity ->
                viewModel.addPantryItem(name, category, quantity)
                showAddPantry = false
            },
        )
    }

    if (showAddPaper) {
        AddPaperDialog(
            onDismiss = { showAddPaper = false },
            onAdd = { title, kind ->
                viewModel.addPaper(title, kind)
                showAddPaper = false
            },
        )
    }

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

        ProjectCard(onClick = onOpenProjects)

        ChalkyCard(onClick = onOpenChalky)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("PANTRY - ${state.pantry.size} ITEMS")
            ChalkChipButton(text = "Add", onClick = { showAddPantry = true }, icon = Icons.Outlined.Add)
        }
        if (state.pantry.isEmpty()) {
            EmptyLane("Nothing tracked yet. Add a pantry item to start the replenish loop.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.pantry.forEach { PantryRow(it, priceLabels[it.name.trim().lowercase()]) }
            }
        }

        SectionLabel("PAPER PILE - ${state.drafts.size} DRAFTS TO CONFIRM")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChalkChipButton(text = "Scan", enabled = !scanning, onClick = { pickImage.launch("image/*") }, icon = Icons.Outlined.PhotoCamera)
            ChalkChipButton(text = "Add", onClick = { showAddPaper = true }, icon = Icons.Outlined.Add)
            if (scanning) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
        if (state.drafts.isEmpty()) {
            EmptyLane("Scan a receipt or document. Chalky drafts it, you confirm.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.drafts.forEach { paper ->
                    PaperRow(paper = paper, onConfirm = { viewModel.confirmPaper(paper) })
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SectionLabel("KID REQUESTS - ${state.requests.size} WAITING")
            ChalkChipButton(text = "Ask", onClick = { showAddRequest = true }, icon = Icons.Outlined.Add)
        }
        if (state.requests.isEmpty()) {
            EmptyLane("No requests yet. Kids add here; an adult approves to the grocery list.")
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
private fun ProjectCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "FAMILY PROJECT",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = ChalkPurpleText,
            )
            Text(
                text = "Backyard remodel",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            Text(
                text = "Tap to open steps, supplies, and budget",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurpleText,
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
                    text = "Chat with your family assistant",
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
private fun PantryRow(item: PantryItemEntity, priceLabel: String?) {
    val subtitle = if (priceLabel.isNullOrEmpty()) item.category else "${item.category} - $priceLabel"
    LaneRow(item.name, subtitle, "x${item.quantity}")
}

@Composable
private fun PaperRow(paper: PaperEntity, onConfirm: () -> Unit) {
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
            TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = MinTapTarget)) {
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
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDecline, modifier = Modifier.heightIn(min = MinTapTarget)) {
                    Text("Decline", color = ChalkPurpleText)
                }
                TextButton(onClick = onApprove, modifier = Modifier.heightIn(min = MinTapTarget)) {
                    Text("Approve", color = ChalkPurple)
                }
            }
        }
    }
}

@Composable
private fun AddPaperDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, kind: PaperKind) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(PaperKind.RECEIPT) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to paper pile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperKind.entries.forEach { option ->
                        TextButton(onClick = { kind = option }) {
                            Text(
                                text = option.name.lowercase(),
                                color = if (option == kind) ChalkPurple else ChalkPurpleText,
                                fontWeight = if (option == kind) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(title, kind) },
                enabled = title.isNotBlank(),
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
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
            TextButton(
                onClick = { onAdd(text, requestedBy) },
                enabled = text.isNotBlank(),
            ) { Text("Ask") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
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
            TextButton(enabled = items.isNotEmpty(), onClick = onConfirm) {
                Text("Add to pantry", color = ChalkPurple)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ChalkPurpleText) }
        },
    )
}

@Composable
private fun AddPantryDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, category: String, quantity: Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add pantry item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { input -> quantity = input.filter { it.isDigit() } },
                    label = { Text("Quantity") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(name, category, quantity.toIntOrNull() ?: 1) },
                enabled = name.isNotBlank(),
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
