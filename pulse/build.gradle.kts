plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        freeCompilerArgs.add("-opt-in=androidx.compose.ui.ExperimentalComposeUiApi")
        freeCompilerArgs.add("-opt-in=androidx.compose.foundation.ExperimentalFoundationApi")
    }

    android {
        namespace = "org.abolestan.pulse"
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
                api(project(":pulse-core"))
                api(project(":pulse-capture"))
                api(project(":pulse-remote"))
                api(project(":pulse-ui"))
            }
        }
        androidMain {
            kotlin.srcDir("src/jvmCommon/kotlin")
            dependencies {
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.core.ktx)
            }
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
        jvmTest {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.compose.ui.test)
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("inspectorShots").orNull?.let { systemProperty("inspector.shots", it) }
    listOf("pulseArchive", "archiveOutput", "remoteServer", "remotePasscode").forEach { name ->
        providers.gradleProperty("inspector.$name").orNull?.let { systemProperty("inspector.$name", it) }
    }
    if (!providers.gradleProperty("inspectorBenchmarks").isPresent) {
        filter.excludeTestsMatching("org.abolestan.pulse.benchmark.*")
        filter.isFailOnNoMatchingTests = false
    }
}
