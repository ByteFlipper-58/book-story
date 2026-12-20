/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.local.room

import android.app.Application
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.DeleteTable
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.byteflipper.everbook.data.local.dto.AudiobookBookmarkEntity
import com.byteflipper.everbook.data.local.dto.AudiobookChapterEntity
import com.byteflipper.everbook.data.local.dto.AudiobookTrackEntity
import com.byteflipper.everbook.data.local.dto.BookEntity
import com.byteflipper.everbook.data.local.dto.ColorPresetEntity
import com.byteflipper.everbook.data.local.dto.HistoryEntity
import com.byteflipper.everbook.data.local.dto.CategoryEntity
import com.byteflipper.everbook.data.local.dto.BookCategoryCrossRef
import com.byteflipper.everbook.data.local.dto.BookTranslationEntity
import com.byteflipper.everbook.data.local.dto.BookTranslationEntryEntity
import com.byteflipper.everbook.data.local.dto.ReadingSessionEntity
import com.byteflipper.everbook.data.local.dto.BookmarkEntity
import java.io.File

@Database(
    entities = [
        BookEntity::class,
        HistoryEntity::class,
        ColorPresetEntity::class,
        CategoryEntity::class,
        BookCategoryCrossRef::class,
        BookTranslationEntity::class,
        BookTranslationEntryEntity::class,
        ReadingSessionEntity::class,
        BookmarkEntity::class,
        AudiobookTrackEntity::class,
        AudiobookChapterEntity::class,
        AudiobookBookmarkEntity::class,
    ],
    version = 17,
    autoMigrations = [
        AutoMigration(1, 2),
        AutoMigration(2, 3),
        AutoMigration(3, 4, spec = DatabaseHelper.MIGRATION_3_4::class),
        AutoMigration(4, 5),
        AutoMigration(5, 6),
        AutoMigration(6, 7),
        AutoMigration(7, 8, spec = DatabaseHelper.MIGRATION_7_8::class),
        AutoMigration(8, 9, spec = DatabaseHelper.MIGRATION_8_9::class),
    ],
    exportSchema = true
)
abstract class BookDatabase : RoomDatabase() {
    abstract val dao: BookDao
    abstract val categoryDao: CategoryDao
    abstract val bookCategoryDao: BookCategoryDao
    abstract val bookTranslationDao: BookTranslationDao
    abstract val audiobookDao: AudiobookDao
}

