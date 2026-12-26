plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

kotlin {
    jvm()

    sourceSets {
        jvmMain.dependencies {
            api(project(":pulse"))
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.coroutines.test)
        }

        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.compose.ui.test)
        }
    }
}

val desktopRuntime: Configuration = configurations.detachedConfiguration(dependencies.create(org.jetbrains.compose.ComposePlugin.DesktopDependencies.currentOs))

tasks.register<JavaExec>("run") {
    group = "application"
    val compilation = kotlin.jvm().compilations.getByName("main")
    dependsOn(compilation.compileTaskProvider)
    classpath(compilation.output.allOutputs, compilation.runtimeDependencyFiles, desktopRuntime)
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
