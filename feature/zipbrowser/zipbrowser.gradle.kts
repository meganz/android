plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
    alias(plugin.plugins.kotlin.serialisation)
    alias(plugin.plugins.compose.screenshot)
}

android {
    lint {
        abortOnError = true
    }
    namespace = "mega.privacy.android.feature.zipbrowser"

    experimentalProperties["android.experimental.enableScreenshotTest"] = true
}

dependencies {
    lintChecks(project(":lint"))

    implementation(project(":core:coroutine"))
    implementation(project(":core:formatter"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:passcode"))
    implementation(project(":core:ui-components:node-components"))
    implementation(project(":navigation"))
    implementation(project(":shared:nodes"))
    implementation(project(":shared:search"))
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:core:transfer"))
    implementation(project(":domain:feature:node"))
    implementation(project(":domain:feature:zipbrowser"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":resources:string-resources"))
    implementation(androidx.navigation3.runtime)
    implementation(lib.mega.core.ui)
    implementation(lib.logging.timber)
    implementation(platform(androidx.compose.bom))
    implementation(androidx.bundles.compose.bom)
    implementation(androidx.material3)
    implementation(androidx.lifecycle.runtime.compose)
    implementation(androidx.hilt.navigation)
    implementation(lib.coil3)
    implementation(lib.coil.compose)
    implementation(lib.compose.state.events)
    implementation(androidx.work.ktx)
    implementation(androidx.hilt.work)
    // WorkManager returns Guava ListenableFutures, which Hilt needs on the classpath to compile.
    implementation(google.guava)

    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    testRuntimeOnly(testlib.junit.jupiter.engine)

    // screenshot tests
    screenshotTestImplementation(project(":core-test"))
    screenshotTestImplementation(platform(androidx.compose.bom))
    screenshotTestImplementation(androidx.compose.ui.tooling)
    screenshotTestImplementation(testlib.compose.screenshot)
}
