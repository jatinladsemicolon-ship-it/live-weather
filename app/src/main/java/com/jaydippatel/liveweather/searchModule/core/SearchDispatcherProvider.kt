package com.jaydippatel.liveweather.searchModule.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject
import javax.inject.Singleton

interface SearchDispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

@Singleton
class DefaultSearchDispatcherProvider @Inject constructor() : SearchDispatcherProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
