package org.greensidegaming.chalkboard.ui.settings

import org.greensidegaming.chalkboard.openPrivacyPolicy
import org.greensidegaming.chalkboard.LaunchFlags
import org.greensidegaming.chalkboard.ui.components.pickDinnerTime
import org.greensidegaming.chalkboard.ui.components.formatDinnerTime
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.data.cookbook.ContactRequest
import org.greensidegaming.chalkboard.ChalkboardApp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.horizontalScroll
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Print
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.print.PrintHelper
import org.greensidegaming.chalkboard.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.greensidegaming.chalkboard.ui.theme.AccentOptions
import org.greensidegaming.chalkboard.ui.theme.PremiumThemes
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.filled.Lock
import org.greensidegaming.chalkboard.ui.theme.shiftHue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.greensidegaming.chalkboard.data.billing.isActive
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget
import org.greensidegaming.chalkboard.data.settings.THEME_DARK
import org.greensidegaming.chalkboard.data.settings.THEME_LIGHT
import org.greensidegaming.chalkboard.data.settings.THEME_SYSTEM
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkSurface

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
    val entitlement by viewModel.entitlement.collectAsState()
    val subscribing by viewModel.subscribing.collectAsState()
    val isAdmin by viewModel.isAdmin.collectAsState()
    val billingMessage by viewModel.message.collectAsState()
    val cancelled by viewModel.cancelled.collectAsState()
    val greetingChoice by viewModel.greetingChoice.collectAsState()
    val greetingCustom by viewModel.greetingCustom.collectAsState()
    val appearance by viewModel.appearance.collectAsState()
    val dinnerTime by viewModel.dinnerTime.collectAsState()
    val altitudeFeet by viewModel.altitudeFeet.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ChalkChipButton(
            text = "Back",
            onClick = onBack,
            icon = Icons.AutoMirrored.Filled.ArrowBack,
        )

        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = ChalkInk,
        )

        if (LaunchFlags.PLUS) {
            SectionLabel("CHALKBOARD PLUS")
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when {
                            entitlement.founder -> "Founders - Plus for life"
                            cancelled -> "Plus is cancelled"
                            entitlement.isActive -> "Plus is active"
                            else -> "Free plan"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    Text(
                        text = if (entitlement.founder) {
                            "Thank you for being here from the start. No ads, Chalky and community recipes for your whole family, for good."
                        } else if (entitlement.isActive) {
                            plusStatusLine(cancelled, entitlement.expiresTs)
                        } else {
                            "No ads, plus chat with Chalky and community recipes, for everyone in your family."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkPurpleText,
                    )
                    if (entitlement.founder) {
                        // ponytail: Founders have nothing to buy or manage.
                    } else if (entitlement.isActive) {
                        ChalkChipButton(
                            text = if (cancelled) "Resubscribe in Google Play" else "Manage in Google Play",
                            onClick = {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse("https://play.google.com/store/account/subscriptions?sku=plus&package=${context.packageName}"),
                                    ),
                                )
                            },
                        )
                    } else if (isAdmin) {
                        Button(
                            onClick = { (context as? android.app.Activity)?.let(viewModel::subscribe) },
                            enabled = !subscribing,
                            modifier = Modifier.heightIn(min = MinTapTarget),
                        ) {
                            Text(if (subscribing) "Working..." else "Subscribe")
                        }
                    } else {
                        Text(
                            text = "A family admin can subscribe for everyone.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkPurpleText,
                        )
                    }
                    if (isAdmin && !entitlement.founder) {
                        var founderOpen by remember { mutableStateOf(false) }
                        ChalkChipButton(text = "Have a founder code?", onClick = { founderOpen = true })
                        if (founderOpen) {
                            var code by remember { mutableStateOf("") }
                            androidx.compose.material3.AlertDialog(
                                onDismissRequest = { founderOpen = false },
                                title = { Text("Founder code") },
                                text = {
                                    OutlinedTextField(
                                        value = code,
                                        onValueChange = { code = it.take(64) },
                                        label = { Text("Code") },
                                        singleLine = true,
                                    )
                                },
                                confirmButton = {
                                    org.greensidegaming.chalkboard.ui.components.ChalkTextButton(
                                        onClick = {
                                            founderOpen = false
                                            viewModel.redeemFounder(code)
                                        },
                                        enabled = code.isNotBlank(),
                                    ) { Text("Redeem") }
                                },
                                dismissButton = {
                                    org.greensidegaming.chalkboard.ui.components.ChalkTextButton(onClick = { founderOpen = false }) { Text("Cancel") }
                                },
                            )
                        }
                    }
                    val activity = context as? android.app.Activity
                    val adsOn by org.greensidegaming.chalkboard.ads.Ads.ready.collectAsState()
                    if (!entitlement.isActive && adsOn && activity != null &&
                        org.greensidegaming.chalkboard.ads.Ads.privacyOptionsRequired(activity)
                    ) {
                        ChalkChipButton(
                            text = "Ad privacy choices",
                            onClick = { org.greensidegaming.chalkboard.ads.Ads.showPrivacyOptions(activity) },
                        )
                    }
                    billingMessage?.let {
                        Text(text = it, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
                    }
                }
            }
        }

        SectionLabel("PREFERENCES")
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Dinner time",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = "Shown on tonight's dinner on Home, on this phone.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                ChalkChipButton(
                    text = formatDinnerTime(context, dinnerTime),
                    onClick = { pickDinnerTime(context, dinnerTime, viewModel::setDinnerTime) },
                    large = true,
                )
            }
        }
        Card {
            val prefs = (context.applicationContext as ChalkboardApp).settingsPrefs
            val askChalky by prefs.askChalky.collectAsState(initial = true)
            val scope = rememberCoroutineScope()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ask Chalky shortcuts",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = ChalkInk,
                    )
                    Text(
                        text = "Show them on Home and Family. The icon at the top stays.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkPurpleText,
                    )
                }
                Switch(
                    checked = askChalky,
                    onCheckedChange = { scope.launch { prefs.setAskChalky(it) } },
                    colors = chalkSwitchColors(),
                )
            }
        }
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Home greeting",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = "What Chalkboard calls you at the top of Home.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    listOf(
                        org.greensidegaming.chalkboard.data.settings.GREETING_NAME to "My name",
                        org.greensidegaming.chalkboard.data.settings.GREETING_MAMA to "Mama",
                        org.greensidegaming.chalkboard.data.settings.GREETING_DAD to "Dad",
                        org.greensidegaming.chalkboard.data.settings.GREETING_CUSTOM to "Custom",
                    ).forEach { (value, label) ->
                        ChalkChipButton(
                            text = label,
                            onClick = { viewModel.setGreetingChoice(value) },
                            selected = greetingChoice == value,
                            large = true,
                        )
                    }
                }
                if (greetingChoice == org.greensidegaming.chalkboard.data.settings.GREETING_CUSTOM) {
                    // Typing goes through local state: the saved value arrives a moment later, and
                    // binding the field to it makes the cursor jump to the start.
                    var typed by remember { mutableStateOf("") }
                    var loaded by remember { mutableStateOf(false) }
                    LaunchedEffect(greetingCustom) {
                        if (!loaded && greetingCustom.isNotEmpty()) {
                            typed = greetingCustom
                            loaded = true
                        }
                    }
                    androidx.compose.material3.OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it; viewModel.setGreetingCustom(it) },
                        label = { Text("Name or nickname") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Card {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Altitude",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = "Above about 3,000 ft baking needs changes. Recipes then show tips and can adjust the amounts. Saved on this phone.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    org.greensidegaming.chalkboard.data.cookbook.Altitude.CHOICES.forEach { (feet, label) ->
                        ChalkChipButton(
                            text = label,
                            selected = altitudeFeet == feet,
                            onClick = { viewModel.setAltitude(feet) },
                        )
                    }
                }
            }
        }

        SectionLabel("APPEARANCE AND ACCESSIBILITY")
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Light or dark",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(THEME_SYSTEM to "System", THEME_LIGHT to "Light", THEME_DARK to "Dark").forEach { (mode, label) ->
                        ChalkChipButton(
                            text = label,
                            onClick = { viewModel.setThemeMode(mode) },
                            selected = appearance.themeMode == mode,
                            modifier = Modifier.weight(1f),
                            large = true,
                            compact = true,
                        )
                    }
                }
            }
        }
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Main color",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = "Recolors bars, buttons and backgrounds. Artwork keeps its purple.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AccentOptions.forEach { option ->
                        val selected = appearance.premiumStyle.isEmpty() && appearance.hueShift == option.shift
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(shiftHue(Color(0xFF5B3A9B), option.shift.toFloat()))
                                    .border(if (selected) 4.dp else 1.dp, if (selected) ChalkInk else Color.White, CircleShape)
                                    .semantics { contentDescription = option.name + " main color" }
                                    .clickable { viewModel.setHueShift(option.shift) },
                            ) {
                                if (selected) Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White)
                            }
                            Text(option.name, style = MaterialTheme.typography.labelSmall, color = ChalkInk)
                        }
                    }
                }
                Text(
                    text = "Plus themes",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                val isPlus = entitlement.isActive
                Text(
                    text = if (isPlus) {
                        "Each one sets its own colors, so light or dark does not apply. Pick a color above to go back."
                    } else {
                        "Subscribe to ChalkBoard Plus above to use these."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PremiumThemes.forEach { theme ->
                        val selected = appearance.premiumStyle == theme.id
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(theme.deep, theme.primary)))
                                    .border(if (selected) 4.dp else 1.dp, if (selected) ChalkInk else Color.White, CircleShape)
                                    .semantics { contentDescription = theme.name + " theme" + if (isPlus) "" else ", Plus only" }
                                    .clickable(enabled = isPlus) { viewModel.setPremiumStyle(theme.id) },
                            ) {
                                if (!isPlus) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White)
                                } else if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White)
                                }
                            }
                            Text(theme.name, style = MaterialTheme.typography.labelSmall, color = ChalkInk)
                        }
                    }
                }
            }
        }

        Card {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Text size",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0.85f to "Small", 1f to "Default", 1.15f to "Large", 1.3f to "Larger", 1.5f to "Largest").forEach { (scale, label) ->
                        ChalkChipButton(
                            text = label,
                            onClick = { viewModel.setTextScale(scale) },
                            selected = appearance.textScale == scale,
                            large = true,
                        )
                    }
                }
                Text(
                    text = "Preview: Dinner is at ${formatDinnerTime(context, dinnerTime)} tonight.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkInk,
                )
            }
        }

        Card {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ToggleRow("High contrast", "Darker text and clear borders for easier reading.", appearance.highContrast, viewModel::setHighContrast)
                ToggleRow("Larger buttons", "Bigger tap targets across the app.", appearance.largeTargets, viewModel::setLargeTargets)
            }
        }

        SectionLabel("PRINTABLE STICKERS")
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Print a full-page Chalky on sticker paper, then cut out your own stickers.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    StickerOption("Classroom", R.drawable.sticker_classroom)
                    StickerOption("Kitchen", R.drawable.sticker_kitchen)
                }
            }
        }

        if (LaunchFlags.CONTACT_FORM) {
            SectionLabel("CONTACT US")
            Card { ContactForm() }
        }

        SectionLabel("HELP")
        Card {
            val scope = rememberCoroutineScope()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Read how every part of the app works, or see the intro tour again.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                ChalkChipButton(text = "How-to guide", onClick = { org.greensidegaming.chalkboard.openGuide(context) }, large = true)
                ChalkChipButton(
                    text = "Replay intro tour",
                    onClick = {
                        scope.launch { (context.applicationContext as org.greensidegaming.chalkboard.ChalkboardApp).settingsPrefs.replayTour() }
                    },
                    large = true,
                )
            }
        }

        SectionLabel("PRIVACY")
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Your family's information is not shown to other families.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
                ChalkChipButton(text = "Privacy policy", onClick = { openPrivacyPolicy(context) }, large = true)
            }
        }

        SectionLabel("FAMILIES")
        Card { FamiliesSection() }

        SectionLabel("ACCOUNT")
        Card { DeleteAccountSection() }
    }
}

