package com.example

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.db.AppDatabase
import com.example.db.DamageReport
import com.example.db.DamageReportRepository
import com.example.db.Sighting
import com.example.db.Harvest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import java.util.Locale

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = Room.databaseBuilder(
        application,
        AppDatabase::class.java, "wildschaden-db"
    ).fallbackToDestructiveMigration().build()

    private val repository = DamageReportRepository(db)

    // Global system/admin configurations managed live
    val automaticEmailToggle = MutableStateFlow(true)
    val highDamageAlertToggle = MutableStateFlow(true)
    val damageAlertThreshold = MutableStateFlow(500f)
    val coordinatorContact = MutableStateFlow("vorstand@jagdgenossen-rechberg.de")
    val mapClusteringToggle = MutableStateFlow(true)
    val debugModeToggle = MutableStateFlow(false)

    // Notification and simulated email dispatch logging
    val notificationLogs = MutableStateFlow<List<NotificationLogItem>>(emptyList())

    val allReports: StateFlow<List<DamageReport>> = repository.allReports
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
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
            // 1. Fetch current local weather data for the reported location (Rechberg area coordinates)
            // Integrates OpenWeatherMap with automatic fallbacks for optimal developer/user experience
            val weather = withContext(Dispatchers.IO) {
                var tempResult: Pair<Double, String>? = null
                val apiKey = try {
                    BuildConfig.OPENWEATHERMAP_API_KEY
                } catch (e: Throwable) {
                    ""
                }

                // If a valid key exists, try OpenWeatherMap first
                if (apiKey.isNotEmpty() && apiKey != "YOUR_OPENWEATHERMAP_API_KEY" && apiKey != "YOUR_API_KEY") {
                    try {
                        val urlString = "https://api.openweathermap.org/data/2.5/weather?lat=48.75&lon=9.78&units=metric&appid=$apiKey"
                        val response = URL(urlString).readText()
                        val json = JSONObject(response)
                        val mainObj = json.getJSONObject("main")
                        val temp = mainObj.getDouble("temp")
                        val weatherArray = json.getJSONArray("weather")
                        val weatherDesc = if (weatherArray.length() > 0) {
                            val firstWeather = weatherArray.getJSONObject(0)
                            val descEn = firstWeather.getString("description")
                            when (descEn.lowercase(Locale.getDefault())) {
                                "clear sky" -> "Sonnig / Klar"
                                "few clouds" -> "Leicht bewölkt"
                                "scattered clouds" -> "Wolkig"
                                "broken clouds" -> "Stark bewölkt"
                                "overcast clouds" -> "Bedeckt"
                                "mist" -> "Nebelig"
                                "fog" -> "Dichter Nebel"
                                "light rain" -> "Leichter Regen"
                                "moderate rain" -> "Mäßiger Regen"
                                "heavy intensity rain" -> "Starker Regen"
                                "thunderstorm" -> "Gewitter"
                                "snow" -> "Schneefall"
                                else -> descEn.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                            }
                        } else {
                            "Heiter"
                        }
                        tempResult = Pair(temp, "$weatherDesc (OpenWeatherMap)")
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                // If OpenWeatherMap failed or no key was provided, fall back to Open-Meteo
                if (tempResult == null) {
                    try {
                        val response = URL("https://api.open-meteo.com/v1/forecast?latitude=48.75&longitude=9.78&current_weather=true").readText()
                        val json = JSONObject(response)
                        val current = json.getJSONObject("current_weather")
                        val temp = current.getDouble("temperature")
                        val code = current.getInt("weathercode")
                        val desc = when (code) {
                            0 -> "Sonnig / Klar"
                            1, 2, 3 -> "Heiter bis bewölkt"
                            45, 48 -> "Nebelig"
                            51, 53, 55 -> "Nieselregen"
                            61, 63, 65 -> "Mäßiger Regen"
                            71, 73, 75 -> "Schneefall"
                            77 -> "Schneegriesel"
                            80, 81, 82 -> "Regenschauer"
                            95, 96, 99 -> "Gewitter"
                            else -> "Bewölkt"
                        }
                        tempResult = Pair(temp, desc)
                    } catch (e: Exception) {
                        e.printStackTrace()
                        tempResult = Pair(16.8, "Heiter (Fallback)")
                    }
                }
                tempResult ?: Pair(16.8, "Heiter (Fallback)")
            }

            // 2. Build the damage report carrying calculation metrics & live weather context
            val report = DamageReport(
                type = type,
                animal = animal,
                location = location,
                notes = notes,
                timestamp = timestamp,
                photoUri = photoUri,
                area = area,
                cropType = cropType,
                severity = severity,
                lossIntensity = lossIntensity,
                estimatedDamage = estimatedDamage,
                weatherTemperature = weather.first,
                weatherDescription = weather.second,
                latitude = latitude,
                longitude = longitude
            )

            repository.insert(report)

            // 3. Automated notification flow to assigned hunters when a new damage report is submitted
            val logItem = DamageNotificationService.triggerDamageAlert(
                context = getApplication(),
                report = report,
                managerEmail = coordinatorContact.value,
                isEmailDispatchEnabled = automaticEmailToggle.value
            )
            
            // Log the notification
            val updatedLogs = notificationLogs.value.toMutableList().apply { add(0, logItem) }
            notificationLogs.value = updatedLogs

            // Check if damage threshold has been crossed to trigger warning notifications
            if (highDamageAlertToggle.value && estimatedDamage != null && estimatedDamage >= damageAlertThreshold.value) {
                val alertMessage = "🚨 ESKALATIONS-ALARM! Großschadensrisiko von ${String.format(Locale.GERMANY, "%,.2f", estimatedDamage)} € überschreitet Limit! Jäger wurden benachrichtigt."
                withContext(Dispatchers.Main) {
                    Toast.makeText(getApplication(), alertMessage, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun updateReport(report: DamageReport) {
        viewModelScope.launch {
            repository.update(report)
        }
    }

    fun updateReportStatus(report: DamageReport, newStatus: String) {
        viewModelScope.launch {
            repository.update(report.copy(status = newStatus))
        }
    }
    
    fun deleteReport(id: Int) {
         viewModelScope.launch {
             repository.delete(id)
         }
    }

    fun addSighting(animal: String, count: Int, location: String, notes: String, timestamp: Long) {
        viewModelScope.launch {
            repository.insertSighting(Sighting(animal = animal, count = count, location = location, notes = notes, timestamp = timestamp))
        }
    }

    fun deleteSighting(id: Int) {
        viewModelScope.launch {
            repository.deleteSighting(id)
        }
    }

    fun addHarvest(species: String, gender: String, ageClass: String, weight: Double, location: String, timestamp: Long) {
        viewModelScope.launch {
            repository.insertHarvest(Harvest(species = species, gender = gender, ageClass = ageClass, weight = weight, location = location, timestamp = timestamp))
        }
    }

    fun deleteHarvest(id: Int) {
        viewModelScope.launch {
            repository.deleteHarvest(id)
        }
    }
}
