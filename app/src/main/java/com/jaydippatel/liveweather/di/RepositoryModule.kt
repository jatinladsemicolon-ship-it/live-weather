package com.jaydippatel.liveweather.di

import com.jaydippatel.liveweather.data.repository.AlertRepositoryImpl
import com.jaydippatel.liveweather.data.repository.LanguageRepositoryImpl
import com.jaydippatel.liveweather.data.repository.LocationSearchRepositoryImpl
import com.jaydippatel.liveweather.data.repository.SavedCityRepositoryImpl
import com.jaydippatel.liveweather.data.repository.WeatherRepositoryImpl
import com.jaydippatel.liveweather.domain.repository.AlertRepository
import com.jaydippatel.liveweather.domain.repository.LanguageRepository
import com.jaydippatel.liveweather.domain.repository.LocationSearchRepository
import com.jaydippatel.liveweather.domain.repository.SavedCityRepository
import com.jaydippatel.liveweather.domain.repository.WeatherRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindLanguageRepository(
        impl: LanguageRepositoryImpl
    ): LanguageRepository

    @Binds
    @Singleton
    abstract fun bindLocationSearchRepository(
        impl: LocationSearchRepositoryImpl
    ): LocationSearchRepository

    @Binds
    @Singleton
    abstract fun bindSavedCityRepository(
        impl: SavedCityRepositoryImpl
    ): SavedCityRepository

    @Binds
    @Singleton
    abstract fun bindWeatherRepository(
        impl: WeatherRepositoryImpl
    ): WeatherRepository

    @Binds
    @Singleton
    abstract fun bindAlertRepository(
        impl: AlertRepositoryImpl
    ): AlertRepository
}
