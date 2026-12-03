package mega.privacy.android.data.repository.security

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import mega.privacy.android.data.gateway.security.PasscodeStoreGateway
import mega.privacy.android.data.mapper.security.PasscodeTimeoutMapper
import mega.privacy.android.data.mapper.security.PasscodeTypeMapper
import mega.privacy.android.data.mapper.security.PasscodeTypeStringMapper
import mega.privacy.android.domain.entity.passcode.PasscodeTimeout
import mega.privacy.android.domain.entity.passcode.PasscodeType
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.qualifier.IoDispatcher
import mega.privacy.android.domain.repository.security.PasscodeRepository
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
internal class PasscodeRepositoryImpl @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val passcodeStoreGateway: PasscodeStoreGateway,
    private val passcodeTimeoutMapper: PasscodeTimeoutMapper,
    private val passcodeTypeMapper: PasscodeTypeMapper,
    private val passcodeTypeStringMapper: PasscodeTypeStringMapper,
    @ApplicationScope applicationScope: CoroutineScope,
) : PasscodeRepository {
    private val unsavedLockState = MutableStateFlow<Boolean?>(null)

    private val isLockStateEvaluated = MutableStateFlow(false)

    private val lockState = currentLockState()
        .stateIn(applicationScope, SharingStarted.Eagerly, null)

    /**
     * Null until the lock state of this process is evaluated. When the evaluation ends,
     * [currentLockState] is collected again instead of [lockState], because [lockState] can still
     * hold the value from before the evaluation wrote the lock state. This flow is shared, so that
     * a collector that starts after the evaluation gets the lock state immediately and does not
     * wait for a store read.
     */
    private val evaluatedLockState = isLockStateEvaluated
        .flatMapLatest { isEvaluated ->
            if (isEvaluated) currentLockState().map { it == true } else emptyFlow()
        }
        .stateIn(applicationScope, SharingStarted.Eagerly, null)

    private fun currentLockState() = combine(
        passcodeStoreGateway.monitorLockState(),
        unsavedLockState,
    ) { stored, unsaved -> unsaved ?: stored }
        .flowOn(ioDispatcher)

    override fun monitorFailedAttempts() = passcodeStoreGateway.monitorFailedAttempts()
        .flowOn(ioDispatcher)

    override suspend fun setFailedAttempts(attempts: Int) = withContext(ioDispatcher) {
        passcodeStoreGateway.setFailedAttempts(attempts)
    }

    override suspend fun setPasscode(passcode: String?) = withContext(ioDispatcher) {
        passcodeStoreGateway.setPasscode(passcode)
    }

    override suspend fun getPasscode() = withContext(ioDispatcher) {
        passcodeStoreGateway.getPasscode()
    }

    /**
     * If the store cannot write the lock state, for example because the device storage is full,
     * the state is kept in memory and used until a later write succeeds. Without the in-memory
     * state, the passcode does not lock when the storage is full, because the store keeps the
     * previous value.
     */
    override suspend fun setLocked(locked: Boolean) = withContext(ioDispatcher) {
        try {
            passcodeStoreGateway.setLockedState(locked)
            unsavedLockState.value = null
        } catch (e: IOException) {
            Timber.w(e, "Passcode lock state write failed, the state is kept in memory")
            unsavedLockState.value = locked
        }
    }

    override fun monitorLockState() = lockState

    override fun setLockStateEvaluated() {
        isLockStateEvaluated.value = true
    }

    override fun monitorEvaluatedLockState() = evaluatedLockState.filterNotNull()

    override suspend fun setLastPausedTime(lastPausedUTCTimestamp: Long?) =
        withContext(ioDispatcher) {
            passcodeStoreGateway.setLastBackgroundTime(
                lastPausedUTCTimestamp
            )
        }

    override suspend fun getLastPausedTime(): Long? = passcodeStoreGateway
        .monitorLastBackgroundTime()
        .flowOn(ioDispatcher)
        .firstOrNull()

    override fun monitorIsPasscodeEnabled() =
        passcodeStoreGateway.monitorPasscodeEnabledState()
            .flowOn(ioDispatcher)

    override suspend fun setPasscodeEnabled(enabled: Boolean) = withContext(ioDispatcher) {
        passcodeStoreGateway.setPasscodeEnabledState(enabled)
    }

    override fun monitorPasscodeTimeOut() =
        passcodeStoreGateway.monitorPasscodeTimeOut()
            .map { passcodeTimeoutMapper(it) }
            .flowOn(ioDispatcher)

    override suspend fun setPasscodeTimeOut(passcodeTimeout: PasscodeTimeout?) =
        withContext(ioDispatcher) {
            passcodeStoreGateway.setPasscodeTimeout(
                when (passcodeTimeout) {
                    null -> null
                    PasscodeTimeout.Immediate -> 0
                    is PasscodeTimeout.TimeSpan -> passcodeTimeout.milliseconds
                }
            )
        }

    override fun monitorPasscodeType() = combine(
        passcodeStoreGateway.monitorPasscodeType(),
        passcodeStoreGateway.monitorBiometricEnabledState()
    ) { type, biometricsEnabled ->
        passcodeTypeMapper(type, biometricsEnabled)
    }.flowOn(ioDispatcher)

    override suspend fun setPasscodeType(passcodeType: PasscodeType?) = withContext(ioDispatcher) {
        when (passcodeType) {
            null -> {
                passcodeStoreGateway.setBiometricsEnabled(false)
                passcodeStoreGateway.setPasscodeType(null)
            }

            is PasscodeType.Biometric -> {
                passcodeStoreGateway.setBiometricsEnabled(true)
                passcodeStoreGateway.setPasscodeType(passcodeTypeStringMapper(passcodeType.fallback))
            }

            else -> {
                passcodeStoreGateway.setBiometricsEnabled(false)
                passcodeStoreGateway.setPasscodeType(passcodeTypeStringMapper(passcodeType))
            }
        }
    }

    override suspend fun setConfigurationChangedStatus(isConfigurationChanged: Boolean) =
        withContext(ioDispatcher) {
            passcodeStoreGateway.setConfigurationChangedStatus(isConfigurationChanged = isConfigurationChanged)
        }

    override fun monitorConfigurationChangedStatus() =
        passcodeStoreGateway.monitorConfigurationChangedStatus()
            .flowOn(ioDispatcher)
}
