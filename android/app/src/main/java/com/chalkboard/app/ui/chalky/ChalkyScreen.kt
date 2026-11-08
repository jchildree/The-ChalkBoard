package com.chalkboard.app.ui.chalky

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.ChalkPurpleMid
import com.chalkboard.app.ui.theme.ChalkPurpleText
import com.chalkboard.app.ui.theme.ChalkPurpleWash
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun ChalkyScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: ChalkyViewModel = viewModel(factory = ChalkyViewModel.Factory)
    val state by viewModel.uiState.collectAsState()
    val isPlus by viewModel.isPlus.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    if (isPlus == false) {
        ChalkyLocked(onBack = onBack, modifier = modifier)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(
            text = "< Back",
            style = MaterialTheme.typography.labelLarge,
            color = ChalkPurple,
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onBack)
                .padding(vertical = 12.dp),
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

        InputRow(
            sending = state.sending,
            onSend = { viewModel.send(it) },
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
                color = if (message.fromUser) Color.White else ChalkInk,
            )
        }
    }
}

@Composable
private fun InputRow(sending: Boolean, onSend: (String) -> Unit) {
    var input by remember { mutableStateOf("") }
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
}

@Composable
private fun ChalkyLocked(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(
            text = "< Back",
            style = MaterialTheme.typography.labelLarge,
            color = ChalkPurple,
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(onClick = onBack)
                .padding(vertical = 12.dp),
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Chalky is part of ChalkBoard Plus",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = ChalkInk,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Ask your household assistant about meals, tasks, and the calendar once your family upgrades.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkPurpleText,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
