package mega.privacy.android.data.database.spec

import androidx.room.DeleteTable
import androidx.room.migration.AutoMigrationSpec
import mega.privacy.android.data.database.MegaDatabaseConstant

/**
 * Auto migration spec from version 128 to 129.
 *
 * Pinned Home items are stored by the SDK as an account attribute, so the local table is dropped.
 * No release ever wrote to it, so there is nothing to carry over.
 */
@DeleteTable(
    tableName = MegaDatabaseConstant.TABLE_HOME_PINNED_ITEM,
)
internal class AutoMigrationSpec128to129 : AutoMigrationSpec
