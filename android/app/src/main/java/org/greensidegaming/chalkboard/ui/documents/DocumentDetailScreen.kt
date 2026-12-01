package org.greensidegaming.chalkboard.ui.documents

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import org.greensidegaming.chalkboard.data.inbox.Attachment
import org.greensidegaming.chalkboard.data.inbox.PaperKind
import org.greensidegaming.chalkboard.data.inbox.PaperStatus
import org.greensidegaming.chalkboard.data.inbox.encodeAttachments
import org.greensidegaming.chalkboard.data.inbox.parseAttachments
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextButton
import org.greensidegaming.chalkboard.ui.components.ChalkTextField
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.components.SecondaryButton
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import kotlinx.coroutines.launch
import java.io.File

/** View and edit one document; a null id starts a new one. */
@Composable
fun DocumentDetailScreen(id: String?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: DocumentsViewModel = viewModel(factory = DocumentsViewModel.Factory)
    val documents by viewModel.documents.collectAsState()
    val stored = documents?.firstOrNull { it.id == id }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loaded by rememberSaveable { mutableStateOf(id == null) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(PaperKind.DOCUMENT) }
    var files by rememberSaveable { mutableStateOf("[]") }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(stored) {
        if (!loaded && stored != null) {
            title = stored.title
            description = stored.description
            kind = stored.kind
            files = stored.files
            loaded = true
        }
    }

    val attachments = parseAttachments(files)
    val dirty = loaded && if (stored == null) {
        id == null && (title.isNotBlank() || description.isNotBlank() || attachments.isNotEmpty())
    } else {
        title != stored.title || description != stored.description || kind != stored.kind || files != stored.files
    }
    val leave = { if (dirty) confirmDiscard = true else onBack() }
    BackHandler(onBack = leave)

    fun attach(uris: List<Uri>) {
        scope.launch {
            message = null
            uris.forEach { uri ->
                val added = viewModel.addFile(context.contentResolver, uri)
                if (added == null) {
                    message = "A file was not added. Files must be 10 MB or smaller."
                } else {
                    files = encodeAttachments(parseAttachments(files) + added)
                }
            }
        }
    }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { attach(it) }
    var photoPath by rememberSaveable { mutableStateOf("") }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) attach(listOf(shareUri(context, File(photoPath))))
    }

    fun open(attachment: Attachment) {
        scope.launch {
            message = null
            val file = viewModel.files.fetch(attachment)
            if (file == null) {
                message = "Could not download that file. Check the connection and try again."
            } else if (!openFile(context, file, attachment)) {
                message = "No app on this phone can open this file."
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChalkChipButton(text = "Back", onClick = leave, icon = Icons.AutoMirrored.Filled.ArrowBack)
        if (!loaded) {
            Text(text = if (documents == null) "Loading..." else "This document is no longer here.", color = ChalkPurpleText)
            return@Column
        }
        Text(
            text = if (id == null) "New document" else if (stored?.status == PaperStatus.DRAFT) "Draft" else "Document",
            style = MaterialTheme.typography.headlineMedium,
            color = ChalkInk,
        )
        ChalkTextField(value = title, onValueChange = { title = it }, label = "Title")
        OutlinedTextField(
            value = description,
            onValueChange = { description = it.take(4000) },
            label = { Text("Description") },
            minLines = 3,
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaperKind.entries.forEach { option ->
                ChalkChipButton(
                    text = option.name.lowercase().replaceFirstChar { it.uppercase() },
                    selected = option == kind,
                    onClick = { kind = option },
                )
            }
        }

        Text(text = "FILES", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold), color = ChalkInk)
        attachments.forEach { attachment ->
            AttachmentCard(
                attachment = attachment,
                preview = viewModel.files.localFile(attachment)?.takeIf { attachment.mime.startsWith("image/") && it.exists() },
                onOpen = { open(attachment) },
                onRemove = { files = encodeAttachments(parseAttachments(files) - attachment) },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChalkChipButton(text = "Add file", onClick = { pickFiles.launch(arrayOf("*/*")) }, icon = Icons.Outlined.AttachFile, modifier = Modifier.weight(1f))
            ChalkChipButton(
                text = "Photo",
                onClick = {
                    val photo = File(context.cacheDir, "share/photo-${System.currentTimeMillis()}.jpg")
                    photo.parentFile?.mkdirs()
                    photoPath = photo.path
                    try {
                        takePhoto.launch(shareUri(context, photo))
                    } catch (e: ActivityNotFoundException) {
                        message = "No camera app found."
                    }
                },
                icon = Icons.Outlined.PhotoCamera,
                modifier = Modifier.weight(1f),
            )
        }
        message?.let { Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

        fun saveAndClose(confirm: Boolean) {
            viewModel.save(id, title, description, kind, files, confirm)
            onBack()
        }
        val canSave = title.isNotBlank()
        PrimaryButton(text = "Save", enabled = canSave, onClick = { saveAndClose(false) })
        if (stored == null || stored.status == PaperStatus.DRAFT) {
            SecondaryButton(text = "Save and confirm", enabled = canSave, onClick = { saveAndClose(true) })
        }
        if (id != null) {
            ChalkTextButton(onClick = { confirmDelete = true }) { Text("Delete document", color = MaterialTheme.colorScheme.error) }
        }
    }

    if (confirmDiscard) {
        ConfirmDialog("Discard your changes?", "Discard", onDismiss = { confirmDiscard = false }, onConfirm = onBack)
    }
    if (confirmDelete && id != null) {
        ConfirmDialog("Delete this document for the whole family?", "Delete", onDismiss = { confirmDelete = false }) {
            viewModel.delete(id)
            onBack()
        }
    }
}

@Composable
private fun AttachmentCard(attachment: Attachment, preview: File?, onOpen: () -> Unit, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (preview != null) {
                AsyncImage(model = preview, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(180.dp))
            }
            Text(text = attachment.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold), color = ChalkInk)
            Text(text = "${(attachment.size / 1024).coerceAtLeast(1)} KB", style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChalkChipButton(text = "Open", onClick = onOpen)
                ChalkChipButton(text = "Remove", onClick = onRemove)
            }
        }
    }
}

@Composable
private fun ConfirmDialog(question: String, action: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(question) },
        confirmButton = {
            ChalkTextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(action) }
        },
        dismissButton = { ChalkTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun shareUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.files", file)

/** Hands another app a copy; only cache/share is exposed through the provider. */
private fun openFile(context: Context, file: File, attachment: Attachment): Boolean {
    val copy = File(context.cacheDir, "share/${attachment.id}/${file.name}")
    file.copyTo(copy, overwrite = true)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(shareUri(context, copy), attachment.mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
