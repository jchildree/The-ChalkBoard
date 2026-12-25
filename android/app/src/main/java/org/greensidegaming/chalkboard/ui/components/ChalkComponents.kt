package org.greensidegaming.chalkboard.ui.components

import org.greensidegaming.chalkboard.ui.theme.ChalkboardTypography
import org.greensidegaming.chalkboard.ui.theme.ChalkError
import org.greensidegaming.chalkboard.ui.theme.CaveatFamily
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.ui.theme.CaveatDisplay
import org.greensidegaming.chalkboard.ui.theme.ChalkSurface
import org.greensidegaming.chalkboard.ui.theme.ChalkOnPurple
import org.greensidegaming.chalkboard.ui.theme.Appearance
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleLight
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val shape = RoundedCornerShape(28.dp)
    val fill = if (enabled) {
        Brush.linearGradient(if (Appearance.dark) listOf(ChalkPurple, ChalkPurple) else listOf(ChalkPurpleLight, ChalkPurple))
    } else {
        Brush.linearGradient(listOf(ChalkBorder, ChalkBorder))
    }
    val clickable = if (enabled && !loading) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(fill)
            .then(clickable)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// Compact pill that reads as a button: white fill, purple outline, soft shadow.
@Composable
fun ChalkChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onDark: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean = false,
    compact: Boolean = false,
    large: Boolean = false,
    danger: Boolean = false,
) {
    val accent = if (danger) ChalkError else ChalkPurple
    val content = if (onDark) Color.White else if (selected) ChalkOnPurple else accent
    // Cursive headings are fine; cursive button labels are hard to read at this size.
    val largeStyle = if (Appearance.premium?.headingFont == CaveatFamily) {
        ChalkboardTypography.titleMedium
    } else {
        MaterialTheme.typography.titleMedium
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp),
        color = if (selected) ChalkPurple else if (onDark) Color.White.copy(alpha = 0.16f) else ChalkSurface,
        border = BorderStroke(1.5.dp, if (onDark) Color.White else accent),
        shadowElevation = if (onDark) 0.dp else 2.dp,
        modifier = modifier.heightIn(min = if (large) 56.dp else MinTapTarget),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else if (large) 22.dp else 16.dp, vertical = if (large) 12.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp, Alignment.CenterHorizontally),
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
            Text(
                text = text,
                style = (if (large) largeStyle else if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge).copy(fontWeight = FontWeight.ExtraBold),
                color = content,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// Drop-in for TextButton: same call shape, drawn as an outlined pill.
@Composable
fun ChalkTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp),
        color = ChalkSurface,
        contentColor = ChalkPurple,
        border = BorderStroke(1.5.dp, ChalkPurple),
        shadowElevation = 2.dp,
        modifier = modifier
            .heightIn(min = MinTapTarget)
            .then(if (enabled) Modifier else Modifier.alpha(0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
fun ChalkRoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ChalkSurface,
        border = BorderStroke(1.5.dp, ChalkPurple),
        shadowElevation = 2.dp,
        modifier = modifier.size(MinTapTarget),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = ChalkPurple, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun ChalkCloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = ChalkSurface,
        border = BorderStroke(1.5.dp, ChalkPurple),
        shadowElevation = 2.dp,
        modifier = modifier.size(MinTapTarget),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = ChalkPurple, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = ChalkPurpleText)
    }
}

@Composable
fun ChalkTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ChalkPurple,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun ChalkCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 6.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun ChalkBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Text(text = text, style = MaterialTheme.typography.labelSmall, color = contentColor)
    }
}

@Composable
fun ScreenScaffold(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // Always scrolls, and stays clear of the status bar, navigation bar and keyboard.
    val column = Modifier
        .fillMaxSize()
        .safeDrawingPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 16.dp)
    Column(
        modifier = modifier.then(column),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            Text(text = title, style = CaveatDisplay, color = ChalkPurple)
            Spacer(modifier = Modifier.height(24.dp))
        }
        content()
    }
}

// Segments move to a second line instead of breaking a word when the text is large.
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SegmentedControl(selected: Int, options: List<String>, onSelect: (Int) -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(ChalkPurpleWash)
            .padding(4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                modifier = Modifier
                    // Full width of its label, so a segment that does not fit moves down whole.
                    .width(IntrinsicSize.Max)
                    .heightIn(min = MinTapTarget)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (active) ChalkPurple else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    maxLines = 1,
                    softWrap = false,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (active) ChalkOnPurple else ChalkPurpleText,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
