plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
}

android {
    buildFeatures {
        buildConfig = true
    }

    lint {
        abortOnError = true
    }

    namespace = "mega.privacy.android.legacy.core.ui"
}

dependencies {
    lintChecks(project(":lint"))

    implementation(project(":core:ui-components:shared-components"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":shared:original-core-ui"))
    testImplementation(project(":core-ui-test"))

    implementation(androidx.constraintlayout.compose)
    implementation(androidx.bundles.compose.bom)
    implementation(lib.kotlin.ktx)
    implementation(androidx.appcompat)
    implementation(google.material)
    implementation(google.accompanist.systemui)
    implementation(google.accompanist.permissions)
    implementation(androidx.compose.activity)
    implementation(androidx.lifecycle.runtime)
    implementation(androidx.lifecycle.runtime.compose)
    implementation(lib.compose.state.events)
    implementation(lib.coil.compose)
    implementation(lib.balloon)
    implementation(google.accompanist.placeholder)

    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.junit5.api)

    debugImplementation(lib.kotlinpoet)
    debugImplementation(google.gson)
}
