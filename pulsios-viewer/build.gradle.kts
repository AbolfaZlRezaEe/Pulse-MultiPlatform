import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvm()

    sourceSets {
        jvmMain {
            kotlin.srcDir("src/main/kotlin")
            resources.srcDir("src/main/resources")
            dependencies {
                implementation(project(":pulsios"))
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "org.abolestan.pulsios.viewer.app.PulsiosViewerApplication"
        providers.gradleProperty("viewerJavaHome").orNull?.let { javaHome = it }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Pulsios Viewer"
            packageVersion = providers.gradleProperty("viewerVersion").getOrElse("1.0.0")
            vendor = "Pulsios"
            description = "Desktop viewer for the Pulsios network inspector"
            modules("java.sql", "java.management", "jdk.unsupported", "jdk.crypto.ec")
            fileAssociation(
                mimeType = "application/x-pulsios",
                extension = "pulsios",
                description = "Pulsios session",
            )

            macOS {
                bundleID = "org.abolestan.pulsios.viewer"
                iconFile.set(rootProject.file("branding/pulsios.icns"))
                infoPlist {
                    extraKeysRawXml = """
                        <key>NSLocalNetworkUsageDescription</key>
                        <string>Pulsios Viewer finds and receives logs from your apps on this network.</string>
                        <key>NSBonjourServices</key>
                        <array><string>_pulsios._tcp</string></array>
                    """.trimIndent()
                }
            }
            windows {
                iconFile.set(rootProject.file("branding/pulsios.ico"))
                menuGroup = "Pulsios"
                upgradeUuid = "6b0f3c3e-9b1a-4c57-9a55-2e1f5b7d8a41"
            }
            linux {
                iconFile.set(rootProject.file("branding/pulsios-1024.png"))
                packageName = "pulsios-viewer"
            }
        }
    }
}
