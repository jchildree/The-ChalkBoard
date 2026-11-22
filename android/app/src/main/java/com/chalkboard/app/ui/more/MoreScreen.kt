package com.chalkboard.app.ui.more

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chalkboard.app.ui.theme.ChalkBorder
import com.chalkboard.app.ui.theme.ChalkInk
import com.chalkboard.app.ui.theme.ChalkPurple
import com.chalkboard.app.ui.theme.MinTapTarget

@Composable
fun MoreScreen(
    onOpenLists: () -> Unit,
    onOpenPantry: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFamily: () -> Unit,
    onLogout: () -> Unit,
    isKid: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text = "More", style = MaterialTheme.typography.headlineMedium, color = ChalkInk)
        if (!isKid) MoreRow("Lists", Icons.Outlined.Checklist, onOpenLists)
        if (!isKid) MoreRow("Pantry", Icons.Outlined.Kitchen, onOpenPantry)
        MoreRow("Family projects", Icons.Outlined.AccountTree, onOpenProjects)
        if (!isKid) MoreRow("Family members", Icons.Outlined.Group, onOpenFamily)
        MoreRow("Settings", Icons.Outlined.Settings, onOpenSettings)
        MoreRow("Log out", Icons.AutoMirrored.Outlined.Logout, onLogout)
    }
}

@Composable
private fun MoreRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.heightIn(min = MinTapTarget).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = ChalkPurple, modifier = Modifier.size(26.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
        }
    }
}
