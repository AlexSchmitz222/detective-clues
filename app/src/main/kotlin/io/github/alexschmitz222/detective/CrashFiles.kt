// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import io.github.alexschmitz222.detective.core.CrashReport
import java.io.File

/** The newest [keep] reports as files in [directory], and which of them the user has already been shown. */
class CrashFiles(private val directory: File, private val keep: Int = 5) {
    private val seen = File(directory, "seen")

    fun save(report: CrashReport) {
        directory.mkdirs()
        File(directory, "crash-${report.millis}.txt").writeText(report.text())
        files().drop(keep).forEach { it.delete() }
    }

    /** Newest first; a file that cannot be read is skipped. */
    fun all(): List<CrashReport> = files().mapNotNull { file -> runCatching { CrashReport.parse(file.readText()) }.getOrNull() }

    /** The newest report if the user has not been shown it yet. */
    fun unseen(): CrashReport? {
        val newest = all().firstOrNull() ?: return null
        val last = runCatching { seen.readText().trim().toLong() }.getOrDefault(0)
        return newest.takeIf { it.millis > last }
    }

    fun markSeen() {
        val newest = all().firstOrNull() ?: return
        seen.writeText(newest.millis.toString())
    }

    fun clear() {
        files().forEach { it.delete() }
        seen.delete()
    }

    private fun files(): List<File> = directory.listFiles { f -> f.name.startsWith("crash-") && f.name.endsWith(".txt") }
        .orEmpty().sortedByDescending { it.name.removePrefix("crash-").removeSuffix(".txt").toLongOrNull() ?: 0 }
}
