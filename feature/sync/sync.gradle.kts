import mega.privacy.android.build.preBuiltSdkDependency

plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.room)
    alias(convention.plugins.mega.android.hilt)
    alias(plugin.plugins.kotlin.serialisation)
    alias(plugin.plugins.compose.screenshot)
    id("kotlin-parcelize")
}

android {
    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    lint {
        abortOnError = true
    }
    defaultConfig {
        testInstrumentationRunner = "mega.privacy.android.app.HiltTestRunner"
    }
    namespace = "mega.privacy.android.feature.sync"
}

dependencies {
    implementation(project(":navigation"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:coroutine"))
    implementation(project(":core:ui-components:node-components"))
    implementation(project(":core:ui-components:shared-components"))
    implementation(project(":core:feature-flags"))
    implementation(project(":core:transfers"))
    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    lintChecks(project(":lint"))
    preBuiltSdkDependency(rootProject.extra)

    implementation(project(":domain:core:shared"))
    implementation(project(":domain:core:transfer"))
    implementation(project(":domain:feature:node"))
    implementation(project(":domain:feature:account"))
    implementation(project(":domain:feature:camerauploads"))
    implementation(project(":data"))
    implementation(project(":core:formatter"))
    implementation(project(":shared:original-core-ui"))
    implementation(project(":shared:sync"))
    implementation(project(":resources:string-resources"))
    implementation(project(":shared:nodes"))
    implementation(project(":legacy-core-ui"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":feature:transfers:transfers-snowflake-components"))
    implementation(project(":core:analytics:analytics-tracker"))

    implementation(lib.kotlin.ktx)
    implementation(lib.logging.timber)
    implementation(lib.mega.analytics)

    implementation(google.gson)
    implementation(androidx.datastore.preferences)
    implementation(androidx.hilt.navigation)

    implementation(androidx.appcompat)
    implementation(androidx.fragment)
    implementation(google.material)
    implementation(google.accompanist.permissions)
    implementation(androidx.lifecycle.viewmodel)
    implementation(androidx.lifecycle.runtime.compose)
    implementation(androidx.lifecycle.service)
    implementation(androidx.compose.activity)
    implementation(androidx.bundles.compose.bom)
    implementation(androidx.work.ktx)
    implementation(androidx.hilt.work)
    implementation(lib.compose.state.events)
    implementation(lib.kotlin.serialisation)
    implementation(lib.kotlinx.collections.immutable)

    // screenshot tests
    screenshotTestImplementation(project(":core-test"))
    screenshotTestImplementation(platform(androidx.compose.bom))
    screenshotTestImplementation(androidx.compose.ui.tooling)
    screenshotTestImplementation(testlib.compose.screenshot)
    implementation(google.guava)
    implementation(androidx.material3)
    implementation(androidx.navigation3.runtime)
    implementation(androidx.navigation3.ui)
    implementation(androidx.documentfile)

    testImplementation(project(":core:analytics:analytics-test"))
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.test.core.ktx)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    testImplementation(google.hilt.android.test)
    testImplementation(androidx.material3)
    testImplementation(androidx.work.test)
}
