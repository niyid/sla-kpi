package com.vasworks.slakpi.di

import android.content.Context
import androidx.room.Room
import com.vasworks.slakpi.BuildConfig
import com.vasworks.slakpi.data.local.AppDatabase
import com.vasworks.slakpi.data.remote.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @OptIn(ExperimentalSerializationApi::class)
    @Provides @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false; coerceInputValues = true }

    private fun baseBuilder(url: ServerUrlInterceptor): OkHttpClient.Builder = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS)
        .addInterceptor(url)
        .apply {
            if (BuildConfig.DEBUG) addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC; redactHeader("Authorization")
            })
        }

    @Provides @Singleton @Named("bare")
    fun bareClient(url: ServerUrlInterceptor): OkHttpClient = baseBuilder(url).build()

    @Provides @Singleton
    fun client(url: ServerUrlInterceptor, auth: AuthInterceptor, authenticator: TokenAuthenticator): OkHttpClient =
        baseBuilder(url).addInterceptor(auth).authenticator(authenticator).build()

    private fun retrofit(c: OkHttpClient, json: Json) = Retrofit.Builder()
        .baseUrl(PLACEHOLDER_BASE).client(c)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build()

    @Provides @Singleton
    fun api(client: OkHttpClient, json: Json): ApiService = retrofit(client, json).create(ApiService::class.java)

    @Provides @Singleton
    fun authApi(@Named("bare") client: OkHttpClient, json: Json): AuthApi = retrofit(client, json).create(AuthApi::class.java)

    @Provides @Singleton
    fun db(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, "slakpi.db").build()   // no destructive fallback – see AppDatabase

    @Provides fun catalogDao(db: AppDatabase) = db.catalog()
    @Provides fun fieldDao(db: AppDatabase) = db.field()
    @Provides fun outboxDao(db: AppDatabase) = db.outbox()
}
