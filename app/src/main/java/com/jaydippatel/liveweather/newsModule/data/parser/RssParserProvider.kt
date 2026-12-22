package com.jaydippatel.liveweather.newsModule.data.parser

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RssParserProvider {

    @Provides
    @Singleton
    fun provideRssParser(): RssParser = RssParser()
}