@Composable
private fun ContactForm() {
    val app = LocalContext.current.applicationContext as ChalkboardApp
    val scope = rememberCoroutineScope()
    var message by rememberSaveable { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Send us a message. We may reply to your account email.",
            style = MaterialTheme.typography.labelSmall,
            color = ChalkPurpleText,
        )
        OutlinedTextField(
            value = message,
            onValueChange = {
                message = it.take(4000)
                status = null
            },
            placeholder = { Text("Your message") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp),
        )
        ChalkChipButton(
            text = if (sending) "Sending..." else "Send message",
            enabled = !sending && message.isNotBlank(),
            large = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                sending = true
                scope.launch {
                    val code = runCatching { app.api.contact(ContactRequest(message.trim())).code() }.getOrNull()
                    status = when (code) {
                        204 -> "Sent. Thank you!"
                        429 -> "Too many messages. Try again in an hour."
                        else -> "Could not send. Your message is still here, so try again later."
                    }
                    if (code == 204) message = ""
                    sending = false
                }
            },
        )
        status?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium, color = ChalkInk) }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChalkPurpleWash,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
        ),
        color = ChalkInk,
        textAlign = TextAlign.Start,
    )
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = ChalkInk,
            )
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = ChalkPurpleText)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = chalkSwitchColors())
    }
}

