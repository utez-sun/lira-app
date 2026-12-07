package com.lira.tracker.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.lira.tracker.data.model.ListenerRecord
import com.lira.tracker.data.model.TopTrack
import com.lira.tracker.data.model.parseTopTracksJson
import com.lira.tracker.ui.components.ListenersChart
import com.lira.tracker.ui.components.MetricCard
import com.lira.tracker.ui.components.SettingsScreen
import com.lira.tracker.ui.components.TopTracksCard
import com.lira.tracker.ui.theme.LiraTheme
import com.lira.tracker.ui.util.ShareCardGenerator
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val isDarkTheme by viewModel.isDarkTheme.collectAsState()
            val appStyle by viewModel.appStyle.collectAsState()

            LiraTheme(isDarkTheme = isDarkTheme, appStyle = appStyle) {
                MainAppScaffold(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScaffold(viewModel: MainViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val artists by viewModel.artists.collectAsState()
    val artistId by viewModel.artistId.collectAsState()
    val recordsAsc by viewModel.recordsAsc.collectAsState()
    val recordsDesc by viewModel.recordsDesc.collectAsState()
    val lastSyncTimestamp by viewModel.lastSyncTimestamp.collectAsState()
    val isDarkTheme by viewModel.isDarkTheme.collectAsState()
    val appStyle by viewModel.appStyle.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val userMessage by viewModel.userMessage.collectAsState()

    val activeArtist = artists.firstOrNull { it.artistId == artistId }
    val activeArtistName = activeArtist?.name ?: "Артист $artistId"

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val json = viewModel.exportHistoryJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    snackbarHostState.showSnackbar("Резервная копия успешно сохранена")
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Ошибка экспорта: ${e.localizedMessage}")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                try {
                    val json = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    }
                    if (!json.isNullOrBlank()) {
                        viewModel.importHistoryJson(json)
                    }
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Ошибка чтения файла: ${e.localizedMessage}")
                }
            }
        }
    }

    LaunchedEffect(userMessage) {
        userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearUserMessage()
        }
    }

    val themeBackground = MaterialTheme.colorScheme.background
    val themeSurface = MaterialTheme.colorScheme.surface
    val themePrimary = MaterialTheme.colorScheme.primary
    val themeOnSurface = MaterialTheme.colorScheme.onSurface
    val themeOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val themeOutline = MaterialTheme.colorScheme.outline

    fun openUrl(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }

    Scaffold(
        containerColor = themeBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .then(
                                        if (!isDarkTheme) {
                                            Modifier.border(1.dp, themeOutline, RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "LU",
                                    color = Color(0xFF1E1E1E),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (selectedTab == 0) activeArtistName else "Настройки",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = themeOnSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selectedTab == 0) {
                                    Text(
                                        text = "ID: $artistId ↗",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = themeOnSurfaceVariant,
                                        modifier = Modifier.clickable {
                                            openUrl("https://music.yandex.ru/artist/$artistId")
                                        }
                                    )
                                }
                            }
                        }

                        if (selectedTab == 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(end = 8.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        ShareCardGenerator.shareArtistCard(
                                            context = context,
                                            artistName = activeArtistName,
                                            latestRecord = recordsDesc.firstOrNull(),
                                            recordsAsc = recordsAsc,
                                            bgColor = themeBackground.toArgb(),
                                            surfaceColor = themeSurface.toArgb(),
                                            primaryColor = themePrimary.toArgb(),
                                            textColor = themeOnSurface.toArgb(),
                                            textSecColor = themeOnSurfaceVariant.toArgb()
                                        )
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Поделиться карточкой",
                                        tint = themeOnSurfaceVariant
                                    )
                                }

                                if (artists.size > 1) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        artists.forEach { artist ->
                                            val isCurrent = artist.artistId == artistId
                                            Box(
                                                modifier = Modifier
                                                    .height(8.dp)
                                                    .width(if (isCurrent) 18.dp else 8.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isCurrent) themePrimary else themeOutline)
                                                    .clickable { viewModel.selectArtist(artist.artistId) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = themeBackground)
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = themeSurface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = "Статистика"
                        )
                    },
                    label = { Text("Статистика", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = themePrimary,
                        selectedTextColor = themePrimary,
                        indicatorColor = themePrimary.copy(alpha = 0.15f),
                        unselectedIconColor = themeOnSurfaceVariant,
                        unselectedTextColor = themeOnSurfaceVariant
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Настройки"
                        )
                    },
                    label = { Text("Настройки", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = themePrimary,
                        selectedTextColor = themePrimary,
                        indicatorColor = themePrimary.copy(alpha = 0.15f),
                        unselectedIconColor = themeOnSurfaceVariant,
                        unselectedTextColor = themeOnSurfaceVariant
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (selectedTab == 0) {
                PullToRefreshBox(
                    isRefreshing = isLoading,
                    onRefresh = { viewModel.fetchAllNow() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (artists.size <= 1) {
                        val releaseId = activeArtist?.lastReleaseId ?: ""
                        val topTracks = remember(activeArtist?.topTracksJson) {
                            parseTopTracksJson(activeArtist?.topTracksJson ?: "[]")
                        }
                        HomeScreen(
                            latestRecord = recordsDesc.firstOrNull(),
                            likes = activeArtist?.likes ?: 0L,
                            lastReleaseTitle = activeArtist?.lastReleaseTitle ?: "",
                            lastSyncTimestamp = lastSyncTimestamp,
                            recordsAsc = recordsAsc,
                            topTracks = topTracks,
                            onReleaseClick = {
                                val url = if (releaseId.isNotEmpty()) {
                                    "https://music.yandex.ru/album/$releaseId"
                                } else {
                                    "https://music.yandex.ru/artist/$artistId"
                                }
                                openUrl(url)
                            },
                            onTrackClick = { tr ->
                                val url = if (tr.id.isNotEmpty()) {
                                    "https://music.yandex.ru/track/${tr.id}"
                                } else {
                                    "https://music.yandex.ru/artist/$artistId/tracks"
                                }
                                openUrl(url)
                            }
                        )
                    } else {
                        val currentIndex = artists.indexOfFirst { it.artistId == artistId }.coerceAtLeast(0)
                        val pagerState = rememberPagerState(
                            initialPage = currentIndex,
                            pageCount = { artists.size }
                        )

                        LaunchedEffect(pagerState) {
                            snapshotFlow { pagerState.settledPage }
                                .distinctUntilChanged()
                                .collect { page ->
                                    val target = artists.getOrNull(page)
                                    if (target != null && target.artistId != artistId) {
                                        viewModel.selectArtist(target.artistId)
                                    }
                                }
                        }

                        LaunchedEffect(artistId, artists.size) {
                            val idx = artists.indexOfFirst { it.artistId == artistId }
                            if (idx >= 0 && idx != pagerState.currentPage) {
                                pagerState.animateScrollToPage(idx)
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val pageArtist = artists.getOrNull(page)
                            val isActivePage = pageArtist?.artistId == artistId
                            val releaseId = pageArtist?.lastReleaseId ?: ""
                            val topTracks = remember(pageArtist?.topTracksJson) {
                                parseTopTracksJson(pageArtist?.topTracksJson ?: "[]")
                            }
                            HomeScreen(
                                latestRecord = if (isActivePage) recordsDesc.firstOrNull() else null,
                                likes = pageArtist?.likes ?: 0L,
                                lastReleaseTitle = pageArtist?.lastReleaseTitle ?: "",
                                lastSyncTimestamp = lastSyncTimestamp,
                                recordsAsc = if (isActivePage) recordsAsc else emptyList(),
                                topTracks = topTracks,
                                onReleaseClick = {
                                    val targetArtistId = pageArtist?.artistId ?: artistId
                                    val url = if (releaseId.isNotEmpty()) {
                                        "https://music.yandex.ru/album/$releaseId"
                                    } else {
                                        "https://music.yandex.ru/artist/$targetArtistId"
                                    }
                                    openUrl(url)
                                },
                                onTrackClick = { tr ->
                                    val targetArtistId = pageArtist?.artistId ?: artistId
                                    val url = if (tr.id.isNotEmpty()) {
                                        "https://music.yandex.ru/track/${tr.id}"
                                    } else {
                                        "https://music.yandex.ru/artist/$targetArtistId/tracks"
                                    }
                                    openUrl(url)
                                }
                            )
                        }
                    }
                }
            } else {
                SettingsScreen(
                    artists = artists,
                    currentArtistId = artistId,
                    isDarkTheme = isDarkTheme,
                    currentStyle = appStyle,
                    onSelectArtist = { viewModel.selectArtist(it) },
                    onAddArtist = { id, name -> viewModel.addArtist(id, name) },
                    onRenameArtist = { id, newName -> viewModel.renameArtist(id, newName) },
                    onResetArtistHistory = { id -> viewModel.clearHistoryForArtist(id) },
                    onDeleteArtist = { viewModel.deleteArtist(it) },
                    onToggleTheme = { viewModel.setDarkTheme(it) },
                    onSelectStyle = { viewModel.setAppStyle(it) },
                    onExportClick = {
                        val dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                        exportLauncher.launch("lira_backup_$dateStr.json")
                    },
                    onImportClick = {
                        importLauncher.launch(arrayOf("application/json", "*/*"))
                    }
                )
            }
        }
    }
}

@Composable
fun HomeScreen(
    latestRecord: ListenerRecord?,
    likes: Long,
    lastReleaseTitle: String,
    lastSyncTimestamp: Long,
    recordsAsc: List<ListenerRecord>,
    topTracks: List<TopTrack>,
    onReleaseClick: () -> Unit,
    onTrackClick: (TopTrack) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        MetricCard(
            record = latestRecord,
            likes = likes,
            lastReleaseTitle = lastReleaseTitle,
            lastSyncTimestamp = lastSyncTimestamp,
            onReleaseClick = onReleaseClick
        )

        Spacer(modifier = Modifier.height(16.dp))

        ListenersChart(records = recordsAsc)

        if (topTracks.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            TopTracksCard(
                tracks = topTracks,
                onTrackClick = onTrackClick
            )
        }

        Spacer(modifier = Modifier.height(30.dp))
    }
}
