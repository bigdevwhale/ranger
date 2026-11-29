package app.ranger

import app.ranger.data.Digest
import app.ranger.data.Pt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.random.Random

class SurgesTest {
    private val t0 = 1_780_000_000_000L
    private val lat0 = 55.75

    /**
     * A track along a straight street from speeds per second. GPS drifts rather than jumps: each fix is off by an
     * error that wanders, a few metres either way ([noise] is its step).
     */
    private fun track(speeds: List<Double>, noise: Double, seed: Int = 1): List<Pt> {
        val rnd = Random(seed)
        val mLat = 111_320.0; val mLon = 111_320.0 * cos(Math.toRadians(lat0))
        var x = 0.0; var ex = 0.0; var ey = 0.0
        return speeds.mapIndexed { i, v ->
            x += v
            ex = .9 * ex + rnd.nextDouble(-noise, noise); ey = .9 * ey + rnd.nextDouble(-noise, noise)
            Pt(t0 + i * 1000L, lat0 + ey / mLat, 37.6 + (x + ex) / mLon)
        }
    }

    private fun steady(sec: Int, v: Double) = List(sec) { v }

    @Test fun anEvenRunWithWobbleAndCrossingsHasNoSurges() {
        val rnd = Random(7)
        // forty minutes at an even 6 min/km, a little uneven by itself, with three traffic lights
        val speeds = ArrayList<Double>()
        repeat(4) { k ->
            repeat(600) { speeds += 2.78 * (1 + rnd.nextDouble(-.06, .06)) }
            if (k < 3) { speeds += steady(40, 0.0); speeds += listOf(1.5, 2.3, 2.9, 3.2, 3.1) }
        }
        for (seed in 1..5) assertEquals("seed $seed", 0, Digest.surgesOf(track(speeds, 1.5, seed)))
    }

    @Test fun intervalsShowAsSurges() {
        // warm up, six fast 90 s with slow 90 s between, cool down
        val speeds = steady(600, 2.8) + (1..6).flatMap { steady(90, 3.9) + steady(90, 2.4) } + steady(600, 2.7)
        val n = Digest.surgesOf(track(speeds, 1.5))
        assertTrue("got $n", n in 5..6)
    }

    @Test fun gpsLeapsAreNotSurges() {
        // an even run where the fix freezes six times and then leaps 80 m to catch up: the old rule saw six surges
        val rnd = Random(3)
        val speeds = List(2400) { 2.78 * (1 + rnd.nextDouble(-.05, .05)) }
        for (seed in 1..5) {
            val pts = track(speeds, 1.5, seed).toMutableList()
            for (k in 1..6) { val at = k * 2400 / 7; for (j in at until at + 29) pts[j] = pts[j].copy(lat = pts[at].lat, lon = pts[at].lon) }
            assertEquals("seed $seed", 0, Digest.surgesOf(pts))
        }
        // and the same leaps with no freeze before them, the track simply jumping ahead
        for (seed in 1..5) {
            val mLon = 111_320.0 * cos(Math.toRadians(lat0))
            val pts = track(speeds, 1.5, seed).mapIndexed { i, p -> val off = (1..6).count { i >= it * 2400 / 7 } * 60.0; p.copy(lon = p.lon!! + off / mLon) }
            assertEquals("leap seed $seed", 0, Digest.surgesOf(pts))
        }
    }
}
