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
        freeCompilerArgs.add("-opt-in=androidx.compose.ui.ExperimentalComposeUiApi")
        freeCompilerArgs.add("-opt-in=androidx.compose.foundation.ExperimentalFoundationApi")
    }

    android {
        namespace = "org.abolestan.pulse.ui"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }
        minSdk = 24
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
                api(project(":pulse-core"))
                api(project(":pulse-remote"))
                api(libs.compose.foundation)
                api(libs.compose.material3)
                implementation(libs.compose.ui.backhandler)
            }
        }
        androidMain {
            dependencies {
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.core.ktx)
            }
        }
        jvmMain {
            dependencies {
                api(libs.compose.desktop)
                implementation(libs.coroutines.swing)
                implementation(libs.pdfbox)
                implementation(libs.jna.platform)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.coroutines.test)
            }
        }
        jvmTest {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.compose.ui.test)
            }
        }
    }
}
