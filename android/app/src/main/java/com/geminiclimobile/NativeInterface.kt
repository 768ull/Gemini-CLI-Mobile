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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun NativeBrandLogo(size: Dp = 28.dp) {
    val context = LocalContext.current
    val bitmap = remember(context) {
        runCatching {
            val encoded = context.assets.open("interface-logo.base64").bufferedReader().use { it.readText() }
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "Logotipo Gemini CLI Mobile",
            modifier = Modifier.size(size),
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            modifier = Modifier.size(size).background(
                Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Color(0xFF3B82F6))),
                RoundedCornerShape(10.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Text("›", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
        }
    }
}

@Composable
internal fun NativeIcon(
    name: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 22.dp
) {
    val vector: ImageVector = when (name) {
        "menu" -> Icons.Outlined.Menu
        "back" -> Icons.Outlined.ArrowBack
        "new-chat", "rename" -> Icons.Outlined.Edit
        "theme", "moon" -> Icons.Outlined.DarkMode
        "sun" -> Icons.Outlined.LightMode
        "oled" -> Icons.Outlined.Brightness6
        "search" -> Icons.Outlined.Search
        "close" -> Icons.Outlined.Close
        "chat" -> Icons.Outlined.ChatBubbleOutline
        "library" -> Icons.Outlined.LibraryBooks
        "palette" -> Icons.Outlined.Palette
        "activity" -> Icons.Outlined.Timeline
        "terminal" -> Icons.Outlined.Code
        "api", "upgrade" -> Icons.Outlined.Bolt
        "settings" -> Icons.Outlined.Settings
        "download" -> Icons.Outlined.Download
        "more" -> Icons.Outlined.MoreVert
        "pin" -> Icons.Outlined.PushPin
        "hide" -> Icons.Outlined.VisibilityOff
        "share" -> Icons.Outlined.Share
        "delete" -> Icons.Outlined.DeleteOutline
        "copy" -> Icons.Outlined.ContentCopy
        "like" -> Icons.Outlined.ThumbUp
        "dislike" -> Icons.Outlined.ThumbDown
        "add", "attach" -> Icons.Outlined.Add
        "camera" -> Icons.Outlined.PhotoCamera
        "image" -> Icons.Outlined.Image
        "file" -> Icons.Outlined.FolderOpen
        "web" -> Icons.Outlined.Language
        "deep", "model" -> Icons.Outlined.Psychology
        "mic" -> Icons.Outlined.Mic
        "send" -> Icons.Outlined.ArrowUpward
        "key" -> Icons.Outlined.Key
        "check" -> Icons.Outlined.Check
        "history" -> Icons.Outlined.History
        else -> Icons.Outlined.Circle
    }
    Icon(
        imageVector = vector,
        contentDescription = null,
        modifier = modifier.size(size),
        tint = tint
    )
}

@Composable
internal fun NativeDrawerLabel(
    icon: String,
    text: String,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        NativeIcon(icon, tint = iconTint, size = 21.dp)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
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
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp)) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            ) {
                label()
            }
        }
    }
}

@Composable
internal fun NativePageHeader(
    title: String,
    buttonScale: Float,
    onBack: () -> Unit,
    onMenu: () -> Unit,
    onNewChat: () -> Unit,
    onCycleTheme: () -> Unit,
    showBack: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onMenu, modifier = Modifier.size(48.dp)) {
                NativeIcon("menu", size = (23f * buttonScale).dp)
            }
            if (showBack) {
                IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) {
                    NativeIcon("back", size = (21f * buttonScale).dp)
                }
            } else {
                NativeBrandLogo(size = 34.dp)
            }
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onNewChat, modifier = Modifier.size(48.dp)) {
                NativeIcon("new-chat", size = (22f * buttonScale).dp)
            }
            IconButton(onClick = onCycleTheme, modifier = Modifier.size(48.dp)) {
                NativeIcon("theme", size = (22f * buttonScale).dp)
            }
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        choices.chunked(2).forEach { rowChoices ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowChoices.forEach { (label, key, color) ->
                    val isSelected = selected == key
                    Surface(
                        modifier = Modifier.weight(1f).clickable { onSelected(key) },
                        shape = RoundedCornerShape(17.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
                            else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(modifier = Modifier.size(42.dp).background(color, CircleShape))
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    }
                }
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
        Triple("sun", "Claro", "light"),
        Triple("moon", "Escuro", "dark"),
        Triple("oled", "OLED", "oled")
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (icon, label, key) ->
            val isSelected = selected == key
            Surface(
                modifier = Modifier.weight(1f).heightIn(min = 82.dp).clickable { onSelected(key) },
                shape = RoundedCornerShape(15.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)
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
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NativeIcon(icon, size = 23.dp)
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
    onClick: () -> Unit,
    iconTint: Color = MaterialTheme.colorScheme.primary
) {
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 88.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(54.dp).background(
                    iconTint.copy(alpha = 0.10f),
                    RoundedCornerShape(15.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                NativeIcon(icon, tint = iconTint, size = 27.dp)
            }
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@Composable
internal fun NativeGradientActionButton(
    text: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier.fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899))))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        NativeIcon(icon, tint = Color.White, size = 20.dp)
        Spacer(modifier = Modifier.size(10.dp))
        Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun NativeStatusChip(
    icon: String,
    label: String,
    onRemove: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NativeIcon(icon, tint = MaterialTheme.colorScheme.primary, size = 16.dp)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            androidx.compose.material3.IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                NativeIcon("close", size = 14.dp)
            }
        }
    }
}
