package com.jaydippatel.liveweather.newsModule.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject
import javax.inject.Singleton

interface NewsDispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

@Singleton
class DefaultNewsDispatcherProvider @Inject constructor() : NewsDispatcherProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
