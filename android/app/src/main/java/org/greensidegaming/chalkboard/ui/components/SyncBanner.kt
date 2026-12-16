package org.greensidegaming.chalkboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.sync.SyncWorker
import org.greensidegaming.chalkboard.data.sync.syncMessage
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget

/** Shown under the top bar only while something has not synced. */
@Composable
fun SyncBanner() {
    val app = LocalContext.current.applicationContext as ChalkboardApp
    val pendingFlow = remember { app.database.syncStatusDao().observePendingCount() }
    val pending by pendingFlow.collectAsState(initial = 0)
    val failed by app.settingsPrefs.syncFailed.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    var syncing by remember { mutableStateOf(false) }

    // A normal upload takes a few seconds; only mention changes that are stuck.
    var waitingLong by remember { mutableStateOf(false) }
    LaunchedEffect(pending > 0) {
        waitingLong = false
        if (pending > 0) {
            delay(10_000)
            waitingLong = true
        }
    }

    val message = if (syncing) "Syncing..." else syncMessage(failed, pending, waitingLong) ?: return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(ChalkPurpleWash)
            .clickable(enabled = !syncing) {
                syncing = true
                scope.launch {
                    try {
                        SyncWorker.syncAll(app)
                    } finally {
                        syncing = false
                    }
                }
            }
            .heightIn(min = MinTapTarget)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = message, style = MaterialTheme.typography.labelLarge, color = ChalkInk)
    }
}
