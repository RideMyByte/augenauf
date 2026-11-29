// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.ui

import androidx.compose.ui.test.junit4.createComposeRule
import de.ridemybyte.augenauf.core.Farbskala
import de.ridemybyte.augenauf.core.AppSettings
import de.ridemybyte.augenauf.core.Muster
import de.ridemybyte.augenauf.ui.AlarmScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RuntimeEnvironment
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.ZonedDateTime
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.RoborazziOptions

@OptIn(ExperimentalRoborazziApi::class)
@Config(sdk = [33])
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AlarmScreenScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testMuster = Muster(
        id = "test",
        name = "Arbeitstag",
        sollZeit = "08:00",
        vorlaufMin = 30,
        wochentage = listOf(1, 2, 3, 4, 5, 6, 7),
        feiertageUeberspringen = false,
    )

    private val testSettings = AppSettings(farbeSkala = Farbskala.GRUEN_GELB_ROT)

    @After
    fun resetFontScale() {
        RuntimeEnvironment.setFontScale(1.0f)
    }

    private fun capture(title: String, progress: Float, fontScale: Float, now: ZonedDateTime) {
        RuntimeEnvironment.setFontScale(fontScale)
        composeTestRule.setContent {
            AlarmScreen(
                controller = null,
                pattern = testMuster,
                settings = testSettings,
                nfcAktiv = false,
                nowOverride = now,
                progressOverride = progress,
            )
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            "$title.png",
            roborazziOptions = RoborazziOptions(
                compareOptions = RoborazziOptions.CompareOptions(
                    imageComparator = com.dropbox.differ.SimpleImageComparator(maxDistance = 0.10f, vShift = 2, hShift = 2),
                ),
            ),
        )
    }

    @Test
    fun alarme_font_1_0() {
        capture("alarm_font_1_0", 0.5f, 1.0f, ZonedDateTime.now().withHour(7).withMinute(45).withSecond(0))
    }

    @Test
    fun alarme_font_1_5() {
        capture("alarm_font_1_5", 0.5f, 1.5f, ZonedDateTime.now().withHour(7).withMinute(45).withSecond(0))
    }

    @Test
    fun alarme_font_2_0() {
        capture("alarm_font_2_0", 0.5f, 2.0f, ZonedDateTime.now().withHour(7).withMinute(45).withSecond(0))
    }

    @Test
    fun alarme_progress_0_1() {
        capture("alarm_progress_0_1", 0.1f, 1.0f, ZonedDateTime.now().withHour(7).withMinute(30).withSecond(0))
    }

    @Test
    fun alarme_progress_0_5() {
        capture("alarm_progress_0_5", 0.5f, 1.0f, ZonedDateTime.now().withHour(7).withMinute(45).withSecond(0))
    }

    @Test
    fun alarme_progress_1_0() {
        capture("alarm_progress_1_0", 1.0f, 1.0f, ZonedDateTime.now().withHour(7).withMinute(59).withSecond(0))
    }

    @Test
    fun alarme_progress_1_2() {
        capture("alarm_progress_1_2", 0.75f, 1.0f, ZonedDateTime.now().withHour(7).withMinute(50).withSecond(0))
    }
}
