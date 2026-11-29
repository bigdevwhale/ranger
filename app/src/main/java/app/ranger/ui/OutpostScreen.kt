package app.ranger.ui

import app.ranger.ui.art.leaf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.ranger.container
import app.ranger.data.Palette
import app.ranger.domain.Bestiary
import app.ranger.domain.Form
import app.ranger.domain.Moon
import app.ranger.domain.Sun
import app.ranger.domain.World
import app.ranger.ui.art.Camp
import app.ranger.ui.art.OutpostScene
import app.ranger.ui.art.Beast
import app.ranger.ui.components.Bar
import app.ranger.ui.components.Btn
import app.ranger.ui.components.Card
import app.ranger.ui.components.Look
import app.ranger.ui.components.Section
import app.ranger.ui.components.t
import app.ranger.ui.theme.C
import app.ranger.ui.theme.Sh
import app.ranger.ui.theme.T
import java.time.Instant

/** The camp itself: how the ranger stands, what's being hunted, the campaign, the boots and the band. */
@Composable
fun OutpostScreen(w: World, nav: Nav) {
    val ru = LocalRu.current
    val busy by LocalContext.current.container.busy.collectAsStateWithLifecycle()
    val camp = remember(w) { camp(w) }
    val fresh = w.met.filter { "met:${it.c.key}" !in w.s.dismissed }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).background(C.night)) {
            OutpostScene(camp, Modifier.fillMaxSize())
            // the scene's lower edge burns into the parchment like a torn page
            androidx.compose.foundation.Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(14.dp)) {
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, size.height); lineTo(0f, size.height * .55f)
                    var x = 0f; val r = kotlin.random.Random(3)
                    while (x < size.width) { x += 6 * density + r.nextFloat() * 10 * density; lineTo(x, size.height * (.25f + r.nextFloat() * .55f)) }
                    lineTo(size.width, size.height); close()
                }
                drawPath(p, C.bg)
            }
            if (busy.isNotEmpty()) Text(busy, style = T.Small.copy(color = C.onDarkSoft), modifier = Modifier.align(Alignment.TopStart).padding(12.dp))
            if (w.patrols.isNotEmpty()) ShareButton({ nav.share(Share.Ranger) }, Modifier.align(Alignment.TopEnd).padding(10.dp), dark = true)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (w.patrols.isEmpty()) Empty(nav)
            val newFeats = w.freshFeats
            if (fresh.isNotEmpty() || newFeats.isNotEmpty()) News(fresh, newFeats, nav)
            if (w.patrols.isNotEmpty()) FormCard(w)
            w.lastPatrol?.let { p ->
                Section(t("Последний дозор", "Last patrol"), ago(p.date, w.today, ru))
                PatrolRow(p) { nav.go(Overlay.Patrol(p.run.id)) }
            }
            StepsCard(w, nav)
            Hunting(w, nav)
            Feats(w, nav)
            CampaignCard(w, nav)
            if (w.patrols.isNotEmpty()) {
                Section(t("Снаряжение и отряд", "Kit and band"))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Card(Modifier.weight(1f), onClick = { nav.go(Overlay.Boots) }) {
                        Text(t("Сапоги", "Boots"), style = T.Eyebrow)
                        val sh = w.shoeStats.filter { it.shoe.retiredAt == null }.maxByOrNull { it.last ?: 0 }
                        if (sh == null) Text(t("Добавьте пару", "Add a pair"), style = T.Muted)
                        else {
                            Text(sh.shoe.name, style = T.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Fmt.km(sh.km * 1000, ru) + " / ${sh.shoe.limitKm}", style = T.Small)
                            Bar(sh.wear.toFloat(), Modifier.fillMaxWidth().padding(top = 6.dp), color = if (sh.wear > .9) C.seal else C.soft)
                        }
                    }
                    Card(Modifier.weight(1f), onClick = { nav.go(Overlay.Band) }) {
                        Text(t("Отряд", "Band"), style = T.Eyebrow)
                        val m = w.mates.firstOrNull()
                        if (m == null) Text(t("Добавьте спутников", "Add companions"), style = T.Muted)
                        else {
                            Text(w.mates.take(3).joinToString(", ") { it.c.name }, style = T.Strong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t("${m.c.name}: ${m.role.ru.lowercase()}", "${m.c.name}: ${m.role.en.lowercase()}"), style = T.Small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Bard(w)
            }
        }
    }
}

