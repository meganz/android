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
import mega.privacy.android.app.interfaces.OnProximitySensorListener
import mega.privacy.android.app.utils.Constants
import org.webrtc.ThreadUtils
import timber.log.Timber

/**
 * AppRTCAudioManager manages all audio related parts of the AppRTC demo.
 */
class AppRTCAudioManager(
    private val apprtcContext: Context,
    type: Int,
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
    private var savedIsMicrophoneMute = false

    // Proximity sensor object. It measures the proximity of an object in cm
    // relative to the view screen of a device and can therefore be used to
    // assist device switching (close to ear <=> use headset earpiece if
    // available, far from ear <=> use speaker phone).
    private var proximitySensor: AppRTCProximitySensor? = null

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
            onProximityRouteChange: (isNear: Boolean) -> Unit,
        ): AppRTCAudioManager {
            return AppRTCAudioManager(
                context,
                type,
                onProximityRouteChange,
            )
        }
    }
}