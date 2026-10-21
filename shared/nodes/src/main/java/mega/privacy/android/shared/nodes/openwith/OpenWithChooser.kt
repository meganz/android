package mega.privacy.android.shared.nodes.openwith

import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Wrap [intent] in a chooser that does not offer MEGA itself.
 *
 * An "Open with" action passes a uri of the app FileProvider, for example for an offline file.
 * MEGA rejects such a uri when it points into the app private storage, so that another app cannot
 * make MEGA read its private files. For this reason MEGA must not be a choice for its own
 * "Open with" action.
 *
 * @param context the context that starts the chooser
 * @param intent the [Intent.ACTION_VIEW] intent to open
 * @return the chooser intent
 */
fun createOpenWithChooser(context: Context, intent: Intent): Intent =
    Intent.createChooser(intent, null).apply {
        putExtra(
            Intent.EXTRA_EXCLUDE_COMPONENTS,
            OPEN_FILE_ACTIVITIES.map { ComponentName(context.packageName, it) }.toTypedArray()
        )
        // The chooser is the activity that is started, so it must carry the task flag that the
        // caller set on the target intent.
        addFlags(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
    }

/**
 * The MEGA activities and activity aliases that have an [Intent.ACTION_VIEW] intent filter for
 * files. A new alias of this kind must be added here, or MEGA is offered for its own
 * "Open with" action again.
 */
private val OPEN_FILE_ACTIVITIES = listOf(
    "mega.privacy.android.app.appstate.MegaActivity",
)
