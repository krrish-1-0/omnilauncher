package com.omnilauncher.app.ui.customizer

import com.omnilauncher.app.ui.design.components.OmniFilterChip

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.IconShapeMask
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.ui.design.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioBottomSheet(
    settings: LauncherSettings,
    onUpdateSettings: (LauncherSettings) -> Unit,
    onOpenThemeHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalOmniTheme.current
    var draft by remember(settings) { mutableStateOf(settings) }
    val gridPresets = listOf(4 to 4, 4 to 5, 5 to 5, 5 to 6, 6 to 7)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.Transparent,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .navigationBarsPadding()
                .omniGlassSurface(shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp, bottomStart = 20.dp, bottomEnd = 20.dp), strong = true)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.width(40.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.24f)))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live Theme Studio", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(theme.primaryAccentColor.copy(alpha = 0.18f))
                        .border(0.75.dp, theme.primaryAccentColor.copy(alpha = 0.45f), CircleShape)
                        .omniPressScale(0.94f, onClick = onOpenThemeHub)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = theme.primaryAccentColor, modifier = Modifier.size(14.dp))
                    Text("Theme Hub", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // Quick Pill Toggles
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OmniFilterChip("Material You", draft.dynamicMaterialYou, { draft = draft.copy(dynamicMaterialYou = !draft.dynamicMaterialYou) }, Modifier.weight(1f))
                OmniFilterChip("Mono Icons", draft.monochromeIcons, { draft = draft.copy(monochromeIcons = !draft.monochromeIcons) }, Modifier.weight(1f))
                OmniFilterChip("Hide Labels", draft.hideIconLabels, { draft = draft.copy(hideIconLabels = !draft.hideIconLabels) }, Modifier.weight(1f))
            }

            // Icon Shape Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Icon Shape", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(IconShapeMask.ALL) { shape ->
                        OmniFilterChip(shape.replace('_', ' '), draft.iconShape == shape, { draft = draft.copy(iconShape = shape) })
                    }
                }
            }

            // Grid Density Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Home Grid Density", color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(gridPresets) { (cols, rows) ->
                        OmniFilterChip("${cols}×${rows}", draft.gridColumns == cols && draft.gridRows == rows, { draft = draft.copy(gridColumns = cols, gridRows = rows) })
                    }
                }
            }

            // Icon Scale Slider
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Icon Scale", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(String.format(Locale.US, "%.2fx", draft.iconSizeScale), color = theme.primaryAccentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Slider(value = draft.iconSizeScale, onValueChange = { draft = draft.copy(iconSizeScale = it) }, valueRange = 0.7f..1.3f)
            }

            // Full Settings Shortcut
            OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(vertical = 4.dp)) {
                OmniPreferenceRow(
                    icon = Icons.Rounded.Settings,
                    iconTint = theme.primaryAccentColor,
                    title = "All Launcher Settings",
                    subtitle = "smooth transitions, clocks, hidden vault & backup",
                    onClick = onOpenSettings
                )
            }

            // Footer Actions
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .omniPressScale(0.95f) { draft = LauncherSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Reset", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(theme.primaryAccentColor)
                        .omniPressScale(0.95f) {
                            onUpdateSettings(draft)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Apply", color = Color(0xFF070B12), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
