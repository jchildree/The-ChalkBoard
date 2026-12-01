package org.greensidegaming.chalkboard.ui.cookbook

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.ui.theme.ChalkWarn
import org.greensidegaming.chalkboard.ui.theme.Appearance

private val IngredientColor get() = ChalkPurple
private val CookwareColor get() = ChalkWarn
private val TimerColor get() = Color(if (Appearance.dark) 0xFF6FD0D0 else 0xFF2A8B8B)
private val MetaColor get() = ChalkPurpleText

class CooklangVisualTransformation : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val annotated = buildAnnotatedString {
            append(raw)
            INGREDIENT.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = IngredientColor), m.range.first, m.range.last + 1)
            }
            COOKWARE.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = CookwareColor), m.range.first, m.range.last + 1)
            }
            TIMER.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = TimerColor), m.range.first, m.range.last + 1)
            }
            METADATA.findAll(raw).forEach { m ->
                addStyle(
                    SpanStyle(color = MetaColor, fontStyle = FontStyle.Italic),
                    m.range.first,
                    m.range.last + 1,
                )
            }
        }
        return TransformedText(annotated, OffsetMapping.Identity)
    }

    companion object {
        private val INGREDIENT = Regex("""@\w[\w\s]*(\{[^}]*\})?""")
        private val COOKWARE = Regex("""#\w[\w\s]*(\{[^}]*\})?""")
        private val TIMER = Regex("""~\{[^}]*\}""")
        private val METADATA = Regex("""^>>\s*.+:.+$""", RegexOption.MULTILINE)
    }
}

@Composable
fun CooklangEditor(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val transformation = remember { CooklangVisualTransformation() }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        visualTransformation = transformation,
        textStyle = TextStyle(color = ChalkInk),
        cursorBrush = SolidColor(ChalkPurple),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp),
    )
}
