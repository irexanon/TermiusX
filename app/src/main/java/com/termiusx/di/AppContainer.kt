package com.termiusx.di

import android.app.Application
import com.termiusx.data.local.AppDatabase
import com.termiusx.data.preferences.UserPreferencesRepository
import com.termiusx.data.repository.VaultRepository
import com.termiusx.terminal.TerminalSessionManager

/**
 * Lightweight manual dependency container for the single `:app` module.
 *
 * Centralizes core singleton construction so ViewModels and future feature
 * controllers receive shared infrastructure without Hilt/Dagger overhead.
 */
class AppContainer(application: Application) {
    val database: AppDatabase by lazy {
        AppDatabase.getInstance(application)
    }

    val vaultRepository: VaultRepository by lazy {
        VaultRepository(database)
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }

    val sessionManager: TerminalSessionManager by lazy {
        TerminalSessionManager(
            appContext = application,
            repository = vaultRepository
        )
    }
}
