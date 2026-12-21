package com.jaydippatel.common.di

import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.common.data.preference.AppPreferencesImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PreferenceModule {

    @Binds
    @Singleton
    abstract fun bindAppPreferences(impl: AppPreferencesImpl): AppPreferences
}

