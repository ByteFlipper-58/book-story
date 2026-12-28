/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import com.byteflipper.everbook.data.local.data_store.DataStore
import com.byteflipper.everbook.data.local.data_store.DataStoreImpl
import com.byteflipper.everbook.data.mapper.book.BookMapper
import com.byteflipper.everbook.data.mapper.book.BookMapperImpl
import com.byteflipper.everbook.data.mapper.color_preset.ColorPresetMapper
import com.byteflipper.everbook.data.mapper.color_preset.ColorPresetMapperImpl
import com.byteflipper.everbook.data.mapper.history.HistoryMapper
import com.byteflipper.everbook.data.mapper.history.HistoryMapperImpl
import com.byteflipper.everbook.data.parser.FileParser
import com.byteflipper.everbook.data.parser.FileParserImpl
import com.byteflipper.everbook.data.parser.TextParser
import com.byteflipper.everbook.data.parser.TextParserImpl
import com.byteflipper.everbook.data.repository.AudiobookRepositoryImpl
import com.byteflipper.everbook.data.repository.BookRepositoryImpl
import com.byteflipper.everbook.data.repository.BookTranslationRepositoryImpl
import com.byteflipper.everbook.data.repository.BookTranslationWorkSchedulerImpl
import com.byteflipper.everbook.data.repository.ColorPresetRepositoryImpl
import com.byteflipper.everbook.data.repository.DataStoreRepositoryImpl
import com.byteflipper.everbook.data.repository.FileSystemRepositoryImpl
import com.byteflipper.everbook.data.repository.HistoryRepositoryImpl
import com.byteflipper.everbook.data.repository.PermissionRepositoryImpl
import com.byteflipper.everbook.data.repository.StatisticsRepositoryImpl
import com.byteflipper.everbook.data.repository.BookmarkRepositoryImpl
import com.byteflipper.everbook.data.repository.ChangelogRepositoryImpl
import com.byteflipper.everbook.domain.repository.AudiobookRepository
import com.byteflipper.everbook.domain.repository.BookRepository
import com.byteflipper.everbook.domain.repository.BookTranslationRepository
import com.byteflipper.everbook.domain.repository.BookTranslationWorkScheduler
import com.byteflipper.everbook.domain.repository.ColorPresetRepository
import com.byteflipper.everbook.domain.repository.DataStoreRepository
import com.byteflipper.everbook.domain.repository.FileSystemRepository
import com.byteflipper.everbook.domain.repository.HistoryRepository
import com.byteflipper.everbook.domain.repository.PermissionRepository
import com.byteflipper.everbook.domain.repository.StatisticsRepository
import com.byteflipper.everbook.domain.repository.BookmarkRepository
import com.byteflipper.everbook.domain.repository.ChangelogRepository
import com.byteflipper.everbook.data.mapper.category.CategoryMapper
import com.byteflipper.everbook.data.mapper.category.CategoryMapperImpl
import com.byteflipper.everbook.data.metadata.BookMetadataRepositoryImpl
import com.byteflipper.everbook.data.metadata.HttpUrlMetadataTransport
import com.byteflipper.everbook.data.metadata.MetadataHttpTransport
import com.byteflipper.everbook.data.repository.CategoryRepositoryImpl
import com.byteflipper.everbook.domain.repository.BookMetadataRepository
import com.byteflipper.everbook.domain.repository.CategoryRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindDataStore(
        dataStoreImpl: DataStoreImpl
    ): DataStore

    @Binds
    @Singleton
    abstract fun bindBookRepository(
        bookRepositoryImpl: BookRepositoryImpl
    ): BookRepository

    @Binds
    @Singleton
    abstract fun bindAudiobookRepository(
        audiobookRepositoryImpl: AudiobookRepositoryImpl
    ): AudiobookRepository

    @Binds
    @Singleton
    abstract fun bindBookTranslationRepository(
        bookTranslationRepositoryImpl: BookTranslationRepositoryImpl
    ): BookTranslationRepository

    @Binds
    @Singleton
    abstract fun bindBookTranslationWorkScheduler(
        bookTranslationWorkSchedulerImpl: BookTranslationWorkSchedulerImpl
    ): BookTranslationWorkScheduler

    @Binds
    @Singleton
    abstract fun bindHistoryRepository(
        historyRepositoryImpl: HistoryRepositoryImpl
    ): HistoryRepository

    @Binds
    @Singleton
    abstract fun bindStatisticsRepository(
        statisticsRepositoryImpl: StatisticsRepositoryImpl
    ): StatisticsRepository

    @Binds
    @Singleton
    abstract fun bindBookmarkRepository(
        bookmarkRepositoryImpl: BookmarkRepositoryImpl
    ): BookmarkRepository

    @Binds
    @Singleton
    abstract fun bindColorPresetRepository(
        colorPresetRepositoryImpl: ColorPresetRepositoryImpl
    ): ColorPresetRepository

    @Binds
    @Singleton
    abstract fun bindDataStoreRepository(
        dataStoreRepositoryImpl: DataStoreRepositoryImpl
    ): DataStoreRepository

    @Binds
    @Singleton
    abstract fun bindFileSystemRepository(
        fileSystemRepositoryImpl: FileSystemRepositoryImpl
    ): FileSystemRepository

    @Binds
    @Singleton
    abstract fun bindPermissionRepository(
        permissionRepositoryImpl: PermissionRepositoryImpl
    ): PermissionRepository

    @Binds
    @Singleton
    abstract fun bindChangelogRepository(
        changelogRepositoryImpl: ChangelogRepositoryImpl
    ): ChangelogRepository

    @Binds
    @Singleton
    abstract fun bindBookMapper(
        bookMapperImpl: BookMapperImpl
    ): BookMapper

    @Binds
    @Singleton
    abstract fun bindHistoryMapper(
        historyMapperImpl: HistoryMapperImpl
    ): HistoryMapper

    @Binds
    @Singleton
    abstract fun bindColorPresetMapper(
        colorPresetMapperImpl: ColorPresetMapperImpl
    ): ColorPresetMapper

    @Binds
    @Singleton
    abstract fun bindFileParser(
        fileParserImpl: FileParserImpl
    ): FileParser

    @Binds
    @Singleton
    abstract fun bindTextParser(
        textParserImpl: TextParserImpl
    ): TextParser

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(
        categoryRepositoryImpl: CategoryRepositoryImpl
    ): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindCategoryMapper(
        categoryMapperImpl: CategoryMapperImpl
    ): CategoryMapper

    @Binds
    @Singleton
    abstract fun bindMetadataHttpTransport(
        httpUrlMetadataTransport: HttpUrlMetadataTransport
    ): MetadataHttpTransport

    @Binds
    @Singleton
    abstract fun bindBookMetadataRepository(
        bookMetadataRepositoryImpl: BookMetadataRepositoryImpl
    ): BookMetadataRepository
}
