package mega.privacy.android.domain.entity.zipbrowser

/**
 * Asks for the archive password while a batch runs.
 *
 * An archive can encrypt some entries and leave others plain. The batch asks when it reaches the
 * first encrypted entry, so that it keeps the entries it already extracted and writes the rest into
 * the same place with the same folder structure.
 */
fun interface ZipBatchPasswordRequest {

    /**
     * Returns the password to extract [entryPath] again with.
     *
     * @param cause [ZipArchiveException.PasswordRequired] when the batch has no password, or
     * [ZipArchiveException.WrongPassword] when the archive rejected the password
     * @return the password, or null to record the entry as failed. The batch does not ask again
     * after null, so that the user is not asked once for each remaining encrypted entry.
     */
    suspend fun requestPassword(entryPath: String, cause: ZipArchiveException): CharArray?
}
