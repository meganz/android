package mega.privacy.android.data.qualifier

import javax.inject.Qualifier

/** Annotation for the MegaApiAndroid dependency that signs in to and out of other accounts. */
@Qualifier
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.VALUE_PARAMETER, AnnotationTarget.FIELD)
annotation class MegaApiOtherAccount
