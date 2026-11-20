package mega.privacy.android.data.database.entity.multiaccount

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import mega.privacy.android.data.database.multiaccount.TABLE_REGISTERED_ACCOUNT

/**
 * An account registered on this device. The database file is encrypted as a whole, so the session
 * is stored as it is.
 *
 * @property userHandle User handle of the account.
 * @property email Email of the account when it was last signed in.
 * @property session Session of the account.
 * @property fullName Full name of the account, or null when unknown.
 * @property accountType Name of the account type, or null when unknown.
 * @property lastLoginTime Time of the last login, in milliseconds since the epoch.
 */
@Entity(tableName = TABLE_REGISTERED_ACCOUNT)
internal data class RegisteredAccountEntity(
    @PrimaryKey
    @ColumnInfo(name = "user_handle") val userHandle: Long,
    @ColumnInfo(name = "email") val email: String,
    @ColumnInfo(name = "session") val session: String,
    @ColumnInfo(name = "full_name") val fullName: String?,
    @ColumnInfo(name = "account_type") val accountType: String?,
    @ColumnInfo(name = "last_login_at") val lastLoginTime: Long,
) {
    // Leaves out the session, email and name, so that logging an entity does not leak them.
    override fun toString(): String = "RegisteredAccountEntity(userHandle=$userHandle, " +
        "accountType=$accountType, lastLoginTime=$lastLoginTime)"
}
