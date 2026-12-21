package com.jaydippatel.liveweather.smsModule.core

import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface TimeProvider {
    fun nowMillis(): Long
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

interface IdGenerator {
    fun generateId(): String
}

@Singleton
class UuidIdGenerator @Inject constructor() : IdGenerator {
    override fun generateId(): String = UUID.randomUUID().toString()
}
