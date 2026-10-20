import mega.privacy.android.build.preBuiltSdkDependency

plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
    alias(plugin.plugins.kotlin.serialisation)
    alias(plugin.plugins.compose.screenshot)
}

android {
    experimentalProperties["android.experimental.enableScreenshotTest"] = true

    lint {
        disable += listOf("CoroutineCreationDuringComposition", "ComposeUnstableCollections")
        abortOnError = true
    }
    namespace = "mega.privacy.android.feature.clouddrive"
}

dependencies {
    preBuiltSdkDependency(rootProject.extra)

    lintChecks(project(":lint"))
    lintChecks(lib.slack.compose.lints)

    implementation(project(":shared:ads"))
    implementation(project(":shared:nodes"))
    implementation(project(":shared:search"))
    implementation(project(":shared:account"))
    implementation(project(":shared:sync"))
    implementation(project(":core:ui-components:node-components"))
    implementation(project(":core:ui-components:shared-components"))
    implementation(project(":feature:transfers:transfers-snowflake-components"))
    implementation(project(":core:transfers"))
    implementation(project(":shared:transfers"))
    implementation(project(":core:formatter"))
    implementation(project(":core:feature-flags"))
    implementation(project(":core:analytics:analytics-tracker"))
    implementation(project(":resources:string-resources"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:coroutine"))
    implementation(project(":navigation"))
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:core:transfer"))
    implementation(project(":domain:feature:node"))
    implementation(project(":domain:feature:account"))
    implementation(project(":domain:feature:setting"))
    implementation(project(":feature:sync"))
    implementation(project(":shared:sync"))
    implementation(lib.mega.core.ui)
    implementation(lib.mega.analytics)
    implementation(lib.kotlin.ktx)
    implementation(lib.logging.timber)
    implementation(androidx.appcompat)
    implementation(google.material)
    implementation(androidx.lifecycle.viewmodel)
    implementation(androidx.lifecycle.runtime.compose)
    implementation(androidx.compose.activity)
    implementation(androidx.compose.viewmodel)
    implementation(androidx.bundles.compose.bom)
    implementation(lib.compose.state.events)
    implementation(androidx.hilt.navigation)
    implementation(platform(androidx.compose.bom))
    implementation(androidx.material3.adaptive.navigation.suite)
    implementation(lib.kotlin.serialisation)
    implementation(androidx.navigation3.runtime)
    implementation(google.services.mlkit.document.scanner)
    implementation(androidx.navigation3.ui)

    // test
    testImplementation(project(":core:analytics:analytics-test"))
    // screenshot tests
    screenshotTestImplementation(platform(androidx.compose.bom))
    screenshotTestImplementation(androidx.compose.ui.tooling)
    screenshotTestImplementation(testlib.compose.screenshot)
    screenshotTestImplementation(project(":core-test"))

    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    testImplementation(androidx.navigation.testing)
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    testImplementation(google.hilt.android.test)
    testRuntimeOnly(testlib.junit.jupiter.engine)
}