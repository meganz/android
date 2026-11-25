plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.room)
    alias(convention.plugins.mega.android.hilt)
    alias(convention.plugins.mega.android.managed.device)
    alias(plugin.plugins.kotlin.serialisation)
    alias(plugin.plugins.compose.screenshot)
}

android {
    namespace = "mega.privacy.android.feature.chat"

    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    testOptions {
        unitTests {
            targetSdk = 34
        }
    }
}

dependencies {
    implementation(project(":resources:icon-pack"))
    implementation(project(":resources:string-resources"))
    implementation(project(":feature:chat:chat-snowflake-components"))
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:feature:contact"))
    implementation(project(":domain:feature:chat"))
    implementation(project(":domain:feature:node"))
    implementation(project(":domain:core:transfer"))
    implementation(project(":navigation"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:coroutine"))
    implementation(project(":core:analytics:analytics-tracker"))
    implementation(project(":core:formatter"))
    implementation(project(":core:ui-components:shared-components"))
    implementation(project(":shared:chats"))
    implementation(project(":shared:nodes"))
    implementation(project(":shared:contact"))
    implementation(project(":third-party-lib:twemoji"))

    implementation(lib.mega.core.ui)
    implementation(lib.mega.analytics)
    implementation(lib.compose.state.events)
    implementation(lib.kotlinx.collections.immutable)
    implementation(lib.coil.compose)
    implementation(androidx.material3.window)
    implementation(androidx.bundles.compose.bom)
    implementation(androidx.compose.activity)
    implementation(androidx.compose.runtime.retain)
    implementation(androidx.material3)
    implementation(androidx.hilt.navigation)
    implementation(lib.kotlin.serialisation)
    implementation(androidx.navigation.compose)
    implementation(androidx.navigation3.runtime)
    implementation(androidx.navigation3.ui)
    implementation(androidx.paging.core)
    implementation(androidx.paging.compose)
    implementation(lib.logging.timber)
    implementation(google.maps.compose)
    implementation(google.services.maps)

    //test
    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    testImplementation(project(":core:analytics:analytics-test"))
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    testImplementation(google.hilt.android.test)
    testImplementation(androidx.paging.testing)
    testRuntimeOnly(testlib.junit.jupiter.engine)

    androidTestImplementation(project(":core-ui-test")) {
        // :core-ui-test carries the JVM unit-test stack. When Robolectric is on the classpath,
        // Espresso drains the main looper through Robolectric, and that fails on a device.
        exclude(group = "org.robolectric")
        exclude(group = "org.mockito")
    }
    androidTestImplementation(platform(androidx.compose.bom))
    androidTestImplementation(testlib.androidx.compose.ui.test.junit4)
    androidTestImplementation(testlib.truth)
    debugImplementation(testlib.androidx.compose.ui.testManifest)

    // screenshot tests
    screenshotTestImplementation(project(":core-test"))
    screenshotTestImplementation(platform(androidx.compose.bom))
    screenshotTestImplementation(androidx.compose.ui.tooling)
    screenshotTestImplementation(testlib.compose.screenshot)
}