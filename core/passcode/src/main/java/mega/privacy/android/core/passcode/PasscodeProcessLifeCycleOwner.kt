package mega.privacy.android.core.passcode

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Build.VERSION_CODES.Q
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.DoNotInline
import androidx.annotation.RequiresApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import timber.log.Timber
import kotlin.time.Duration

/**
 * Class that provides lifecycle for the whole application process.
 *
 * You can consider this LifecycleOwner as the composite of all of your Activities, except that
 * [Lifecycle.Event.ON_CREATE] will be dispatched once and [Lifecycle.Event.ON_DESTROY]
 * will never be dispatched. Other lifecycle events will be dispatched with following rules:
 * ProcessLifecycleOwner will dispatch [Lifecycle.Event.ON_START],
 * [Lifecycle.Event.ON_RESUME] events, as a first activity moves through these events.
 * [Lifecycle.Event.ON_PAUSE], [Lifecycle.Event.ON_STOP], events will be dispatched with
 * a **delay** after a last activity
 * passed through them. This delay is long enough to guarantee that ProcessLifecycleOwner
 * won't send any events if activities are destroyed and recreated due to a
 * configuration change.
 *
 * It is useful for use cases where you would like to react on your app coming to the foreground or
 * going to the background and you don't need a milliseconds accuracy in receiving lifecycle
 * events.
 */
