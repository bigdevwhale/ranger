package app.ranger.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.ranger.BuildConfig
import app.ranger.container
import kotlinx.coroutines.launch
import app.ranger.data.Geo
import app.ranger.domain.World
import app.ranger.ui.art.Chart
import app.ranger.ui.art.MapArt
import app.ranger.ui.art.Beast
import app.ranger.ui.art.leaf
import app.ranger.domain.Hunt
import app.ranger.ui.components.Chip
import app.ranger.ui.components.t
import app.ranger.ui.theme.C
import app.ranger.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A place the ranger ran: home, or somewhere visited. */
private data class Area(val lat: Double, val lon: Double, val runs: Int)

/** Groups run starts into places about 30 km across, the busiest first. */
private fun areas(w: World): List<Area> {
    val out = ArrayList<Triple<Double, Double, Int>>()
    for (p in w.patrols) {
        val la = p.run.lat ?: continue; val lo = p.run.lon ?: continue
        val i = out.indexOfFirst { Geo.dist(it.first, it.second, la, lo) < 30_000 }
        if (i < 0) out += Triple(la, lo, 1) else out[i] = out[i].copy(third = out[i].third + 1)
    }
    return out.sortedByDescending { it.third }.map { Area(it.first, it.second, it.third) }
}

@Composable
fun MapScreen(w: World, nav: Nav) {
    val ru = LocalRu.current
    val ctx = LocalContext.current
    val places = remember(w.patrols.size) { areas(w) }
    if (places.isEmpty()) {
        EmptyMap(w)
        return
    }
    var area by remember { mutableIntStateOf(0) }
    val a = places[area.coerceIn(0, places.size - 1)]
    val terrainDone = w.patrols.count { it.run.terrainDone }
    var box by remember { mutableStateOf(IntSize.Zero) }
    val chart by produceState<Chart?>(null, area, w.patrols.size, terrainDone, box.width > 0) {
        if (box.width == 0) return@produceState
        value = withContext(Dispatchers.Default) {
            val last = w.patrols.lastOrNull { it.run.hasTrack }?.run?.id
            val trails = w.patrols.filter { it.run.line.isNotEmpty() && it.run.lat != null && Geo.dist(a.lat, a.lon, it.run.lat, it.run.lon!!) < 40_000 }
                .map { MapArt.trail(it.run.id, it.run.line, w.s.hidden, fresh = it.run.id == last) }
            val home = w.s.hidden.firstOrNull()?.let { it.lat to it.lon }?.takeIf { Geo.dist(a.lat, a.lon, it.first, it.second) < 40_000 }
            runCatching { MapArt.draw(ctx, trails, 2200, online = !BuildConfig.DEMO, focus = a.lat to a.lon, home = home, aspect = if (box.width > 0) box.height.toDouble() / box.width else 1.6) }.getOrNull()
        }
    }
    val meetings = remember(w.patrols.size, area, w.s.hidden) { meetings(w, a.lat, a.lon) }
    var picked by remember(area) { mutableStateOf<List<String>>(emptyList()) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        val maxX = box.width * (scale - 1) / 2; val maxY = box.height * (scale - 1) / 2
        offset = Offset((offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
    }
    Column(Modifier.fillMaxSize().background(C.deep)) {
        if (places.size > 1) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            places.take(8).forEachIndexed { i, p ->
                Chip(if (i == 0) t("Дом", "Home") else t("Поход ${i}", "Trip $i") + " · ${p.runs}", area == i, { area = i; scale = 1f; offset = Offset.Zero })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { box = it }.transformable(state)
            .pointerInput(Unit) { detectTapGestures(onTap = { picked = emptyList() }, onDoubleTap = { if (scale > 1.2f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f }) }, contentAlignment = Alignment.Center) {
            val c = chart
            if (c == null) Text(t("Картограф чертит карту…", "The cartographer is drawing…"), style = T.Lore)
            else Image(c.bitmap.asImageBitmap(), t("Карта Пограничья", "Map of the Borderlands"),
                Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }, contentScale = ContentScale.Fit)
            if (c != null) Seals(c, meetings, box, scale, offset, picked) { picked = if (picked == it) emptyList() else it }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val shown = meetings.filter { it.h.c.key in picked }
            if (shown.isEmpty()) Text(if (ru) "${w.cells.size} участков разведано" else "${w.cells.size} squares scouted", style = T.Small.copy(color = C.soft),
                modifier = Modifier.padding(12.dp).background(C.bg.copy(alpha = .8f)).padding(horizontal = 8.dp, vertical = 3.dp))
            if (shown.isNotEmpty()) MetCard(shown.map { it.h }, nav)
            else if (meetings.isNotEmpty() && HINT !in w.s.dismissed) SealHint()
            }
        }
    }
}

private const val HINT = "map:seals"

/** A creature's first meeting and the place of it: the middle of that patrol's trail. */
internal class Meeting(val h: Hunt, val lat: Double, val lon: Double)

/** Meetings near a place, those inside hidden circles left out. */
internal fun meetings(w: World, lat: Double, lon: Double): List<Meeting> = w.met.mapNotNull { h ->
    val pts = h.metAt?.run?.line?.takeIf { it.isNotEmpty() }?.let { Geo.decode(it) }?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
    val (la, lo) = pts[pts.size / 2]
    if (Geo.dist(lat, lon, la, lo) >= 40_000 || w.s.hidden.any { Geo.dist(it.lat, it.lon, la, lo) < it.radiusM }) null else Meeting(h, la, lo)
}

/** Points closer than [near] to a group's first one join that group, so seals never cover each other. */
internal fun groups(at: List<Offset>, near: Float): List<List<Int>> {
    val out = ArrayList<MutableList<Int>>()
    at.forEachIndexed { i, p -> (out.firstOrNull { (at[it[0]] - p).getDistance() < near } ?: ArrayList<Int>().also { out += it }).add(i) }
    return out
}

/** Wax seals with the creatures' portraits where they were met; one seal for those met side by side, with their number. */
@Composable
private fun Seals(c: Chart, all: List<Meeting>, box: IntSize, scale: Float, offset: Offset, picked: List<String>, onPick: (List<String>) -> Unit) {
    val ru = LocalRu.current
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val k = minOf(box.width.toFloat() / c.bitmap.width, box.height.toFloat() / c.bitmap.height)
    val mid = Offset(box.width / 2f, box.height / 2f)
    // on the unzoomed map; zooming moves the seals apart but keeps their size
    val flat = remember(c, all, box) { all.map { m -> val (x, y) = c.px(m.lat, m.lon); Offset((x - c.bitmap.width / 2f) * k, (y - c.bitmap.height / 2f) * k) } }
    val step = (scale * 4).toInt() / 4f
    val sets = remember(flat, step) { groups(flat.map { it * step }, with(dens) { 38.dp.toPx() }) }
    val half = with(dens) { 24.dp.toPx() }
    Box(Modifier.fillMaxSize().clipToBounds()) {
        for (g in sets) {
            val m = all[g[0]]; val keys = g.map { all[it].h.c.key }
            androidx.compose.runtime.key(m.h.c.key) {
                val label = g.joinToString { all[it].h.c.name.of(ru) }
                Box(Modifier.offset { val p = mid + flat[g[0]] * scale + offset; IntOffset((p.x - half).toInt(), (p.y - half).toInt()) }
                    .size(48.dp).clickable(remember { MutableInteractionSource() }, null) { onPick(keys) }.semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(if (keys == picked) C.gold else C.seal), contentAlignment = Alignment.Center) {
                        Beast(m.h.c, 3, Modifier.size(32.dp), m.h.n) }
                    if (g.size > 1) Box(Modifier.align(Alignment.BottomEnd).size(19.dp).clip(CircleShape).background(C.seal), contentAlignment = Alignment.Center) {
                        Text("${g.size}", style = T.Small.copy(color = C.page, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)) }
                }
            }
        }
    }
}

