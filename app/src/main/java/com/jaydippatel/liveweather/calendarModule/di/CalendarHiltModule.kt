package com.jaydippatel.liveweather.calendarModule.di

import com.jaydippatel.liveweather.calendarModule.data.repository.DeviceCalendarRepositoryImpl
import com.jaydippatel.liveweather.calendarModule.domain.repository.DeviceCalendarRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CalendarHiltModule {

    @Binds
    @Singleton
    abstract fun bindDeviceCalendarRepository(
        impl: DeviceCalendarRepositoryImpl
    ): DeviceCalendarRepository
}
