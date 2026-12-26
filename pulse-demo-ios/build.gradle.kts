plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    iosSimulatorArm64().binaries.framework {
        baseName = "PulseDemoKit"
        isStatic = true
        export(project(":pulse"))
    }

    sourceSets {
        iosMain {
            kotlin.srcDir("../pulse-sample/src/shared/kotlin")
            dependencies {
                api(project(":pulse"))
            }
        }
    }
}
