// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
        // Only for the text recognition, which is published nowhere else.
        maven("https://jitpack.io") { content { includeGroup("cz.adaptech.tesseract4android") } }
    }
}

rootProject.name = "detective-clues"

include(":core")
include(":app")
include(":web")
