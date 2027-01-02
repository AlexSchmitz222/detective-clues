// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import io.github.alexschmitz222.detective.core.LayDown
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.events.Event

// What only some browsers can do. Without it the app works too.

/** The storage of the browser for this website. */
object BrowserShelf : Shelf {
    private val storage get() = window.localStorage

    // It can be switched off altogether; then nothing is there and nothing can be stored.
    override val names: List<String> get() = try {
        List(storage.length) { storage.key(it) }.filterNotNull()
    } catch (e: Throwable) {
        emptyList()
    }

    override fun get(name: String): String? = try {
        storage.getItem(name)
    } catch (e: Throwable) {
        null
    }

    override fun put(name: String, text: String): Boolean = try {
        storage.setItem(name, text)
        true
    } catch (e: Throwable) {
        console.warn("could not store $name", e)
        false
    }

    override fun remove(name: String) = try {
        storage.removeItem(name)
    } catch (e: Throwable) {
        console.warn("could not remove $name", e)
    }
}

/** Whether and how the app gets onto the home screen, see [InstallWay]. */
object Install {
    /** Opened from the home screen already. */
    private val installed: Boolean get() = window.matchMedia("(display-mode: standalone)").matches || window.navigator.asDynamic().standalone == true
    private val agent get() = window.navigator.userAgent
    private val touch get() = window.navigator.maxTouchPoints > 1
    val apple: Boolean get() = InstallWay.isApple(agent, touch)

    /** What makes the browser ask the user, as long as it offers that. */
    private var prompt: (() -> Unit)? = null
    val way: InstallWay? get() = if (installed) null else InstallWay.of(agent, touch, prompt != null)

    /** It can be asked only once; if the user has declined, the browser may offer it again. */
    fun ask() {
        prompt?.invoke()
        prompt = null
    }

    fun watch(onChange: () -> Unit) {
        window.addEventListener("beforeinstallprompt", { event ->
            event.preventDefault()
            prompt = { event.asDynamic().prompt() }
            onChange()
        })
        // Also from the menu of the browser.
        window.addEventListener("appinstalled", { prompt = null; onChange() })
    }
}

/** The phone lies on the table for an hour and is touched now and then; it should not have to be unlocked each time. */
object Screen {
    private var wanted = false
    private var lock: dynamic = null

    fun keepOn(keep: Boolean) {
        if (keep == wanted) return
        wanted = keep
        if (keep) ask() else { lock?.release(); lock = null }
    }

    /** The browser lets go of it whenever the page is out of sight. */
    fun watch() = document.addEventListener("visibilitychange", { if (wanted && document.asDynamic().visibilityState == "visible") ask() })

    private fun ask() {
        val locks = window.navigator.asDynamic().wakeLock ?: return
        // Refused, for example, when the battery is low.
        locks.request("screen").then({ got -> if (wanted) lock = got else got.release() }, { error -> console.info("the screen may go off", error) })
    }
}

/** Tells how the phone is held. */
object Motion {
    /** A phone tells how it is held many times in this time. */
    private const val SILENCE_MILLIS = 1500
    private val kind: dynamic get() = window.asDynamic().DeviceMotionEvent

    /** A computer knows the event too, but there it never comes. Browsers offer it only to pages that came over a safe connection. */
    private val offered: Boolean get() = kind != null && window.asDynamic().isSecureContext == true && window.navigator.maxTouchPoints > 0

    /** An iPhone tells nothing before the user has allowed it. */
    private val asks: Boolean get() = jsTypeOf(kind.requestPermission) == "function"

    /** It is offered, but nothing comes: a computer with a touch screen, or a browser that blocks the sensors. */
    private var silent = false
    val possible: Boolean get() = offered && !silent

    /** Finds out whether the sensors really tell something. [onChange]: [possible] is no longer what it was. */
    fun check(onChange: () -> Unit) {
        if (!offered || asks) return
        var heard = false
        var listener: ((Event) -> Unit)? = null
        listener = { event ->
            // Without a sensor some browsers send a single event with nothing in it.
            if (hasGravity(event)) {
                heard = true
                window.removeEventListener("devicemotion", listener)
                if (silent) { silent = false; onChange() }
            }
        }
        window.addEventListener("devicemotion", listener)
        // It goes on listening: a page that was opened in the background hears nothing until it is in sight.
        window.setTimeout({ if (!heard) { silent = true; onChange() } }, SILENCE_MILLIS)
    }

    private fun hasGravity(event: Event): Boolean = event.asDynamic().accelerationIncludingGravity?.z != null

    var onMove: (LayDown.Move) -> Unit = {}

    /** Gets the angle to the table in degrees, all the time. */
    var onAngle: (Double) -> Unit = {}
    private var allowed = false
    private var angles: Pair<Int, Int>? = null
    private var listener: ((Event) -> Unit)? = null

    /** An iPhone asks the user first, and only after a tap; other browsers just tell. */
    fun ask(onDenied: () -> Unit) {
        if (allowed || !offered || !asks) return
        kind.requestPermission().then({ answer -> if (answer == "granted") { allowed = true; listen() } else onDenied() }, { onDenied() })
    }

    /** Watches with these [wanted] angles for covering and showing the notes, or not at all. */
    fun watch(wanted: Pair<Int, Int>?) {
        if (wanted == angles) return
        angles = wanted
        listen()
    }

    private fun listen() {
        listener?.let { window.removeEventListener("devicemotion", it) }
        listener = null
        val (hide, show) = angles ?: return
        val rule = LayDown(hide, show)
        // On an iPhone all directions are the other way round.
        val sign = if (Install.apple) -1 else 1
        listener = { event: Event ->
            if (hasGravity(event)) {
                val force = event.asDynamic().accelerationIncludingGravity
                val move = rule.sample(event.timeStamp.toDouble().toLong(), sign * force.x.unsafeCast<Double>(), sign * force.y.unsafeCast<Double>(), sign * force.z.unsafeCast<Double>())
                rule.angle?.let(onAngle)
                move?.let(onMove)
            }
        }.also { window.addEventListener("devicemotion", it) }
    }
}

/** Whether the user works with a mouse or with the fingers. */
object Pointing {
    private var last: String? = null

    /**
     * What was used last. The browser could be asked what the device has, but a phone with a pen then looks like a computer, and a
     * computer with a touch screen can be used either way.
     */
    val withMouse: Boolean get() = last?.let { it == "mouse" } ?: (window.navigator.maxTouchPoints == 0)

    fun watch() = window.addEventListener("pointerdown", { last = it.asDynamic().pointerType.unsafeCast<String>() }, true)
}

object Vibration {
    private const val MILLIS = 30
    val possible: Boolean get() = jsTypeOf(window.navigator.asDynamic().vibrate) == "function"

    /** A short one when something is done without looking, if the user wants it. */
    fun tick(settings: Settings) {
        if (possible && settings.haptics) window.navigator.asDynamic().vibrate(MILLIS)
    }
}

/** Keeps the app for the times without a connection, and asks the browser not to throw the games away. */
fun settleIn() {
    val navigator = window.navigator.asDynamic()
    if (navigator.serviceWorker) navigator.serviceWorker.register("sw.js").catch { error -> console.warn("works only online", error) }
    if (navigator.storage && navigator.storage.persist) navigator.storage.persist()
}

/** Instead of a page that no longer reacts. */
fun watchErrors(show: () -> Unit) {
    window.addEventListener("error", { show() })
    window.addEventListener("unhandledrejection", { show() })
}
