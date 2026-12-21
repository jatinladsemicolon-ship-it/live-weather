package com.jaydippatel.liveweather.contactModule.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface ContactDispatcherProvider {
    val main: CoroutineDispatcher
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

@Singleton
class DefaultContactDispatcherProvider @Inject constructor() : ContactDispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

interface ContactTimeProvider {
    fun nowMillis(): Long
}

@Singleton
class SystemContactTimeProvider @Inject constructor() : ContactTimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

interface ContactIdGenerator {
    fun generateId(): String
}

@Singleton
class UuidContactIdGenerator @Inject constructor() : ContactIdGenerator {
    override fun generateId(): String = UUID.randomUUID().toString()
}

object PhoneNumberNormalizer {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits.ifEmpty { trimmed }
    }

    fun areEqual(first: String, second: String): Boolean {
        val n1 = normalize(first)
        val n2 = normalize(second)
        return n1.isNotEmpty() && n1 == n2
    }
}
