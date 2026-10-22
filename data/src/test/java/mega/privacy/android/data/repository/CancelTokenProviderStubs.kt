package mega.privacy.android.data.repository

import nz.mega.sdk.MegaCancelToken
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.wheneverBlocking

/**
 * Runs the SDK call that a paged query passes to [CancelTokenProvider.withCallToken] with
 * [token], in the same way as the real provider runs it with a token of its own.
 */
internal suspend fun CancelTokenProvider.stubCallToken(token: MegaCancelToken) {
    wheneverBlocking { withCallToken<Any?>(any()) }
        .doSuspendableAnswer { invocation ->
            invocation.getArgument<suspend (MegaCancelToken) -> Any?>(0).invoke(token)
        }
}
