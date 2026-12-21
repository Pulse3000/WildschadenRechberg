package de.wildschaden.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "wildschaden_settings")

data class AdminSettingsState(
    val automaticEmail: Boolean = true,
    val highDamageAlert: Boolean = true,
    val damageAlertThreshold: Float = 500f,
    val coordinatorContact: String = "",
    val mapClustering: Boolean = true,
    val debugMode: Boolean = false,
    val lastSyncLabel: String = "Gerade eben"
)

class AppPreferences(
    private val context: Context,
    private val defaultCoordinatorEmail: String
) {
    private object Keys {
        val AUTO_EMAIL = booleanPreferencesKey("auto_email")
        val HIGH_DAMAGE_ALERT = booleanPreferencesKey("high_damage_alert")
        val ALERT_THRESHOLD = floatPreferencesKey("alert_threshold")
        val COORDINATOR_EMAIL = stringPreferencesKey("coordinator_email")
        val MAP_CLUSTERING = booleanPreferencesKey("map_clustering")
        val DEBUG_MODE = booleanPreferencesKey("debug_mode")
        val LAST_SYNC_LABEL = stringPreferencesKey("last_sync_label")
        val CHECKLIST_DONE_IDS = stringSetPreferencesKey("checklist_done_ids")
    }

    val adminSettings: Flow<AdminSettingsState> = context.dataStore.data.map { prefs ->
        AdminSettingsState(
            automaticEmail = prefs[Keys.AUTO_EMAIL] ?: true,
            highDamageAlert = prefs[Keys.HIGH_DAMAGE_ALERT] ?: true,
            damageAlertThreshold = prefs[Keys.ALERT_THRESHOLD] ?: 500f,
            coordinatorContact = prefs[Keys.COORDINATOR_EMAIL] ?: defaultCoordinatorEmail,
            mapClustering = prefs[Keys.MAP_CLUSTERING] ?: true,
            debugMode = prefs[Keys.DEBUG_MODE] ?: false,
            lastSyncLabel = prefs[Keys.LAST_SYNC_LABEL] ?: "Gerade eben"
        )
    }

    val checkedChecklistIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.CHECKLIST_DONE_IDS] ?: emptySet()
    }

    suspend fun setAutomaticEmail(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_EMAIL] = enabled }
    }

    suspend fun setHighDamageAlert(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_DAMAGE_ALERT] = enabled }
    }

    suspend fun setDamageAlertThreshold(value: Float) {
        context.dataStore.edit { it[Keys.ALERT_THRESHOLD] = value }
    }

    suspend fun setCoordinatorContact(email: String) {
        context.dataStore.edit { it[Keys.COORDINATOR_EMAIL] = email }
    }

    suspend fun setMapClustering(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MAP_CLUSTERING] = enabled }
    }

    suspend fun setDebugMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DEBUG_MODE] = enabled }
    }

    suspend fun setLastSyncLabel(label: String) {
        context.dataStore.edit { it[Keys.LAST_SYNC_LABEL] = label }
    }

    suspend fun toggleChecklistItem(itemId: String, checked: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.CHECKLIST_DONE_IDS] ?: emptySet()).toMutableSet()
            if (checked) current.add(itemId) else current.remove(itemId)
            prefs[Keys.CHECKLIST_DONE_IDS] = current
        }
    }

    suspend fun resetChecklist() {
        context.dataStore.edit { it[Keys.CHECKLIST_DONE_IDS] = emptySet() }
    }
}
