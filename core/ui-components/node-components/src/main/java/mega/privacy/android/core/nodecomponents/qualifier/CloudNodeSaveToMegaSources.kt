package mega.privacy.android.core.nodecomponents.qualifier

import javax.inject.Qualifier

/**
 * Annotation for the node sources that save their nodes to MEGA as cloud nodes
 */
@Retention(AnnotationRetention.RUNTIME)
@Qualifier
annotation class CloudNodeSaveToMegaSources
