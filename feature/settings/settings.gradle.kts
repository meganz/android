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
    namespace = "mega.privacy.android.feature.settings"

    experimentalProperties["android.experimental.enableScreenshotTest"] = true
}

dependencies {
    lintChecks(project(":lint"))

    implementation(project(":core:analytics:analytics-tracker"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:coroutine"))
    implementation(project(":core:formatter"))
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:feature:account"))
    implementation(project(":domain:feature:node"))
    implementation(project(":domain:feature:setting"))
    implementation(project(":navigation"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":resources:string-resources"))

    implementation(lib.mega.core.ui)
    implementation(lib.logging.timber)
    implementation(lib.mega.analytics)
    implementation(lib.compose.state.events)
    implementation(lib.kotlinx.collections.immutable)
    implementation(androidx.bundles.compose.bom)
    implementation(androidx.material3)
    implementation(androidx.hilt.navigation)
    implementation(androidx.lifecycle.viewmodel)
    implementation(androidx.lifecycle.runtime.compose)
    implementation(androidx.navigation3.runtime)

    testImplementation(project(":core:analytics:analytics-test"))
    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    testRuntimeOnly(testlib.junit.jupiter.engine)

    screenshotTestImplementation(platform(androidx.compose.bom))
    screenshotTestImplementation(androidx.compose.ui.tooling)
    screenshotTestImplementation(testlib.compose.screenshot)
}
