plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
    alias(plugin.plugins.kotlin.serialisation)
    id("kotlin-parcelize")
}

android {
    namespace = "mega.privacy.android.navigation.contract"
}

dependencies {
    implementation(project(":domain:core:common"))
    implementation(project(":domain:core:shared"))
    implementation(project(":resources:string-resources"))
    implementation(project(":resources:icon-pack"))

    // AndroidX
    implementation(androidx.navigation.compose)
    implementation(androidx.navigation3.runtime)
    implementation(androidx.navigation3.ui)
    implementation(androidx.compose.runtime.retain)
    implementation(androidx.hilt.navigation)
    implementation(androidx.material3)

    // Core components
    implementation(lib.mega.core.ui)
    implementation(lib.mega.analytics)

    // Logging
    implementation(lib.logging.timber)

    implementation(lib.javax.inject)

    implementation(google.hilt.android)

    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.junit5.api)
    testRuntimeOnly(testlib.junit.jupiter.engine)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.truth)
    testImplementation(testlib.truth.ext)
    testImplementation(testlib.compose.junit)
    debugImplementation(testlib.compose.manifest)
    testImplementation(testlib.roboelectric)
}