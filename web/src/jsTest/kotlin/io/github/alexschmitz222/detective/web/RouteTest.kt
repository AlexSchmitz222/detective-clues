// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
package io.github.alexschmitz222.detective.web

import kotlin.test.Test
import kotlin.test.assertEquals

class RouteTest {
    @Test
    fun everyPageIsFoundByItsAddress() {
        for (route in listOf(Route.Games, Route.New, Route.Settings, Route.Play("g1"), Route.Setup("g1"))) assertEquals(route, Route.of(route.address))
    }

    @Test
    fun anAddressThatLeadsNowhereIsTheFirstPage() {
        for (address in listOf("", "#", "#/", "#/nothing", "#/game", "#/game/", "#/game/g1/what", "#/game/g1/setup/more")) assertEquals(Route.Games, Route.of(address), address)
    }
}
