// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleasesTest {
    @Test fun `without an answer every opening asks`() {
        assertTrue(Releases.due(0, null))
        assertTrue(Releases.due(5_000, null))
    }

    @Test fun `after an answer it is quiet for an hour`() {
        assertFalse(Releases.due(1_000, 1_000))
        assertFalse(Releases.due(1_000 + Releases.PAUSE_MILLIS - 1, 1_000))
        assertTrue(Releases.due(1_000 + Releases.PAUSE_MILLIS, 1_000))
    }

    @Test fun `reads the version of the latest release`() {
        assertEquals("0.6.0", Releases.version("""{"url":"https://example.org","tag_name":"v0.6.0","draft":false,"assets":[{"size":12}]}"""))
        assertEquals("1.10", Releases.version("""{"tag_name":"1.10"}"""))
    }

    @Test fun `anything else is no version`() {
        assertNull(Releases.version(""))
        assertNull(Releases.version("<html>Please sign in to this network</html>"))
        assertNull(Releases.version("[]"))
        assertNull(Releases.version("""{"message":"Not Found"}"""))
        assertNull(Releases.version("""{"tag_name":7}"""))
        assertNull(Releases.version("""{"tag_name":"nightly"}"""))
        assertNull(Releases.version("""{"tag_name":"v0.6.0 now with viruses"}"""))
    }

    @Test fun `compares versions by number`() {
        assertTrue(Versions.isNewer("0.10.0", "0.9.1"))
        assertTrue(Versions.isNewer("v1", "0.9"))
        assertFalse(Versions.isNewer("0.5.0", "0.5.0"))
        assertFalse(Versions.isNewer("0.5", "0.5.0"))
        assertFalse(Versions.isNewer("0.4.9", "0.5.0"))
    }
}