fun camp(w: World): Camp {
    val now = w.now
    val local = Instant.ofEpochMilli(now).atZone(w.zone)
    val min = local.hour * 60 + local.minute
    val home = w.home
    val sun = if (home != null) Sun.times(local.toLocalDate(), home.first, home.second, w.zone) else Sun.times(local.toLocalDate(), 52.0, w.zone.rules.getOffset(local.toInstant()).totalSeconds / 240.0, w.zone)
    val daylight = if (sun == null) (if (local.monthValue in 4..9) 1f else 0f) else when {
        min < sun.rise - 40 || min > sun.set + 40 -> 0f
        min < sun.rise + 40 -> (min - (sun.rise - 40)) / 80f
        min > sun.set - 40 -> 1 - (min - (sun.set - 40)) / 80f
        else -> 1f
    }
    val glow = sun != null && (kotlin.math.abs(min - sun.rise) < 50 || kotlin.math.abs(min - sun.set) < 50)
    val fire = when (w.form) { Form.SPENT -> .35f; Form.IDLE -> .2f; Form.TIRED -> .6f; else -> 1f }
    return Camp(
        rank = w.rank, daylight = daylight, glow = glow, moon = Moon.light(now),
        tents = w.companions.count { !it.dog }, dog = w.companions.any { it.dog },
        pennants = w.patrols.count { it.run.race },
        boots = w.shoes.filter { it.retiredAt != null }.map { Palette.boots[it.color.mod(Palette.BOOTS)] },
        forge = w.patrols.any { it.run.treadmill }, fire = fire,
        season = when (local.monthValue) { 12, 1, 2 -> 0; 3, 4, 5 -> 1; 6, 7, 8 -> 2; else -> 3 },
    )
}

