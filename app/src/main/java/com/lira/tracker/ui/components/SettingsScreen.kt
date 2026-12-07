package com.lira.tracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lira.tracker.data.model.ArtistEntity
import com.lira.tracker.data.preferences.AppPreferences
import com.lira.tracker.data.repository.ArtistSearchResult
import com.lira.tracker.ui.theme.DeltaPositive
import com.lira.tracker.ui.theme.LiraCoralPrimary
import com.lira.tracker.ui.theme.WavePrimary
import com.lira.tracker.ui.theme.WaveSecondary

@Composable
fun SettingsScreen(
    artists: List<ArtistEntity>,
    currentArtistId: String,
    isDarkTheme: Boolean,
    currentStyle: String,
    isYandexAuthorized: Boolean,
    searchResults: List<ArtistSearchResult>,
    isSearching: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectArtist: (artistId: String) -> Unit,
    onAddArtist: (artistId: String, name: String, avatarUrl: String) -> Unit,
    onRenameArtist: (artistId: String, newName: String) -> Unit,
    onResetArtistHistory: (artistId: String) -> Unit,
    onDeleteArtist: (artist: ArtistEntity) -> Unit,
    onToggleTheme: (isDark: Boolean) -> Unit,
    onSelectStyle: (style: String) -> Unit,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
    onYandexLoginClick: () -> Unit,
    onYandexLogoutClick: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showManualAdd by remember { mutableStateOf(false) }
    var newArtistName by remember { mutableStateOf("") }
    var newArtistId by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    var artistPendingDelete by remember { mutableStateOf<ArtistEntity?>(null) }
    var artistPendingEdit by remember { mutableStateOf<ArtistEntity?>(null) }
    var artistPendingReset by remember { mutableStateOf<ArtistEntity?>(null) }

    val themeSurface = MaterialTheme.colorScheme.surface
    val themeSurfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val themeOnSurface = MaterialTheme.colorScheme.onSurface
    val themeOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val themeOutline = MaterialTheme.colorScheme.outline
    val themePrimary = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // ------------------ БЛОК 1: АРТИСТЫ И ПОИСК ------------------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = themeSurface),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.horizontalGradient(listOf(themeOutline.copy(alpha = 0.6f), themeOutline.copy(alpha = 0.6f)))
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(themePrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = themePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Артисты",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeOnSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Список добавленных артистов
                artists.forEach { artist ->
                    val isSelected = artist.artistId == currentArtistId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) themePrimary else themeOutline.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .background(if (isSelected) themePrimary.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable { onSelectArtist(artist.artistId) }
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            RemoteCoverImage(
                                url = artist.avatarUrl,
                                fallbackText = artist.name.take(2).uppercase(),
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape),
                                fallbackBg = if (isSelected) themePrimary else themeSurfaceVariant,
                                fallbackTextColor = if (isSelected) Color.White else themeOnSurface,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = themeOnSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "ID: ${artist.artistId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = themeOnSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { artistPendingEdit = artist },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Редактировать артиста",
                                    tint = themeOnSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }

                            if (artists.size > 1) {
                                IconButton(
                                    onClick = { artistPendingDelete = artist },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Удалить артиста",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Поиск артиста по имени",
                    style = MaterialTheme.typography.bodyMedium,
                    color = themeOnSurfaceVariant,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        onSearchQueryChange(it)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Введите имя исполнителя...", color = themeOnSurfaceVariant.copy(alpha = 0.6f)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = themeOnSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (isSearching) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = themePrimary
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = themeOnSurface,
                        unfocusedTextColor = themeOnSurface,
                        focusedBorderColor = themePrimary,
                        unfocusedBorderColor = themeOutline
                    )
                )

                if (searchResults.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        searchResults.forEach { res ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(themeSurfaceVariant)
                                    .border(1.dp, themeOutline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                    .clickable {
                                        onAddArtist(res.artistId, res.name, res.avatarUrl)
                                        searchQuery = ""
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    RemoteCoverImage(
                                        url = res.avatarUrl,
                                        fallbackText = res.name.take(2).uppercase(),
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape),
                                        fallbackBg = themePrimary,
                                        fontSize = 11.sp
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = res.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = themeOnSurface,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${res.genre} • ID ${res.artistId}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = themeOnSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = "+ Добавить",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = themePrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                TextButton(onClick = { showManualAdd = !showManualAdd }) {
                    Text(
                        text = if (showManualAdd) "▾ Скрыть ручной ввод ID" else "▸ Ввести ID вручную",
                        style = MaterialTheme.typography.labelMedium,
                        color = themePrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (showManualAdd) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newArtistName,
                        onValueChange = {
                            newArtistName = it
                            inputError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Имя артиста") },
                        placeholder = { Text("Например: LIRA ULTRA", color = themeOnSurfaceVariant.copy(alpha = 0.6f)) },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeOnSurface,
                            unfocusedTextColor = themeOnSurface,
                            focusedBorderColor = themePrimary,
                            unfocusedBorderColor = themeOutline
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = newArtistId,
                        onValueChange = {
                            newArtistId = it.filter { c -> c.isDigit() }
                            inputError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("ID артиста на Яндекс Музыке") },
                        placeholder = { Text("Например: 24578741", color = themeOnSurfaceVariant.copy(alpha = 0.6f)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeOnSurface,
                            unfocusedTextColor = themeOnSurface,
                            focusedBorderColor = themePrimary,
                            unfocusedBorderColor = themeOutline
                        )
                    )

                    if (inputError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = inputError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (newArtistName.isBlank()) {
                                inputError = "Укажите имя артиста"
                                return@Button
                            }
                            if (newArtistId.isBlank()) {
                                inputError = "Укажите ID артиста"
                                return@Button
                            }
                            onAddArtist(newArtistId, newArtistName, "")
                            newArtistName = ""
                            newArtistId = ""
                            showManualAdd = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = themePrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Добавить артиста", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ------------------ БЛОК 2: ВНЕШНИЙ ВИД И ТЕМЫ ------------------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = themeSurface),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.horizontalGradient(listOf(themeOutline.copy(alpha = 0.6f), themeOutline.copy(alpha = 0.6f)))
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(themePrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = themePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Внешний вид",
                        style = MaterialTheme.typography.titleMedium,
                        color = themeOnSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = null,
                            tint = themePrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Тёмная тема",
                                style = MaterialTheme.typography.bodyLarge,
                                color = themeOnSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isDarkTheme) "Включена тёмная тема" else "Включена светлая тема",
                                style = MaterialTheme.typography.labelSmall,
                                color = themeOnSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = isDarkTheme,
                        onCheckedChange = onToggleTheme,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = themePrimary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Стиль оформления",
                    style = MaterialTheme.typography.bodyMedium,
                    color = themeOnSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                val isCoralSelected = currentStyle == AppPreferences.STYLE_CORAL
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = if (isCoralSelected) 2.dp else 1.dp,
                            color = if (isCoralSelected) LiraCoralPrimary else themeOutline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .background(if (isCoralSelected) LiraCoralPrimary.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable { onSelectStyle(AppPreferences.STYLE_CORAL) }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(LiraCoralPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("LU", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "LIRA Coral",
                                style = MaterialTheme.typography.bodyLarge,
                                color = themeOnSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Фирменный стиль с коралловым сердцем",
                                style = MaterialTheme.typography.labelSmall,
                                color = themeOnSurfaceVariant
                            )
                        }
                    }

                    if (isCoralSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = LiraCoralPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                val isWaveSelected = currentStyle == AppPreferences.STYLE_NEON_WAVE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = if (isWaveSelected) 2.dp else 1.dp,
                            color = if (isWaveSelected) WavePrimary else themeOutline.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .background(if (isWaveSelected) WavePrimary.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable { onSelectStyle(AppPreferences.STYLE_NEON_WAVE) }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(WavePrimary, WaveSecondary))
                                )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Neon Wave (Волна)",
                                style = MaterialTheme.typography.bodyLarge,
                                color = themeOnSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Электрик-фиолетовый и бирюзовый градиент",
                                style = MaterialTheme.typography.labelSmall,
                                color = themeOnSurfaceVariant
                            )
                        }
                    }

                    if (isWaveSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = WavePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ------------------ БЛОК 3: ЭКСПОРТ И ИМПОРТ ДАННЫХ ------------------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = themeSurface),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.horizontalGradient(listOf(themeOutline.copy(alpha = 0.6f), themeOutline.copy(alpha = 0.6f)))
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(themePrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Backup,
                            contentDescription = null,
                            tint = themePrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Резервная копия",
                            style = MaterialTheme.typography.titleMedium,
                            color = themeOnSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Сохранение и перенос истории (JSON)",
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Upload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Экспорт", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onImportClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Импорт", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ------------------ БЛОК 4: АККАУНТ ЯНДЕКСА ------------------
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = themeSurface),
            border = CardDefaults.outlinedCardBorder().copy(
                brush = Brush.horizontalGradient(listOf(themeOutline.copy(alpha = 0.6f), themeOutline.copy(alpha = 0.6f)))
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Аккаунт Яндекса",
                            style = MaterialTheme.typography.titleMedium,
                            color = themeOnSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isYandexAuthorized) "Авторизован ✓" else "Повышает стабильность запросов к API",
                            style = MaterialTheme.typography.labelSmall,
                            color = themeOnSurfaceVariant
                        )
                    }

                    if (isYandexAuthorized) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(DeltaPositive.copy(alpha = 0.15f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Активен",
                                style = MaterialTheme.typography.labelSmall,
                                color = DeltaPositive,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isYandexAuthorized) {
                    OutlinedButton(
                        onClick = onYandexLogoutClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Выйти из аккаунта Яндекса", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onYandexLoginClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFC3F1D))
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Я",
                                color = Color(0xFFFC3F1D),
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Войти через Яндекс",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))
    }

    // Диалог редактирования имени и сброса статистики
    artistPendingEdit?.let { artist ->
        var editedName by remember(artist.artistId) { mutableStateOf(artist.name) }
        AlertDialog(
            onDismissRequest = { artistPendingEdit = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = themeSurface,
            title = {
                Text(
                    text = "Редактировать артиста",
                    style = MaterialTheme.typography.titleLarge,
                    color = themeOnSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it },
                        singleLine = true,
                        label = { Text("Имя артиста") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedButton(
                        onClick = {
                            artistPendingReset = artist
                            artistPendingEdit = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Сбросить накопленную статистику")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editedName.isNotBlank()) {
                            onRenameArtist(artist.artistId, editedName)
                            artistPendingEdit = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themePrimary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Сохранить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { artistPendingEdit = null }) {
                    Text("Отмена", color = themeOnSurfaceVariant)
                }
            }
        )
    }

    // Диалог подтверждения сброса статистики артиста
    artistPendingReset?.let { artist ->
        AlertDialog(
            onDismissRequest = { artistPendingReset = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = themeSurface,
            title = { Text("Сбросить статистику?", color = themeOnSurface, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Все сохранённые измерения для «${artist.name}» будут удалены.",
                    color = themeOnSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetArtistHistory(artist.artistId)
                        artistPendingReset = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Сбросить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { artistPendingReset = null }) {
                    Text("Отмена", color = themeOnSurfaceVariant)
                }
            }
        )
    }

    // Диалог подтверждения удаления артиста
    artistPendingDelete?.let { artist ->
        AlertDialog(
            onDismissRequest = { artistPendingDelete = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = themeSurface,
            title = { Text("Удалить артиста?", color = themeOnSurface, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Артист «${artist.name}» и вся его история измерений будут удалены безвозвратно.",
                    color = themeOnSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteArtist(artist)
                        artistPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Удалить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { artistPendingDelete = null }) {
                    Text("Отмена", color = themeOnSurfaceVariant)
                }
            }
        )
    }
}
