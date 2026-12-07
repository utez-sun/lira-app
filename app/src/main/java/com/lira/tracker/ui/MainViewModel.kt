package com.lira.tracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lira.tracker.data.db.AppDatabase
import com.lira.tracker.data.model.ArtistEntity
import com.lira.tracker.data.model.ListenerRecord
import com.lira.tracker.data.preferences.AppPreferences
import com.lira.tracker.data.repository.ArtistRepository
import com.lira.tracker.widget.LiraWidgetProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val preferences = AppPreferences(application)
    private val repository = ArtistRepository(
        database.listenerDao(),
        database.artistDao(),
        preferences
    )

    private val _artistId = MutableStateFlow(preferences.artistId)
    val artistId: StateFlow<String> = _artistId.asStateFlow()

    val artists: StateFlow<List<ArtistEntity>> = repository.allArtists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordsAsc: StateFlow<List<ListenerRecord>> = _artistId
        .flatMapLatest { id -> repository.getRecordsAscForArtist(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordsDesc: StateFlow<List<ListenerRecord>> = _artistId
        .flatMapLatest { id -> repository.getRecordsDescForArtist(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _lastSyncTimestamp = MutableStateFlow(preferences.lastSyncTimestamp)
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(preferences.isDarkTheme)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _appStyle = MutableStateFlow(preferences.appStyle)
    val appStyle: StateFlow<String> = _appStyle.asStateFlow()

    // Вкладка: 0 = Главная, 1 = Настройки
    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _userMessage = MutableStateFlow<String?>(null)
    val userMessage: StateFlow<String?> = _userMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultArtistExists()
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun clearUserMessage() {
        _userMessage.value = null
    }

    fun setDarkTheme(isDark: Boolean) {
        preferences.isDarkTheme = isDark
        _isDarkTheme.value = isDark
    }

    fun setAppStyle(style: String) {
        preferences.appStyle = style
        _appStyle.value = style
    }

    fun selectArtist(artistId: String) {
        preferences.artistId = artistId
        _artistId.value = artistId
        LiraWidgetProvider.updateAllWidgets(getApplication())
    }

    fun addArtist(artistId: String, name: String) {
        viewModelScope.launch {
            val cleanId = artistId.trim()
            val cleanName = name.trim()
            repository.addArtist(cleanId, cleanName)
            preferences.artistId = cleanId
            _artistId.value = cleanId
            _userMessage.value = "Артист «${cleanName.ifEmpty { cleanId }}» добавлен и выбран"
        }
    }

    fun deleteArtist(artist: ArtistEntity) {
        viewModelScope.launch {
            val currentList = artists.value
            if (currentList.size <= 1) {
                _userMessage.value = "Нельзя удалить единственного артиста"
                return@launch
            }
            repository.deleteArtist(artist)
            if (_artistId.value == artist.artistId) {
                val nextArtist = currentList.firstOrNull { it.artistId != artist.artistId }
                if (nextArtist != null) {
                    preferences.artistId = nextArtist.artistId
                    _artistId.value = nextArtist.artistId
                }
            }
            _userMessage.value = "Артист «${artist.name}» удалён"
        }
    }

    fun clearHistoryForArtist(targetArtistId: String = _artistId.value) {
        viewModelScope.launch {
            repository.clearHistoryForArtist(targetArtistId)
            _userMessage.value = "Статистика артиста очищена."
        }
    }

    fun renameArtist(targetArtistId: String, newName: String) {
        viewModelScope.launch {
            val cleanName = newName.trim()
            if (cleanName.isNotEmpty()) {
                repository.renameArtist(targetArtistId, cleanName)
                _userMessage.value = "Имя обновлено: $cleanName"
            }
        }
    }

    fun fetchNow() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val result = repository.syncCurrentArtist()
                if (result.isSuccess) {
                    val syncResult = result.getOrThrow()
                    _lastSyncTimestamp.value = System.currentTimeMillis()
                    _userMessage.value = syncResult.message
                    LiraWidgetProvider.updateAllWidgets(getApplication())
                } else {
                    val err = result.exceptionOrNull()?.localizedMessage ?: "Ошибка связи"
                    _userMessage.value = "Не удалось обновить: $err"
                }
            } catch (e: Exception) {
                _userMessage.value = "Ошибка: ${e.localizedMessage}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun fetchAllNow() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val results = repository.syncAllArtists()
                val successCount = results.count { it.isSuccess }
                _lastSyncTimestamp.value = System.currentTimeMillis()
                _userMessage.value = "Обновлено артистов: $successCount из ${results.size}"
                LiraWidgetProvider.updateAllWidgets(getApplication())
            } catch (e: Exception) {
                _userMessage.value = "Ошибка: ${e.localizedMessage}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    suspend fun exportHistoryJson(): String {
        return repository.exportToJson()
    }

    fun importHistoryJson(jsonString: String) {
        viewModelScope.launch {
            val res = repository.importFromJson(jsonString)
            if (res.isSuccess) {
                val count = res.getOrThrow()
                _artistId.value = preferences.artistId
                _userMessage.value = "Импортировано записей: $count"
            } else {
                _userMessage.value = "Ошибка импорта: ${res.exceptionOrNull()?.localizedMessage}"
            }
        }
    }
}