@Composable
private fun Empty(nav: Nav) {
    Card {
        Text(t("Застава ждёт первого дозора", "The outpost awaits its first patrol"), style = T.Name)
        Text(t("Подтяните пробежки из Health Connect, файлов GPX, TCX, FIT или архива Strava. Можно записать дозор прямо здесь или внести вручную. По старым пробежкам Пограничье сразу оживёт.",
            "Bring runs in from Health Connect, GPX, TCX or FIT files, or a Strava archive. You can also record a patrol here or add one by hand. With your old runs the Borderlands come alive at once."), style = T.Muted)
        Btn(t("Добавить дозоры", "Add patrols"), { nav.go(Overlay.Add) }, Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun News(fresh: List<app.ranger.domain.Hunt>, newFeats: List<app.ranger.domain.FeatState>, nav: Nav) {
    val feats = newFeats.size
    val ru = LocalRu.current
    val n = fresh.size
    Row(Modifier.fillMaxWidth().clip(Sh.Lg).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(C.night2, C.night))).clickable { nav.go(Overlay.Reveal) }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box {
            fresh.take(3).forEachIndexed { i, h -> Beast(h.c, 3, Modifier.padding(start = (i * 30).dp).size(56.dp)) }
            if (fresh.isEmpty()) newFeats.take(3).forEachIndexed { i, st -> app.ranger.ui.art.Medal(st, Modifier.padding(start = (i * 18).dp).size(52.dp)) }
        }
        Column(Modifier.weight(1f)) {
            Text(t("Вести с Рубежа", "News from the Border"), style = T.Eyebrow.copy(color = C.fire))
            if (n > 0) Text(if (ru) "Новые встречи: $n" else "New encounters: $n", style = T.Name.copy(color = C.onDark))
            if (feats > 0) Text(if (ru) "Новые подвиги: $feats" else "New feats: $feats", style = (if (n > 0) T.Strong else T.Name).copy(color = if (n > 0) C.onDarkSoft else C.onDark))
        }
        Text(t("Читать", "Read"), style = T.Button.copy(color = C.fire))
    }
}

@Composable
private fun FormCard(w: World) {
    val ru = LocalRu.current
    val f = w.form
    val up = w.pulseUp
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("Состояние", "Condition"), style = T.Eyebrow)
                Text(f.title.of(ru), style = T.Title.copy(color = when (f) { Form.SPENT -> C.seal; Form.TIRED -> C.gold; Form.FRESH -> C.forest; else -> C.ink }))
            }
            Stat(Fmt.weeks(w.streak, ru), t("подряд с дозором", "in a row"))
        }
        Text(f.about.of(ru), style = T.Muted)
        if (up != null) {
            Box(Modifier.padding(top = 8.dp).fillMaxWidth().clip(Sh.Md).background(C.sealSoft).padding(12.dp)) {
                Text(if (ru) "Знахарка: пульс покоя сегодня на $up выше обычного. Тело ещё восстанавливается, так что лучше привал или тихий шаг."
                    else "The healer: your resting pulse is $up above usual today. The body is still recovering, so rest or go very easy.", style = T.Body)
            }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Stat("${w.fitness.toInt()}", t("закалка, 6 нед.", "fitness, 6 wk"))
            Stat("${w.fatigue.toInt()}", t("усталость, 7 дн.", "fatigue, 7 d"))
            Stat(Fmt.km(w.lastWeekKm * 1000, ru), t("за 7 дней", "last 7 days"))
        }
        var how by remember { mutableStateOf(false) }
        Text(if (how) t("Скрыть", "Hide") else t("Как это считается?", "How is this counted?"), style = T.Small.copy(color = C.seal),
            modifier = Modifier.padding(top = 8.dp).clickable { how = !how })
        if (how) Text(t(
            "У каждого дозора есть нагрузка. С пульсом — по нему: каждая минута весит тем больше, чем ближе пульс к максимальному, и растёт это круто, а не ровно. Без пульса — по времени, по темпу против вашего обычного и по набору высоты.\n\n" +
                "Закалка — средняя нагрузка в день примерно за шесть недель, свежие дни весят больше. Растёт и тает медленно: это то, к чему тело привыкло.\n\n" +
                "Усталость — то же за последнюю неделю. Быстро растёт после тяжёлых дней и быстро уходит на отдыхе.\n\n" +
                "Состояние — их разница. Усталость намного выше закалки — «Устали» или «Выбились из сил»; ниже — «Полны сил». Больше десяти дней без дозоров — «Засиделись».",
            "Every patrol has a load. With a pulse, it comes from that: each minute weighs more the closer the pulse is to your maximum, and steeply so. Without one, from the time, the pace against your usual, and the climb.\n\n" +
                "Fitness is the average load a day over about six weeks, recent days weighing more. It rises and fades slowly: it's what the body is used to.\n\n" +
                "Fatigue is the same over the last week. It jumps after hard days and drains quickly with rest.\n\n" +
                "Condition is the gap between them. Fatigue well above fitness reads Tired or Worn out; below it, Fresh. Over ten days without a patrol reads Idle."),
            style = T.Small, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Hunting(w: World, nav: Nav) {
    val ru = LocalRu.current
    val list = w.tracking
    if (list.isEmpty()) return
    Section(t("Идёт охота", "On the trail"), "${w.met.size} / ${Bestiary.all.size}")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (h in list.take(10)) {
            Column(Modifier.width(136.dp).leaf().clip(Sh.Md).clickable { nav.go(Overlay.Creature(h.c.key)) }.padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Beast(h.c, h.stage, Modifier.size(84.dp), h.n)
                NameSlot(h.c.name.of(ru), T.Strong.copy(fontSize = T.Small.fontSize * 1.05f, lineHeight = T.Small.lineHeight), Modifier.padding(top = 6.dp))
                Text((if (h.stage == 2) t("логово", "lair") else t("следы", "tracks")) + " · ${h.n}/${h.c.need}", style = T.Small.copy(color = C.gold))
            }
        }
    }
}

/** The feats closest to being earned, and the way into the hall. */
@Composable
private fun Feats(w: World, nav: Nav) {
    val ru = LocalRu.current
    if (w.patrols.isEmpty()) return
    val all = w.feats.values
    Section(t("Подвиги", "Feats"), "${all.count { it.done }} / ${all.size}")
    val near = w.nearFeats(3)
    Card(onClick = { nav.trophies() }) {
        if (near.isNotEmpty()) {
            Text(t("Ближе всего", "Almost there"), style = T.Eyebrow)
            MedalRow(near, nav)
        }
        Text(t("Весь зал подвигов →", "The whole hall of feats →"), style = T.Strong.copy(color = C.seal), modifier = Modifier.padding(top = 4.dp))
    }
}

