package com.cihat.egitim.lottieanimation.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [CategoryEntity::class, QuizEntity::class, QuestionEntity::class, SettingEntity::class],
    version = 3
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        /**
         * There is deliberately no general destructive fallback: raising the version without
         * a migration must fail during development instead of erasing the user's quizzes.
         * Only version 1 is dropped, as before: its tables changed without a version number.
         */
        fun create(context: Context, name: String = "app.db"): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(MIGRATION_2_3)
                .fallbackToDestructiveMigrationFrom(true, 1)
                .build()
    }
}
