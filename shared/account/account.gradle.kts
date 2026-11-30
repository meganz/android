plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.library.compose)
    alias(convention.plugins.mega.android.hilt)
}

android {
    lint {
        abortOnError = true
    }
    defaultConfig {
        testInstrumentationRunner = "mega.privacy.android.app.HiltTestRunner"
    }
    namespace = "mega.privacy.android.shared.account"
    testOptions {
        unitTests {
            targetSdk = 34
        }
    }
}

dependencies {
    lintChecks(project(":lint"))

    implementation(project(":domain:core:shared"))
    implementation(project(":domain:core:transfer"))
    implementation(project(":domain:feature:account"))
    implementation(project(":domain:feature:chat"))
    implementation(project(":data"))
    implementation(project(":resources:string-resources"))
    implementation(project(":resources:icon-pack"))
    implementation(project(":shared:original-core-ui"))
    implementation(project(":third-party-lib:twemoji"))

    //core components
    implementation(lib.mega.core.ui)
    implementation(lib.mega.core.ui.tokens)
    implementation(lib.coil3)
    implementation(lib.coil.compose)

    implementation(project(":core:analytics:analytics-tracker"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":navigation"))
    implementation(project(":core:coroutine"))
    implementation(lib.mega.analytics)

    implementation(lib.kotlin.ktx)
    implementation(lib.logging.timber)

    implementation(androidx.hilt.navigation)
    implementation(androidx.lifecycle.viewmodel)
    implementation(androidx.lifecycle.runtime.compose)
    implementation(androidx.bundles.compose.bom)
    implementation(androidx.material3)

    //test
    testImplementation(project(":core-test"))
    testImplementation(project(":core-ui-test"))
    testImplementation(project(":core:analytics:analytics-test"))
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.bundles.junit5.api)
    testRuntimeOnly(testlib.junit.jupiter.engine)
}
