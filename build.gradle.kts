import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.jetbrains.compose) apply false
}

val isJitPack = providers.environmentVariable("JITPACK").orNull == "true"
val projectUrl = "https://github.com/AbolfaZlRezaEe/Pulsios"

allprojects {
    group = if (isJitPack) "com.github.AbolfaZlRezaEe.Pulsios" else "org.abolestan.pulsios"
    version = providers.environmentVariable("VERSION").orNull ?: "1.0.0"
}

subprojects {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            if (name.endsWith("Jvm")) freeCompilerArgs.add("-Xjdk-release=17")
        }
    }

    plugins.withId("maven-publish") {
        if (isJitPack) {
            afterEvaluate {
                extensions.configure<PublishingExtension> {
                    publications.withType<MavenPublication>()
                        .matching { it.name.startsWith("ios") }
                        .configureEach {
                            val resources = "${name}ZipMultiplatformResourcesForPublication"
                            if (resources in tasks.names) {
                                artifact(tasks.named(resources)) {
                                    classifier = null
                                    extension = "zip"
                                }
                            }
                        }
                }
            }
        }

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
