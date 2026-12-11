package app.chompass.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.chompass.ui.components.AvenBanner
import app.chompass.ui.components.AvenBannerVariant
import app.chompass.ui.components.AvenInlineSnackbar
import app.chompass.ui.components.ChompassSheetDefaults
import app.chompass.ui.components.glassMenuColor
import app.chompass.ui.theme.AppThemeColor
import app.chompass.ui.theme.AvenSpace
import app.chompass.ui.theme.AvenType
import app.chompass.ui.theme.ChompassTheme

/*
 * Previews of the sheet template and messages (design system step 5, the
 * Android half of the sheet / banner / snackbar states in
 * web/app/dev/components.html). Light and dark, plum accent.
 */

@Composable
private fun SheetFrame(content: @Composable () -> Unit) {
    ChompassTheme(themeColor = AppThemeColor.PLUM, useDynamicColor = false) {
        Surface(color = ChompassSheetDefaults.containerColor) {
            Column(verticalArrangement = Arrangement.spacedBy(AvenSpace.s12)) {
                content()
            }
        }
    }
}

@Preview(name = "Sheet chrome light", showBackground = true, widthDp = 360)
@Preview(name = "Sheet chrome dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SheetChromePreview() {
    SheetFrame {
        SheetReviewToolbar(title = "Vérifier l'aliment", onCancel = {}, primaryLabel = "Journal", onPrimary = {})
        SheetReviewToolbar(title = "Lebensmittel überprüfen und speichern", onCancel = {})
        Column(
            Modifier.padding(horizontal = AvenSpace.s16),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            SheetPillRow(onClick = {}) {
                Text("Repas", style = AvenType.body, modifier = Modifier.weight(1f))
                Text("Déjeuner", style = AvenType.numSm)
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
            }
            SheetPillCard {
                SheetPillRow {
                    Text("Protéines", style = AvenType.body, modifier = Modifier.weight(1f))
                    Text("32 g", style = AvenType.numSm)
                }
                SheetHairline()
                SheetPillRow {
                    Text("Glucides", style = AvenType.body, modifier = Modifier.weight(1f))
                    Text("48 g", style = AvenType.numSm)
                }
            }
        }
        Spacer(Modifier.padding(AvenSpace.s8))
        SheetStickyPrimaryBar(
            primaryLabel = "Ajouter au journal",
            onPrimary = {},
            textActionLabel = "Enregistrer en favori",
            onTextAction = {},
        )
        SheetStickyPrimaryBar(primaryLabel = "Enregistrer", onPrimary = {}, primaryLoading = true)
    }
}

@Preview(name = "Menu items", showBackground = true, widthDp = 280)
@Composable
private fun SheetMenuItemsPreview() {
    ChompassTheme(themeColor = AppThemeColor.PLUM, useDynamicColor = false) {
        Surface(color = glassMenuColor()) {
            Column {
                SheetGlassDropdownMenuItem(label = "Petit-déjeuner", reserveSelectionSlot = true, onClick = {})
                SheetGlassDropdownMenuItem(label = "Déjeuner", selected = true, reserveSelectionSlot = true, onClick = {})
                SheetGlassDropdownMenuItem(label = "Supprimer", leadingIcon = Icons.Filled.Delete, destructive = true, onClick = {})
            }
        }
    }
}

@Preview(name = "Messages light", showBackground = true, widthDp = 360)
@Preview(name = "Messages dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MessagesPreview() {
    SheetFrame {
        Column(
            Modifier.padding(AvenSpace.s16),
            verticalArrangement = Arrangement.spacedBy(AvenSpace.s8),
        ) {
            AvenBanner(text = "Astuce : photographiez l'assiette de haut.", icon = Icons.Outlined.Info)
            AvenBanner(
                text = "3 valeurs manquantes à compléter",
                variant = AvenBannerVariant.Highlight,
                icon = Icons.Filled.AutoAwesome,
                onDismiss = {},
            )
            AvenBanner(
                text = "Tous les ingrédients ont été retirés",
                variant = AvenBannerVariant.Warning,
                icon = Icons.Outlined.Info,
            )
            AvenBanner(
                text = "Open Food Facts est injoignable",
                variant = AvenBannerVariant.Error,
                actionLabel = "Réessayer",
                onAction = {},
            )
            AvenInlineSnackbar(message = "« Course à pied » supprimée", icon = Icons.Filled.CheckCircle)
            AvenInlineSnackbar(message = "Aliment supprimé", actionLabel = "Annuler", onAction = {})
        }
    }
}
