package com.campusweb.app.di

import android.content.Context
import androidx.room.Room
import com.campusweb.app.data.local.CampusWebDatabase
import com.campusweb.app.data.local.dao.AttendanceDao
import com.campusweb.app.data.local.dao.EventDao
import com.campusweb.app.data.local.dao.HolidayDao
import com.campusweb.app.data.local.dao.MarkDao
import com.campusweb.app.data.local.dao.SubjectDao
import com.campusweb.app.data.local.dao.TimetableDao
import com.campusweb.app.data.local.dao.UserProfileDao
import com.campusweb.app.data.remote.CampusPortalApi
import com.campusweb.app.data.repository.CampusRepository
import com.campusweb.app.data.repository.DataStorePreferencesRepository
import com.campusweb.app.data.repository.PortalSyncRepository
import com.campusweb.app.data.repository.PortalSyncer
import com.campusweb.app.data.repository.PreferencesRepository
import com.campusweb.app.data.repository.RoomCampusRepository
import com.campusweb.app.domain.usecase.AttendanceNotifier
import com.campusweb.app.reminder.AndroidAttendanceNotifier
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CampusWebDatabase =
        Room.databaseBuilder(
            context,
            CampusWebDatabase::class.java,
            "campusweb.db"
        ).fallbackToDestructiveMigration(dropAllTables = true).build()

    @Provides
    fun provideUserProfileDao(db: CampusWebDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideSubjectDao(db: CampusWebDatabase): SubjectDao = db.subjectDao()

    @Provides
    fun provideTimetableDao(db: CampusWebDatabase): TimetableDao = db.timetableDao()

    @Provides
    fun provideAttendanceDao(db: CampusWebDatabase): AttendanceDao = db.attendanceDao()

    @Provides
    fun provideMarkDao(db: CampusWebDatabase): MarkDao = db.markDao()

    @Provides
    fun provideHolidayDao(db: CampusWebDatabase): HolidayDao = db.holidayDao()

    @Provides
    fun provideEventDao(db: CampusWebDatabase): EventDao = db.eventDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCampusRepository(impl: RoomCampusRepository): CampusRepository

    @Binds
    @Singleton
    abstract fun bindPreferencesRepository(impl: DataStorePreferencesRepository): PreferencesRepository

    @Binds
    @Singleton
    abstract fun bindAttendanceNotifier(impl: AndroidAttendanceNotifier): AttendanceNotifier

    @Binds
    @Singleton
    abstract fun bindPortalSyncer(impl: PortalSyncRepository): PortalSyncer
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    // Replace with your official campus portal API base URL when available.
    private const val PLACEHOLDER_BASE_URL = "https://portal.example.edu/api/"

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit = Retrofit.Builder()
        .baseUrl(PLACEHOLDER_BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    @Provides
    @Singleton
    fun provideCampusPortalApi(retrofit: Retrofit): CampusPortalApi =
        retrofit.create(CampusPortalApi::class.java)
}
