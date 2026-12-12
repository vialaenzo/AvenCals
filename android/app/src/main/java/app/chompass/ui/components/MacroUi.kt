package app.chompass.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import app.chompass.R
import app.chompass.models.MacroValueFormatter
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenTheme
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.MacroKind
import app.chompass.ui.theme.tabular

@Composable
fun MacroChip(
    kind: MacroKind,
    value: Double,
    modifier: Modifier = Modifier,
) {
    val color = kind.color()
    val glyph = stringResource(kind.glyphRes())
    Box(
        modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            "$glyph ${macroGramsText(value)}",
            style = AvenType.overline,
            fontWeight = FontWeight.SemiBold,
            // R21: carbs letters read macro-carbs-text.
            color = kind.textColor(),
        )
    }
}

/**
 * Macro letters of the design v3 mockup (`A.mac`): « 12P 30G 8L », each
 * gram value in tabular figures in [color], followed by its localized letter
 * ([MacroKind.glyphRes]: P / G / L in French, P / C / F in English) in bold
 * in the macro's text tone ([MacroKind.textColor]: `macro-carbs-text` for
 * carbs). One accessibility node reads the full names (« Protéines : 12 g,
 * … »).
 *
 * @param style `caption` by default (food rows, meal headers).
 * @param spacing gap between two macros (8 in rows, 12 in summary cards).
 */
@Composable
fun MacroLetters(
    protein: Double,
    carbs: Double,
    fat: Double,
    modifier: Modifier = Modifier,
    style: TextStyle = AvenType.caption,
    color: Color = AvenTheme.colors.onSurfaceVariant,
    spacing: Dp = AvenSpace.s8,
) {
    val macros = listOf(
        MacroKind.PROTEIN to protein,
        MacroKind.CARBS to carbs,
        MacroKind.FAT to fat,
    )
    val description = listOf(
        stringResource(R.string.macro_protein_format, gramsText(protein)),
        stringResource(R.string.macro_carbs_format, gramsText(carbs)),
        stringResource(R.string.macro_fat_format, gramsText(fat)),
    ).joinToString(", ")
    val numberStyle = style.tabular()
    Row(
        modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        macros.forEach { (kind, grams) ->
            val letter = stringResource(kind.glyphRes())
            val letterColor = kind.textColor()
            Text(
                buildAnnotatedString {
                    append(MacroValueFormatter.string(grams))
                    // Hair space: the mockup's 2 px between the value and its letter.
                    append('\u200A')
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = letterColor)) {
                        append(letter)
                    }
                },
                style = numberStyle,
                color = color,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
