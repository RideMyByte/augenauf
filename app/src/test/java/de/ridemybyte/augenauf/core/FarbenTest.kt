// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FarbenTest {

    @Test
    fun dringlichkeitsFarbe_gradient_gruenn_zu_rot() {
        val start = dringlichkeitsFarbe(0f, Farbskala.GRUEN_GELB_ROT)
        val ende = dringlichkeitsFarbe(1f, Farbskala.GRUEN_GELB_ROT)
        // grün → rot Richtung
        assertTrue("start green-ish", start.g > start.r && start.g > start.b)
        assertTrue("end red-ish", ende.r > ende.g && ende.r > ende.b)
        // Zwischenwerte monoton im Durchschnitt
        val mid = dringlichkeitsFarbe(0.5f, Farbskala.GRUEN_GELB_ROT)
        assertTrue("mid yellowish", mid.r > 0.8f && mid.g > 0.6f)
    }

    @Test
    fun dringlichkeitsFarbe_blau_orange() {
        val start = dringlichkeitsFarbe(0f, Farbskala.BLAU_ORANGE)
        val ende = dringlichkeitsFarbe(1f, Farbskala.BLAU_ORANGE)
        assertTrue("start blue-ish", start.b > start.r)
        assertTrue("end orange-ish", ende.r > ende.b && ende.r > ende.g)
    }

    @Test
    fun kontrast_white_true() {
        val kontrastSchwarzAufWeisse = kontrast(Farbe(0f, 0f, 0f), Farbe(1f, 1f, 1f))
        assertTrue("black vs white = 21", kontrastSchwarzAufWeisse >= 20.9f)
        val kontrastBilSchwarz = kontrast(Farbe(0f, 0f, 0f), Farbe(0f, 0f, 0f))
        assertTrue("same color = 1", kontrastBilSchwarz < 1.1f)
    }

    @Test
    fun textFarbe_passt_sich_an() {
        assertEquals(Farbe(1f, 1f, 1f), textFarbe(Farbe(0.1f, 0.1f, 0.1f)))  // dunkel → weiß
        assertEquals(Farbe(0f, 0f, 0f), textFarbe(Farbe(1f, 1f, 1f)))        // hell → schwarz
    }

    @Test
    fun blendschutz_progress_1_soll_100() {
        assertEquals(0.35f, blendschutzHelligkeit(0f), 0.001f)
        assertEquals(1.0f, blendschutzHelligkeit(1f), 0.001f)
        assertTrue("monoton steigend", blendschutzHelligkeit(0.3f) < blendschutzHelligkeit(0.7f))
    }

    @Test
    fun atem_linear_exponentiell() {
        assertEquals(0f, atemHelligkeit(0f, exponentiell = true), 0.001f)
        assertEquals(1f, atemHelligkeit(1f, exponentiell = true), 0.001f)
        assertTrue("fast start lower than linear", atemHelligkeit(0.5f, exponentiell = true) < atemHelligkeit(0.5f, exponentiell = false))
    }

    @Test
    fun ausreichenderKontrast_fuer_helle_und_dunkle() {
        val hell = Farbe(1f, 1f, 1f)
        val dunkel = Farbe(0.2f, 0.2f, 0.2f)
        assertTrue("hell bg -> white text contrast >=4.5", ausreichenderKontrastTest(hell) >= 4.5f)
        assertTrue("dunkel bg -> white text contrast >=4.5", ausreichenderKontrastTest(dunkel) >= 4.5f)
    }
}
