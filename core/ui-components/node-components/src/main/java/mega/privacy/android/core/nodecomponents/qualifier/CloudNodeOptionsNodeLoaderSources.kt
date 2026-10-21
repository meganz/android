package mega.privacy.android.core.nodecomponents.qualifier

import javax.inject.Qualifier

/**
 * Annotation for the node sources that load the node options node from the cloud
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class CloudNodeOptionsNodeLoaderSources
