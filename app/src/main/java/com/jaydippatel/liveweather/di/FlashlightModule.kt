package com.jaydippatel.liveweather.di

import com.jaydippatel.liveweather.flashlightModule.BatteryRepositoryImpl
import com.jaydippatel.liveweather.data.repository.FlashlightRepositoryImpl
import com.jaydippatel.liveweather.flashlightModule.BatteryRepository
import com.jaydippatel.liveweather.flashlightModule.FlashlightRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class FlashlightModule {

    @Binds
    abstract fun bindFlashlightRepository(impl: FlashlightRepositoryImpl): FlashlightRepository

    @Binds
    abstract fun bindBatteryRepository(impl: BatteryRepositoryImpl): BatteryRepository
}
