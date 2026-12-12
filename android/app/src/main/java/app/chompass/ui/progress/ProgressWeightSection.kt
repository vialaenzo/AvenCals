package app.chompass.ui.progress

import app.chompass.ui.theme.AvenTheme
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.chompass.models.UnitFormat
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.AvenRadius
import app.chompass.ui.components.rememberHatchBrush
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape

internal fun formatWeight(kg: Double, useMetric: Boolean): String =
    UnitFormat.weight(kg, useMetric)

internal fun formatWeightChange(deltaKg: Double, useMetric: Boolean): String {
    val displayValue = if (useMetric) deltaKg else UnitFormat.kgToLbs(deltaKg)
    val unit = if (useMetric) "kg" else "lbs"
    return "${UnitFormat.signedDelta(displayValue)} $unit"
}

@Composable
internal fun LegendSwatch(
    color: Color,
    label: String,
    dashed: Boolean = false,
    /** Hollow 8dp ring — raw readings drawn without a connecting line. */
    dot: Boolean = false,
    /** 12dp hatched tile — the chart's hatched bands (untracked days). */
    hatched: Boolean = false,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hatched) {
            Box(
                Modifier
                    .size(12.dp)
                    .background(rememberHatchBrush(color), RoundedCornerShape(AvenRadius.xs))
            )
        } else if (dot) {
            Box(
                Modifier
                    .size(8.dp)
                    .border(2.dp, color, CircleShape)
            )
        } else if (dashed) {
            Canvas(Modifier.width(18.dp).height(3.dp)) {
                drawLine(
                    color = color,
                    start = androidx.compose.ui.geometry.Offset(0f, size.height / 2f),
                    end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2f),
                    strokeWidth = size.height,
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
            }
        } else {
            Canvas(Modifier.width(18.dp).height(3.dp)) {
                drawLine(
                    color = color,
                    start = androidx.compose.ui.geometry.Offset(0f, size.height / 2f),
                    end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2f),
                    strokeWidth = size.height,
                )
            }
        }
        Text(label, style = AvenType.caption, color = AvenTheme.colors.onSurfaceVariant)
    }
}
