package com.jaydippatel.liveweather.di

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.jaydippatel.liveweather.BuildConfig
import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.data.remote.ApiRequestPolicy
import com.jaydippatel.liveweather.data.remote.api.WeatherApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApiKeyInterceptor

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MapLibreHttpClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val TIMEOUT_SECONDS = 30L
    private const val QUERY_PARAM_KEY = "key"
    private const val WEATHER_API_REST_HOST = "api.weatherapi.com"
    private const val USER_AGENT_HEADER = "User-Agent"
    private const val USER_AGENT_VALUE = "LiveWeather-AndroidApp/1.0 (com.jaydippatel.liveweather)"

    @Provides
    @Singleton
    fun provideGson(): Gson = GsonBuilder().create()

    @Provides
    @Singleton
    @ApiKeyInterceptor
    fun provideApiKeyInterceptor(): Interceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        if (originalRequest.url.host == WEATHER_API_REST_HOST &&
            originalRequest.url.queryParameter(QUERY_PARAM_KEY) == null
        ) {
            val updatedUrl = originalRequest.url.newBuilder()
                .addQueryParameter(QUERY_PARAM_KEY, BuildConfig.WEATHER_API_KEY)
                .build()
            val updatedRequest = originalRequest.newBuilder()
                .url(updatedUrl)
                .build()
            chain.proceed(updatedRequest)
        } else {
            chain.proceed(originalRequest)
        }
    }

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor =
        HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        @ApiKeyInterceptor apiKeyInterceptor: Interceptor,
        loggingInterceptor: HttpLoggingInterceptor,
        apiRequestPolicy: ApiRequestPolicy
    ): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header(USER_AGENT_HEADER, USER_AGENT_VALUE)
                .build()
            chain.proceed(request)
        }
        .addInterceptor(apiRequestPolicy.interceptor())
        .addInterceptor(loggingInterceptor)
        .addInterceptor(apiKeyInterceptor)
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    @MapLibreHttpClient
    fun provideMapLibreHttpClient(apiRequestPolicy: ApiRequestPolicy): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(apiRequestPolicy.interceptor())
            .dispatcher(
                Dispatcher().apply {
                    maxRequests = ApiProtectionConfig.MAP_TILE_MAX_TOTAL_CONCURRENT_REQUESTS
                    maxRequestsPerHost =
                        ApiProtectionConfig.MAP_TILE_MAX_CONCURRENT_REQUESTS_PER_HOST
                }
            )
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun provideRetrofit(
        okHttpClient: OkHttpClient,
        gson: Gson
    ): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    @Provides
    @Singleton
    fun provideWeatherApiService(retrofit: Retrofit): WeatherApiService =
        retrofit.create(WeatherApiService::class.java)
}
