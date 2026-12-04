package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.local.FPScopeDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FPScopeRepository

class FPScopeApplication : Application() {
  val database: FPScopeDatabase by lazy {
    Room.databaseBuilder(this, FPScopeDatabase::class.java, "fpscope_local.db")
      .fallbackToDestructiveMigration(dropAllTables = true)
      .build()
  }

  val repository: FPScopeRepository by lazy {
    FPScopeRepository(
      fpsSessionDao = database.fpsSessionDao(),
      diagnosticResultDao = database.diagnosticResultDao(),
      benchmarkRunDao = database.benchmarkRunDao(),
    )
  }

  val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
}
