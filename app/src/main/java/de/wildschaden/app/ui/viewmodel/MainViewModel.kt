package de.wildschaden.app.ui.viewmodel

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.wildschaden.app.R
import de.wildschaden.app.data.local.AdminSettingsState
import de.wildschaden.app.data.local.AppDatabase
import de.wildschaden.app.data.local.AppPreferences
import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.data.local.DamageReportDraft
import de.wildschaden.app.data.local.Harvest
import de.wildschaden.app.data.local.Sighting
import de.wildschaden.app.data.local.WalkedPerimeterResult
import de.wildschaden.app.data.local.WildschadenRepository
import de.wildschaden.app.data.remote.WeatherService
import de.wildschaden.app.notification.DamageNotificationService
import de.wildschaden.app.notification.NotificationLogItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = WildschadenRepository(db)
    private val preferences = AppPreferences(
        context = application,
        defaultCoordinatorEmail = application.getString(R.string.default_coordinator_email)
    )

    val adminSettings: StateFlow<AdminSettingsState> = preferences.adminSettings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AdminSettingsState(
                coordinatorContact = application.getString(R.string.default_coordinator_email)
            )
        )

    val checkedChecklistIds: StateFlow<Set<String>> = preferences.checkedChecklistIds
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    private val _notificationLogs = MutableStateFlow<List<NotificationLogItem>>(emptyList())
    val notificationLogs: StateFlow<List<NotificationLogItem>> = _notificationLogs.asStateFlow()

    val allReports: StateFlow<List<DamageReport>> = repository.allReports
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeDraft: StateFlow<DamageReportDraft?> = repository.activeDraft
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val allSightings: StateFlow<List<Sighting>> = repository.allSightings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allHarvests: StateFlow<List<Harvest>> = repository.allHarvests
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _pinnedLocationForNewReport = MutableStateFlow<Pair<Double, Double>?>(null)
    val pinnedLocationForNewReport: StateFlow<Pair<Double, Double>?> =
        _pinnedLocationForNewReport.asStateFlow()

    private val _walkedPerimeterResult = MutableStateFlow<WalkedPerimeterResult?>(null)
    val walkedPerimeterResult: StateFlow<WalkedPerimeterResult?> =
        _walkedPerimeterResult.asStateFlow()

    fun setPinnedLocation(latitude: Double, longitude: Double) {
        _pinnedLocationForNewReport.value = latitude to longitude
    }

    fun clearPinnedLocation() {
        _pinnedLocationForNewReport.value = null
    }

    fun setWalkedPerimeter(result: WalkedPerimeterResult) {
        _walkedPerimeterResult.value = result
        _pinnedLocationForNewReport.value = result.centerLat to result.centerLon
    }

    fun clearWalkedPerimeter() {
        _walkedPerimeterResult.value = null
    }

    fun saveDraft(draft: DamageReportDraft) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveDraft(draft.copy(id = 1, updatedAt = System.currentTimeMillis()))
        }
    }

    fun clearDraft() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearDraft()
        }
    }

    suspend fun getDraftOnce(): DamageReportDraft? = withContext(Dispatchers.IO) {
        repository.getDraftOnce()
    }

    fun addReport(
        type: String,
        animal: String,
        location: String,
        notes: String,
        timestamp: Long,
        photoUri: String?,
        area: Double? = null,
        cropType: String? = null,
        severity: String? = null,
        lossIntensity: Float? = null,
        estimatedDamage: Double? = null,
        latitude: Double? = null,
        longitude: Double? = null
    ) {
        viewModelScope.launch {
            val weather = withContext(Dispatchers.IO) {
                WeatherService.fetchCurrentWeather(latitude, longitude)
            }

            val draftReport = DamageReport(
                type = type.trim(),
                animal = animal.trim(),
                location = location.trim(),
                notes = notes.trim(),
                timestamp = timestamp,
                photoUri = photoUri,
                area = area,
                cropType = cropType,
                severity = severity,
                lossIntensity = lossIntensity,
                estimatedDamage = estimatedDamage,
                weatherTemperature = weather.temperatureCelsius,
                weatherDescription = weather.description,
                latitude = latitude,
                longitude = longitude
            )

            val insertedId = repository.insertReport(draftReport).toInt()
            repository.clearDraft()
            _pinnedLocationForNewReport.value = null
            _walkedPerimeterResult.value = null

            val savedReport = draftReport.copy(id = insertedId)
            val currentSettings = adminSettings.value

            val logItem = DamageNotificationService.triggerDamageAlert(
                context = getApplication(),
                report = savedReport,
                managerEmail = currentSettings.coordinatorContact,
                isEmailDispatchEnabled = currentSettings.automaticEmail
            )

            _notificationLogs.value = listOf(logItem) + _notificationLogs.value

            if (
                currentSettings.highDamageAlert &&
                estimatedDamage != null &&
                estimatedDamage >= currentSettings.damageAlertThreshold
            ) {
                val formatted = String.format(Locale.GERMANY, "%,.2f", estimatedDamage)
                val alertMessage =
                    "ESKALATIONS-ALARM! Großschadensrisiko von $formatted € überschreitet Limit! Jäger wurden benachrichtigt."
                withContext(Dispatchers.Main) {
                    Toast.makeText(getApplication(), alertMessage, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun updateReport(report: DamageReport) {
        viewModelScope.launch {
            repository.updateReport(report)
        }
    }

    fun updateReportStatus(report: DamageReport, newStatus: String) {
        viewModelScope.launch {
            repository.updateReport(report.copy(status = newStatus))
        }
    }

    fun deleteReport(id: Int) {
        viewModelScope.launch {
            repository.deleteReport(id)
        }
    }

    fun addSighting(animal: String, count: Int, location: String, notes: String, timestamp: Long) {
        viewModelScope.launch {
            repository.insertSighting(
                Sighting(
                    animal = animal.trim(),
                    count = count,
                    location = location.trim(),
                    notes = notes.trim(),
                    timestamp = timestamp
                )
            )
        }
    }

    fun deleteSighting(id: Int) {
        viewModelScope.launch {
            repository.deleteSighting(id)
        }
    }

    fun addHarvest(
        species: String,
        gender: String,
        ageClass: String,
        weight: Double,
        location: String,
        timestamp: Long
    ) {
        viewModelScope.launch {
            repository.insertHarvest(
                Harvest(
                    species = species.trim(),
                    gender = gender.trim(),
                    ageClass = ageClass.trim(),
                    weight = weight,
                    location = location.trim(),
                    timestamp = timestamp
                )
            )
        }
    }

    fun deleteHarvest(id: Int) {
        viewModelScope.launch {
            repository.deleteHarvest(id)
        }
    }

    fun setAutomaticEmail(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutomaticEmail(enabled) }
    }

    fun setHighDamageAlert(enabled: Boolean) {
        viewModelScope.launch { preferences.setHighDamageAlert(enabled) }
    }

    fun setDamageAlertThreshold(value: Float) {
        viewModelScope.launch { preferences.setDamageAlertThreshold(value) }
    }

    fun setCoordinatorContact(email: String) {
        viewModelScope.launch { preferences.setCoordinatorContact(email) }
    }

    fun setMapClustering(enabled: Boolean) {
        viewModelScope.launch { preferences.setMapClustering(enabled) }
    }

    fun setDebugMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setDebugMode(enabled) }
    }

    fun toggleChecklistItem(itemId: String, checked: Boolean) {
        viewModelScope.launch { preferences.toggleChecklistItem(itemId, checked) }
    }

    fun resetChecklist() {
        viewModelScope.launch { preferences.resetChecklist() }
    }

    fun recordSyncCompleted() {
        val stamp = de.wildschaden.app.domain.DateFormats.formatDateTimeDe(System.currentTimeMillis())
        viewModelScope.launch { preferences.setLastSyncLabel(stamp) }
    }

    fun computeLocalCacheSizeMb(): Double {
        val app = getApplication<Application>()
        val cacheBytes = calculateDirSizeSafe(app.cacheDir)
        val photoDir = File(app.filesDir, "photos")
        val photoBytes = calculateDirSizeSafe(photoDir)
        return (cacheBytes + photoBytes).toDouble() / (1024.0 * 1024.0)
    }

    private fun calculateDirSizeSafe(root: File?): Long {
        if (root == null || !root.exists()) return 0L
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.addLast(root)
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val children = try {
                dir.listFiles()
            } catch (_: SecurityException) {
                null
            } ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    total += child.length()
                }
            }
        }
        return total
    }

    fun clearTemporaryCache() {
        val app = getApplication<Application>()
        runCatching {
            app.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}
