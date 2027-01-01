package org.greensidegaming.chalkboard.ui.more

import org.greensidegaming.chalkboard.ui.components.ChalkTopBar
import org.greensidegaming.chalkboard.ui.cookbook.CookbookViewModel
import org.greensidegaming.chalkboard.ui.cookbook.ExportEvent
import android.content.Intent
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.material.icons.outlined.Description
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.sp
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple

@Composable
fun MoreScreen(
    onOpenLists: () -> Unit,
    onOpenPantry: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenDocuments: () -> Unit,
    onLogout: () -> Unit,
    isKid: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val cookbook: CookbookViewModel = viewModel(factory = CookbookViewModel.Factory)
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        cookbook.exportEvents.collect { event ->
            when (event) {
                is ExportEvent.Saved -> {
                    val result = snackbar.showSnackbar(
                        message = "Cookbook saved to Downloads",
                        actionLabel = "Open",
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(event.uri, "application/pdf")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(intent)
                    }
                }
                ExportEvent.Error -> snackbar.showSnackbar("Export failed")
            }
        }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChalkTopBar(title = "More")
        if (!isKid) MoreRow("Lists", Icons.Outlined.Checklist, onOpenLists, Modifier.weight(1f))
        if (!isKid) MoreRow("Pantry", Icons.Outlined.Kitchen, onOpenPantry, Modifier.weight(1f))
        if (!isKid) MoreRow("Documents", Icons.Outlined.Description, onOpenDocuments, Modifier.weight(1f))
        if (!isKid) MoreRow("Export cookbook", Icons.Outlined.PictureAsPdf, cookbook::exportCookbook, Modifier.weight(1f))
        MoreRow("Family projects", Icons.Outlined.AccountTree, onOpenProjects, Modifier.weight(1f))
        if (!isKid) MoreRow("Family members", Icons.Outlined.Group, onOpenFamily, Modifier.weight(1f))
        MoreRow("Settings", Icons.Outlined.Settings, onOpenSettings, Modifier.weight(1f))
        MoreRow("Log out", Icons.AutoMirrored.Outlined.Logout, onLogout, Modifier.weight(1f))
        // Kids have fewer rows; keep theirs the same height as everyone else.
        if (isKid) Spacer(Modifier.weight(5f))
        SnackbarHost(snackbar)
    }
}

@Composable
private fun MoreRow(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Icon(icon, contentDescription = null, tint = ChalkPurple, modifier = Modifier.size(44.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
                color = ChalkInk,
            )
        }
    }
}
