package dev.community.dionative.core

import android.content.Context
import dev.community.dionative.data.local.AppDatabase
import dev.community.dionative.data.local.PreferencesStorage
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.data.remote.ApiInspectorBus
import dev.community.dionative.data.remote.AuthInterceptor
import dev.community.dionative.data.remote.DioApiService
import dev.community.dionative.data.remote.HeadlessDomScraper
import dev.community.dionative.data.repository.MockDioRepository
import dev.community.dionative.data.repository.RemoteDioRepository
import dev.community.dionative.data.repository.RoomNoteRepository
import dev.community.dionative.data.repository.SwitchableDioRepository
import dev.community.dionative.domain.repository.DioRepository
import dev.community.dionative.domain.repository.NoteRepository
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Lightweight manual dependency injection container keeping the app fast to build
 * and simple for community contributors to understand.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val database: AppDatabase = AppDatabase.build(appContext)
    val sessionStorage: SessionStorage = SessionStorage(appContext)
    val preferencesStorage: PreferencesStorage = PreferencesStorage(appContext)
    val apiInspectorBus: ApiInspectorBus = ApiInspectorBus()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(sessionStorage))
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl("https://web.dio.me/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val dioApiService: DioApiService = retrofit.create(DioApiService::class.java)

    val headlessDomScraper: HeadlessDomScraper = HeadlessDomScraper(
        context = appContext,
        sessionStorage = sessionStorage,
        apiInspectorBus = apiInspectorBus,
        json = json
    )

    private val mockDioRepository: MockDioRepository = MockDioRepository(
        progressDao = database.lessonProgressDao(),
        favoriteDao = database.favoriteTrackDao()
    )

    val remoteDioRepository: RemoteDioRepository = RemoteDioRepository(
        apiService = dioApiService,
        sessionStorage = sessionStorage,
        preferencesStorage = preferencesStorage,
        headlessDomScraper = headlessDomScraper,
        progressDao = database.lessonProgressDao(),
        favoriteDao = database.favoriteTrackDao(),
        json = json
    )

    val switchableDioRepository: SwitchableDioRepository = SwitchableDioRepository(
        preferencesStorage = preferencesStorage,
        mockRepository = mockDioRepository,
        remoteRepository = remoteDioRepository
    )

    val dioRepository: DioRepository = switchableDioRepository

    val noteRepository: NoteRepository = RoomNoteRepository(database.noteDao())
}
