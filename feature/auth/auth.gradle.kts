plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
    alias(plugin.plugins.compose.screenshot)
    id("kotlin-parcelize")
}

android {
    lint {
        abortOnError = true
    }
    namespace = "mega.privacy.android.feature.auth"

    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    testOptions {
        unitTests {
            targetSdk = 34
        }
    }
}

dependencies {
    lintChecks(project(":lint"))

    implementation(project(":core:analytics:analytics-tracker"))
    implementation(project(":core:coroutine"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:ui-components:shared-components"))
    implementation(project(":domain:core:shared"))
    implementation(project(":navigation"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":resources:string-resources"))
    implementation(project(":shared:account"))
    implementation(project(":shared:original-core-ui"))
    implementation(lib.compose.state.events)
    implementation(lib.kotlinx.collections.immutable)
    implementation(lib.mega.analytics)
    implementation(lib.mega.core.ui)
    implementation(platform(androidx.compose.bom))
    implementation(androidx.bundles.compose.bom)
    implementation(androidx.material3)
    implementation(androidx.navigation3.runtime)
    implementation(androidx.hilt.navigation)
    implementation(androidx.lifecycle.viewmodel)
    implementation(androidx.lifecycle.runtime.compose)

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
