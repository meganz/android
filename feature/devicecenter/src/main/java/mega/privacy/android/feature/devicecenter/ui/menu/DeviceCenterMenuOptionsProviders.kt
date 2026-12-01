package mega.privacy.android.feature.devicecenter.ui.menu

import dagger.Lazy
import mega.android.core.ui.model.menu.MenuActionWithIcon
import mega.privacy.android.core.nodecomponents.menu.provider.NodeMenuOptionsProvider
import mega.privacy.android.core.nodecomponents.model.NodeBottomSheetMenuItem
import mega.privacy.android.core.nodecomponents.model.NodeSelectionMenuItem
import mega.privacy.android.core.nodecomponents.qualifier.CloudDrive
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER
import mega.privacy.android.feature.devicecenter.domain.entity.DEVICE_CENTER_OTHER_DEVICE
import javax.inject.Inject

/**
 * Options of a folder row of this device. The Cloud drive options are used so that a folder gets
 * the same menu in Device centre and in Cloud drive or Backups: each option hides itself for a
 * folder in Backups.
 */
class DeviceCenterMenuOptionsProvider @Inject constructor(
    @CloudDrive private val cloudDriveOptions: Lazy<Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>>,
) : NodeMenuOptionsProvider {
    override val supportedSourceType: NodeSourceType = NodeSourceType.DEVICE_CENTER

    override fun getBottomSheetOptions(): Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>> =
        cloudDriveOptions.get()

    override fun getSelectionModeOptions(): Set<@JvmSuppressWildcards NodeSelectionMenuItem<MenuActionWithIcon>> =
        emptySet()
}

/**
 * Options of a folder row of another device: the options of [DeviceCenterMenuOptionsProvider]
 * and "Remove connection".
 */
class OtherDeviceFolderMenuOptionsProvider @Inject constructor(
    @CloudDrive private val cloudDriveOptions: Lazy<Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>>>,
    private val removeConnectionMenuItem: Lazy<RemoveConnectionBottomSheetMenuItem>,
) : NodeMenuOptionsProvider {
    override val supportedSourceType: NodeSourceType = NodeSourceType.DEVICE_CENTER_OTHER_DEVICE

    override fun getBottomSheetOptions(): Set<@JvmSuppressWildcards NodeBottomSheetMenuItem<MenuActionWithIcon>> =
        cloudDriveOptions.get() + removeConnectionMenuItem.get()

    override fun getSelectionModeOptions(): Set<@JvmSuppressWildcards NodeSelectionMenuItem<MenuActionWithIcon>> =
        emptySet()
}
