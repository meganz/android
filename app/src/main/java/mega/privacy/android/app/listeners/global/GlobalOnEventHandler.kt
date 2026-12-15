package mega.privacy.android.app.listeners.global

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mega.privacy.android.data.mapper.StorageStateMapper
import mega.privacy.android.data.wrapper.CookieEnabledCheckWrapper
import mega.privacy.android.domain.entity.MyAccountUpdate
import mega.privacy.android.domain.entity.StorageState
import mega.privacy.android.domain.entity.featureflag.MiscLoadedState
import mega.privacy.android.domain.featuretoggle.ApiFeatures
import mega.privacy.android.domain.qualifier.ApplicationScope
import mega.privacy.android.domain.usecase.GetAccountDetailsUseCase
import mega.privacy.android.domain.usecase.account.BroadcastMyAccountUpdateUseCase
import mega.privacy.android.domain.usecase.account.SetSecurityUpgradeInAppUseCase
import mega.privacy.android.domain.usecase.domainmigration.UpdateDomainNameUseCase
import mega.privacy.android.domain.usecase.featureflag.GetFeatureFlagValueUseCase
import mega.privacy.android.domain.usecase.setting.BroadcastMiscStateUseCase
import nz.mega.sdk.MegaEvent
import timber.log.Timber
import javax.inject.Inject

class GlobalOnEventHandler @Inject constructor(
    @ApplicationContext private val appContext: Context,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val storageStateMapper: StorageStateMapper,
    private val setSecurityUpgradeInAppUseCase: SetSecurityUpgradeInAppUseCase,
    private val broadcastMiscStateUseCase: BroadcastMiscStateUseCase,
    private val getAccountDetailsUseCase: GetAccountDetailsUseCase,
    private val updateDomainNameUseCase: UpdateDomainNameUseCase,
    private val broadcastMyAccountUpdateUseCase: BroadcastMyAccountUpdateUseCase,
    private val cookieEnabledCheckWrapper: CookieEnabledCheckWrapper,
    private val getFeatureFlagValueUseCase: GetFeatureFlagValueUseCase,
) {

    operator fun invoke(event: MegaEvent?) {
        if (event == null) return

        Timber.d("Event received: text(${event.text}), type(${event.type}), number(${event.number})")

        when (event.type) {
            MegaEvent.EVENT_STORAGE -> {
                val state = storageStateMapper(event.number.toInt())
                Timber.d("EVENT_STORAGE: $state")
                when (state) {
                    StorageState.Change -> refreshAccountDetail()
                    // `OverDiskQuotaPaywallInitialiser` opens the paywall from
                    // `MonitorStorageStateEventUseCase`, because the paywall screen uses the
                    // same use case to close itself.
                    StorageState.PayWall -> Unit

                    else -> sendMyAccountUpdateBroadcast(
                        MyAccountUpdate.Action.STORAGE_STATE_CHANGED,
                        state
                    )
                }
            }

            MegaEvent.EVENT_ACCOUNT_BLOCKED -> {
                Timber.d("EVENT_ACCOUNT_BLOCKED: %s", event.number)
            }

            MegaEvent.EVENT_BUSINESS_STATUS -> sendBroadcastUpdateAccountDetails()
            MegaEvent.EVENT_MISC_FLAGS_READY -> {
                applicationScope.launch {
                    broadcastMiscStateUseCase(MiscLoadedState.FlagsReady)
                    updateDomainName()
                    updateExternalOpenState(EXTERNAL_IMAGE_ALIAS, ApiFeatures.ExternalImageOpen)
                    updateExternalOpenState(EXTERNAL_VIDEO_ALIAS, ApiFeatures.ExternalVideoOpen)
                    // The file opens in the revamped audio player, so both flags are required.
                    updateExternalOpenState(
                        EXTERNAL_AUDIO_ALIAS,
                        ApiFeatures.ExternalAudioOpen,
                        ApiFeatures.AudioPlayerRevamp,
                    )
                }
                cookieEnabledCheckWrapper.checkEnabledCookies()
            }

            MegaEvent.EVENT_UPGRADE_SECURITY -> applicationScope.launch {
                setSecurityUpgradeInAppUseCase(true)
            }
        }
    }

    private fun refreshAccountDetail() {
        applicationScope.launch {
            runCatching {
                getAccountDetailsUseCase(forceRefresh = true)
            }.onFailure {
                Timber.e(it)
            }
        }
    }

    private suspend fun updateDomainName() {
        runCatching { updateDomainNameUseCase() }
            .onFailure { Timber.e(it, "UpdateDomainNameUseCase failed") }
    }

    /**
     * Shows or hides MEGA in the "Open with" chooser for one file type, from [flags]. MEGA is shown
     * only when all [flags] are enabled. The manifest declares the activity-alias of each file type
     * as disabled, so the alias stays hidden until this function enables it.
     *
     * @param alias the class name of the activity-alias of the file type
     * @param flags the remote flags of the file type
     */
    private suspend fun updateExternalOpenState(alias: String, vararg flags: ApiFeatures) {
        val isEnabled = flags.all { flag ->
            runCatching { getFeatureFlagValueUseCase(flag) }.getOrElse { false }
        }
        runCatching {
            val component = ComponentName(appContext.packageName, alias)
            // DEFAULT, not DISABLED, so that the manifest value applies again if the alias is
            // declared enabled in the manifest after the rollout.
            val desiredState = if (isEnabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            }
            val packageManager = appContext.packageManager
            if (packageManager.getComponentEnabledSetting(component) != desiredState) {
                packageManager.setComponentEnabledSetting(
                    component, desiredState, PackageManager.DONT_KILL_APP,
                )
            }
        }.onFailure {
            Timber.e(it, "Failed to update the external open state of $alias")
        }
    }

    private fun sendBroadcastUpdateAccountDetails() {
        sendMyAccountUpdateBroadcast(MyAccountUpdate.Action.UPDATE_ACCOUNT_DETAILS, null)
    }

    /**
     * Send broadcast to App Event
     */
    private fun sendMyAccountUpdateBroadcast(
        action: MyAccountUpdate.Action,
        storageState: StorageState?,
    ) =
        applicationScope.launch {
            val data = MyAccountUpdate(
                action = action,
                storageState = storageState
            )
            broadcastMyAccountUpdateUseCase(data)
        }

    companion object {
        private const val EXTERNAL_IMAGE_ALIAS =
            "mega.privacy.android.app.appstate.MegaActivityExternalImage"
        private const val EXTERNAL_VIDEO_ALIAS =
            "mega.privacy.android.app.appstate.MegaActivityExternalVideo"
        private const val EXTERNAL_AUDIO_ALIAS =
            "mega.privacy.android.app.appstate.MegaActivityExternalAudio"
    }
}
