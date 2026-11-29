// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import de.ridemybyte.augenauf.core.AppSettings
import de.ridemybyte.augenauf.core.Farbskala
import de.ridemybyte.augenauf.core.Muster
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RuntimeEnvironment
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.ZonedDateTime

@Config(sdk = [33])
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AlarmScreenSemanticsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun urgentTextRendersAtFontScale2() {
        RuntimeEnvironment.setFontScale(2.0f)
        val muster = Muster(id = "t", name = "t", sollZeit = "08:00", vorlaufMin = 30, wochentage = listOf(1,2,3,4,5,6,7), feiertageUeberspringen = false)
        val settings = AppSettings(farbeSkala = Farbskala.GRUEN_GELB_ROT)
        composeTestRule.setContent {
            AlarmScreen(
                controller = null,
                pattern = muster,
                settings = settings,
                nfcAktiv = false,
                nowOverride = ZonedDateTime.now().withHour(7).withMinute(45).withSecond(0),
                progressOverride = 0.5f,
            )
        }
        composeTestRule.onNodeWithText("noch 15 min").assertExists()
        composeTestRule.onNodeWithText("07:45").assertExists()
    }
}
