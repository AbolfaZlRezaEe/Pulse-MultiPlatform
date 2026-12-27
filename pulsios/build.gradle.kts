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
        freeCompilerArgs.add("-opt-in=org.abolestan.pulsios.InternalPulsiosApi")
        freeCompilerArgs.add("-opt-in=androidx.compose.ui.ExperimentalComposeUiApi")
        freeCompilerArgs.add("-opt-in=androidx.compose.foundation.ExperimentalFoundationApi")
    }

    android {
        namespace = "org.abolestan.pulsios"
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
                api(libs.compose.foundation)
                api(libs.compose.material3)
                api(libs.coroutines.core)
                api(libs.serialization.json)
                api(libs.datetime)
                api(libs.okio)
                implementation(libs.androidx.sqlite.bundled)
                implementation(libs.compose.ui.backhandler)
                implementation(libs.cryptography.core)
                implementation(libs.cryptography.optimal)
                implementation(libs.cryptography.random)
            }
        }
        androidMain {
            kotlin.srcDir("src/jvmCommon/kotlin")
            dependencies {
                api(libs.okhttp)
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.core.ktx)
            }
        }
        jvmMain {
            kotlin.srcDir("src/jvmCommon/kotlin")
            dependencies {
                api(libs.okhttp)
                api(libs.compose.desktop)
                implementation(libs.coroutines.swing)
                implementation(libs.pdfbox)
                implementation(libs.jna.platform)
                implementation(libs.jmdns)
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
                implementation(libs.compose.ui.test)
            }
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "org.abolestan.pulsios.resources"
}

tasks.withType<Test>().configureEach {
    providers.gradleProperty("inspectorShots").orNull?.let { systemProperty("inspector.shots", it) }
    listOf("pulseArchive", "archiveOutput", "remoteServer", "remotePasscode").forEach { name ->
        providers.gradleProperty("inspector.$name").orNull?.let { systemProperty("inspector.$name", it) }
    }
    if (!providers.gradleProperty("inspectorBenchmarks").isPresent) {
        filter.excludeTestsMatching("org.abolestan.pulsios.benchmark.*")
        filter.isFailOnNoMatchingTests = false
    }
}

val isJitPackBuild = providers.environmentVariable("JITPACK").orNull == "true"

if (isJitPackBuild) {
    afterEvaluate {
        publishing.publications.withType<MavenPublication>()
            .matching { it.name.startsWith("ios") }
            .configureEach {
                artifact(tasks.named("${name}ZipMultiplatformResourcesForPublication")) {
                    classifier = null
                    extension = "zip"
                }
            }
    }
}
