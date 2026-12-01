package mega.privacy.android.feature.sync.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import mega.privacy.android.domain.entity.uri.UriPath
import mega.privacy.android.feature.sync.domain.entity.ParsedMegaIgnore
import mega.privacy.android.feature.sync.domain.entity.SyncExclusionRule
import mega.privacy.android.feature.sync.domain.entity.SyncSizeExclusion
import mega.privacy.android.feature.sync.ui.exclusion.AddSyncExclusionRuleRoute
import mega.privacy.android.feature.sync.ui.exclusion.EditSyncExclusionRuleRoute
import mega.privacy.android.feature.sync.ui.exclusion.EditSyncSizeExclusionRoute
import mega.privacy.android.feature.sync.ui.exclusion.ManageSyncExclusionsRoute
import mega.privacy.android.feature.sync.ui.exclusion.SyncLocalRootState
import mega.privacy.android.feature.sync.ui.exclusion.SyncLocalRootViewModel
import mega.privacy.android.navigation.contract.NavigationHandler
import mega.privacy.android.navigation.destination.SyncExclusionsNavKey

/**
 * Full-screen destination listing everything one sync leaves out, or, while a folder pair is
 * still being set up, for configuring exclusions to hand back to the setup screen.
 *
 * @param syncId id of the sync whose exclusions these are, or null in Review mode, before a
 * folder pair exists to belong to
 * @param localRoot the folder whose `.megaignore` is read in both modes
 * @param staged in Review mode, the model the setup screen has already staged, so that
 * re-entering this screen shows the user's own work rather than resetting it from the file
 */
@Serializable
data class ManageSyncExclusionsNavKey(
    val syncId: Long?,
    val localRoot: UriPath,
    val staged: ParsedMegaIgnore? = null,
) : NavKey {
    override fun toString() = "ManageSyncExclusionsNavKey(syncId=$syncId)"

    companion object {
        /** Result key for the model Review mode hands back to the setup screen. */
        const val RESULT = "ManageSyncExclusionsNavKey::result"
    }
}

/**
 * Full-screen destination for authoring a new sync exclusion rule.
 *
 * The destination writes nothing itself: [RESULT] carries the rules or the bounds the user
 * authored, and the exclusions list stages them into the file it holds, to be written on its own
 * save. The rules travel back because the list never rereads the file — a reread would take the
 * file as it was before the edits it is staging.
 *
 * @param syncId id of the sync the rule belongs to, or null while the rule is staged during setup,
 * before a folder pair exists.
 * @param staged the rules the exclusions list has staged, so that a draft repeating one already in
 * force is refused where it is typed. Checked against the staged model rather than the file, which
 * does not yet hold the edits being staged
 */
@Serializable
data class AddSyncExclusionRuleNavKey(
    val syncId: Long? = null,
    val staged: List<SyncExclusionRule>,
) : NavKey {
    override fun toString() = "AddSyncExclusionRuleNavKey(syncId=$syncId, staged=${staged.size})"

    companion object {
        /**
         * Result key for what the user authored.
         *
         * Returning a result pops this destination on its own, so a destination that also removes
         * itself takes the exclusions list down with it. The result then stays put until it is
         * cleared, so the list has to clear it as it stages the change; left in place, it is
         * replayed to the next collector and adds a rule the user only cancelled.
         */
        const val RESULT = "AddSyncExclusionRuleNavKey::result"
    }
}

/**
 * Full-screen destination for editing or deleting an existing sync exclusion rule.
 *
 * The key carries the chosen rule as well as its position. Every other client of the account
 * writes to the same `.megaignore`, and an insertion above shifts every rule down while leaving
 * each position resolvable, so a destination given only [ruleIndex] would prefill, and then
 * overwrite, whichever rule had taken that place. A moved target is rejected by comparing the rule
 * the user chose against the one now at that position, which is only possible while the chosen
 * rule travels with the position.
 *
 * @param ruleIndex position of the rule among the rules of the sync's `.megaignore`, which tells
 * apart rules that are otherwise identical
 * @param rule the rule as the exclusions list showed it
 * @param syncId id of the sync the rule belongs to, or null while the rule is staged during setup,
 * before a folder pair exists.
 */
@Serializable
data class EditSyncExclusionRuleNavKey(
    val ruleIndex: Int,
    val rule: SyncExclusionRule,
    val syncId: Long? = null,
) : NavKey {
    override fun toString() = "EditSyncExclusionRuleNavKey(ruleIndex=$ruleIndex, " +
            "matchType=${rule.matchType}, target=${rule.target}, syncId=$syncId)"

    companion object {
        /** Result key for the change, or the deletion, the user asked for. */
        const val RESULT = "EditSyncExclusionRuleNavKey::result"
    }
}

/**
 * Full-screen destination for editing the size bounds of a sync's `.megaignore`, or clearing
 * both of them through the trash.
 *
 * The bounds travel whole rather than by position, because they are not rules: the SDK applies
 * the last `exclude-smaller` and the last `exclude-larger` line, so a file has at most one bound
 * in each direction and neither has an index an edit could be anchored to.
 *
 * @param exclusion the bounds as the exclusions list showed them
 * @param syncId id of the sync the bounds belong to, or null while they are staged during setup,
 * before a folder pair exists.
 */
