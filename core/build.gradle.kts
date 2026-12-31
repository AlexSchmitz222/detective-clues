// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
plugins {
    kotlin("jvm")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
    // The classes do not depend on each other; the ones that try out many games take longest.
    maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
}

// ./gradlew -q :core:deductionReport shows how long the deduction takes in long games.
tasks.register<JavaExec>("deductionReport") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.github.alexschmitz222.detective.core.DeductionReportKt")
}
