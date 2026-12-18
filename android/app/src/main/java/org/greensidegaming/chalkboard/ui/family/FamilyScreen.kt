package org.greensidegaming.chalkboard.ui.family

import org.greensidegaming.chalkboard.ChalkboardApp
import androidx.compose.material3.OutlinedTextField
import org.greensidegaming.chalkboard.BuildConfig
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.family.MemberDto
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget

private fun roleLabel(role: String) = when (role) {
    "admin" -> "Admin"
    "kid" -> "Kid"
    else -> "Adult"
}

@Composable
fun FamilyScreen(
    isAdmin: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm: FamilyViewModel = viewModel(factory = FamilyViewModel.Factory)
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var removing by remember { mutableStateOf<MemberDto?>(null) }
    var resetting by remember { mutableStateOf<MemberDto?>(null) }
    var renaming by remember { mutableStateOf<MemberDto?>(null) }
    val myId by (context.applicationContext as ChalkboardApp).tokenStore.userId.collectAsState(initial = null)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkChipButton(text = "Back", onClick = onBack, icon = Icons.AutoMirrored.Filled.ArrowBack)
        Text(text = "Family members", style = MaterialTheme.typography.headlineMedium, color = ChalkInk)

        state.message?.let {
            Text(text = it, style = MaterialTheme.typography.bodyMedium, color = ChalkPurpleText)
        }

        Text(text = "MEMBERS", style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText)
        state.members.forEach { m ->
            MemberRow(
                member = m,
                canManage = isAdmin,
                onRole = { vm.setRole(m.id, it) },
                onRemove = { removing = m },
                onRename = { renaming = m },
                // Your own password is changed with "Forgot password?" at sign-in.
                onResetPassword = if (myId != null && m.id != myId) ({ resetting = m }) else null,
            )
        }

        if (isAdmin) {
            Text(text = "INVITE SOMEONE", style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText)
            Text(
                text = "Adults get full access. Kids get requests, health, projects and the calendar.",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkPurpleText,
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChalkChipButton(text = "Invite adult", onClick = { vm.createInvite("adult") }, modifier = Modifier.weight(1f), large = true)
                ChalkChipButton(text = "Invite kid", onClick = { vm.createInvite("kid") }, modifier = Modifier.weight(1f), large = true)
            }

            if (state.invites.isNotEmpty()) {
                Text(text = "ACTIVE INVITE CODES", style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText)
                state.invites.forEach { inv ->
                    Card {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = roleLabel(inv.role) + " - code " + inv.code,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = ChalkInk,
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ChalkChipButton(text = "Share", onClick = { shareInvite(context, inv.code, inv.role) }, modifier = Modifier.weight(1f), large = true)
                                ChalkChipButton(text = "Revoke", onClick = { vm.revokeInvite(inv.id) }, modifier = Modifier.weight(1f), large = true)
                            }
                        }
                    }
                }
            }
        }
    }

    state.newInvite?.let { inv ->
        AlertDialog(
            onDismissRequest = vm::dismissInvite,
            title = { Text(roleLabel(inv.role) + " invite ready") },
            text = {
                Text(
                    "Code: " + inv.code + "\n\nShare it with them. Anyone with this code can join for 7 days, until you revoke it." +
                        if (inv.role == "kid") " They pick a username instead of using an email." else "",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    shareInvite(context, inv.code, inv.role)
                    vm.dismissInvite()
                }) { Text("Share") }
            },
            dismissButton = { TextButton(onClick = vm::dismissInvite) { Text("Done") } },
        )
    }

    resetting?.let { m ->
        var password by remember(m.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { resetting = null },
            title = { Text("New password for " + m.displayName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("They are signed out everywhere and use this to log back in. " +
                        "Changes on their phone that have not synced are lost.")
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("8 or more characters") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = password.length >= 8,
                    onClick = {
                        vm.setPassword(m, password)
                        resetting = null
                    },
                ) { Text("Set password") }
            },
            dismissButton = { TextButton(onClick = { resetting = null }) { Text("Cancel") } },
        )
    }

    renaming?.let { m ->
        var name by remember(m.id) { mutableStateOf(m.displayName) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename " + m.displayName) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name shown in the family") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        vm.rename(m.id, name)
                        renaming = null
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }

    removing?.let { m ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove " + m.displayName + "?") },
            text = { Text("They lose access to the household and are signed out. Shared household data stays.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.remove(m.id)
                    removing = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}

private fun shareInvite(context: android.content.Context, code: String, role: String) {
    val text = "Join our family on The Chalkboard. Open the app, tap \"Have an invite? Enter code\" and use code " +
        code + ".\n" + BuildConfig.API_BASE_URL.trimEnd('/') + "/invite?code=" + code +
        if (role == "kid") "\nPick a username when you sign up." else ""
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(send, "Share invite"))
}

@Composable
private fun MemberRow(
    member: MemberDto,
    canManage: Boolean,
    onRole: (String) -> Unit,
    onRemove: () -> Unit,
    onRename: () -> Unit,
    onResetPassword: (() -> Unit)?,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = member.displayName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(text = member.loginName, style = MaterialTheme.typography.bodySmall, color = ChalkPurpleText)
            }
            if (canManage) {
                androidx.compose.foundation.layout.Box {
                    ChalkChipButton(text = roleLabel(member.role), onClick = { menuOpen = true })
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        listOf("admin", "adult", "kid").filter { it != member.role }.forEach { role ->
                            DropdownMenuItem(
                                text = { Text("Make " + roleLabel(role).lowercase()) },
                                onClick = {
                                    menuOpen = false
                                    onRole(role)
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            onClick = {
                                menuOpen = false
                                onRename()
                            },
                        )
                        if (onResetPassword != null) {
                            DropdownMenuItem(
                                text = { Text("Set new password") },
                                onClick = {
                                    menuOpen = false
                                    onResetPassword()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Remove from family") },
                            onClick = {
                                menuOpen = false
                                onRemove()
                            },
                        )
                    }
                }
            } else {
                Text(text = roleLabel(member.role), style = MaterialTheme.typography.labelLarge, color = ChalkPurple)
            }
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth().heightIn(min = MinTapTarget),
    ) {
        Column(modifier = Modifier.padding(14.dp)) { content() }
    }
}