/** Who was met under the seal, and when. */
@Composable
private fun MetCard(met: List<Hunt>, nav: Nav) {
    val ru = LocalRu.current
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp).leaf().clickable(remember { MutableInteractionSource() }, null) {}
        .heightIn(max = 250.dp).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp)) {
        met.forEach { h ->
            val p = h.metAt!!
            Row(Modifier.fillMaxWidth().clickable { nav.go(Overlay.Creature(h.c.key)) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Beast(h.c, 3, Modifier.size(50.dp), h.n)
                Column(Modifier.weight(1f)) {
                    Text(h.c.name.of(ru), style = T.Name)
                    Text(if (ru) "первая встреча ${Fmt.date(p.date, true)} · дозор ${Fmt.km(p.run.distanceM, true)}" else "first met ${Fmt.date(p.date, false)} · a patrol of ${Fmt.km(p.run.distanceM, false)}", style = T.Small)
                }
                Text("›", style = T.Title.copy(color = C.soft))
            }
        }
    }
}

/** What the seals are, until it is read. */
@Composable
private fun SealHint() {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp).leaf().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(t("Печати на карте – места, где вы впервые встретили существ. Нажмите на печать, чтобы узнать, кто это был и когда.",
            "The seals on the map are the places where you first met creatures. Tap a seal to see who it was and when."), style = T.Body)
        Text(t("Понятно", "Got it"), style = T.Strong.copy(color = C.seal), modifier = Modifier.clickable { scope.launch { ctx.container.settings.update { it.copy(dismissed = it.dismissed + HINT) } } }.padding(vertical = 6.dp))
    }
}

