package com.harsh.gymmanager.domain.demo

import com.harsh.gymmanager.domain.model.AppSettings
import com.harsh.gymmanager.domain.model.GymProfile
import com.harsh.gymmanager.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

/** The sample gym every demo opens on. */
val DEMO_GYM = GymProfile(name = "Iron Temple Gym", address = "Main Road, Ranchi")

/**
 * The demo's settings: the phone's own look and language, but its own gym. The demo opens straight
 * on [DEMO_GYM] rather than asking to set one up, and a name changed during the demo is kept only
 * in memory, so it's gone with the demo and never reaches the real settings.
 */
class DemoSettingsRepository(private val real: SettingsRepository) : SettingsRepository by real {
    private val gym = MutableStateFlow(DEMO_GYM)

    override fun observe(): Flow<AppSettings> = combine(real.observe(), gym) { settings, gym -> settings.copy(gym = gym) }

    override suspend fun setGym(profile: GymProfile) {
        gym.value = profile
    }
}
