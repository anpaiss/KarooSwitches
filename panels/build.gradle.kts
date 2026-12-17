import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.jetbrains.kotlin.android)
    `maven-publish`
}

// com.github.anpaiss:karoopanels: the panel look shared by every extension of ours (Andrea 17/12/2026: "stili
// COERENTI"). A module of its own, not inside :lib, so the switches' permissions and receiver stay out of the
// extensions that only draw panels (Antigravity, Stili 02).
group = "com.github.anpaiss"
version = "0.1.3"

android {
    namespace  = "com.anpaiss.karoopanels"
    compileSdk = 34
    resourcePrefix = "kp_"

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions { jvmTarget = "11" }

    testOptions { unitTests.isReturnDefaultValues = true }

    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

dependencies {
    implementation(libs.androidx.core)   // ResourcesCompat.getFont: not every host has androidx.core
    implementation(libs.kotlinx.coroutines.android)   // PanelNight's flow (every host ships it; the higher version wins)
    testImplementation(libs.junit)
}

val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
fun gpr(name: String, env: String): String =
    providers.gradleProperty(name).orNull ?: localProps.getProperty(name) ?: System.getenv(env) ?: ""

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "karoopanels"
            afterEvaluate { from(components["release"]) }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/anpaiss/KarooSwitches")
            credentials {
                username = gpr("gpr.user", "GPR_USER")
                password = gpr("gpr.key", "GPR_TOKEN")
            }
        }
    }
}
