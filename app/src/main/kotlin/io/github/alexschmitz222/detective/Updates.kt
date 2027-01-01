// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective

import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import io.github.alexschmitz222.detective.core.Releases
import io.github.alexschmitz222.detective.core.Versions
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "Updates"
private const val TIMEOUT_MILLIS = 8000

/** What came of a question the user asked. */
enum class UpdateAnswer { NEWEST, NEWER, UNREACHABLE }

/**
 * The only thing the app does online: it asks GitHub for the number of the latest release when it is opened ([Releases.due] says
 * how often), as long as the user leaves that on, and when asked to. It sends nothing but the question; GitHub sees the IP
 * address. Nothing is downloaded or installed, the app only links to the release.
 */
class Updates(private val settings: AppSettings, private val scope: CoroutineScope) {
    /** The version of a newer release, once GitHub has told of one. */
    private var newer by mutableStateOf<String?>(null)

    /** What the first page tells the user about, until it is dismissed. */
    val announced: String? get() = newer.takeIf { settings.updateCheck && it != settings.dismissedUpdate }

    var asking by mutableStateOf(false)
        private set

    /** To the last question the user asked; [version] goes with [UpdateAnswer.NEWER]. */
    var answer by mutableStateOf<UpdateAnswer?>(null)
    val version: String? get() = newer

    /** When GitHub last answered, on the clock that runs since the device started. */
    private var answered: Long? = null

    /** By itself, quietly: without a connection the user hears nothing of it. */
    fun lookIfDue() {
        if (settings.updateCheck && !asking && Releases.due(SystemClock.elapsedRealtime(), answered)) look {}
    }

    fun ask() {
        if (asking) return
        answer = null
        look { answer = it }
    }

    fun dismiss() {
        settings.dismissedUpdate = newer
    }

    private fun look(onAnswer: (UpdateAnswer) -> Unit) {
        asking = true
        scope.launch {
            val latest = withContext(Dispatchers.IO) { latestVersion() }
            if (latest != null) {
                answered = SystemClock.elapsedRealtime()
                newer = latest.takeIf { Versions.isNewer(it, BuildConfig.VERSION_NAME) }
            }
            asking = false
            onAnswer(if (latest == null) UpdateAnswer.UNREACHABLE else if (newer == null) UpdateAnswer.NEWEST else UpdateAnswer.NEWER)
        }
    }

    /** Blocks. Null if GitHub could not be asked or did not give a version. */
    private fun latestVersion(): String? {
        val connection = URL(Links.LATEST_VERSION).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "DetectiveClues")
            if (connection.responseCode == HttpURLConnection.HTTP_OK) Releases.version(connection.inputStream.use { it.readBytes().decodeToString() })
            else null.also { Log.w(TAG, "GitHub answered ${connection.responseCode}") }
        } catch (e: IOException) {
            // Being offline is nothing special, so it does not go into the crash reports.
            Log.w(TAG, "could not reach GitHub: ${e.javaClass.simpleName}")
            null
        } catch (e: SecurityException) {
            // Some systems let the user take the internet away from an app.
            Log.w(TAG, "may not go online: ${e.javaClass.simpleName}")
            null
        } finally {
            connection.disconnect()
        }
    }
}

@Composable
fun UpdateToggle(model: GamesModel, checked: Boolean = model.settings.updateCheck) = SettingToggle(
    R.drawable.ic_update, R.string.update_check, checked,
    {
        model.settings.updateCheck = it
        model.updates.lookIfDue()
    },
    R.string.update_check_hint,
)

@Composable
fun UpdatesPage(model: GamesModel, onBack: () -> Unit) = SubPage(stringResource(R.string.updates), onBack, Modifier.pageWidth()) {
    val context = LocalContext.current
    val updates = model.updates
    DisposableEffect(Unit) { onDispose { updates.answer = null } }
    UpdateToggle(model)
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
        PillButton(stringResource(if (updates.asking) R.string.update_asking else R.string.update_now), updates::ask, icon = R.drawable.ic_refresh, enabled = !updates.asking)
        PillButton(stringResource(R.string.latest_release), { context.openLink(Links.LATEST_RELEASE) }, icon = R.drawable.ic_open_in_new)
    }
    updates.answer?.let { answer ->
        val good = answer != UpdateAnswer.UNREACHABLE
        Outcome(
            good,
            when (answer) {
                UpdateAnswer.NEWEST -> stringResource(R.string.update_none)
                UpdateAnswer.NEWER -> stringResource(R.string.update_available, updates.version.orEmpty())
                UpdateAnswer.UNREACHABLE -> stringResource(R.string.update_failed)
            },
        )
    }
}

/** On the first page: there is a newer version. A tap leads to it. */
@Composable
fun UpdateRow(version: String, modifier: Modifier, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        FilledRow(Modifier.clickable(role = Role.Button) { context.openLink(Links.LATEST_RELEASE) }) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.update_available, version)) },
                modifier = it,
                supportingContent = { Text(stringResource(R.string.update_open)) },
                leadingContent = { SymbolIcon(R.drawable.ic_update, null, tint = MaterialTheme.colorScheme.primary) },
                trailingContent = { SymbolButton(R.drawable.ic_close_thick, stringResource(R.string.update_dismiss), onDismiss) },
                colors = rowColors(),
            )
        }
    }
}
