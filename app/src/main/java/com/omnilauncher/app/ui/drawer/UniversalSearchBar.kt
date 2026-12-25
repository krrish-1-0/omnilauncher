package com.omnilauncher.app.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.search.SearchResult
import com.omnilauncher.app.themeengine.LocalOmniTheme

@Composable
fun UniversalSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    results: List<SearchResult>,
    onShortcutClick: (SearchResult.Shortcut) -> Unit,
    onWebSearchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOmniTheme.current
    val clipboard = LocalClipboardManager.current
    val mathResults = results.filterIsInstance<SearchResult.MathOrUnit>()
    val shortcutResults = results.filterIsInstance<SearchResult.Shortcut>()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(theme.surfaceGlassColor)
                .border(1.2.dp, theme.primaryAccentColor.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = theme.primaryAccentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text("Search apps, shortcuts, math, web…", color = theme.textSecondaryColor, fontSize = 14.sp)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = theme.textPrimaryColor, fontSize = 15.sp),
                    cursorBrush = SolidColor(theme.primaryAccentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear, modifier = Modifier.size(28.dp).clip(CircleShape)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = theme.textPrimaryColor, modifier = Modifier.size(16.dp))
                }
            }
        }

        mathResults.forEach { math ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(theme.primaryAccentColor.copy(alpha = 0.16f))
                    .border(1.dp, theme.primaryAccentColor.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .clickable { clipboard.setText(AnnotatedString(math.formattedAnswer)) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Calculate, contentDescription = null, tint = theme.primaryAccentColor)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(math.expression, color = theme.textSecondaryColor, fontSize = 12.sp)
                    Text("= ${math.formattedAnswer}", color = theme.textPrimaryColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = theme.primaryAccentColor, modifier = Modifier.size(18.dp))
            }
        }

        if (shortcutResults.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shortcutResults) { sc ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(theme.surfaceGlassColor)
                            .border(1.dp, theme.secondaryAccentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable { onShortcutClick(sc) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shortcut, contentDescription = null, tint = theme.secondaryAccentColor, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${sc.appLabel}: ${sc.label}", color = theme.textPrimaryColor, fontSize = 12.sp)
                    }
                }
            }
        }

        if (query.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(theme.surfaceGlassColor.copy(alpha = 0.7f))
                    .clickable { onWebSearchClick(query.trim()) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = theme.primaryAccentColor, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Search web for \"${query.trim()}\"", color = theme.textPrimaryColor, fontSize = 13.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}
