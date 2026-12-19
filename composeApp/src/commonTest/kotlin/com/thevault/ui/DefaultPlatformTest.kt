package com.thevault.ui

import com.thevault.ui.screen.add.AddCandidate
import com.thevault.ui.screen.add.defaultPlatform
import com.thevault.ui.screen.collection.ItemKind
import kotlin.test.Test
import kotlin.test.assertEquals

class DefaultPlatformTest {
    private val minishCap = AddCandidate(ItemKind.Game, "Minish Cap", listOf("Nintendo 3DS", "Game Boy Advance", "Wii U"))

    @Test
    fun severalPlatformsAreNotGuessed() = assertEquals("", defaultPlatform(minishCap, null))

    @Test
    fun theResultFilterIsKept() = assertEquals("Game Boy Advance", defaultPlatform(minishCap, "Game Boy Advance"))

    @Test
    fun aSinglePlatformIsTaken() =
        assertEquals("Nintendo GameCube", defaultPlatform(AddCandidate(ItemKind.Game, "Pikmin", listOf("Nintendo GameCube")), null))

    @Test
    fun aConsoleIsItsOwnPlatform() =
        assertEquals("Wii", defaultPlatform(AddCandidate(ItemKind.Console, "Wii", listOf("Wii", "GameCube")), null))
}
