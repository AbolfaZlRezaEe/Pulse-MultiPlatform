plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

kotlin {
    jvm()

    sourceSets {
        jvmMain {
            kotlin.srcDir("src/shared/kotlin")
        }

        jvmMain.dependencies {
            api(project(":pulse"))
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.coroutines.test)
        }

        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
        }
    }
}

tasks.register<JavaExec>("run") {
    group = "application"
    val compilation = kotlin.jvm().compilations.getByName("main")
    dependsOn(compilation.compileTaskProvider)
    classpath(compilation.output.allOutputs, compilation.runtimeDependencyFiles)
    mainClass.set("org.abolestan.pulse.sample.PulseSampleApp")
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
