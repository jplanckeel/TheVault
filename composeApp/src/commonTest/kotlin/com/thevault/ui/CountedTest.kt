package com.thevault.ui

import com.thevault.ui.component.counted
import kotlin.test.Test
import kotlin.test.assertEquals

class CountedTest {
    @Test
    fun frenchAgreementIsSingularUpToOne() {
        assertEquals("0 objet", counted(0, "objet"))
        assertEquals("1 plateforme", counted(1, "plateforme"))
        assertEquals("2 objets", counted(2, "objet"))
    }
}
