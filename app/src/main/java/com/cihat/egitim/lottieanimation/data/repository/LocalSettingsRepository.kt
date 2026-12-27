package com.cihat.egitim.lottieanimation.data.repository

import com.cihat.egitim.lottieanimation.data.local.SettingEntity
import com.cihat.egitim.lottieanimation.data.local.SettingsDao
import com.cihat.egitim.lottieanimation.domain.model.ThemeMode
import com.cihat.egitim.lottieanimation.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LocalSettingsRepository(private val dao: SettingsDao) : SettingsRepository {
    override val themeMode: Flow<ThemeMode> = dao.observe(THEME_KEY).map { stored ->
        ThemeMode.entries.find { it.name == stored } ?: ThemeMode.SYSTEM
    }

    override suspend fun setThemeMode(mode: ThemeMode) = dao.set(SettingEntity(THEME_KEY, mode.name))

    private companion object {
        const val THEME_KEY = "theme"
    }
}
