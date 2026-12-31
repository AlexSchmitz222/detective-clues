// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
plugins {
    kotlin("multiplatform")
}

// The Android app takes the JVM version, the web app the one for the browser. What only Android needs is in jvmMain.
kotlin {
    jvmToolchain(21)
    jvm()
    js { nodejs { testTask { useMocha { timeout = "60s" } } } }
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
    // The classes do not depend on each other; the ones that try out many games take longest.
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
}

// ./gradlew -q :core:deductionReport shows how long the deduction takes in long games.
tasks.register<JavaExec>("deductionReport") {
    val tests = kotlin.jvm().compilations.getByName("test")
    classpath = tests.output.allOutputs + tests.runtimeDependencyFiles
    mainClass.set("io.github.alexschmitz222.detective.core.DeductionReportKt")
}
