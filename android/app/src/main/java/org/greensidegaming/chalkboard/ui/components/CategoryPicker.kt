package org.greensidegaming.chalkboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash

val DefaultCategories = listOf(
    "Produce", "Dairy", "Meat", "Seafood", "Bakery", "Pantry", "Spices", "Condiments", "Frozen", "Household",
)

/**
 * Pick a suggested category or type your own; both edit the same value.
 * compact = one text field with a dropdown arrow; otherwise suggestion chips above the field.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    choices: List<String> = DefaultCategories,
    label: String = "Category",
    compact: Boolean = false,
) {
    if (compact) {
        var open by remember { mutableStateOf(false) }
        Box(modifier = modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label) },
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { open = true }) {
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose category")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            val scroll = rememberScrollState()
            val thumb = ChalkPurple.copy(alpha = 0.55f)
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                scrollState = scroll,
                modifier = Modifier
                    .heightIn(max = 336.dp)
                    .background(ChalkPurpleWash)
                    .drawWithContent {
                        drawContent()
                        if (scroll.maxValue > 0) {
                            val trackH = size.height
                            val thumbH = trackH * trackH / (trackH + scroll.maxValue)
                            val top = (trackH - thumbH) * scroll.value / scroll.maxValue
                            drawRoundRect(
                                color = thumb,
                                topLeft = Offset(size.width - 8.dp.toPx(), top),
                                size = Size(4.dp.toPx(), thumbH),
                                cornerRadius = CornerRadius(2.dp.toPx()),
                            )
                        }
                    },
            ) {
                choices.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(choice) },
                        onClick = {
                            open = false
                            onValueChange(choice)
                        },
                    )
                }
            }
        }
        return
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            choices.forEach { choice ->
                val selected = value.trim().equals(choice, ignoreCase = true)
                ChalkChipButton(
                    text = choice,
                    selected = selected,
                    compact = true,
                    onClick = { onValueChange(if (selected) "" else choice) },
                )
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
