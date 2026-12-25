package com.omnilauncher.app.di

import android.content.Context
import com.omnilauncher.app.data.local.AppDatabase
import com.omnilauncher.app.data.local.dao.AppOverrideDao
import com.omnilauncher.app.data.local.dao.FocusDao
import com.omnilauncher.app.data.local.dao.FolderDao
import com.omnilauncher.app.data.local.dao.HomeItemDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    fun provideAppOverrideDao(database: AppDatabase): AppOverrideDao = database.appOverrideDao()

    @Provides
    fun provideFolderDao(database: AppDatabase): FolderDao = database.folderDao()

    @Provides
    fun provideHomeItemDao(database: AppDatabase): HomeItemDao = database.homeItemDao()

    @Provides
    fun provideFocusDao(database: AppDatabase): FocusDao = database.focusDao()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = true
    }
}
