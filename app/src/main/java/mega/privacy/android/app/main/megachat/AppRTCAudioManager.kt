/*
 *  Copyright 2014 The WebRTC Project Authors. All rights reserved.
 *
 *  Use of this source code is governed by a BSD-style license
 *  that can be found in the LICENSE file in the root of the source
 *  tree. An additional intellectual property rights grant can be found
 *  in the file PATENTS.  All contributing project authors may
 *  be found in the AUTHORS file in the root of the source tree.
 */
package mega.privacy.android.app.main.megachat

import android.content.Context
import android.media.AudioManager
import android.os.Looper
import mega.privacy.android.app.utils.Constants
import org.webrtc.ThreadUtils
import timber.log.Timber

/**
 * AppRTCAudioManager manages all audio related parts of the AppRTC demo.
 */
class AppRTCAudioManager(
    private val apprtcContext: Context,
    type: Int,
) {

    /**
     * Type audio manager
     */
    var typeAudioManager = type

    private val audioManager: AudioManager?
    private var amState = AudioManagerState.UNINITIALIZED
    private var savedIsMicrophoneMute = false

    init {
        check(Thread.currentThread() == Looper.getMainLooper().thread) { "Not on main thread!" }
        audioManager = apprtcContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        start()
        AppRTCUtils.logDeviceInfo(TAG)
    }

    /**
     * Get Audio Manager
     */
    fun getAudioManager() = audioManager

    private fun start() {
        ThreadUtils.checkIsOnMainThread()
        if (amState == AudioManagerState.RUNNING) {
            Timber.e("AudioManager is already active")
            return
        }
        Timber.d("AudioManager starts... ")
        amState = AudioManagerState.RUNNING

        // Store current audio state so we can restore it when stop() is called.
        savedIsMicrophoneMute = audioManager?.isMicrophoneMute ?: false

        // Always disable microphone mute during a WebRTC call.
        setMicrophoneMute(false)
        Timber.d("AudioManager started")
    }

    /**
     * Stop
     *
     */
    fun stop() {
        Timber.d("Stopping audio manager")
        ThreadUtils.checkIsOnMainThread()
        if (amState != AudioManagerState.RUNNING) {
            Timber.e("Trying to stop AudioManager in incorrect state: $amState")
            return
        }
        typeAudioManager = Constants.INVALID_CALL_STATUS
        amState = AudioManagerState.UNINITIALIZED

        // Restore previously stored audio states.
        setMicrophoneMute(savedIsMicrophoneMute)
        Timber.d("AudioManager stopped")
    }

    /**
     * Sets the microphone mute state.
     */
    private fun setMicrophoneMute(on: Boolean) {
        if (audioManager == null) return
        val wasMuted = audioManager.isMicrophoneMute

        if (wasMuted == on) {
            return
        }
        Timber.d("Is microphone mute $on")
        audioManager.isMicrophoneMute = on
    }

    /**
     * AudioManager state.
     */
    enum class AudioManagerState {
        /**
         * Uninitialized
         */
        UNINITIALIZED,

        /**
         * Running
         */
        RUNNING
    }

    companion object {
        private const val TAG = "AppRTCAudioManager"

        /**
         * Construction.
         */
        @JvmStatic
        fun create(
            context: Context,
            type: Int,
        ): AppRTCAudioManager {
            return AppRTCAudioManager(
                context,
                type,
            )
        }
    }
}