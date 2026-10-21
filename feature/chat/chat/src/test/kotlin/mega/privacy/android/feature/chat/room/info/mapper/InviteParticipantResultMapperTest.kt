package mega.privacy.android.feature.chat.room.info.mapper

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.domain.entity.ChatRequest
import mega.privacy.android.domain.exception.MegaException
import mega.privacy.android.domain.exception.chat.ParticipantAlreadyExistsException
import mega.privacy.android.feature.chat.room.info.model.InviteContactToChatResult
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock

class InviteParticipantResultMapperTest {

    private val underTest = InviteParticipantResultMapper()

    private val chatRequest = mock<ChatRequest>()

    @Test
    fun `test that invoke returns GeneralError when the only error is not ParticipantAlreadyExistsException`() {
        val results = listOf(Result.success(chatRequest), Result.failure(generalError()))

        assertThat(underTest(results)).isEqualTo(InviteContactToChatResult.GeneralError)
    }

    @Test
    fun `test that invoke returns AlreadyExistsError when the only error is ParticipantAlreadyExistsException`() {
        val results = listOf(
            Result.success(chatRequest),
            Result.failure(ParticipantAlreadyExistsException()),
        )

        assertThat(underTest(results)).isEqualTo(InviteContactToChatResult.AlreadyExistsError)
    }

    @Test
    fun `test that invoke returns SomeAddedSomeNot when more than one contact fails`() {
        val results = listOf(
            Result.success(chatRequest),
            Result.success(chatRequest),
            Result.failure(ParticipantAlreadyExistsException()),
            Result.failure(generalError()),
        )

        assertThat(underTest(results))
            .isEqualTo(InviteContactToChatResult.SomeAddedSomeNot(success = 2, error = 2))
    }

    @Test
    fun `test that invoke returns MultipleContactsAdded when all the contacts are added`() {
        val results = List(4) { Result.success(chatRequest) }

        assertThat(underTest(results))
            .isEqualTo(InviteContactToChatResult.MultipleContactsAdded(success = 4))
    }

    @Test
    fun `test that invoke returns OnlyOneContactAdded when the only contact is added`() {
        val results = listOf(Result.success(chatRequest))

        assertThat(underTest(results)).isEqualTo(InviteContactToChatResult.OnlyOneContactAdded)
    }

    private fun generalError() = MegaException(errorCode = -11, errorString = "access error")
}