/** "today", "yesterday", "3 days ago", then the date itself. */
private fun ago(d: java.time.LocalDate, today: java.time.LocalDate, ru: Boolean): String {
    val n = java.time.temporal.ChronoUnit.DAYS.between(d, today).toInt()
    return when {
        n <= 0 -> if (ru) "сегодня" else "today"
        n == 1 -> if (ru) "вчера" else "yesterday"
        n < 7 -> if (ru) "${Fmt.days(n, true)} назад" else "${Fmt.days(n, false)} ago"
        else -> Fmt.date(d, ru)
    }
}

@Composable
private fun CampaignCard(w: World, nav: Nav) {
    val ru = LocalRu.current
    val q = w.quests.lastOrNull { it.active }
    Section(t("Поход", "Campaign"))
    if (q == null) {
        Card(onClick = { nav.go(Overlay.Board) }) {
            Text(t("Доска заданий", "The board"), style = T.Name)
            Text(t("Возьмите поход на несколько недель: тракт, перевал, ночной дозор, тихий шаг…", "Take on a campaign for a few weeks: the old road, the high pass, the night watch, the quiet step…"), style = T.Muted)
        }
        return
    }
    Card(onClick = { nav.go(Overlay.Board) }) {
        Text(q.c.name.of(ru), style = T.Name)
        Text(q.c.about.of(ru), style = T.Muted)
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Bar(q.progress.toFloat() / q.c.target, Modifier.weight(1f))
            Text("  ${q.progress.coerceAtMost(q.c.target)} / ${q.c.target} ${q.c.unit.of(ru)}", style = T.Small)
        }
        val left = ((q.q.endsAt - w.now) / 86_400_000L).toInt() + 1
        Text(if (ru) "Осталось ${Fmt.days(left, true)}" else "${Fmt.days(left, false)} left", style = T.Small)
    }
}

/** Today's steps against the goal, and the last week as a row of small bars. */
@Composable
private fun StepsCard(w: World, nav: Nav) {
    val ru = LocalRu.current
    val today = w.todaySteps
    Card(onClick = { nav.go(Overlay.Steps) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t("Пеший обход", "On foot"), style = T.Eyebrow)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(today?.let { Fmt.int(it, ru) } ?: "—", style = T.Title)
                    Text(" / ${Fmt.int(w.s.stepGoal, ru)} " + t("шагов", "steps"), style = T.Muted, modifier = Modifier.padding(bottom = 3.dp))
                }
            }
            app.ranger.ui.Bars(w.steps(7).map { it.second.toDouble() }, Modifier.width(92.dp).height(36.dp), color = C.forest, last = C.seal)
        }
        Bar(((today ?: 0).toFloat() / w.s.stepGoal), Modifier.fillMaxWidth().padding(top = 8.dp), color = if ((today ?: 0) >= w.s.stepGoal) C.forest else C.seal)
        Text(if (today == null) t("Шаги придут из Health Connect, или впишите их сами.", "Steps come from Health Connect, or type them in.")
            else if (today >= w.s.stepGoal) t("Норма пройдена.", "Goal walked.") else if (ru) "До нормы ${Fmt.int(w.s.stepGoal - today, true)}" else "${Fmt.int(w.s.stepGoal - today, false)} to go", style = T.Small)
    }
}

/** What the bard noticed about the music. */
@Composable
private fun Bard(w: World) {
    val ru = LocalRu.current
    val top = w.tunes.filter { kotlin.math.abs(it.faster) >= 5 }.take(3)
    if (top.isEmpty()) return
    Section(t("Бард заметил", "The bard noticed"))
    Card {
        for (tn in top) {
            val s = kotlin.math.abs(tn.faster)
            Text(if (ru) (if (tn.faster > 0) "Под ${tn.artist} вы бежите на $s с/км быстрее обычного." else "Под ${tn.artist} вы бежите на $s с/км медленнее обычного.")
                else (if (tn.faster > 0) "To ${tn.artist} you run $s s/km faster than usual." else "To ${tn.artist} you run $s s/km slower than usual."), style = T.Lore)
        }
    }
}

