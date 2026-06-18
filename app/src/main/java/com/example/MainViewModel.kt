package com.example

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.db.AppDatabase
import com.example.db.DamageReport
import com.example.db.DamageReportRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = Room.databaseBuilder(
        application,
        AppDatabase::class.java, "wildschaden-db"
    ).build()

    private val repository = DamageReportRepository(db.damageReportDao())

    val allReports: StateFlow<List<DamageReport>> = repository.allReports
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun addReport(type: String, animal: String, location: String, notes: String) {
        viewModelScope.launch {
            repository.insert(DamageReport(type = type, animal = animal, location = location, notes = notes))
        }
    }
    
    fun deleteReport(id: Int) {
         viewModelScope.launch {
             repository.delete(id)
         }
    }
}