@Composable
private fun chalkSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = ChalkPurple,
    checkedThumbColor = ChalkOnPurple,
    uncheckedTrackColor = ChalkSurface,
    uncheckedThumbColor = ChalkPurple,
    uncheckedBorderColor = ChalkPurple,
)

@Composable
private fun StickerOption(name: String, @DrawableRes image: Int) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Image(
            painter = painterResource(image),
            contentDescription = "Chalky in the $name, sticker preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(140.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, ChalkBorder, RoundedCornerShape(16.dp)),
        )
        ChalkChipButton(
            text = "Print $name",
            onClick = {
                val bitmap = BitmapFactory.decodeResource(context.resources, image)
                PrintHelper(context).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }
                    .printBitmap("Chalky $name sticker", bitmap)
            },
            icon = Icons.Filled.Print,
            large = true,
        )
    }
}

// Cancelling stops renewal; Plus keeps working until the paid period ends.
internal fun plusStatusLine(cancelled: Boolean, expiresTs: Long): String {
    val date = if (expiresTs > 0) {
        java.time.format.DateTimeFormatter.ofPattern("MMM d").format(
            java.time.Instant.ofEpochMilli(expiresTs).atZone(java.time.ZoneId.systemDefault()),
        )
    } else {
        null
    }
    return when {
        cancelled && date != null -> "Ends $date. Resubscribe to keep no ads, Chalky and community recipes."
        cancelled -> "Ends at the end of this billing period. Resubscribe to keep no ads, Chalky and community recipes."
        date != null -> "Active through $date. Thanks for supporting the family board."
        else -> "Thanks for supporting the family board."
    }
}
