package mega.privacy.android.domain.entity.photos

/**
 * One page of [Photo]s read from the SDK.
 *
 * @property photos the photos of the page. A node that does not map to a [Photo] is not in the list.
 * @property nodeCount the number of nodes that the SDK returned for the page, including the nodes
 * that are not in [photos]. The next page starts at the current offset plus [nodeCount].
 * @property hasMore true when the SDK returned a full page, so more nodes can exist after it
 */
data class PhotosPage(
    val photos: List<Photo>,
    val nodeCount: Int,
    val hasMore: Boolean,
)
