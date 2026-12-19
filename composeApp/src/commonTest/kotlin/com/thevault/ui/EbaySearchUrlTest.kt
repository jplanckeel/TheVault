package com.thevault.ui

import com.thevault.ui.component.ebaySearchUrl
import kotlin.test.Test
import kotlin.test.assertEquals

class EbaySearchUrlTest {
    @Test
    fun encodesAccentsColonsAndSpaces() {
        assertEquals(
            "https://www.ebay.fr/sch/i.html?_nkw=Pok%C3%A9mon+%3A+Rubis+GBA",
            ebaySearchUrl(" Pokémon : Rubis GBA "),
        )
    }
}
