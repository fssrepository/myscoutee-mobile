import java.net.URI
import java.util.Properties

plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}

val huawei = providers.gradleProperty("mobile.store").orNull == "huawei"
val huaweiDir = rootProject.file("../huawei")
val mobilePackage = "com.myscoutee.mobile"
val huaweiConfig = huaweiDir.resolve("agconnect-services.json")
val huaweiClient = if (huawei && huaweiConfig.isFile) {
    val config = groovy.json.JsonSlurper().parse(huaweiConfig) as Map<*, *>
    val client = config["client"] as Map<*, *>
    val app = (config["appInfos"] as? List<*>)?.filterIsInstance<Map<*, *>>()
        ?.firstOrNull { it["package_name"] == mobilePackage }
        ?: client.takeIf { it["package_name"] == mobilePackage }
        ?: error("Huawei package name does not match $mobilePackage")
    listOf("app_id", "cp_id", "product_id").associateWith { key ->
        val value = if (key == "app_id") app[key] else client[key]
        value?.toString()?.takeIf { it.matches(Regex("[0-9]+")) }
            ?: error("Missing or invalid Huawei client.$key")
    }
} else emptyMap()

if (huawei) {
    layout.buildDirectory.set(huaweiDir.resolve("build"))
}

fun configuredOrigin(profile: String): String {
    val profileFile = rootProject.file(".env.${profile}")
    require(profileFile.isFile) {
        "Missing ${profileFile.name}; define MOBILE_ORIGIN in the profile config"
    }
    val profileProperties = Properties().apply {
        profileFile.inputStream().use { load(it) }
    }
    val defaultOrigin = profileProperties.getProperty("MOBILE_ORIGIN")?.trim()
    require(!defaultOrigin.isNullOrBlank()) {
        "${profileFile.name} must define MOBILE_ORIGIN"
    }
    val value = providers.gradleProperty("mobile.origin").orElse(defaultOrigin).get().trimEnd('/')
    val uri = URI(value)
    require(uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank()) {
        "mobile.origin in .env.${profile} must be an absolute HTTP(S) origin"
    }
    require(uri.rawPath.isNullOrEmpty() || uri.rawPath == "/") {
        "mobile.origin in .env.${profile} must not contain a path"
    }
    require(uri.rawQuery == null && uri.rawFragment == null && uri.userInfo == null) {
        "mobile.origin in .env.${profile} must not contain credentials, a query, or a fragment"
    }
    return value
}

fun buildConfigString(value: String): String = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

val localOrigin = configuredOrigin("local")
val devOrigin = configuredOrigin("dev")
val prodOrigin = configuredOrigin("prod")
val signingPropertiesFile = rootProject.file("keystore.properties")
val signingProperties = Properties().apply {
    if (signingPropertiesFile.isFile) {
        signingPropertiesFile.inputStream().use { load(it) }
    }
}
val hasReleaseSigning = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    .all { !signingProperties.getProperty(it).isNullOrBlank() }

android {
    namespace = "com.myscoutee.mobile"
    compileSdk = 36

    defaultConfig {
        applicationId = mobilePackage
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        buildConfigField("boolean", "HUAWEI_STORE", huawei.toString())
        versionName = "1.5.2"
    }

    val providerDir = if (huawei) huaweiDir.resolve("src/main") else file("src/google")
    sourceSets.getByName("main").java.directories.add(providerDir.resolve("java").path)
    if (huawei) {
        defaultConfig {
            for (key in listOf("app_id", "cp_id", "product_id")) {
                buildConfigField("String", "HUAWEI_" + key.uppercase(), buildConfigString(huaweiClient[key].orEmpty()))
            }
            manifestPlaceholders["huaweiAppId"] = huaweiClient["app_id"].orEmpty()
        }
    }
    flavorDimensions += "server"
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        getByName("release") {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    productFlavors {
        create("local") {
            dimension = "server"
            buildConfigField("String", "APP_ORIGIN", buildConfigString(localOrigin))
            manifestPlaceholders["allowCleartextTraffic"] = "true"
        }
        create("dev") {
            dimension = "server"
            buildConfigField("String", "APP_ORIGIN", buildConfigString(devOrigin))
            manifestPlaceholders["allowCleartextTraffic"] = "false"
        }
        create("prod") {
            dimension = "server"
            buildConfigField("String", "APP_ORIGIN", buildConfigString(prodOrigin))
            manifestPlaceholders["allowCleartextTraffic"] = "false"
        }
    }

    productFlavors.all {
        sourceSets.getByName(name).manifest.srcFile(providerDir.resolve("AndroidManifest.xml"))
    }

    buildFeatures {
        buildConfig = true
    }
}

tasks.configureEach {
    if (huawei && name.matches(Regex("pre.+ReleaseBuild"))) {
        doFirst {
            check(huaweiClient.isNotEmpty()) { "Huawei release requires huawei/agconnect-services.json" }
        }
    }
    if (name.matches(Regex("(assemble|bundle).+Release"))) {
        doFirst {
            check(hasReleaseSigning) {
                "Missing Android release signing credentials in android/keystore.properties"
            }
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-auth")
    if (huawei) {
        implementation("com.huawei.hms:push:6.13.0.302")
        implementation("com.huawei.agconnect:agconnect-core:1.9.6.300")
    } else {
        implementation("com.google.firebase:firebase-messaging")
    }
}

val frontendDir = layout.projectDirectory.dir("../myscoutee-frontend")
val frontendBundle = layout.projectDirectory.dir("src/main/assets/www")
val syncFrontend by tasks.registering(Exec::class) {
    workingDir = rootProject.projectDir
    commandLine("bash", "scripts/build-frontend.sh")
    inputs.files(
        fileTree(frontendDir) {
            exclude("node_modules/**", ".angular/**", "prod/**", ".git/**")
        },
    )
    outputs.dir(frontendBundle)
}

tasks.named("preBuild").configure {
    dependsOn(syncFrontend)
}
