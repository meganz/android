import mega.privacy.android.build.preBuiltSdkDependency

plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
    alias(plugin.plugins.kotlin.serialisation)
}

android {
    lint {
        disable += "CoroutineCreationDuringComposition"
        abortOnError = true
    }
    namespace = "mega.privacy.android.feature.devicecenter"
}

dependencies {
    preBuiltSdkDependency(rootProject.extra)

    implementation(project(":core:formatter"))
    implementation(project(":core:ui-components:shared-components"))
    lintChecks(project(":lint"))

    implementation(project(":core:navigation-contract"))
    implementation(project(":core:analytics:analytics-tracker"))
    implementation(project(":core:coroutine"))
    implementation(project(":core:ui-components:node-components"))
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:feature:camerauploads"))
    implementation(project(":navigation"))
    implementation(project(":data"))
    implementation(project(":shared:original-core-ui"))
    implementation(project(":shared:sync"))
    implementation(project(":shared:nodes"))
    implementation(project(":resources:string-resources"))
    implementation(project(":legacy-core-ui"))
    implementation(project(":resources:icon-pack"))

    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    testImplementation(project(":domain:feature:node"))

    implementation(lib.mega.analytics)
    implementation(lib.kotlin.ktx)
    implementation(lib.logging.timber)
    implementation(androidx.appcompat)
    implementation(androidx.fragment)
    implementation(google.material)
    implementation(androidx.lifecycle.viewmodel)
    implementation(androidx.lifecycle.service)
    implementation(androidx.navigation3.runtime)

    // Compose
    implementation(androidx.lifecycle.runtime.compose)
    implementation(androidx.compose.activity)
    implementation(androidx.compose.viewmodel)
    implementation(androidx.bundles.compose.bom)
    implementation(lib.compose.state.events)
    implementation(androidx.hilt.navigation)
    implementation(androidx.constraintlayout.compose)
    implementation(lib.compose.state.events)
    implementation(androidx.material3)

    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)

    testRuntimeOnly(testlib.junit.jupiter.engine)
    testImplementation(testlib.bundles.junit5.api)
}
