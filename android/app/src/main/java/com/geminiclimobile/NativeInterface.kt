package com.geminiclimobile

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun NativeBrandLogo(size: androidx.compose.ui.unit.Dp = 28.dp) {
    val context = LocalContext.current
    val bitmap = remember(context) {
        runCatching {
            val encoded = context.assets.open("interface-logo.base64").bufferedReader().use { it.readText() }
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = "Logotipo Gemini CLI Mobile", modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Fit)
    } else {
        Box(modifier = Modifier.size(size).background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Color(0xFF3B82F6))), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
            Text("✦", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
@Composable
internal fun NativeDrawerItem(
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f) else Color.Transparent
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            ) { label() }
        }
    }
}

@Composable
internal fun NativePageHeader(
    title: String,
    buttonScale: Float,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    onTerminal: () -> Unit,
    onNewChat: () -> Unit,
    onCycleTheme: () -> Unit,
    showBack: Boolean = true,
    subtitle: String = "Gemini CLI Mobile",
    modelSelector: @Composable () -> Unit = {}
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            androidx.compose.material3.TextButton(
                onClick = onMenu,
                modifier = Modifier.size(48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) { Text("☰", fontSize = (20f * buttonScale).sp, maxLines = 1) }
            if (showBack) {
                androidx.compose.material3.TextButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) { Text("‹", fontSize = (25f * buttonScale).sp, maxLines = 1) }
            }
            if (!showBack) NativeBrandLogo(size = 30.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                modelSelector()
            }
            androidx.compose.material3.TextButton(
                onClick = onTerminal,
                modifier = Modifier.size(48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) { Text("CLI", fontSize = (12f * buttonScale).sp, maxLines = 1) }
            androidx.compose.material3.TextButton(
                onClick = onNewChat,
                modifier = Modifier.size(48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) { Text("＋", fontSize = (24f * buttonScale).sp, maxLines = 1) }
            androidx.compose.material3.TextButton(
                onClick = onCycleTheme,
                modifier = Modifier.size(48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) { Text("◐", fontSize = (20f * buttonScale).sp, maxLines = 1) }
        }
    }
}

private fun accentColorFor(key: String): Color = when (key) {
    "purple" -> Color(0xFF8B5CF6)
    "blue" -> Color(0xFF3B82F6)
    "green" -> Color(0xFF10B981)
    "pink" -> Color(0xFFEC4899)
    else -> Color(0xFF8B5CF6)
}

@Composable
internal fun AccentChoiceGrid(
    selected: String,
    onSelected: (String) -> Unit
) {
    val choices = listOf(
        Triple("Lilás", "purple", accentColorFor("purple")),
        Triple("Azul", "blue", accentColorFor("blue")),
        Triple("Verde", "green", accentColorFor("green")),
        Triple("Rosa", "pink", accentColorFor("pink"))
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.chunked(2).forEach { rowChoices ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowChoices.forEach { (label, key, color) ->
                    val isSelected = selected == key
                    Surface(
                        modifier = Modifier.weight(1f).clickable { onSelected(key) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                            else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(28.dp).background(color, CircleShape)
                            )
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
                if (rowChoices.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun ThemeChoiceRow(
    selected: String,
    onSelected: (String) -> Unit
) {
    val choices = listOf(
        Triple("☀️", "Claro", "light"),
        Triple("🌙", "Escuro", "dark"),
        Triple("⚫", "OLED", "oled")
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (icon, label, key) ->
            val isSelected = selected == key
            Surface(
                modifier = Modifier.weight(1f).clickable { onSelected(key) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                    else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (isSelected) 1.5.dp else 1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(icon, fontSize = 18.sp)
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
internal fun NativeFeatureCard(
    modifier: Modifier = Modifier,
    icon: String,
    title: String,
    description: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 132.dp),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(icon, fontSize = 25.sp, maxLines = 1)
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
