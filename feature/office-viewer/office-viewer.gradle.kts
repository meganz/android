plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
}

android {
    lint {
        abortOnError = true
    }
    namespace = "mega.privacy.android.feature.officeviewer"
}

dependencies {
    lintChecks(project(":lint"))

    implementation(project(":core:navigation-contract"))
    implementation(project(":navigation"))

    // Compose
    implementation(androidx.bundles.compose.bom)

    // Navigation3
    implementation(androidx.navigation3.runtime)
}
