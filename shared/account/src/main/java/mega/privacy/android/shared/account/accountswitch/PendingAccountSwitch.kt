package mega.privacy.android.shared.account.accountswitch

import mega.privacy.android.domain.entity.user.UserId
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps in memory the account to switch to, until the new task runs the switch.
 *
 * [AccountSwitchLauncher] sets the target and then restarts the main activity, so that the screens
 * of the outgoing account and their chat and call subscriptions are gone before the switch runs.
 * The fetch nodes screen of the new task reads the target once and runs the switch. When the
 * process is killed, the target is lost and the outgoing account stays the current account.
 */
@Singleton
class PendingAccountSwitch @Inject constructor() {

    private val target = AtomicReference<Target?>(null)

    /**
     * Record the account to switch to.
     *
     * @param session Session of the account.
     * @param userId User handle of the account.
     */
    fun set(session: String, userId: UserId) {
        target.set(Target(session = session, userId = userId))
    }

    /**
     * Return the target without consuming it.
     */
    fun peek(): Target? = target.get()

    /**
     * Return the target and clear it in one atomic step, so that only one caller runs the switch.
     */
    fun consume(): Target? = target.getAndSet(null)

    /**
     * Clear the stored target only if it is the same instance as [target], so that a newer target
     * with the same values is kept.
     */
    fun discard(target: Target) {
        this.target.compareAndSet(target, null)
    }

    /**
     * Account to switch to.
     *
     * @property session Session of the account.
     * @property userId User handle of the account.
     */
    data class Target(val session: String, val userId: UserId) {
        // Leaves out the session, so that logging a target does not leak it.
        override fun toString(): String = "Target(userId=${userId.id})"
    }
}