@Suppress("ClassName")
object DatabaseHelper {

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `LanguageHistoryEntity` (" +
                        "`languageCode` TEXT NOT NULL," +
                        " `order` INTEGER NOT NULL," +
                        " PRIMARY KEY(`languageCode`)" +
                        ")"
            )
        }
    }

    @DeleteColumn("BookEntity", "enableTranslator")
    @DeleteColumn("BookEntity", "translateFrom")
    @DeleteColumn("BookEntity", "translateTo")
    @DeleteColumn("BookEntity", "doubleClickTranslation")
    @DeleteColumn("BookEntity", "translateWhenOpen")
    @DeleteTable("LanguageHistoryEntity")
    class MIGRATION_3_4 : AutoMigrationSpec

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `ColorPresetEntity` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "`name` TEXT, " +
                        "`backgroundColor` INTEGER NOT NULL, " +
                        "`fontColor` INTEGER NOT NULL, " +
                        "`isSelected` INTEGER NOT NULL, " +
                        "`order` INTEGER NOT NULL" +
                        ")"
            )
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `FavoriteDirectoryEntity` (" +
                        "`path` TEXT NOT NULL, " +
                        "PRIMARY KEY(`path`)" +
                        ")"
            )
        }
    }

    @DeleteColumn("BookEntity", "textPath")
    @DeleteColumn("BookEntity", "chapters")
    class MIGRATION_7_8 : AutoMigrationSpec {
        companion object {
            /**
             * Along with textPath deletion,
             * books directory with text does not
             * serve any purpose.
             */
            fun removeBooksDir(application: Application) {
                val booksDir = File(application.filesDir, "books")

                if (booksDir.exists()) {
                    booksDir.deleteRecursively()
                }
            }
        }
    }

    @DeleteTable("FavoriteDirectoryEntity")
    class MIGRATION_8_9 : AutoMigrationSpec

    /**
     * Миграция с версии 9 на версию 10.
     * 
     * В этой миграции мы не изменяем структуру таблиц, 
     * а только добавляем функциональность переупорядочивания категорий.
     */
    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `CategoryEntity` (" +
                        "`id` INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT, " +
                        "`name` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`isVisible` INTEGER NOT NULL, " +
                        "`position` INTEGER NOT NULL, " +
                        "`isDefault` INTEGER NOT NULL" +
                        ")"
            )

            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (0, 'All', 'SYSTEM_MAIN', 1, -1, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (1, 'Reading', 'SYSTEM', 1, 0, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (2, 'Already read', 'SYSTEM', 1, 1, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (3, 'Planning', 'SYSTEM', 1, 2, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (4, 'Dropped', 'SYSTEM', 1, 3, 1)")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `BookCategoryCrossRef` (" +
                        "`bookId` INTEGER NOT NULL, " +
                        "`categoryId` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`bookId`, `categoryId`)" +
                        ")"
            )

            db.execSQL("INSERT INTO `BookCategoryCrossRef` (bookId, categoryId) SELECT id, 0 FROM BookEntity")

            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `BookEntity_new` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`author` TEXT, " +
                        "`description` TEXT, " +
                        "`filePath` TEXT NOT NULL, " +
                        "`scrollIndex` INTEGER NOT NULL, " +
                        "`scrollOffset` INTEGER NOT NULL, " +
                        "`progress` REAL NOT NULL, " +
                        "`image` TEXT, " +
                        "`categoryId` INTEGER NOT NULL" +
                        ")"
            )

            val cursor = db.query("PRAGMA table_info(BookEntity)")
            var hasOldCategory = false
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                if (name == "category") { hasOldCategory = true; break }
            }
            cursor.close()

            if (hasOldCategory) {
                db.execSQL(
                    "INSERT INTO `BookEntity_new` (id, title, author, description, filePath, scrollIndex, scrollOffset, progress, image, categoryId) " +
                            "SELECT id, title, author, description, filePath, scrollIndex, scrollOffset, progress, image, " +
                            "CASE category " +
                            "WHEN 'READING' THEN 1 " +
                            "WHEN 'ALREADY_READ' THEN 2 " +
                            "WHEN 'PLANNING' THEN 3 " +
                            "WHEN 'DROPPED' THEN 4 " +
                            "ELSE 1 END " +
                            "FROM BookEntity"
                )
            } else {
                db.execSQL(
                    "INSERT INTO `BookEntity_new` (id, title, author, description, filePath, scrollIndex, scrollOffset, progress, image, categoryId) " +
                            "SELECT id, title, author, description, filePath, scrollIndex, scrollOffset, progress, image, categoryId FROM BookEntity"
                )
            }

            db.execSQL("DROP TABLE BookEntity")
            db.execSQL("ALTER TABLE BookEntity_new RENAME TO BookEntity")

            db.execSQL(
                "INSERT INTO `BookCategoryCrossRef` (bookId, categoryId) " +
                        "SELECT id, categoryId FROM BookEntity WHERE categoryId != 0"
            )
        }
    }

    /**
     * Миграция с версии 10 на 11.
     *
     * Добавляет поля сортировки для категорий библиотеки.
     */
    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE CategoryEntity " +
                        "ADD COLUMN `sortOrder` TEXT NOT NULL DEFAULT 'LAST_READ'"
            )
            db.execSQL(
                "ALTER TABLE CategoryEntity " +
                        "ADD COLUMN `sortOrderDescending` INTEGER NOT NULL DEFAULT 1"
            )
        }
    }

    /**
     * Миграция с версии 11 на 12.
     *
     * Добавляет настройки режима чтения PDF и отдельный прогресс нативного PDF.
     */
    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE BookEntity " +
                        "ADD COLUMN `pdfReadingMode` TEXT NOT NULL DEFAULT 'PARSED_TEXT'"
            )
            db.execSQL(
                "ALTER TABLE BookEntity " +
                        "ADD COLUMN `pdfTextModeAvailable` INTEGER NOT NULL DEFAULT 1"
            )
            db.execSQL(
                "ALTER TABLE BookEntity " +
                        "ADD COLUMN `pdfPageIndex` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE BookEntity " +
                        "ADD COLUMN `pdfPageOffset` INTEGER NOT NULL DEFAULT 0"
            )
        }
    }

    /**
     * Migration from version 12 to 13.
     *
     * Adds persistent full-book translation metadata and translated text entries.
     */
    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `BookTranslationEntity` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookId` INTEGER NOT NULL, " +
                        "`providerMode` TEXT NOT NULL, " +
                        "`sourceLanguageCode` TEXT, " +
                        "`detectedSourceLanguageCode` TEXT, " +
                        "`targetLanguageCode` TEXT NOT NULL, " +
                        "`requireWifi` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`sourceFingerprint` TEXT NOT NULL, " +
                        "`totalUnits` INTEGER NOT NULL, " +
                        "`completedUnits` INTEGER NOT NULL, " +
                        "`failedUnits` INTEGER NOT NULL, " +
                        "`errorMessage` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "`queuedAt` INTEGER, " +
                        "`startedAt` INTEGER, " +
                        "`lastAttemptAt` INTEGER, " +
                        "`retryCount` INTEGER NOT NULL, " +
                        "`completedAt` INTEGER, " +
                        "FOREIGN KEY(`bookId`) REFERENCES `BookEntity`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE" +
                        ")"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_BookTranslationEntity_bookId` " +
                        "ON `BookTranslationEntity` (`bookId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS " +
                        "`index_BookTranslationEntity_bookId_providerMode_sourceLanguageCode_targetLanguageCode` " +
                        "ON `BookTranslationEntity` " +
                        "(`bookId`, `providerMode`, `sourceLanguageCode`, `targetLanguageCode`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS " +
                        "`index_BookTranslationEntity_bookId_providerMode_sourceLanguageCode_targetLanguageCode_sourceFingerprint` " +
                        "ON `BookTranslationEntity` " +
                        "(`bookId`, `providerMode`, `sourceLanguageCode`, `targetLanguageCode`, `sourceFingerprint`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `BookTranslationEntryEntity` (" +
                        "`translationId` INTEGER NOT NULL, " +
                        "`readerTextIndex` INTEGER NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`originalText` TEXT NOT NULL, " +
                        "`translatedText` TEXT NOT NULL, " +
                        "`sourceLanguageCode` TEXT, " +
                        "`targetLanguageCode` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`translationId`, `readerTextIndex`), " +
                        "FOREIGN KEY(`translationId`) REFERENCES `BookTranslationEntity`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE" +
                        ")"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_BookTranslationEntryEntity_translationId` " +
                        "ON `BookTranslationEntryEntity` (`translationId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS " +
                        "`index_BookTranslationEntryEntity_translationId_readerTextIndex` " +
                        "ON `BookTranslationEntryEntity` (`translationId`, `readerTextIndex`)"
            )
        }
    }

    /**
     * Migration from version 13 to 14.
     *
     * Adds reading sessions table — the data source for reading statistics.
     */
    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `ReadingSessionEntity` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookId` INTEGER NOT NULL, " +
                        "`startTime` INTEGER NOT NULL, " +
                        "`endTime` INTEGER NOT NULL, " +
                        "`progressStart` REAL NOT NULL, " +
                        "`progressEnd` REAL NOT NULL, " +
                        "`pagesRead` INTEGER NOT NULL DEFAULT 0" +
                        ")"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_ReadingSessionEntity_bookId` " +
                        "ON `ReadingSessionEntity` (`bookId`)"
            )
        }
    }

    /**
     * Migration from version 14 to 15.
     *
     * Adds the bookmarks table — one store for bookmarks, highlights/quotes and notes.
     */
    val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `BookmarkEntity` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookId` INTEGER NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`chapterIndex` INTEGER NOT NULL, " +
                        "`chapterTitle` TEXT NOT NULL, " +
                        "`paragraphIndex` INTEGER NOT NULL, " +
                        "`charStart` INTEGER NOT NULL, " +
                        "`charEnd` INTEGER NOT NULL, " +
                        "`quotedText` TEXT NOT NULL, " +
                        "`paragraphHash` INTEGER NOT NULL, " +
                        "`prefix` TEXT NOT NULL, " +
                        "`suffix` TEXT NOT NULL, " +
                        "`note` TEXT, " +
                        "`colorArgb` INTEGER, " +
                        "`progress` REAL NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL" +
                        ")"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_BookmarkEntity_bookId` " +
                        "ON `BookmarkEntity` (`bookId`)"
            )
        }
    }

    /**
     * Migration from version 15 to 16.
     *
     * Adds audiobook metadata columns to BookEntity and creates track, chapter,
     * and timestamped audio bookmark tables.
     */
    val MIGRATION_15_16 = object : Migration(15, 16) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `mediaType` TEXT NOT NULL DEFAULT 'EBOOK'"
            )
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `audioTrackIndex` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `audioPositionMs` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `audioDurationMs` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `audioPlaybackSpeed` REAL NOT NULL DEFAULT 1.0"
            )
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `audioSkipSilence` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `audioBoostDb` INTEGER NOT NULL DEFAULT 0"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `AudiobookTrackEntity` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookId` INTEGER NOT NULL, " +
                        "`trackIndex` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`uri` TEXT NOT NULL, " +
                        "`filePath` TEXT NOT NULL, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`startOffsetMs` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`bookId`) REFERENCES `BookEntity`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE" +
                        ")"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_AudiobookTrackEntity_bookId` " +
                        "ON `AudiobookTrackEntity` (`bookId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `AudiobookChapterEntity` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookId` INTEGER NOT NULL, " +
                        "`chapterIndex` INTEGER NOT NULL, " +
                        "`trackIndex` INTEGER NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`startMs` INTEGER NOT NULL, " +
                        "`endMs` INTEGER NOT NULL, " +
                        "`bookStartMs` INTEGER NOT NULL, " +
                        "`bookEndMs` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`bookId`) REFERENCES `BookEntity`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE" +
                        ")"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_AudiobookChapterEntity_bookId` " +
                        "ON `AudiobookChapterEntity` (`bookId`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `AudiobookBookmarkEntity` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`bookId` INTEGER NOT NULL, " +
                        "`trackIndex` INTEGER NOT NULL, " +
                        "`positionMs` INTEGER NOT NULL, " +
                        "`bookPositionMs` INTEGER NOT NULL, " +
                        "`chapterTitle` TEXT NOT NULL, " +
                        "`note` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`bookId`) REFERENCES `BookEntity`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE" +
                        ")"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_AudiobookBookmarkEntity_bookId` " +
                        "ON `AudiobookBookmarkEntity` (`bookId`)"
            )
        }
    }

    /**
     * Migration from version 16 to 17.
     *
     * Adds optional book series name and volume/order number columns to BookEntity.
     */
    val MIGRATION_16_17 = object : Migration(16, 17) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `series` TEXT DEFAULT NULL"
            )
            db.execSQL(
                "ALTER TABLE BookEntity ADD COLUMN `seriesNumber` TEXT DEFAULT NULL"
            )
        }
    }

    /**
     * Callback, который вызывается при создании базы данных (fresh install).
     * Заполняет таблицу `CategoryEntity` четырьмя стандартными категориями, если она пуста.
     */
    val PREPOPULATE_CATEGORIES = object : RoomDatabase.Callback() {
        private fun insertDefaults(db: SupportSQLiteDatabase) {
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (0, 'All', 'SYSTEM_MAIN', 1, -1, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (1, 'Reading', 'SYSTEM', 1, 0, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (2, 'Already read', 'SYSTEM', 1, 1, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (3, 'Planning', 'SYSTEM', 1, 2, 1)")
            db.execSQL("INSERT OR IGNORE INTO `CategoryEntity` (id, name, kind, isVisible, position, isDefault) VALUES (4, 'Dropped', 'SYSTEM', 1, 3, 1)")
        }

        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            insertDefaults(db)
        }

        override fun onOpen(db: SupportSQLiteDatabase) {
            super.onOpen(db)
            val cursor = db.query("SELECT COUNT(*) FROM CategoryEntity")
            var count = 0
            if (cursor.moveToFirst()) count = cursor.getInt(0)
            cursor.close()
            if (count == 0) {
                insertDefaults(db)
            }
        }
    }

    fun getDatabase(application: Application): BookDatabase {
        return Room.databaseBuilder(
            application.applicationContext,
            BookDatabase::class.java,
            "book-database"
        )
            .addMigrations(MIGRATION_2_3)
            .addMigrations(MIGRATION_4_5)
            .addMigrations(MIGRATION_5_6)
            .addMigrations(MIGRATION_9_10)
            .addMigrations(MIGRATION_10_11)
            .addMigrations(MIGRATION_11_12)
            .addMigrations(MIGRATION_12_13)
            .addMigrations(MIGRATION_13_14)
            .addMigrations(MIGRATION_14_15)
            .addMigrations(MIGRATION_15_16)
            .addMigrations(MIGRATION_16_17)
            .build()
    }
}
