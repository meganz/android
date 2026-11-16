package mega.privacy.android.domain.entity.node

import mega.privacy.android.domain.entity.search.SearchCategory
import mega.privacy.android.domain.entity.search.SearchTarget

/**
 * Describes how the nodes of one [NodeSourceType] behave, so that callers read the behaviour from
 * the policy and do not compare the source with specific [NodeSourceType] values.
 *
 * The module that owns a [NodeSourceType] must contribute exactly one policy for it.
 *
 * @property type The node source that this policy describes
 * @property tracksOfflineAvailability True if the nodes can be made available offline, so their
 * node updates and offline download progress are tracked
 * @property nodesAreOfflineCopies True if the nodes are the device copies in offline storage. The
 * node options sheet closes when the copy is removed.
 * @property downloadsAsPublicNodes True if the nodes are downloaded as public link nodes
 * @property sortOrderPreference Which stored sort order applies to the nodes
 * @property searchTarget The [SearchTarget] that a search from this source uses
 * @property searchRoot The root node that a search starts from when no parent node is given
 * @property listCategory The [SearchCategory] the source lists across the whole account, such as
 * the favourites; null when the source lists the children of a folder
 * @property isShared True if the nodes are incoming shares, outgoing shares or links
 * @property excludesHiddenNodes True if the node queries leave hidden nodes out when the account
 * hides them. Shares, links and the rubbish bin show every node.
 * @property showsContactVerification True if the nodes show the contact verification state of
 * their share, so the verification setting is read for them
 * @property searchesPublicNodes True if the nodes are the public nodes of a folder link, so a search
 * from this source must run over the folder link and not over the nodes of the account
 * @property accessCanChange True if another account grants the access to the nodes, so the access
 * can be lowered or removed while the nodes are shown
 */
data class NodeSourcePolicy(
    val type: NodeSourceType,
    val tracksOfflineAvailability: Boolean,
    val nodesAreOfflineCopies: Boolean,
    val downloadsAsPublicNodes: Boolean,
    val sortOrderPreference: SortOrderPreference,
    val searchTarget: SearchTarget,
    val searchRoot: SearchRoot,
    val isShared: Boolean,
    val excludesHiddenNodes: Boolean,
    val showsContactVerification: Boolean,
    val searchesPublicNodes: Boolean,
    val accessCanChange: Boolean,
    val listCategory: SearchCategory? = null,
)
