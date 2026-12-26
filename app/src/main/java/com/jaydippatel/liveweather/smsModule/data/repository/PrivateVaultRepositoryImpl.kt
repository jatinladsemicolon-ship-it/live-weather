package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.PrivateVaultConfigEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.domain.model.PrivateVaultStatus
import com.jaydippatel.liveweather.smsModule.domain.repository.PrivateVaultRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrivateVaultRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : PrivateVaultRepository {

    override fun observeVaultStatus(): Flow<PrivateVaultStatus> {
        return localDataSource.observeVaultConfig()
            .map { config ->
                PrivateVaultStatus(
                    isPinSet = !config?.pinHash.isNullOrBlank(),
                    isBiometricEnabled = config?.isBiometricEnabled == true,
                    securityQuestion = config?.securityQuestion,
                    recoveryEmail = config?.recoveryEmail,
                    hasSecurityAnswer = !config?.securityAnswerHash.isNullOrBlank()
                )
            }
            .flowOn(dispatchers.io)
    }

    override suspend fun setPin(pin: String): SmsResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            val current = localDataSource.getVaultConfig() ?: PrivateVaultConfigEntity()
            localDataSource.upsertVaultConfig(current.copy(pinHash = sha256(pin)))
            SmsResult.Success(Unit)
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun verifyPin(pin: String): SmsResult<Boolean> = withContext(dispatchers.io) {
        runCatching {
            val storedHash = localDataSource.getVaultConfig()?.pinHash
            SmsResult.Success(storedHash != null && storedHash == sha256(pin))
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun setBiometricEnabled(enabled: Boolean): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                val current = localDataSource.getVaultConfig() ?: PrivateVaultConfigEntity()
                localDataSource.upsertVaultConfig(current.copy(isBiometricEnabled = enabled))
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setSecurityQuestion(question: String, answer: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                val normalizedQuestion = question.trim()
                val answerHash = hashAnswer(answer)
                val current = localDataSource.getVaultConfig() ?: PrivateVaultConfigEntity()
                localDataSource.upsertVaultConfig(
                    current.copy(
                        securityQuestion = normalizedQuestion,
                        securityAnswerHash = answerHash
                    )
                )
                val saved = localDataSource.getVaultConfig()
                if (saved?.securityQuestion != normalizedQuestion || saved.securityAnswerHash != answerHash) {
                    SmsResult.Error(SmsError.DatabaseError())
                } else {
                    SmsResult.Success(Unit)
                }
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun verifySecurityAnswer(answer: String): SmsResult<Boolean> =
        withContext(dispatchers.io) {
            runCatching {
                val stored = localDataSource.getVaultConfig()?.securityAnswerHash
                SmsResult.Success(!stored.isNullOrBlank() && stored == hashAnswer(answer))
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setRecoveryEmail(email: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                val normalized = email.trim()
                val current = localDataSource.getVaultConfig() ?: PrivateVaultConfigEntity()
                localDataSource.upsertVaultConfig(current.copy(recoveryEmail = normalized))
                val saved = localDataSource.getVaultConfig()
                if (saved?.recoveryEmail != normalized) {
                    SmsResult.Error(SmsError.DatabaseError())
                } else {
                    SmsResult.Success(Unit)
                }
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun verifyRecoveryEmail(email: String): SmsResult<Boolean> =
        withContext(dispatchers.io) {
            runCatching {
                val stored = localDataSource.getVaultConfig()?.recoveryEmail
                SmsResult.Success(
                    !stored.isNullOrBlank() && stored.equals(email.trim(), ignoreCase = true)
                )
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun clearVaultPin(): SmsResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            val current = localDataSource.getVaultConfig() ?: PrivateVaultConfigEntity()
            localDataSource.upsertVaultConfig(
                current.copy(pinHash = null, isBiometricEnabled = false)
            )
            SmsResult.Success(Unit)
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    private fun hashAnswer(answer: String): String =
        sha256(answer.trim().lowercase(Locale.ROOT))

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
