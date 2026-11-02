package mega.privacy.android.core.nodecomponents.qualifier

import javax.inject.Qualifier

/**
 * Annotation for the node sources that download their nodes as cloud nodes
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class CloudNodeDownloadSources
