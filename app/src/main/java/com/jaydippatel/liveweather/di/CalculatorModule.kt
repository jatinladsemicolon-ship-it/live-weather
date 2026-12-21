package com.jaydippatel.liveweather.di

import com.jaydippatel.liveweather.calculatorModule.domain.repository.CalculatorRepository
import com.jaydippatel.liveweather.calculatorModule.data.repository.CalculatorRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CalculatorHiltModule {

    @Binds
    @Singleton
    abstract fun bindCalculatorRepository(
        impl: CalculatorRepositoryImpl
    ): CalculatorRepository
}
