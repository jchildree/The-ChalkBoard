package com.chalkboard.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.MinTapTarget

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
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(MinTapTarget)
                    .clip(RoundedCornerShape(50))
                    .background(ChalkPurple)
                    .clickable(onClick = onOpenChalky)
                    .semantics { contentDescription = "Ask Chalky" },
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "C", color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
            Box(
                modifier = Modifier
                    .size(MinTapTarget)
                    .clip(RoundedCornerShape(50))
                    .background(ChalkPurple)
                    .clickable(onClick = onOpenSettings)
                    .semantics { contentDescription = "Settings" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = Color.White,
                )
            }
            Text(
                text = "Log out",
                style = MaterialTheme.typography.labelSmall,
                color = ChalkPurple,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onLogout)
                    .heightIn(min = MinTapTarget)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            )
        }
    }
}
