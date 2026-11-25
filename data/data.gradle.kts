import mega.privacy.android.build.preBuiltSdkDependency
import mega.privacy.android.build.shouldUsePrebuiltSdk

plugins {
    alias(convention.plugins.mega.android.library)
    alias(convention.plugins.mega.android.room)
    alias(convention.plugins.mega.android.hilt)
    alias(convention.plugins.mega.android.managed.device)
    alias(plugin.plugins.kotlin.serialisation)
}

android {
    defaultConfig {
        val appVersion: String by rootProject.extra
        resValue("string", "app_version", "\"${appVersion}\"")
        consumerProguardFiles("consumer-rules.pro")
    }
    sourceSets {
        // Adds exported schema location as test app assets.
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
    }
    configurations {
        implementation {
            exclude(module = "protolite-well-known-types")
            exclude(module = "protobuf-javalite")
        }
    }
    lint {
        abortOnError = true
        warningsAsErrors = true
    }
    namespace = "mega.privacy.android.data"
}

configurations.matching { it.name.contains("AndroidTest") }.configureEach {
    exclude(group = "com.google.guava", module = "listenablefuture")
}

dependencies {
    implementation(project(":domain:core:shared"))
    implementation(project(":domain:core:transfer"))
    implementation(project(":domain:feature:chat"))
    implementation(project(":core:coroutine"))
    implementation(project(":shared:sync"))
    implementation(project(":resources:string-resources"))
    implementation(google.guava)
    api(project(":third-party-lib:pdfiumAndroid"))

    //Test Modules
    testImplementation(project(":core-test"))

    preBuiltSdkDependency(rootProject.extra)
    if (!shouldUsePrebuiltSdk()) {
        implementation(files("../sdk/libs/libwebrtc.jar"))
    }

    implementation(lib.coroutines.core)
    implementation(lib.kotlin.serialisation)
    implementation(lib.zip4j)
    implementation(google.gson)
    implementation(lib.retrofit)
    implementation(lib.retrofit.gson)
    implementation(lib.okhttp3)
    implementation(google.play.age.signals)
    implementation(google.services.auth.blockstore)
    implementation(google.services.location)
    implementation(google.zxing)
    implementation(androidx.java.core)
    implementation(androidx.exifinterface)
    implementation(androidx.datastore.preferences)
    implementation(androidx.datastore.preferences.proto)
    implementation(androidx.preferences)
    implementation(androidx.lifecycle.process)
    implementation(androidx.work.ktx)
    implementation(androidx.hilt.work)
    implementation(androidx.concurrent.futures)
    implementation(androidx.paging)
    implementation(androidx.documentfile)
    implementation(androidx.credentials)
    implementation(androidx.core.telecom)

    implementation(lib.billing.client.ktx)

    implementation(platform(google.firebase.bom))
    implementation(google.firebase.perf)
    implementation(google.firebase.config)
    implementation(google.firebase.analytics)

    // Logging
    implementation(lib.bundles.logging)
    // sqlcipherlib
    implementation(lib.sqlcipher) { artifact { type = "aar" } }

    implementation(google.tink)

    implementation(google.protobuff)

    // Testing dependencies
    testImplementation(testlib.bundles.unit.test)
    testImplementation(testlib.truth.ext)
    testImplementation(testlib.test.core.ktx)
    testImplementation(lib.bundles.unit.test)
    testImplementation(platform(testlib.junit5.bom))
    testImplementation(testlib.bundles.junit5.api)
    testImplementation(testlib.bundles.ui.test)
    testImplementation(testlib.junit.test.ktx)
    testRuntimeOnly(testlib.junit.jupiter.engine)

    androidTestImplementation(testlib.truth.ext)
    androidTestImplementation(lib.coroutines.test)

    androidTestImplementation(testlib.bundles.unit.test)
    androidTestImplementation(lib.bundles.unit.test)
    androidTestImplementation(testlib.junit.test.ktx)
    androidTestImplementation(testlib.runner)
    androidTestImplementation(androidx.security.crypto)
}
