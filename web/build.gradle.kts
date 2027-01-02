// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
import java.security.MessageDigest
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

plugins {
    kotlin("multiplatform")
}

val generated = layout.buildDirectory.dir("generated/kotlin")
val appVersion = Regex("versionName = \"(.*)\"").find(rootProject.file("app/build.gradle.kts").readText())!!.groupValues[1]

kotlin {
    js {
        browser {
            commonWebpackConfig { outputFileName = "app.js"; sourceMaps = false }
            // The tests need no browser; the pages are tested in a real one by tests/web.mjs.
            testTask { enabled = false }
        }
        nodejs()
        binaries.executable()
    }
    sourceSets {
        jsMain {
            kotlin.srcDir(generated)
            dependencies {
                implementation(project(":core"))
                // Only its finished files are taken, see "site". The app loads them when a photo is to be read.
                implementation(npm("tesseract.js", "7.0.0"))
            }
        }
        jsTest.dependencies { implementation(kotlin("test")) }
    }
}

/** The texts and symbols of the Android app as Kotlin, so that everything has the same name in both. Its own are in `texts` and `icons`. */
val generateSources by tasks.registering {
    val resources = rootProject.file("app/src/main/res")
    val own = file("texts")
    val ownIcons = file("icons")
    val leptonica = rootProject.file("app/src/main/assets/licences/leptonica.txt")
    inputs.files(fileTree(resources) { include("values*/strings.xml", "drawable/ic_*.xml") }, fileTree(own), fileTree(ownIcons), leptonica)
    inputs.property("version", appVersion)
    outputs.dir(generated)
    doLast {
        fun root(file: File) = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        fun Element.elements(tag: String) = getElementsByTagName(tag).let { list -> List(list.length) { list.item(it) as Element } }
        fun plain(text: String) = text.trim().removeSurrounding("\"").replace(Regex("""\\(.)""")) { if (it.groupValues[1] == "n") "\n" else it.groupValues[1] }
        fun quoted(text: String) = "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$").replace("\n", "\\n") + "\""
        /** Each text by its name; a plural as its form for one and the one for more. */
        fun texts(folder: String) = listOf(resources, own).flatMap { base ->
            val root = root(base.resolve("$folder/strings.xml"))
            root.elements("string").map { it.getAttribute("name") to listOf(plain(it.textContent)) } +
                root.elements("plurals").map { plural ->
                    val forms = plural.elements("item").associate { it.getAttribute("quantity") to plain(it.textContent) }
                    plural.getAttribute("name") to listOf(forms["one"] ?: forms.getValue("other"), forms.getValue("other"))
                }
        }.toMap()
        val english = texts("values")
        val german = texts("values-de")
        val head = "// Generated from the resources of the Android app, see web/build.gradle.kts.\npackage io.github.alexschmitz222.detective.web\n\n"
        // Functions, not values: what is not used does not get into the page.
        generated.get().file("Texts.kt").asFile.writeText(
            head + "const val VERSION = ${quoted(appVersion)}\nconst val LEPTONICA_LICENCE = ${quoted(leptonica.readText())}\n\nobject Texts {\n" + english.entries.joinToString("") { (name, forms) ->
                val both = forms + (german[name] ?: forms)
                "    val `$name` get() = ${if (forms.size == 1) "Message" else "Plural"}(${both.joinToString { quoted(it) }})\n"
            } + "}\n",
        )
        generated.get().file("Icons.kt").asFile.writeText(
            head + "/** The outline of each symbol, in a square of 24. */\nobject Icons {\n" +
                listOf(resources.resolve("drawable"), ownIcons).flatMap { folder ->
                    folder.listFiles { file -> file.name.startsWith("ic_") && !file.name.startsWith("ic_launcher") }!!.toList()
                }.sortedBy { it.name }.joinToString("") { file ->
                    val path = root(file).elements("path").joinToString("") { it.getAttribute("android:pathData") }
                    "    val `${file.nameWithoutExtension.removePrefix("ic_")}` get() = ${quoted(path)}\n"
                } + "}\n",
        )
    }
}

tasks.named("compileKotlinJs") { dependsOn(generateSources) }

/**
 * The finished website: `build/site`, with a service worker that knows all its files. The text recognition is in `ocr`: it is large, and
 * many will never need it, so it is only loaded and kept once it is used.
 */
val site by tasks.registering(Sync::class) {
    from(tasks.named("jsBrowserDistribution"))
    // For the news in the app.
    from(rootProject.files("CHANGELOG.md", "CHANGELOG.de.md"))
    val modules = rootProject.layout.buildDirectory.dir("js/node_modules")
    from(modules.map { it.dir("tesseract.js/dist") }) { include("tesseract.min.js*", "worker.min.js*"); exclude("*.map"); into("ocr") }
    from(modules.map { it.dir("tesseract.js-core") }) { include("tesseract-core-simd-lstm.js", "tesseract-core-simd-lstm.wasm"); into("ocr") }
    from(rootProject.file("app/src/main/assets/tessdata/deu.traineddata")) { into("ocr") }
    into(layout.buildDirectory.dir("site"))
    doLast {
        val (reader, files) = destinationDir.walk().filter { it.isFile && it.name != "sw.js" }.sorted().partition { it.parentFile.name == "ocr" }
        check(reader.size == 7) { "the text recognition is not complete: ${reader.map { it.name }}" }
        fun sum(of: List<File>) = MessageDigest.getInstance("SHA-256").apply { for (file in of) update(file.readBytes()) }.digest().take(8).joinToString("") { "%02x".format(it) }
        val worker = destinationDir.resolve("sw.js")
        fun names(of: List<File>) = of.map { it.relativeTo(destinationDir).invariantSeparatorsPath }.filter { it != "index.html" }
        fun list(names: List<String>) = names.joinToString(prefix = "[", postfix = "]") { "'$it'" }
        worker.writeText(
            worker.readText().replace("@VERSION@", sum(files + worker)).replace("@READER@", sum(reader))
                .replace("[/* files */]", list(listOf("./") + names(files))).replace("[/* reader */]", list(names(reader))),
        )
    }
}
