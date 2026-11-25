pluginManagement {
    includeBuild("build-logic")

    // Optional per-developer composite build of the megagradle plugins. Point megagradle.dir at a
    // local megagradle checkout in local.properties (never committed) to build its plugins from
    // source instead of resolving them from Artifactory.
    val localMegagradleDir = java.util.Properties().apply {
        val localProperties = java.io.File(settingsDir, "local.properties")
        if (localProperties.exists()) localProperties.inputStream().use { load(it) }
    }.getProperty("megagradle.dir")?.trim()?.takeIf { it.isNotEmpty() }?.let { path ->
        java.io.File(path).takeIf { it.isAbsolute } ?: java.io.File(settingsDir, path)
    }?.canonicalFile

    if (localMegagradleDir != null) {
        require(localMegagradleDir.isDirectory) {
            "megagradle.dir in local.properties points at $localMegagradleDir, which does not exist"
        }
        println("megagradle: using local composite build at $localMegagradleDir")
        includeBuild(localMegagradleDir)
    }

    repositories {
        // `mega.privacy:megagradle` must resolve only from Artifactory. `pluginManagement` does
        // not allow `exclusiveContent` while the root `buildscript` declares repositories, so the
        // public repositories exclude the module and the Artifactory repository includes only it.
        google { content { excludeModule("mega.privacy", "megagradle") } }
        mavenCentral { content { excludeModule("mega.privacy", "megagradle") } }
        gradlePluginPortal { content { excludeModule("mega.privacy", "megagradle") } }
        maven {
            url =
                uri("${System.getenv("ARTIFACTORY_BASE_URL")}/artifactory/mega-gradle/megagradle")
            content { includeModule("mega.privacy", "megagradle") }
        }
    }
    resolutionStrategy {
        eachPlugin {
            // The local composite build supplies these plugins by id, so it must not be redirected
            // to the published module.
            if (localMegagradleDir != null) return@eachPlugin
            when (requested.id.id) {
                "mega.android.release",
                "mega.android.cicd",
                "mega.artifactory.publish.convention",
                    -> useModule("mega.privacy:megagradle:${requested.version}")

                else -> {}
            }
        }
    }
}

dependencyResolutionManagement {
    versionCatalogs {
        for (file in fileTree("./gradle/catalogs").matching { include("**/*.toml") }) {
            val name = file.name.split(".")[0]
            create(name) {
                from(files(file))
            }
        }
    }
}


rootProject.name = "MEGA"

if (!shouldUsePrebuiltSdk() || isServerBuild()) {
    include(":sdk")
}

include(":a11y-test")
include(":app")
include(":baselineprofile")
include(":core-test")
include(":core-ui-test")
include(":core:analytics:analytics-test")
include(":core:analytics:analytics-tracker")
include(":core:coroutine")
include(":core:feature-flags")
include(":core:formatter")
include(":core:navigation-contract")
include(":core:navigation-snowflake-components")
include(":core:ui-components:node-components")
include(":core:passcode")
include(":feature:passcode:passcode")
include(":feature:passcode:passcode-snowflake-components")
include(":core:transfers")
include(":core:qr")
include(":data")
include(":data:camerauploads")
include(":data-test")
include(":domain:core:common")
include(":domain:core:shared")
include(":domain:core:transfer")
include(":domain:feature:account")
include(":domain:feature:camerauploads")
include(":domain:feature:chat")
include(":domain:feature:contact")
include(":domain:feature:mediaplayer")
include(":domain:feature:node")
include(":domain:feature:photos")
include(":domain:feature:setting")
include(":domain:feature:texteditor")
include(":domain:feature:zipbrowser")
include(":feature:chat:chat")
include(":feature:chat:chat-snowflake-components")
include(":feature:cloud-drive:cloud-drive")
include(":feature:devicecenter")
include(":feature:home:home")
include(":feature:myaccount:myaccount")
include(":feature:myaccount:myaccount-snowflake-components")
include(":feature:payment:payment")
include(":feature:payment:payment-snowflake-components")
include(":feature:notifications:notifications-snowflakes")
include(":feature:cloudexplorer")
include(":feature:sync")
include(":feature:voice-transcription")
include(":feature:text-editor:text-editor")
include(":feature:text-editor:text-editor-snowflake-components")
include(":feature:document-scanner:document-scanner")
include(":feature:document-scanner:document-scanner-snowflake-components")
include(":feature:media-player:media-player")
include(":feature:media-player:media-player-snowflake-components")
include(":feature:transfers:transfers")
include(":feature:transfers:transfers-snowflake-components")
include(":resources:icon-pack")
include(":legacy-core-ui")
include(":lint")
include(":navigation")
include(":shared:original-core-ui")
include(":resources:string-resources")
include(":shared:sync")
include(":third-party-lib:pdfiumAndroid")
include(":third-party-lib:twemoji")
include(":feature:photos:photos")
include(":feature:photos:photos-snowflake-components")
include(":feature:contact:contact")
include(":feature:pdfviewer")
include(":feature:pdfviewer-snowflake-components")
include(":feature:office-viewer")
include(":feature:sign-in-external")
include(":feature:video-editor:video-editor")
include(":feature:video-editor:video-editor-snowflakes")
include(":feature:share-link")
include(":feature:file-info")
include(":feature:settings")
include(":feature:zipbrowser")
include(":feature:auth")
include(":core:ui-components:shared-components")
include(":shared:nodes")
include(":shared:chats")
include(":shared:account")
include(":shared:ads")
include(":shared:transfers")
include(":shared:contact")
include(":shared:search")

// Configure modules to use their own name as the build file name
// app/build.gradle.kts -> app/app.gradle.kts
// features/home/build.gradle.kts -> features/home/home.gradle.kts

rootProject.children.forEach { project ->
    fun configureProject(project: ProjectDescriptor) {
        project.buildFileName = "${project.name}.gradle.kts"
        project.children.forEach { child ->
            configureProject(child)
        }
    }
    configureProject(project)
}

println("isServerBuild = ${isServerBuild()}")

buildCache {
    local {
        isEnabled = !isServerBuild()
        isPush = !isServerBuild()
    }

    remote<HttpBuildCache> {
        System.getenv("GRADLE_CACHE_URL")?.takeIf { it.isNotBlank() }?.let { url = uri(it) }
        credentials {
            username = System.getenv()["GRADLE_CACHE_USER"]
            password = System.getenv()["GRADLE_CACHE_TOKEN"]
        }
        isUseExpectContinue = true
        isPush = isServerBuild()
        isEnabled = isServerBuild()
    }
}

fun shouldUsePrebuiltSdk(): Boolean =
    System.getenv("USE_PREBUILT_SDK")?.let { it != "false" } ?: true

fun isServerBuild(): Boolean = System.getenv("BUILD_NUMBER") != null
