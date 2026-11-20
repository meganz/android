package mega.privacy.android.data.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import mega.privacy.android.data.database.entity.multiaccount.RegisteredAccountEntity
import mega.privacy.android.data.database.multiaccount.TABLE_REGISTERED_ACCOUNT

/**
 * DAO for the registered accounts table.
 */
@Dao
internal interface RegisteredAccountDao {

    /**
     * Get all registered accounts.
     */
    @Query("SELECT * FROM $TABLE_REGISTERED_ACCOUNT")
    suspend fun getAll(): List<RegisteredAccountEntity>

    /**
     * Get the registered account with [userHandle], or null when it is not registered.
     */
    @Query("SELECT * FROM $TABLE_REGISTERED_ACCOUNT WHERE user_handle = :userHandle")
    suspend fun getByUserHandle(userHandle: Long): RegisteredAccountEntity?

    /**
     * Insert the account, or update it when it is already registered.
     */
    @Upsert
    suspend fun upsert(entity: RegisteredAccountEntity)

    /**
     * Delete the account with [userHandle].
     */
    @Query("DELETE FROM $TABLE_REGISTERED_ACCOUNT WHERE user_handle = :userHandle")
    suspend fun deleteByUserHandle(userHandle: Long)

    /**
     * Replace the account with [userHandle] by the result of [transform] in one transaction.
     *
     * @param transform Receives the stored account, or null when it is not registered, and returns
     * the account to store, or null to leave the table unchanged.
     */
    @Transaction
    suspend fun update(
        userHandle: Long,
        transform: (RegisteredAccountEntity?) -> RegisteredAccountEntity?,
    ) {
        val updated = transform(getByUserHandle(userHandle)) ?: return
        upsert(updated)
    }
}
