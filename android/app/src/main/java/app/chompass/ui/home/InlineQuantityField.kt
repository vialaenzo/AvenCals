package app.chompass.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.tabular

/**
 * AvenCals: the amount typed straight into an ingredient's collapsed quantity row (« 150 » g),
 * without opening the wheel. Every parsable value is pushed through [onQuantityChange] as it is
 * typed, so the ingredient's macros follow live. While focused the field keeps its own draft
 * (« 1, » or an emptied field are not reformatted under the cursor); once focus leaves, it shows
 * [quantityText] again, the value the host actually kept.
 *
 * A relative amount (« +50 », « -20 ») is only sent when the field is left or Done is pressed:
 * hosts apply it to the current amount, so sending each keystroke would add 5, then 50.
 */
@Composable
internal fun InlineQuantityField(
    quantityText: String,
    onQuantityChange: (String) -> Unit,
    contentDescription: String,
    enabled: Boolean = true,
    onEditingDone: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(TextFieldValue(quantityText, TextRange(quantityText.length))) }
    LaunchedEffect(quantityText, focused) {
        if (!focused && draft.text != quantityText) {
            draft = TextFieldValue(quantityText, TextRange(quantityText.length))
        }
    }
    val focusManager = LocalFocusManager.current
    Box(
        modifier = modifier
            .widthIn(min = 56.dp)
            .background(AvenTheme.colors.surfaceContainerHigh, RoundedCornerShape(AvenRadius.sm))
            .padding(horizontal = AvenSpace.s8, vertical = AvenSpace.s4),
        contentAlignment = Alignment.Center,
    ) {
        BasicTextField(
            value = draft,
            onValueChange = { next ->
                // Selection-only changes (focus, cursor moves) are not edits.
                val edited = next.text != draft.text
                draft = next
                if (edited && !isRelativeAmount(next.text)) onQuantityChange(next.text)
            },
            enabled = enabled,
            singleLine = true,
            textStyle = AvenType.body.tabular().copy(
                color = AvenTheme.colors.onSurface,
                textAlign = TextAlign.End,
            ),
            cursorBrush = SolidColor(AvenTheme.colors.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .widthIn(min = 40.dp, max = 96.dp)
                .semantics { this.contentDescription = contentDescription }
                .onFocusChanged { state ->
                    if (state.isFocused) {
                        // Select all on entry: typing replaces the amount instead of appending.
                        draft = draft.copy(selection = TextRange(0, draft.text.length))
                    } else if (focused) {
                        if (isRelativeAmount(draft.text)) onQuantityChange(draft.text)
                        onEditingDone?.invoke()
                    }
                    focused = state.isFocused
                },
        )
    }
}

/** « +50 » / « -20 »: an amount relative to the current one, applied once on commit. */
internal fun isRelativeAmount(text: String): Boolean = text.trim().let { it.startsWith("+") || it.startsWith("-") }
