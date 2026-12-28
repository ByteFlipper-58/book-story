/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.di

import com.byteflipper.everbook.data.tts.DefaultTtsProviderRegistry
import com.byteflipper.everbook.data.tts.SystemTtsClock
import com.byteflipper.everbook.domain.tts.TtsClock
import com.byteflipper.everbook.domain.tts.TtsBookPlanFactory
import com.byteflipper.everbook.domain.tts.DefaultTtsBookPlanFactory
import com.byteflipper.everbook.data.tts.TtsPlaybackStoreImpl
import com.byteflipper.everbook.domain.tts.TtsPlaybackStore
import com.byteflipper.everbook.domain.tts.TtsProviderRegistry
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TtsModule {
    @Binds
    abstract fun bindProgress(
        impl: com.byteflipper.everbook.data.tts.TtsProgressRepositoryImpl
    ): com.byteflipper.everbook.domain.tts.TtsProgressRepository
    @Binds
    @Singleton
    abstract fun bindPreferences(
        impl: com.byteflipper.everbook.data.tts.TtsPreferencesRepositoryImpl
    ): com.byteflipper.everbook.domain.tts.TtsPreferencesRepository
    @Binds
    abstract fun bindBookPlanFactory(impl: DefaultTtsBookPlanFactory): TtsBookPlanFactory

    @Binds
    abstract fun bindTtsClock(impl: SystemTtsClock): TtsClock

    @Binds
    @Singleton
    abstract fun bindTtsProviderRegistry(
        impl: DefaultTtsProviderRegistry
    ): TtsProviderRegistry

    @Binds
    @Singleton
    abstract fun bindTtsPlaybackStore(impl: TtsPlaybackStoreImpl): TtsPlaybackStore

    @Binds
    @Singleton
    abstract fun bindTtsSleepTimerFeedback(
        impl: com.byteflipper.everbook.data.tts.AndroidTtsSleepTimerFeedback
    ): com.byteflipper.everbook.domain.tts.TtsSleepTimerFeedback
}
