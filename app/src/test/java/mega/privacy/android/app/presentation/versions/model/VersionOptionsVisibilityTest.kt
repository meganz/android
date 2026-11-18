package mega.privacy.android.app.presentation.versions.model

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.shares.AccessPermission
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import java.util.stream.Stream

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class VersionOptionsVisibilityTest {

    private val deletePermissions = setOf(AccessPermission.FULL, AccessPermission.OWNER)
    private val revertPermissions =
        setOf(AccessPermission.READWRITE, AccessPermission.FULL, AccessPermission.OWNER)

    fun permissions(): Stream<AccessPermission?> =
        (AccessPermission.entries + listOf(null)).stream()

    private fun visibility(
        isCurrentVersion: Boolean = false,
        versionsCount: Int = 2,
        accessPermission: AccessPermission? = AccessPermission.OWNER,
        isInBackups: Boolean = false,
        isInRubbishBin: Boolean = false,
    ) = versionOptionsVisibility(
        isCurrentVersion = isCurrentVersion,
        versionsCount = versionsCount,
        accessPermission = accessPermission,
        isInBackups = isInBackups,
        isInRubbishBin = isInRubbishBin,
    )

    @ParameterizedTest(name = "isCurrentVersion={0}, isInBackups={1}, isInRubbishBin={2}")
    @MethodSource("allFlags")
    fun `test that versionOptionsVisibility always shows download`(
        isCurrentVersion: Boolean,
        isInBackups: Boolean,
        isInRubbishBin: Boolean,
    ) {
        val result = visibility(
            isCurrentVersion = isCurrentVersion,
            versionsCount = 1,
            accessPermission = AccessPermission.READ,
            isInBackups = isInBackups,
            isInRubbishBin = isInRubbishBin,
        )

        assertThat(result.showDownload).isTrue()
    }

    @ParameterizedTest(name = "permission={0}")
    @MethodSource("permissions")
    fun `test that versionOptionsVisibility shows delete only for full or owner permission when the file is not in backups and has more than one version`(
        permission: AccessPermission?,
    ) {
        val result = visibility(versionsCount = 2, accessPermission = permission)

        assertThat(result.showDelete).isEqualTo(permission in deletePermissions)
    }

    @Test
    fun `test that versionOptionsVisibility hides delete when the file is not in backups and has one version`() {
        val result = visibility(versionsCount = 1, accessPermission = AccessPermission.OWNER)

        assertThat(result.showDelete).isFalse()
    }

    @Test
    fun `test that versionOptionsVisibility shows delete for the current version when the file is not in backups and has more than one version`() {
        val result = visibility(isCurrentVersion = true, versionsCount = 3)

        assertThat(result.showDelete).isTrue()
    }

    @ParameterizedTest(name = "permission={0}")
    @MethodSource("permissions")
    fun `test that versionOptionsVisibility shows delete for a previous version in backups only for full or owner permission`(
        permission: AccessPermission?,
    ) {
        val result = visibility(
            isCurrentVersion = false,
            versionsCount = 1,
            accessPermission = permission,
            isInBackups = true,
        )

        assertThat(result.showDelete).isEqualTo(permission in deletePermissions)
    }

    @Test
    fun `test that versionOptionsVisibility hides delete for the current version when the file is in backups`() {
        val result = visibility(
            isCurrentVersion = true,
            versionsCount = 3,
            accessPermission = AccessPermission.OWNER,
            isInBackups = true,
        )

        assertThat(result.showDelete).isFalse()
    }

    @ParameterizedTest(name = "permission={0}")
    @MethodSource("permissions")
    fun `test that versionOptionsVisibility shows revert for a previous version only for read write, full or owner permission`(
        permission: AccessPermission?,
    ) {
        val result = visibility(accessPermission = permission)

        assertThat(result.showRevert).isEqualTo(permission in revertPermissions)
    }

    @Test
    fun `test that versionOptionsVisibility hides revert for the current version`() {
        val result = visibility(isCurrentVersion = true)

        assertThat(result.showRevert).isFalse()
    }

    @Test
    fun `test that versionOptionsVisibility hides revert when the file is in backups`() {
        val result = visibility(isInBackups = true)

        assertThat(result.showRevert).isFalse()
    }

    @Test
    fun `test that versionOptionsVisibility hides revert when the file is in the rubbish bin`() {
        val result = visibility(isInRubbishBin = true)

        assertThat(result.showRevert).isFalse()
    }

    @Test
    fun `test that versionOptionsVisibility shows delete when the file is in the rubbish bin and has more than one version`() {
        val result = visibility(isInRubbishBin = true, versionsCount = 2)

        assertThat(result.showDelete).isTrue()
    }

    fun allFlags(): Stream<Arguments> {
        val values = listOf(true, false)
        return values.flatMap { current ->
            values.flatMap { backups ->
                values.map { rubbish -> Arguments.of(current, backups, rubbish) }
            }
        }.stream()
    }
}
