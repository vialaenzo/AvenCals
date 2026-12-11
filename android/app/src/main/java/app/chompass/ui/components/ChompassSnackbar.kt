package app.chompass.ui.components

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import app.chompass.ui.theme.AvenSize
import app.chompass.ui.theme.AvenTheme

/**
 * Themed, swipe-dismissable [SnackbarHost] (Snackbar, design system step 5):
 * opaque `surface-container-highest` (never glass, to stay readable over
 * anything), `radius-lg`, hairline `outline-variant`, `body` text and a
 * `primary` text action; left/right swipe dismisses like a timeout
 * (`SnackbarResult.Dismissed`).
 *
 * Solid by design — it composes inside the `bottomBarHazeSource` Box in
 * ChompassNavHost, so a haze effect here would blur itself.
 */
@Composable
fun ChompassSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data ->
        key(data) { // fresh swipe state per snackbar instance
            val dismissState = rememberSwipeToDismissBoxState(
                confirmValueChange = { value ->
                    if (value != SwipeToDismissBoxValue.Settled) {
                        data.dismiss()
                        true
                    } else {
                        false
                    }
                },
            )
            SwipeToDismissBox(
                state = dismissState,
                backgroundContent = {},
            ) {
                val colors = AvenTheme.colors
                Snackbar(
                    snackbarData = data,
                    modifier = Modifier.border(AvenSize.hairline, colors.outlineVariant, MaterialTheme.shapes.large),
                    shape = MaterialTheme.shapes.large,
                    containerColor = colors.surfaceContainerHighest,
                    contentColor = colors.onSurface,
                    actionColor = colors.primary,
                    actionContentColor = colors.primary,
                    dismissActionContentColor = colors.onSurfaceVariant,
                )
            }
        }
    }
}
