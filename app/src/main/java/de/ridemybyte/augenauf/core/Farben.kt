// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.core

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

/** RGB-Farbe (0..1). */
data class Farbe(val r: Float, val g: Float, val b: Float) {
    fun alsHex(): String =
        "#%02X%02X%02X".format((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt())
}

@Serializable
enum class Farbskala(val titel: String) {
    /** Ursprünglich: Grün → Gelb → Rot */
    GRUEN_GELB_ROT("Grün → Gelb → Rot"),
    /** Für Rot-Grün-Schwäche */
    BLAU_ORANGE("Blau → Orange"),
}

/** Referenzfarben der beiden Skalen (grün/blau-Anfang, gelb/orange, rot-Ende). */
private val GRAFIK = mapOf(
    Farbskala.GRUEN_GELB_ROT to listOf(Farbe(0.22f, 0.65f, 0.32f), Farbe(1f, 0.75f, 0f), Farbe(0.96f, 0.25f, 0.25f)),
    Farbskala.BLAU_ORANGE to listOf(Farbe(0.13f, 0.42f, 0.80f), Farbe(0.55f, 0.75f, 0.95f), Farbe(1f, 0.45f, 0.05f)),
)

/**
 * Dringlichkeitsfarbe für den Fortschritt (0 = erster Reiz, 1 = Soll).
 * Nach der Soll-Zeit: volle Sättigung am Ende der Skala.
 */
fun dringlichkeitsFarbe(progress: Float, skala: Farbskala): Farbe {
    val p = progress.coerceIn(0f, 1f)
    val colors = GRAFIK[skala] ?: GRAFIK.getValue(Farbskala.GRUEN_GELB_ROT)
    return if (p < 0.5f) {
        mischen(colors[0], colors[1], p * 2f)
    } else {
        mischen(colors[1], colors[2], (p - 0.5f) * 2f)
    }
}

private fun mischen(a: Farbe, b: Farbe, t: Float): Farbe = Farbe(
    a.r + (b.r - a.r) * t,
    a.g + (b.g - a.g) * t,
    a.b + (b.b - a.b) * t,
)

/** Relative Luminanz nach WCAG (linearisiert). */
fun luminanz(farbe: Farbe): Float {
    fun linearisiere(c: Float): Float = if (c <= 0.03928f) c / 12.92f else Math.pow((c.toDouble() + 0.055) / 1.055, 2.4).toFloat()
    return 0.2126f * linearisiere(farbe.r) + 0.7152f * linearisiere(farbe.g) + 0.0722f * linearisiere(farbe.b)
}

/** Kontrastverhältnis nach WCAG (1.0..21.0). */
fun kontrast(a: Farbe, b: Farbe): Float {
    val la = luminanz(a); val lb = luminanz(b)
    val (heller, dunkler) = if (la >= lb) la to lb else lb to la
    return (heller + 0.05f) / (dunkler + 0.05f)
}

/** Wählt die bessere Textfarbe (Schwarz oder Weiß) für den Hintergrund. */
fun textFarbe(hintergrund: Farbe): Farbe {
    val schwarz = Farbe(0f, 0f, 0f)
    val weiss = Farbe(1f, 1f, 1f)
    return if (kontrast(schwarz, hintergrund) >= kontrast(weiss, hintergrund)) schwarz else weiss
}

/**
 * Bildschirmhelligkeit für die Blendschutz-Rampe:
 * zu Beginn gedämpft (0.35), bei Soll-Zeit 1.0, nie schlagartig grell.
 */
fun blendschutzHelligkeit(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return 0.35f + 0.65f * p
}

/**
 * Display-Licht-Rampe (Dämmerung): warmweiß, von gedämpft bis hell.
 * Exponentiell (langsamer Anfang).
 */
fun atemHelligkeit(progress: Float, exponentiell: Boolean): Float {
    val p = progress.coerceIn(0f, 1f)
    return if (exponentiell) p * p else p
}

/**
 * Warmweiß-Displayfarben bei Dämmerung (Display als Lichtquelle).
 */
fun warmWeisseFarbe(progress: Float): Farbe {
    // warmweiß ~ (1.0, 0.88, 0.70), Helligkeit steigt mit progress
    val p = progress.coerceIn(0f, 1f)
    return Farbe(0.75f + 0.25f * p, 0.68f + 0.20f * p, 0.55f + 0.15f * p)
}

/** Text-Farbe aus einem vorgegebenen Hintergrund. */
fun ausreichenderKontrastTest(hintergrund: Farbe): Float = max(kontrast(Farbe(0f, 0f, 0f), hintergrund), kontrast(Farbe(1f, 1f, 1f), hintergrund))

/** Test-Hilfsfunktion: assert-ähnlich. */
fun assertKontrast(hintergrund: Farbe, min: Float = 4.5f) {
    require(ausreichenderKontrastTest(hintergrund) >= min) {
        "Kontrast ${ausreichenderKontrastTest(hintergrund)} unter $min für ${hintergrund.alsHex()}"
    }
}
