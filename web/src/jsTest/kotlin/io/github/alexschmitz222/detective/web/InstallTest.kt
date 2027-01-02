// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import kotlin.test.Test
import kotlin.test.assertEquals

class InstallTest {
    private val iPhone = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko)"
    private val mac = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko)"
    private val chrome = "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0"

    private fun way(agent: String, touch: Boolean = true, asks: Boolean = false) = InstallWay.of(agent, touch, asks)

    @Test
    fun whereTheBrowserAsksThereIsAButton() {
        assertEquals(InstallWay.ASKS_ON_PHONE, way("Mozilla/5.0 (Linux; Android 10; K) $chrome Mobile Safari/537.36", asks = true))
        assertEquals(InstallWay.ASKS_ON_COMPUTER, way("Mozilla/5.0 (Windows NT 10.0; Win64; x64) $chrome Safari/537.36 Edg/143.0.0.0", asks = true))
        assertEquals(InstallWay.ASKS_ON_COMPUTER, way("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) $chrome Safari/537.36", touch = false, asks = true))
    }

    /** It does not ask when the app is installed already. */
    @Test
    fun aBrowserThatCouldAskButDoesNotIsLeftAlone() {
        assertEquals(null, way("Mozilla/5.0 (Linux; Android 10; K) $chrome Mobile Safari/537.36"))
        assertEquals(null, way("Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) $chrome Safari/537.36", touch = false))
        assertEquals(null, way("Mozilla/5.0 (X11; Linux x86_64) $chrome Safari/537.36", touch = false))
    }

    @Test
    fun anIPhoneOrIPadIsToldWhereToTap() {
        assertEquals(InstallWay.SAFARI_ON_IPHONE, way("$iPhone Version/26.0 Mobile/15E148 Safari/604.1"))
        assertEquals(InstallWay.SAFARI_ON_IPHONE, way("$mac Version/18.6 Safari/605.1.15"))
        assertEquals(InstallWay.OTHER_ON_IPHONE, way("$iPhone CriOS/143.0.7499.38 Mobile/15E148 Safari/604.1"))
        assertEquals(InstallWay.OTHER_ON_IPHONE, way("$iPhone FxiOS/146.0 Mobile/15E148 Safari/605.1.15"))
        assertEquals(InstallWay.OTHER_ON_IPHONE, way("$iPhone Version/18.0 EdgiOS/143.0.0.0 Mobile/15E148 Safari/604.1"))
    }

    @Test
    fun anAppThatOnlyShowsAWebsiteCannotDoIt() {
        assertEquals(null, way("$iPhone Mobile/15E148 Instagram 400.0.0"))
        assertEquals(null, way("Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/AP2A; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/143.0.0.0 Mobile Safari/537.36"))
    }

    @Test
    fun firefoxCanDoItOnAndroidOnly() {
        assertEquals(InstallWay.FIREFOX_ON_ANDROID, way("Mozilla/5.0 (Android 14; Mobile; rv:146.0) Gecko/146.0 Firefox/146.0"))
        assertEquals(null, way("Mozilla/5.0 (X11; Linux x86_64; rv:146.0) Gecko/20100101 Firefox/146.0", touch = false))
        assertEquals(null, way("Mozilla/5.0 (Macintosh; Intel Mac OS X 10.15; rv:146.0) Gecko/20100101 Firefox/146.0", touch = false))
    }

    @Test
    fun safariOnAMacHasTheDockSinceVersion17() {
        assertEquals(InstallWay.SAFARI_ON_MAC, way("$mac Version/17.0 Safari/605.1.15", touch = false))
        assertEquals(null, way("$mac Version/16.6 Safari/605.1.15", touch = false))
    }
}