@Serializable
data class EditSyncSizeExclusionNavKey(
    val exclusion: SyncSizeExclusion,
    val syncId: Long? = null,
) : NavKey {
    companion object {
        /** Result key for the bounds the file should end up declaring, which the trash empties. */
        const val RESULT = "EditSyncSizeExclusionNavKey::result"
    }
}

/**
 * Registers the exclusion destinations.
 *
 * Only the Manage destination writes: its save hands the staged file to the repository and the
 * sync rescans. The Add, Edit and size destinations hand back what the user authored, which the
 * Manage screen stages alongside its own edits, so a single save covers a whole visit however many
 * screens it passed through.
 *
 * [SyncExclusionsNavKey] opens the Manage destination for a caller outside this feature that has
 * only the sync id; the destination reads the local root first, and closes with an error snackbar
 * if the sync is gone.
 */
fun EntryProviderScope<NavKey>.syncExclusionScreens(
    navigationHandler: NavigationHandler,
) {
    entry<ManageSyncExclusionsNavKey> { navKey ->
        ManageSyncExclusionsEntry(
            syncId = navKey.syncId,
            localRoot = navKey.localRoot,
            staged = navKey.staged,
            navigationHandler = navigationHandler,
        )
    }

    entry<SyncExclusionsNavKey> { navKey ->
        val viewModel =
            hiltViewModel<SyncLocalRootViewModel, SyncLocalRootViewModel.Factory>(
                creationCallback = { it.create(navKey.syncId) }
            )
        when (val state = viewModel.state.collectAsStateWithLifecycle().value) {
            SyncLocalRootState.Loading -> SyncLocalRootLoading()
            is SyncLocalRootState.Found -> ManageSyncExclusionsEntry(
                syncId = navKey.syncId,
                localRoot = state.localRoot,
                staged = null,
                navigationHandler = navigationHandler,
            )

            SyncLocalRootState.NotFound -> LaunchedEffect(Unit) { navigationHandler.remove(navKey) }
        }
    }

    // returning a result pops the destination itself, so none of these also asks to go back
    entry<AddSyncExclusionRuleNavKey> { navKey ->
        AddSyncExclusionRuleRoute(
            staged = navKey.staged,
            onConfirm = {
                navigationHandler.returnResult(AddSyncExclusionRuleNavKey.RESULT, it)
            },
            onDismiss = { navigationHandler.back() },
        )
    }

    entry<EditSyncExclusionRuleNavKey> { navKey ->
        EditSyncExclusionRuleRoute(
            rule = navKey.rule,
            onDelete = {
                navigationHandler.returnResult(
                    EditSyncExclusionRuleNavKey.RESULT,
                    EditSyncExclusionRuleResult.Deleted(navKey.ruleIndex, navKey.rule),
                )
            },
            onSave = { edit ->
                navigationHandler.returnResult(
                    EditSyncExclusionRuleNavKey.RESULT,
                    EditSyncExclusionRuleResult.Saved(navKey.ruleIndex, navKey.rule, edit),
                )
            },
            onDismiss = { navigationHandler.back() },
        )
    }

    entry<EditSyncSizeExclusionNavKey> { navKey ->
        EditSyncSizeExclusionRoute(
            exclusion = navKey.exclusion,
            onDelete = {
                navigationHandler.returnResult(
                    EditSyncSizeExclusionNavKey.RESULT,
                    EditSyncSizeExclusionResult(SyncSizeExclusion()),
                )
            },
            onSave = { bounds ->
                navigationHandler.returnResult(
                    EditSyncSizeExclusionNavKey.RESULT,
                    EditSyncSizeExclusionResult(bounds),
                )
            },
            onDismiss = { navigationHandler.back() },
        )
    }
}

/**
 * Shown while the local root of the sync is read
 */
@Composable
private fun SyncLocalRootLoading() {
    Box(modifier = Modifier.fillMaxSize()) {
        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
private fun ManageSyncExclusionsEntry(
    syncId: Long?,
    localRoot: UriPath,
    staged: ParsedMegaIgnore?,
    navigationHandler: NavigationHandler,
) {
    ManageSyncExclusionsRoute(
        syncId = syncId,
        localRoot = localRoot,
        staged = staged,
        monitorResult = navigationHandler::monitorResult,
        clearResult = navigationHandler::clearResult,
        onFinished = { navigationHandler.back() },
        onAddExclusion = { ruleSyncId, stagedRules ->
            navigationHandler.navigate(AddSyncExclusionRuleNavKey(ruleSyncId, stagedRules))
        },
        onEditRule = { row ->
            navigationHandler.navigate(
                EditSyncExclusionRuleNavKey(
                    ruleIndex = row.ruleIndex,
                    rule = row.rule,
                    syncId = syncId,
                ),
            )
        },
        onEditSize = { exclusion ->
            navigationHandler.navigate(
                EditSyncSizeExclusionNavKey(exclusion, syncId),
            )
        },
        // returning a result pops the destination itself, so this does not also ask to go
        // back
        onReviewSaved = {
            navigationHandler.returnResult(
                ManageSyncExclusionsNavKey.RESULT,
                ManageSyncExclusionsResult(it),
            )
        },
    )
}
