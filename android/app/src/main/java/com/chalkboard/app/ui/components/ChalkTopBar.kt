package com.chalkboard.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.MinTapTarget

// Chalky, settings and log out now live in the shell's ChalkBrandBar and the
// More tab. The callbacks stay in the signature so screen call sites keep compiling.
@Suppress("UNUSED_PARAMETER")
@Composable
fun ChalkTopBar(
    title: String,
    onOpenChalky: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = MinTapTarget),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Text(
                text = "< Back",
                style = MaterialTheme.typography.labelLarge,
                color = ChalkPurple,
                modifier = Modifier
                    .heightIn(min = MinTapTarget)
                    .clickable(onClick = onBack)
                    .padding(end = 8.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = ChalkInk,
            modifier = Modifier.weight(1f),
        )
    }
}
