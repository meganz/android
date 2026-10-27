package mega.privacy.android.app.components

import android.os.CountDownTimer

/**
 * Class responsible for executing a countdown, reporting each interval and when the countdown has ended
 *
 * @param onFinish Called when the countdown is finished. It is not called when the countdown is stopped.
 */
class CustomCountDownTimer(private val onFinish: () -> Unit) {
    /**
     * Count down timer
     */
    lateinit var timer: CountDownTimer

    /**
     * Method to stop the counter
     */
    fun stop() {
        if (this::timer.isInitialized) {
            timer.cancel()
        }
    }

    /**
     * Method to start the counter
     */
    fun start(seconds: Long) {
        stop()

        timer = object : CountDownTimer(seconds * 1000, 1000) {

            override fun onTick(millisUntilFinished: Long) {}

            override fun onFinish() {
                this@CustomCountDownTimer.onFinish()
            }
        }.start()
    }
}