class PasscodeProcessLifecycleOwner internal constructor(
    private val elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
) {


    // ground truth counters
    private var startedCounter = 0
    private var resumedCounter = 0
    private var skipPasscode = false

    @Volatile
    private var returnSkip: ReturnSkip? = null

    var observer: PasscodeProcessLifeCycleObserver? = null

    /**
     * Skip the next passcode check cycle (stop + start).
     * Call this before launching an external activity (e.g. file/folder picker).
     * The flag resets automatically when the activity returns to foreground.
     */
    fun skipNextPasscodeCheck() {
        skipPasscode = true
    }

    /**
     * Skip the passcode check when the app returns to the foreground through the activity that
     * the caller is about to start.
     *
     * Call this immediately before an external flow starts an activity in this process that sends
     * the app to the background and is started again when the flow returns. An example is the
     * delegate activity of the ML Kit code scanner. The next activity that starts while the app is
     * in the foreground is recorded as the return activity.
     *
     * The skip applies to the next foreground event only. The passcode check is skipped only if
     * the first activity that starts is the recorded activity and the app returns within
     * [maxDuration] of this call. If no activity was recorded, or another activity starts first,
     * the skip is removed and the passcode check runs as usual. While the external screen stays on
     * top of the task, a return through it within [maxDuration] is also skipped, so keep
     * [maxDuration] short.
     *
     * A skipped return clears the stored paused time through
     * [PasscodeProcessLifeCycleObserver.onSkippedStart], so that a later lock evaluation does not
     * use it.
     *
     * @param maxDuration Maximum time between this call and the return to the app. It must be
     * positive and finite.
     */
    fun skipPasscodeCheckOnReturnToNextActivity(maxDuration: Duration) {
        require(maxDuration.isPositive() && maxDuration.isFinite()) {
            "maxDuration must be positive and finite: $maxDuration"
        }
        returnSkip = ReturnSkip(
            activityClassName = null,
            deadline = elapsedRealtime() + maxDuration.inWholeMilliseconds,
        )
    }

    /**
     * Remove a skip requested with [skipPasscodeCheckOnReturnToNextActivity].
     *
     * Call this when the external flow ends, so that a skip that was not used, for example
     * because the external activity did not start, cannot apply to a later activity.
     */
    fun cancelReturnSkip() {
        returnSkip = null
    }

    private fun recordReturnActivity(activity: Activity?) {
        val skip = returnSkip ?: return
        if (skip.activityClassName == null && activity != null) {
            returnSkip = skip.copy(activityClassName = activity.javaClass.name)
        }
    }

    private fun consumeReturnSkip(activity: Activity?): Boolean {
        val skip = returnSkip ?: return false
        returnSkip = null
        return skip.activityClassName != null &&
                activity?.javaClass?.name == skip.activityClassName &&
                elapsedRealtime() <= skip.deadline
    }

    private data class ReturnSkip(val activityClassName: String?, val deadline: Long)

    companion object {
        private val newInstance = PasscodeProcessLifecycleOwner()

        /**
         * The LifecycleOwner for the whole application process. Note that if your application
         * has multiple processes, this provider does not know about other processes.
         *
         * @return [LifecycleOwner] for the whole application.
         */
        @JvmStatic
        fun get(): PasscodeProcessLifecycleOwner {
            return newInstance
        }

        @JvmStatic
        fun init(context: Context) {
            newInstance.attach(context)
        }
    }

    private fun getStateString(activity: Activity?) = buildString {
        activity?.let {
            append("Activity: ${activity.localClassName}\n")
            val orientation = it.resources.configuration.orientation
            append("Orientation: $orientation\n")
        }
        append("Started count: $startedCounter\n")
        append("Resumed count: $resumedCounter\n")
    }

    internal fun activityStarted(activity: Activity?) {
        startedCounter++
        if (startedCounter > 1) {
            recordReturnActivity(activity)
        }
        if (startedCounter == 1) {
            Timber.d("Process lifecycle event: STARTED \n ${getStateString(activity)}")
            val isReturnSkipMatched = consumeReturnSkip(activity)
            if (skipPasscode) {
                Timber.d("Skipping passcode check: returning from external activity")
                skipPasscode = false
                if (isReturnSkipMatched) observer?.onSkippedStart()
                return
            }
            if (isReturnSkipMatched) {
                Timber.d("Skipping passcode check: returning through ${activity?.localClassName}")
                observer?.onSkippedStart()
                return
            }
            activity?.let {
                observer?.onStart(
                    data = PasscodeProcessLifeCycleEventData(
                        isConfigurationChanged = activity.isChangingConfigurations
                    )
                )
            }
        }
    }

    internal fun activityResumed() {
        resumedCounter++
    }

    internal fun activityPaused() {
        resumedCounter--
    }

    internal fun activityStopped(activity: Activity?) {
        startedCounter--
        if (startedCounter == 0 && !skipPasscode) {
            Timber.d("Process lifecycle event: STOPPED \n ${getStateString(activity)}")
            activity?.let {
                observer?.onStop(
                    data = PasscodeProcessLifeCycleEventData(
                        isConfigurationChanged = activity.isChangingConfigurations
                    )
                )
            }
        }
    }

    @SuppressLint("RestrictedApi")
    @Suppress("DEPRECATION")
    internal fun attach(context: Context) {
        val app = context.applicationContext as Application
        app.registerActivityLifecycleCallbacks(object : EmptyCallbacks() {
            @RequiresApi(29)
            override fun onActivityPreCreated(
                activity: Activity,
                savedInstanceState: Bundle?,
            ) {
                // We need the ProcessLifecycleOwner to get ON_START and ON_RESUME precisely
                // before the first activity gets its LifecycleOwner started/resumed.
                // The activity's LifecycleOwner gets started/resumed via an activity registered
                // callback added in onCreate(). By adding our own activity registered callback in
                // onActivityPreCreated(), we get our callbacks first while still having the
                // right relative order compared to the Activity's onStart()/onResume() callbacks.
                Api29Impl.registerActivityLifecycleCallbacks(
                    activity,
                    object : EmptyCallbacks() {
                        override fun onActivityPostStarted(activity: Activity) {
                            activityStarted(activity)
                        }

                        override fun onActivityPostResumed(activity: Activity) {
                            activityResumed()
                        }
                    })
            }

            override fun onActivityStarted(activity: Activity) {
                // Below API 29 only; not via ReportFragment, whose single listener slot is shared
                // with androidx ProcessLifecycleOwner.
                if (Build.VERSION.SDK_INT < Q) {
                    activityStarted(activity)
                }
            }

            override fun onActivityResumed(activity: Activity) {
                if (Build.VERSION.SDK_INT < Q) {
                    activityResumed()
                }
            }

            override fun onActivityPaused(activity: Activity) {
                activityPaused()
            }

            override fun onActivityStopped(activity: Activity) {
                activityStopped(activity)
            }
        })
    }


    @RequiresApi(29)
    internal object Api29Impl {
        @DoNotInline
        @JvmStatic
        fun registerActivityLifecycleCallbacks(
            activity: Activity,
            callback: Application.ActivityLifecycleCallbacks,
        ) {
            activity.registerActivityLifecycleCallbacks(callback)
        }
    }
}

interface PasscodeProcessLifeCycleObserver {
    fun onStart(data: PasscodeProcessLifeCycleEventData)
    fun onStop(data: PasscodeProcessLifeCycleEventData)

    /**
     * Called instead of [onStart] when the app returns to the foreground and
     * [PasscodeProcessLifecycleOwner.skipPasscodeCheckOnReturnToNextActivity] skips the passcode
     * check.
     */
    fun onSkippedStart()
}

data class PasscodeProcessLifeCycleEventData(
    val isConfigurationChanged: Boolean,
)
