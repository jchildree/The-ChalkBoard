package org.greensidegaming.chalkboard.ui.chalky

import org.greensidegaming.chalkboard.LaunchFlags
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleMid
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple

@Composable
fun ChalkyScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: ChalkyViewModel = viewModel(factory = ChalkyViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    val isPlus by viewModel.isPlus.collectAsState()
    val listState = rememberLazyListState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var geminiNote by remember { mutableStateOf<String?>(null) }
    val askGemini: (String) -> Unit = { question ->
        scope.launch {
            val result = org.greensidegaming.chalkboard.data.chalky.openGemini(context, viewModel.geminiPrompt(question))
            geminiNote = if (result == org.greensidegaming.chalkboard.data.chalky.GeminiResult.CopiedOpenedWeb) {
                "Gemini app not found. Your question is copied: paste it into the page that opened."
            } else {
                null
            }
        }
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    if (isPlus == false) {
        ChalkyLocked(onBack = onBack, onAskGemini = askGemini, note = geminiNote, modifier = modifier)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        ChalkChipButton(
            text = "Back",
            onClick = onBack,
            icon = Icons.AutoMirrored.Filled.ArrowBack,
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.messages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillParentMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Ask Chalky anything about your household.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = ChalkPurpleText,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            items(state.messages) { message ->
                MessageBubble(message)
            }
        }

        state.error?.let { msg ->
            LaunchedEffect(msg) {
                delay(3000)
                viewModel.clearError()
            }
            Text(
                text = msg,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }

        geminiNote?.let {
            Text(text = it, style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText, modifier = Modifier.padding(vertical = 4.dp))
        }

        InputRow(
            sending = state.sending,
            onSend = { viewModel.send(it) },
            onAskGemini = askGemini,
        )
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (message.fromUser) ChalkPurple else ChalkPurpleWash)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.fromUser) ChalkOnPurple else ChalkInk,
            )
        }
    }
}

@Composable
private fun InputRow(sending: Boolean, onSend: (String) -> Unit, onAskGemini: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
    Column {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("Ask Chalky") },
            singleLine = true,
            enabled = !sending,
            modifier = Modifier.weight(1f),
        )
        val canSend = !sending && input.isNotBlank()
        Box(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clip(RoundedCornerShape(22.dp))
                .background(if (canSend) ChalkPurpleMid else ChalkPurpleWash)
                .then(
                    if (canSend) {
                        Modifier.clickable {
                            onSend(input)
                            input = ""
                        }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (sending) "..." else "Send",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (canSend) Color.White else ChalkPurpleText,
            )
        }
    }
    ChalkChipButton(
        text = "Ask Gemini instead",
        onClick = { onAskGemini(input) },
        enabled = input.isNotBlank(),
        modifier = Modifier.padding(top = 6.dp),
    )
    }
}

@Composable
private fun ChalkyLocked(onBack: () -> Unit, onAskGemini: (String) -> Unit, note: String?, modifier: Modifier = Modifier) {
    var question by remember { mutableStateOf("") }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        ChalkChipButton(
            text = "Back",
            onClick = onBack,
            icon = Icons.AutoMirrored.Filled.ArrowBack,
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (LaunchFlags.PLUS) "Chalky is part of ChalkBoard Plus" else "Ask Chalky",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = ChalkInk,
                    textAlign = TextAlign.Center,
                )
                if (LaunchFlags.PLUS) {
                    Text(
                        text = "Ask your household assistant about meals, tasks, and the calendar once your family upgrades.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkPurpleText,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    text = "Ask Gemini with your own Google account. Your household snapshot is added to the question.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                    textAlign = TextAlign.Center,
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    placeholder = { Text("Ask about meals, tasks, the calendar") },
                    modifier = Modifier.fillMaxWidth(),
                )
                ChalkChipButton(text = "Ask Gemini", onClick = { onAskGemini(question) }, enabled = question.isNotBlank())
                note?.let {
                    Text(text = it, style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
