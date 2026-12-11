package app.chompass.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Two-option segmented control, e.g. metric/imperial unit switches. It is a
 * [ChompassSegmentedTabs] that wraps its labels unless [modifier] sets a width.
 */
@Composable
fun UnitToggle(
    leftLabel: String,
    rightLabel: String,
    isLeft: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    ChompassSegmentedTabs(
        options = listOf(true, false),
        selected = isLeft,
        onSelect = onSelect,
        label = { left -> if (left) leftLabel else rightLabel },
        modifier = modifier,
        fillWidth = false,
    )
}
