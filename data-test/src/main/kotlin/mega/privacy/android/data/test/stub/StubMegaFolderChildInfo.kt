package mega.privacy.android.data.test.stub

import nz.mega.sdk.MegaError
import nz.mega.sdk.MegaFolderChildInfo

/**
 * In-memory stub of [MegaFolderChildInfo] that is safe to use in unit tests.
 *
 * Every public instance method is overridden, so no call ever reaches the native SDK
 * (which would crash the JVM given the null native pointer). Data getters are backed by
 * constructor parameters with sensible defaults.
 */
class StubMegaFolderChildInfo(
    private val numFiles: Int = 0,
    private val numFolders: Int = 0,
    private val numByMimeType: Map<Int, Int> = emptyMap(),
    private val error: Int = MegaError.API_OK,
) : MegaFolderChildInfo(0, false) {

    override fun delete() = Unit

    override fun getTotalNum(): Int = numFiles + numFolders
    override fun getNumFiles(): Int = numFiles
    override fun getNumFolders(): Int = numFolders
    override fun getNumByMimeType(mimeType: Int): Int = numByMimeType[mimeType] ?: 0
    override fun getError(): Int = error
}