/**
 * No trails yet. When Health Connect runs came without their routes because that permission is missing,
 * say so and offer to allow it, then read those runs again so their tracks arrive.
 */
@Composable
private fun EmptyMap(w: World) {
    val ru = LocalRu.current
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    val routes by produceState<Boolean?>(null, status) { value = app.ranger.data.Health.ROUTES in app.ranger.data.Health.granted(ctx) }
    val hcRuns = w.patrols.filter { it.run.source == "hc" && !it.run.treadmill }
    val missing = w.s.healthConnect && routes == false && hcRuns.isNotEmpty()
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.health.connect.client.PermissionController.createRequestPermissionResultContract()) { got ->
        if (app.ranger.data.Health.ROUTES !in got) { status = t2(ru, "Доступ к маршрутам не дан.", "Route access wasn't given."); return@rememberLauncherForActivityResult }
        status = t2(ru, "Читаем маршруты…", "Reading routes…")
        val from = hcRuns.minOf { it.run.start } - 86_400_000L
        scope.launch { status = app.ranger.ui.sheets.syncHealth(ctx, ru, setOf(app.ranger.data.Health.Kind.RUNS), from) }
    }
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
        app.ranger.ui.art.SheetBanner("map")
        Text(t("Карта пока пустая", "The map is still blank"), style = T.Title)
        if (missing) {
            Text(if (ru) "У ${Fmt.patrols(hcRuns.size, true)} из Health Connect нет маршрута: приложению не разрешено читать маршруты тренировок. Разрешите, и треки подтянутся, а карта откроет разведанные земли."
                else "${Fmt.patrols(hcRuns.size, false)} from Health Connect came without a route: the app isn't allowed to read exercise routes. Allow it and the tracks will come, and the map will open the land you've scouted.", style = T.Muted)
            app.ranger.ui.components.Btn(t("Разрешить маршруты", "Allow routes"), { ask.launch(app.ranger.data.Health.permissions) }, Modifier.fillMaxWidth())
        } else Text(t("На ней появятся пробежки с GPS: каждый дозор открывает кусок пергамента вокруг тропы. Дозоры на дорожке уходят в подземелья, их видно в летописи.",
            "Runs with GPS appear on it: every patrol uncovers parchment around its trail. Treadmill patrols go to the deeps; they're in the chronicle."), style = T.Lore)
        if (status.isNotEmpty()) Text(status, style = T.Small.copy(color = app.ranger.ui.theme.C.forest))
    }
}

private fun t2(ru: Boolean, a: String, b: String) = if (ru) a else b
