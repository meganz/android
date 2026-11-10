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
    namespace = "mega.privacy.android.feature.texteditor"
    testOptions {
        unitTests {
            targetSdk = 34
        }
    }

    experimentalProperties["android.experimental.enableScreenshotTest"] = true
}

dependencies {
    implementation(project(":core:analytics:analytics-tracker"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:feature:node"))
    implementation(project(":domain:feature:chat"))
    implementation(project(":domain:feature:texteditor"))
    implementation(project(":navigation"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":resources:string-resources"))
    implementation(project(":shared:search"))

    implementation(platform(androidx.compose.bom))
    implementation(androidx.compose.material)
    implementation(androidx.hilt.navigation)
    implementation(androidx.material3)
    implementation(androidx.navigation3.runtime)
    implementation(lib.compose.state.events)
    implementation(lib.kotlin.serialisation)
    implementation(lib.logging.timber)
    implementation(project(":feature:text-editor:text-editor-snowflake-components"))
    implementation(lib.mega.analytics)
    implementation(lib.mega.core.ui)

    testImplementation(project(":core-test"))
    testImplementation(project(":core:analytics:analytics-test"))
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.junit5.api)

    // screenshot tests
    screenshotTestImplementation(project(":core-test"))
    screenshotTestImplementation(platform(androidx.compose.bom))
    screenshotTestImplementation(androidx.compose.ui.tooling)
    screenshotTestImplementation(testlib.compose.screenshot)
}
