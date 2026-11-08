package com.chalkboard.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chalkboard.app.R
import com.chalkboard.app.ui.theme.CaveatFamily
import com.chalkboard.app.ui.theme.ChalkMetalBrush
import com.chalkboard.app.ui.theme.ChalkOnMetal
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun ChalkBrandBar(
    onOpenChalky: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(ChalkMetalBrush)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "The Chalkboard",
            fontFamily = CaveatFamily,
            fontSize = 30.sp,
            color = ChalkOnMetal,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(MinTapTarget)
                .clip(CircleShape)
                .border(BorderStroke(2.dp, ChalkOnMetal), CircleShape)
                .clickable(onClick = onOpenChalky)
                .semantics { contentDescription = "Ask Chalky" },
        ) {
            Image(
                painter = painterResource(R.drawable.chalky_avatar),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(MinTapTarget),
            )
        }
        Box(
            modifier = Modifier
                .size(MinTapTarget)
                .clip(CircleShape)
                .clickable(onClick = onOpenSettings)
                .semantics { contentDescription = "Settings" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = null, tint = ChalkOnMetal)
        }
    }
}
