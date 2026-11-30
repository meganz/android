plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
    alias(plugin.plugins.kotlin.serialisation)
    alias(plugin.plugins.compose.screenshot)
}

android {
    namespace = "mega.privacy.android.core.nodecomponents"
    experimentalProperties["android.experimental.enableScreenshotTest"] = true
    testOptions {
        unitTests {
            targetSdk = 34
        }
    }
}

dependencies {
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:feature:photos"))
    implementation(project(":domain:core:transfer"))
    implementation(project(":domain:feature:node"))
    implementation(project(":domain:feature:zipbrowser"))
    implementation(project(":domain:feature:account"))
    implementation(project(":domain:feature:chat"))
    implementation(project(":domain:feature:camerauploads"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":resources:string-resources"))
    implementation(project(":core:formatter"))
    implementation(project(":navigation"))
    implementation(project(":core:ui-components:shared-components"))
    implementation(project(":core:feature-flags"))
    implementation(project(":core:passcode"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:coroutine"))
    implementation(project(":core:analytics:analytics-tracker"))

    //core components
    implementation(lib.mega.core.ui)
    implementation(lib.mega.core.ui.tokens)
    implementation(project(":shared:nodes"))

    // Compose
    implementation(androidx.bundles.compose.bom)
    implementation(androidx.material3)
    implementation(androidx.material3.adaptive)
    implementation(androidx.material3.adaptive.layout)
    implementation(androidx.material3.adaptive.navigation)
    implementation(androidx.material3.window)
    implementation(androidx.navigation.compose)
    implementation(lib.compose.state.events)
    implementation(lib.kotlinx.collections.immutable)
    implementation(lib.kotlin.serialisation)
    implementation(lib.logging.timber)
    implementation(lib.coil3)
    implementation(lib.coil.compose)
    implementation(androidx.hilt.navigation)
    implementation(google.services.mlkit.document.scanner)
    implementation(androidx.navigation3.runtime)
    implementation(lib.mega.analytics)
    implementation(androidx.navigation3.ui)

    //test
    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    testImplementation(project(":core:analytics:analytics-test"))
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    testRuntimeOnly(testlib.junit.jupiter.engine)

    // screenshot tests
    screenshotTestImplementation(platform(androidx.compose.bom))
    screenshotTestImplementation(androidx.compose.ui.tooling)
    screenshotTestImplementation(testlib.compose.screenshot)
}