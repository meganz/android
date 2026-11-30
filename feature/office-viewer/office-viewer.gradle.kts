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

    implementation(lib.logging.timber)

    // Compose
    implementation(androidx.bundles.compose.bom)

    // Navigation3
    implementation(androidx.navigation3.runtime)

    // Testing
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    // Android provides the XML pull parser in the platform, so only the JVM tests need kxml2.
    testImplementation(testlib.kxml2)
    // Apache POI is an independent implementation of Excel's number formats, which the number format tests compare with.
    testImplementation(testlib.apache.poi)
    testRuntimeOnly(testlib.junit.jupiter.engine)
}
