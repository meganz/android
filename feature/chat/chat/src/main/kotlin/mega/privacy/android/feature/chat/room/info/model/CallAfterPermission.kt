package mega.privacy.android.feature.chat.room.info.model

/**
 * The call action that runs after the user grants the call permissions.
 */
enum class CallAfterPermission {
    AudioCall,
    VideoCall,
    StartOrJoinMeeting,
    AnswerCall,
    HoldAndAnswerCall,
    EndAndAnswerCall,
}
