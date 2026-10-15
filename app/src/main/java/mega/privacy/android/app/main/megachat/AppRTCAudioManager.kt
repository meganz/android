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
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Looper
import android.os.Vibrator
import android.provider.Settings
import androidx.core.net.toUri
import mega.privacy.android.app.R
import mega.privacy.android.app.interfaces.OnProximitySensorListener
import mega.privacy.android.app.utils.CallUtil
import mega.privacy.android.app.utils.ChatUtil
import mega.privacy.android.app.utils.Constants
import org.webrtc.ThreadUtils
import timber.log.Timber
import java.io.IOException

/**
 * AppRTCAudioManager manages all audio related parts of the AppRTC demo.
 */
class AppRTCAudioManager(
    private val apprtcContext: Context,
    type: Int,
    private val removeRingInAudioManager: () -> Unit,
    private val onProximityRouteChange: (isNear: Boolean) -> Unit,
) {


    /**
     * Proximity sensor listener
     */
    var proximitySensorListener: OnProximitySensorListener? = null

    /**
     * Type audio manager
     */
    var typeAudioManager = type

    private val audioManager: AudioManager?
    private var amState = AudioManagerState.UNINITIALIZED
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var savedIsMicrophoneMute = false
    private var isIncomingSound = false
    private var previousVolume = 0

    // Proximity sensor object. It measures the proximity of an object in cm
    // relative to the view screen of a device and can therefore be used to
    // assist device switching (close to ear <=> use headset earpiece if
    // available, far from ear <=> use speaker phone).
    private var proximitySensor: AppRTCProximitySensor? = null

    // Callback method for changes in audio focus.
    private var audioFocusChangeListener: AudioManager.OnAudioFocusChangeListener? = null

    init {
        check(Thread.currentThread() == Looper.getMainLooper().thread) { "Not on main thread!" }
        audioManager = apprtcContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        start()
        AppRTCUtils.logDeviceInfo(TAG)
    }

    private fun registerProximitySensor(): Boolean {
        // Create and initialize the proximity sensor.
        // Note that, the sensor will not be active until start() has been called.
        //This method will be called each time a state change is detected.
        if (proximitySensor != null) return false
        Timber.d("Registering proximity sensor")
        proximitySensor =
            AppRTCProximitySensor.create(apprtcContext) { onProximitySensorChangedState() }
        return true
    }


    /**
     * Get Audio Manager
     */
    fun getAudioManager() = audioManager

    /**
     * Start proximity sensor
     *
     * @return
     */
    fun startProximitySensor(): Boolean {
        if (registerProximitySensor()) {
            Timber.d("Starting proximity sensor")
            proximitySensor?.start()
            return true
        }
        return false
    }

    /**
     * This method is called when the proximity sensor reports a state change,
     * e.g. from "NEAR to FAR" or from "FAR to NEAR".
     */
    private fun onProximitySensorChangedState() {
        val isNear = proximitySensor?.sensorReportsNearState() ?: false
        if (isNear) {
            proximitySensor?.turnOffScreen()
            Timber.d("Screen off")
        } else {
            proximitySensor?.turnOnScreen()
            Timber.d("Screen on")
        }
        onProximityRouteChange(isNear)
        proximitySensorListener?.needToUpdate(isNear)
    }

    private fun setAudioManagerValues() {
        Timber.d("Updating values of Chat Audio Manager...")
        if (typeAudioManager == Constants.AUDIO_MANAGER_CALL_OUTGOING) {
            Timber.d("If there was also an incoming call (stop incoming call sound)")
            stopAudioSignals()
            outgoingCallSound()
        } else if (typeAudioManager == Constants.AUDIO_MANAGER_CALL_RINGING) {
            Timber.d("If there is another incoming call (stop the sound of the previous incoming call)")
            stopAudioSignals()
            incomingCallSound()
            checkVibration()
        }
    }

    private fun outgoingCallSound() {
        if (audioManager == null || mediaPlayer?.isPlaying == true) return
        audioManager.setStreamVolume(
            AudioManager.STREAM_VOICE_CALL, audioManager.getStreamVolume(
                AudioManager.STREAM_VOICE_CALL
            ), 0
        )
        val res = apprtcContext.resources
        val afd = res.openRawResourceFd(R.raw.outgoing_voice_video_call)
        if (mediaPlayer != null) {
            stopSound()
        }
        mediaPlayer = MediaPlayer().apply {
            setAudioStreamType(AudioManager.STREAM_VOICE_CALL)
            isLooping = true
        }
        try {
            mediaPlayer?.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            Timber.d("Preparing mediaPlayer")
            mediaPlayer?.prepare()
        } catch (e: IOException) {
            e.printStackTrace()
            Timber.e(e, "Error preparing mediaPlayer")
            return
        }
        Timber.d("Start outgoing call sound")
        mediaPlayer?.start()
        isIncomingSound = false
    }

    private fun incomingCallSound() {
        if (audioManager == null || mediaPlayer?.isPlaying == true) return
        val ringtoneUri = Settings.System.getString(
            apprtcContext.contentResolver,
            Settings.System.RINGTONE
        )?.toUri() ?: return
        if (mediaPlayer != null) {
            stopSound()
        }
        mediaPlayer = MediaPlayer()
        if (audioManager.ringerMode != AudioManager.RINGER_MODE_SILENT) {
            audioManager.setStreamVolume(
                AudioManager.STREAM_RING, audioManager.getStreamVolume(
                    AudioManager.STREAM_RING
                ), 0
            )
        }
        mediaPlayer?.setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build()
        )
        mediaPlayer?.setAudioStreamType(AudioManager.STREAM_RING)
        mediaPlayer?.isLooping = true
        try {
            mediaPlayer?.setDataSource(apprtcContext, ringtoneUri)
            Timber.d("Preparing mediaPlayer")
            mediaPlayer?.prepare()
        } catch (e: IOException) {
            e.printStackTrace()
            Timber.e(e, "Error preparing mediaPlayer")
            return
        }
        Timber.d("Start incoming call sound")
        mediaPlayer?.start()
        previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_RING)
        isIncomingSound = true
    }

    private fun checkVibration() {
        if (audioManager == null) return
        Timber.d(
            "Ringer mode: ${audioManager.ringerMode}, Stream volume: ${
                audioManager.getStreamVolume(
                    AudioManager.STREAM_RING
                )
            }, Voice call volume: ${audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)}",
        )
        if (CallUtil.participatingInACall()) {
            if (vibrator == null || vibrator?.hasVibrator() == false) return
            stopVibration()
            return
        }
        when (audioManager.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> stopVibration()
            AudioManager.RINGER_MODE_VIBRATE -> startVibration()
            AudioManager.RINGER_MODE_NORMAL -> if (audioManager.getStreamVolume(AudioManager.STREAM_RING) == 0 && audioManager.isStreamMute(
                    AudioManager.STREAM_RING
                )
            ) {
                stopVibration()
            } else {
                startVibration()
            }
        }
    }

    private fun startVibration() {
        if (vibrator == null) {
            vibrator = apprtcContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (vibrator == null || vibrator?.hasVibrator() == false) return
        val pattern = longArrayOf(0, 1000, 500, 500, 1000)
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_ALARM)
            .build()
        Timber.d("Vibration begins")
        vibrator?.vibrate(pattern, 0, audioAttributes)
    }

    /**
     * Method of checking whether the volume has been raised or lowered using the keys on the device.
     *
     * @param newVolume The new volume detected.
     */
    fun checkVolume(newVolume: Int) {
        if (newVolume < previousVolume) {
            muteOrUnMuteIncomingCall(true)
        } else if (newVolume > previousVolume && isPlayingIncomingCall) {
            muteOrUnMuteIncomingCall(false)
        }
        previousVolume = newVolume
    }

    /**
     * Method to know if an incoming call is ringing
     *
     * @return True, if it's ringing. False, if not.
     */
    private val isPlayingIncomingCall: Boolean
        get() = mediaPlayer?.isPlaying == true && isIncomingSound && audioManager != null

    /**
     * Method to mute or un-mute an incoming call.
     */
    fun muteOrUnMuteIncomingCall(isNecessaryMute: Boolean) {
        if (audioManager == null || audioManager.ringerMode == AudioManager.RINGER_MODE_SILENT || isNecessaryMute && !isPlayingIncomingCall) {
            return
        }
        if (audioManager.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
            if (isNecessaryMute) {
                stopVibration()
            } else {
                startVibration()
            }
            return
        }
        if (isNecessaryMute && !audioManager.isStreamMute(AudioManager.STREAM_RING)) {
            audioManager.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_MUTE, 0)
            stopVibration()
            if (CallUtil.participatingInACall()) {
                removeRingInAudioManager()
            }
        } else if (!isNecessaryMute && audioManager.isStreamMute(AudioManager.STREAM_RING)) {
            adjustStreamVolume()
        }
    }

    private fun adjustStreamVolume() {
        audioManager?.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, 0)
        checkVibration()
    }

    /**
     * Method for stopping sound and vibration.
     */
    fun stopAudioSignals() {
        stopSound()
        stopVibration()
    }

    private fun stopSound() {
        try {
            if (mediaPlayer != null) {
                Timber.d("Stopping sound...")
                mediaPlayer?.stop()
                mediaPlayer?.reset()
                mediaPlayer?.release()
                mediaPlayer = null
                muteOrUnMuteIncomingCall(false)
            }
        } catch (e: Exception) {
            Timber.w(e, "Exception stopping player")
        }
    }

    private fun stopVibration() {
        try {
            if (vibrator == null || vibrator?.hasVibrator() == true) {
                Timber.d("Canceling vibration...")
                vibrator?.cancel()
                vibrator = null
            }
        } catch (e: Exception) {
            Timber.w(e, "Exception canceling vibrator")
        }
    }

    /**
     * Unregister proximity sensor
     *
     */
    fun unregisterProximitySensor() {
        if (proximitySensor == null) return
        Timber.d("Stopping proximity sensor")
        proximitySensor?.stop()
        proximitySensor = null
    }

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

        if (typeAudioManager == Constants.AUDIO_MANAGER_CALL_RINGING) {
            audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange: Int ->
                Timber.d("Audio focus change $focusChange")
            }
            val result = audioManager?.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_RING,
                ChatUtil.AUDIOFOCUS_DEFAULT
            )
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                Timber.d("Audio focus request granted for RING streams")
            } else {
                Timber.e("Audio focus request failed")
            }
            Timber.d("Mode normal")
            audioManager?.mode = AudioManager.MODE_NORMAL
        }

        // Always disable microphone mute during a WebRTC call.
        setMicrophoneMute(false)

        if (typeAudioManager == Constants.AUDIO_MANAGER_CALL_RINGING || typeAudioManager == Constants.AUDIO_MANAGER_CALL_OUTGOING) {
            setAudioManagerValues()
        }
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
        if (typeAudioManager == Constants.AUDIO_MANAGER_CALL_RINGING) {
            audioManager?.mode = AudioManager.MODE_NORMAL
        }
        typeAudioManager = Constants.INVALID_CALL_STATUS
        amState = AudioManagerState.UNINITIALIZED
        stopAudioSignals()

        // Restore previously stored audio states.
        setMicrophoneMute(savedIsMicrophoneMute)

        // Abandon audio focus. Gives the previous focus owner, if any, focus.
        if (audioFocusChangeListener != null) audioManager?.abandonAudioFocus(
            audioFocusChangeListener
        )
        audioFocusChangeListener = null
        unregisterProximitySensor()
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
            removeRingInAudioManager: () -> Unit,
            onProximityRouteChange: (isNear: Boolean) -> Unit,
        ): AppRTCAudioManager {
            return AppRTCAudioManager(
                context,
                type,
                removeRingInAudioManager,
                onProximityRouteChange,
            )
        }
    }
}