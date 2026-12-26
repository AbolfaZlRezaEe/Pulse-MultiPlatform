plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    `maven-publish`
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    android {
        namespace = "org.abolestan.pulse.core"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }
        minSdk = 24

        androidResources {
            enable = true
        }
    }

    iosArm64()
    iosSimulatorArm64()
    jvm()

    sourceSets.configureEach {
        if (name.startsWith("ios") || name.startsWith("apple") || name.startsWith("native")) {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlinx.cinterop.BetaInteropApi")
        }
    }

    sourceSets {
        commonMain {
            dependencies {
                api(libs.compose.runtime)
                api(libs.compose.resources)
                api(libs.coroutines.core)
                api(libs.serialization.json)
                api(libs.datetime)
                api(libs.okio)
                implementation(libs.androidx.sqlite.bundled)
            }
        }
        androidMain {
            kotlin.srcDir("src/jvmCommon/kotlin")
        }
        jvmMain {
            kotlin.srcDir("src/jvmCommon/kotlin")
        }
        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.coroutines.test)
            }
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "org.abolestan.pulse.resources"
}
