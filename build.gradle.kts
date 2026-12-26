import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.jetbrains.compose) apply false
}

val isJitPack = providers.environmentVariable("JITPACK").orNull == "true"
val projectUrl = "https://github.com/AbolfaZlRezaEe/Pulse-MultiPlatform"

allprojects {
    group = if (isJitPack) "com.github.AbolfaZlRezaEe.Pulse-MultiPlatform" else "org.abolestan.pulse"
    version = providers.environmentVariable("VERSION").orNull ?: "1.1.0"
}

subprojects {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            if (name.endsWith("Jvm")) freeCompilerArgs.add("-Xjdk-release=17")
        }
    }

    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            publications.withType<MavenPublication>().configureEach {
                pom {
                    name.set(artifactId)
                    description.set("Network inspector for Kotlin Multiplatform")
                    url.set(projectUrl)
                    licenses {
                        license {
                            name.set("MIT License")
                            url.set("$projectUrl/blob/main/LICENSE")
                        }
                    }
                    developers {
                        developer {
                            id.set("AbolfaZlRezaEe")
                            name.set("AbolfaZlRezaEe")
                        }
                    }
                    scm {
                        url.set(projectUrl)
                        connection.set("scm:git:$projectUrl.git")
                        developerConnection.set("scm:git:$projectUrl.git")
                    }
                }
            }
        }
    }
}
