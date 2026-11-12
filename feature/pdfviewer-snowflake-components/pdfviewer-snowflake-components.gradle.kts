plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
}

android {
    namespace = "mega.privacy.android.feature.pdfviewer.components"
}

dependencies {
    lintChecks(project(":lint"))

    implementation(platform(androidx.compose.bom))
    implementation(androidx.compose.foundation)
    implementation(lib.mega.core.ui.tokens)
}
