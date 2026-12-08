import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * Release signing, from outside the repository (the shared master key, as for
 * every Alsatian app): `$TATTLETALE_SIGNING_PROPERTIES`, then
 * `~/.config/tattletale/keystore.properties`, then
 * `~/dev/keys/tattletale-signing.properties`. Absent, the release build is
 * unsigned rather than broken.
 */
val signingProperties: Properties? = listOfNotNull(
    System.getenv("TATTLETALE_SIGNING_PROPERTIES"),
    "${System.getProperty("user.home")}/.config/tattletale/keystore.properties",
    "${System.getProperty("user.home")}/dev/keys/tattletale-signing.properties",
).map(::File).firstOrNull { it.isFile }?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }

val versionText = file("../VERSION").readText().trim()

android {
    namespace = "dev.alsatianconsulting.tattletale"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.alsatianconsulting.tattletale"
        minSdk = 29
        targetSdk = 36
        // 1.0.0 -> 10000: major, minor, patch two digits each.
        versionCode = versionText.split('.').map { it.toInt() }.let { (a, b, c) -> a * 10000 + b * 100 + c }
        versionName = versionText
        // `-PidSuffix=.second` installs a second copy beside the first, to compare
        // per-app values (Android ID, Widevine ID) between two apps.
        (findProperty("idSuffix") as String?)?.let { applicationIdSuffix = it }
    }

    signingConfigs {
        if (signingProperties != null) {
            create("release") {
                storeFile = File(signingProperties.getProperty("storeFile"))
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.05.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("androidx.health.connect:connect-client:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    testImplementation("junit:junit:4.13.2")
}
