package app.ranger.ui.sheets

import app.ranger.ui.art.leaf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ranger.container
import app.ranger.data.Friend
import app.ranger.data.Palette
import app.ranger.data.Quest
import app.ranger.data.Shoe
import app.ranger.domain.Campaigns
import app.ranger.domain.Feat
import app.ranger.domain.Hunt
import app.ranger.domain.Ranks
import app.ranger.domain.Skill
import app.ranger.domain.World
import app.ranger.ui.Fmt
import app.ranger.ui.LocalRu
import app.ranger.ui.Nav
import app.ranger.ui.Overlay
import app.ranger.ui.Pips
import app.ranger.ui.art.Beast
import app.ranger.ui.art.Medal
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import app.ranger.ui.components.Bar
import app.ranger.ui.components.Btn
import app.ranger.ui.components.Card
import app.ranger.ui.components.Chip
import app.ranger.ui.components.Field
import app.ranger.ui.components.Flow
import app.ranger.ui.components.Look
import app.ranger.ui.components.Section
import app.ranger.ui.components.Sheet
import app.ranger.ui.components.t
import app.ranger.ui.patrolTitle
import app.ranger.ui.theme.C
import app.ranger.ui.theme.Sh
import app.ranger.ui.theme.T

@Composable
fun CreatureSheet(w: World, h: Hunt, nav: Nav) {
    val ru = LocalRu.current
    val c = h.c
    Sheet(nav::close) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Beast(c, h.stage, Modifier.fillMaxWidth(.72f).widthIn(max = 280.dp).aspectRatio(1f), h.n) }
        Text(when (c.tier) { 3 -> t("легенда", "legend"); 2 -> t("редкий гость", "rare visitor"); else -> t("обитатель Пограничья", "dweller of the Borderlands") }.uppercase(),
            style = T.Eyebrow.copy(color = if (c.tier == 3) C.gold else C.seal), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(c.name.of(ru), style = T.Display, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text(if (h.stage == 3) c.lore.of(ru) else t("Страница журнала пуста, пока вы не встретитесь.", "This journal page stays blank until you meet."),
            style = T.Lore.copy(color = if (h.stage == 3) C.soft else C.faint), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (h.stage == 3) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { app.ranger.ui.ShareButton({ nav.share(app.ranger.ui.Share.Creature(c.key)) }) }
        if (c.need > 1) Trail(h)
        Card {
            Text(t("Где искать", "Where to look"), style = T.Eyebrow)
            Text(c.hint.of(ru), style = T.Body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium))
            if (c.need > 1) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Bar(h.n.coerceAtMost(c.need).toFloat() / c.need, Modifier.weight(1f), color = if (h.stage == 3) C.forest else C.gold)
                    Text("  ${h.n.coerceAtMost(c.need)} / ${c.need}", style = T.Small)
                }
                Text(when (h.stage) {
                    0 -> t("Нужно ${Fmt.patrols(c.need, true)} в таких условиях: сначала следы, потом логово, потом встреча.", "Takes ${Fmt.patrols(c.need, false)} like that: first tracks, then the lair, then the meeting.")
                    1 -> t("Свежие следы. Ещё немного — и найдётся логово.", "Fresh tracks. A little more and you'll find the lair.")
                    2 -> t("Логово рядом. Ещё один такой дозор — и встретитесь.", "The lair is near. One more patrol like that and you'll meet.")
                    else -> if (ru) "Встреч всего: ${h.n}" else "Meetings in all: ${h.n}"
                }, style = T.Small)
            } else Text(t("Хватит одного такого дозора.", "One patrol like that is enough."), style = T.Small)
        }
        h.metAt?.let { p ->
            Section(t("Первая встреча", "First meeting"))
            app.ranger.ui.PatrolRow(p) { nav.go(Overlay.Patrol(p.run.id)) }
        }
        if (h.last != null && h.last != h.metAt) {
            Section(t("Последний раз", "Last time"))
            app.ranger.ui.PatrolRow(h.last) { nav.go(Overlay.Patrol(h.last.run.id)) }
        }
    }
}

/** The three steps of a hunt, tracks, lair, meeting, with the ones behind you inked in. */
@Composable
private fun Trail(h: Hunt) {
    val steps = listOf(t("Следы", "Tracks"), t("Логово", "Lair"), t("Встреча", "Meeting"))
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        steps.forEachIndexed { i, label ->
            val done = h.stage >= i + 1
            val now = h.stage == i
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape)
                    .background(if (done) (if (i == 2) C.seal else C.gold) else C.page)
                    .border(1.5.dp, if (done) Color.Transparent else if (now) C.gold else C.line, CircleShape), contentAlignment = Alignment.Center) {
                    Text(if (done) "✓" else "${i + 1}", style = T.Strong.copy(color = if (done) C.page else if (now) C.gold else C.faint, fontSize = T.Small.fontSize))
                }
                Text(label, style = T.Small.copy(color = if (done) C.ink else if (now) C.gold else C.faint), modifier = Modifier.padding(top = 4.dp))
            }
            if (i < steps.lastIndex) Box(Modifier.weight(1f).padding(bottom = 18.dp).height(2.dp).background(if (h.stage >= i + 2) C.gold else C.line))
        }
    }
}

/** The new meetings since last read, one portrait after another; reading marks them seen. */
@Composable
fun RevealSheet(w: World, nav: Nav) {
    val ru = LocalRu.current
    val c = LocalContext.current.container
    val fresh = remember { w.met.filter { "met:${it.c.key}" !in w.s.dismissed } }
    val feats = remember { w.freshFeats }
    LaunchedEffect(Unit) { c.settings.update { s -> s.copy(dismissed = s.dismissed + fresh.map { "met:${it.c.key}" } + feats.map { "feat:${it.f.name}" }) } }
    Sheet(nav::close) {
        app.ranger.ui.art.SheetBanner("news")
        Text(t("Вести с Рубежа", "News from the Border"), style = T.Title)
        Text(if (ru) "Пока вас не было, Пограничье кое-что рассказало о ваших дозорах." else "While you were away, the Borderlands told a few things about your patrols.", style = T.Muted)
        for (h in fresh) {
            Row(Modifier.fillMaxWidth().leaf().clip(Sh.Md).clickable { nav.go(Overlay.Creature(h.c.key)) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Beast(h.c, 3, Modifier.size(84.dp), h.n)
                Column(Modifier.weight(1f)) {
                    Text(h.c.name.of(ru), style = T.Name)
                    Text(h.c.lore.of(ru), style = T.Small)
                    h.metAt?.let { Text(patrolTitle(it, ru), style = T.Small.copy(color = C.seal)) }
                }
            }
        }
        if (feats.isNotEmpty()) {
            Section(t("Новые подвиги", "New feats"), "${feats.size}")
            for (st in feats) Row(Modifier.fillMaxWidth().leaf().clip(Sh.Md).clickable { nav.go(Overlay.Feat(st.f.name)) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                app.ranger.ui.art.Medal(st, Modifier.size(56.dp))
                Column(Modifier.weight(1f)) {
                    Text(st.f.title.of(ru), style = T.Strong)
                    Text(st.f.about.of(ru), style = T.Small)
                }
            }
        }
    }
}

/** The board: campaigns to take on; the current one with its progress, and the ones done. */
@Composable
fun BoardSheet(w: World, nav: Nav) {
    val ru = LocalRu.current
    val c = LocalContext.current.container
    val active = w.quests.lastOrNull { it.active }
    Sheet(nav::close) {
        app.ranger.ui.art.SheetBanner("board")
        Text(t("Доска заданий", "The board"), style = T.Title)
        if (active != null) Card {
            Text(t("Сейчас в походе", "Under way"), style = T.Eyebrow)
            Text(active.c.name.of(ru), style = T.Name)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bar(active.progress.toFloat() / active.c.target, Modifier.weight(1f))
                Text("  ${active.progress.coerceAtMost(active.c.target)} / ${active.c.target}", style = T.Small)
            }
            var sure by remember { mutableStateOf(false) }
            Btn(if (sure) t("Точно сойти? Прогресс пропадёт", "Really? Progress will be lost") else t("Сойти с пути", "Give it up"), {
                if (!sure) sure = true else c.write { dao.update(active.q.copy(abandonedAt = System.currentTimeMillis())) }
            }, Modifier.padding(top = 8.dp), kind = Look.GHOST, small = true)
        } else Text(t("Выберите поход. Он засчитывает дозоры с сегодняшнего дня.", "Choose a campaign. It counts patrols from today."), style = T.Muted)
        Text(t("За каждый пройденный поход — его медаль в зале подвигов, а за все походы — медаль «Бывалый путник».",
            "Each campaign finished earns its medal in the hall of feats, and all of them together earn \"Seasoned wayfarer\"."), style = T.Small)
        val done = w.quests.filter { it.doneAt != null }.groupingBy { it.c.key }.eachCount()
        for (cp in Campaigns.all) Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(cp.name.of(ru), style = T.Name)
                    Text(cp.about.of(ru), style = T.Muted)
                    Text((if (ru) "${Fmt.days(cp.days, true)}" else Fmt.days(cp.days, false)) + (done[cp.key]?.let { if (ru) " · пройден ×$it" else " · done ×$it" } ?: ""), style = T.Small)
                }
                Feat.entries.firstOrNull { it.campaign == cp.key }?.let { f -> w.feats[f]?.let { st ->
                    Medal(st, Modifier.size(44.dp).clip(CircleShape).clickable { nav.go(Overlay.Feat(f.name)) })
                } }
            }
            if (active == null) Btn(t("Выступить", "Set out"), {
                val now = System.currentTimeMillis()
                val end = java.time.LocalDate.now().plusDays(cp.days.toLong() - 1).atTime(23, 59).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                c.write { dao.insert(Quest(key = cp.key, startedAt = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli().coerceAtMost(now), endsAt = end)) }
                nav.close()
            }, Modifier.padding(top = 8.dp), small = true)
        }
    }
}

/** Running shoes: their kilometres, and hanging them on the wall when they're done. */
@Composable
fun BootsSheet(w: World, nav: Nav) {
    val ru = LocalRu.current
    val c = LocalContext.current.container
    var name by remember { mutableStateOf("") }
    var base by remember { mutableStateOf("") }
    var limit by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<Long?>(null) }
    Sheet(nav::close) {
        app.ranger.ui.art.SheetBanner("boots")
        Text(t("Сапоги", "Boots"), style = T.Title)
        Text(t("Пара служит обычно 600–800 км; свой срок можно задать каждой паре. Когда она отслужит, её вешают на частокол заставы.",
            "A pair usually lasts 600–800 km; each pair can have its own. When it's done, it's hung on the outpost's wall."), style = T.Muted)
        for (st in w.shoeStats.sortedBy { it.shoe.retiredAt != null }) Card {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(18.dp).clip(CircleShape).background(Color(Palette.boots[st.shoe.color.mod(Palette.BOOTS)])))
                Column(Modifier.weight(1f)) {
                    Text(st.shoe.name, style = T.Strong)
                    Text("${Fmt.km(st.km * 1000, ru)} / ${st.shoe.limitKm} · ${Fmt.patrols(st.runs, ru)}" + (st.shoe.retiredAt?.let { if (ru) " · на стене с ${Fmt.date(it, true)}" else " · on the wall since ${Fmt.date(it, false)}" } ?: ""), style = T.Small)
                }
                if (st.shoe.retiredAt == null) Chip(if (w.s.defaultShoe == st.shoe.id) t("основные", "main") else t("сделать основными", "make main"), w.s.defaultShoe == st.shoe.id,
                    { c.write { settings.update { s -> s.copy(defaultShoe = if (s.defaultShoe == st.shoe.id) null else st.shoe.id) } } })
            }
            if (st.shoe.retiredAt == null) Bar(st.wear.toFloat(), Modifier.fillMaxWidth().padding(top = 8.dp), color = if (st.wear > .9) C.seal else C.soft)
            if (editing == st.shoe.id) ShoeEditor(st.shoe, onDone = { editing = null })
            else Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(t("Править", "Edit"), { editing = st.shoe.id }, kind = Look.GHOST, small = true)
                if (st.shoe.retiredAt == null) Btn(t("Повесить на частокол", "Hang on the wall"), { c.write { dao.update(st.shoe.copy(retiredAt = System.currentTimeMillis())); if (settings.now().defaultShoe == st.shoe.id) settings.update { it.copy(defaultShoe = null) } } },
                    kind = Look.GHOST, small = true)
                else Btn(t("Снять со стены", "Take down"), { c.write { dao.update(st.shoe.copy(retiredAt = null)) } }, kind = Look.GHOST, small = true)
            }
        }
        Section(t("Новая пара", "A new pair"))
        Field(name, { name = it }, t("Как называются", "What they're called"))
        Field(base, { base = it }, t("Уже набегано, км (если не новые)", "Kilometres they already have"), number = true)
        Field(limit, { limit = it }, t("Сколько прослужат, км (обычно 700)", "How long they'll last, km (usually 700)"), number = true)
        BootColors(color) { color = it }
        Btn(t("Поставить на полку", "Put on the shelf"), {
            val n = name.trim(); if (n.isEmpty()) return@Btn
            c.write {
                val id = dao.insert(Shoe(name = n, color = color, baseKm = parseKm(base) ?: 0.0, limitKm = limitOf(limit) ?: 700))
                if (settings.now().defaultShoe == null) settings.update { it.copy(defaultShoe = id) }
            }
            name = ""; base = ""; limit = ""
        }, Modifier.fillMaxWidth())
    }
}

private fun parseKm(s: String) = s.filterNot { it.isWhitespace() }.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }
private fun limitOf(s: String) = parseKm(s)?.toInt()?.takeIf { it > 0 }

@Composable
private fun BootColors(color: Int, pick: (Int) -> Unit) {
    Flow { Palette.boots.forEachIndexed { i, col -> Box(Modifier.size(30.dp).clip(CircleShape).background(Color(col)).border(if (color == i) 3.dp else 0.dp, C.ink, CircleShape).clickable { pick(i) }) } }
}

/** Fixing a pair already on the shelf: its name, colour, the kilometres it came with and how long it should last. */
@Composable
private fun ShoeEditor(shoe: Shoe, onDone: () -> Unit) {
    val c = LocalContext.current.container
    val ru = LocalRu.current
    var name by remember(shoe.id) { mutableStateOf(shoe.name) }
    var base by remember(shoe.id) { mutableStateOf(shoe.baseKm.let { b -> if (b == 0.0) "" else if (b % 1 == 0.0) b.toInt().toString() else b.toString().let { if (ru) it.replace('.', ',') else it } }) }
    var limit by remember(shoe.id) { mutableStateOf(shoe.limitKm.toString()) }
    var color by remember(shoe.id) { mutableStateOf(shoe.color) }
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // filled fields hide their hints, so each one is named above
        Text(t("Название", "Name"), style = T.Small)
        Field(name, { name = it }, t("Как называются", "What they're called"))
        Text(t("Было набегано до приложения, км", "Kilometres they had before the app"), style = T.Small)
        Field(base, { base = it }, "0", number = true)
        Text(t("Сколько прослужат, км", "How long they'll last, km"), style = T.Small)
        Field(limit, { limit = it }, "700", number = true)
        BootColors(color) { color = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(t("Сохранить", "Save"), {
                val n = name.trim(); if (n.isEmpty()) return@Btn
                c.write { dao.update(shoe.copy(name = n, color = color, baseKm = parseKm(base) ?: 0.0, limitKm = limitOf(limit) ?: shoe.limitKm)) }
                onDone()
            }, small = true)
            Btn(t("Отмена", "Cancel"), onDone, kind = Look.GHOST, small = true)
        }
    }
}

/** The band: everyone who runs along, and the roles their patrols gave them. */
@Composable
fun BandSheet(w: World, nav: Nav) {
    val ru = LocalRu.current
    val c = LocalContext.current.container
    var name by remember { mutableStateOf("") }
    var dog by remember { mutableStateOf(false) }
    Sheet(nav::close) {
        app.ranger.ui.art.SheetBanner("band")
        Text(t("Отряд", "The band"), style = T.Title)
        Text(t("Роль каждому даёт то, как вы бегаете вместе: с кем-то быстро, с кем-то долго, с кем-то тихо.", "Each gets a role from how you run together: fast with one, long with another, quietly with a third."), style = T.Muted)
        for (m in w.mates) Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text((if (m.c.dog) "🐾 " else "") + m.c.name, style = T.Strong)
                    Text(m.role.of(ru) + " · " + Fmt.patrols(m.runs, ru) + " · " + Fmt.km(m.km * 1000, ru), style = T.Small)
                }
                var sure by remember { mutableStateOf(false) }
                Chip(if (sure) t("точно?", "sure?") else t("убрать", "remove"), sure, { if (!sure) sure = true else c.write { dao.unlinkCompanion(m.c.id); dao.delete(m.c) } }, color = C.seal)
            }
        }
        Section(t("Новый спутник", "A new companion"))
        Field(name, { name = it }, t("Имя", "Name"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(t("человек", "person"), !dog, { dog = false }); Chip(t("собака", "dog"), dog, { dog = true })
        }
        Btn(t("Принять в отряд", "Welcome to the band"), {
            val n = name.trim(); if (n.isEmpty()) return@Btn
            c.write { dao.insert(Friend(name = n, dog = dog)) }; name = ""
        }, Modifier.fillMaxWidth())
    }
}

/** Rank and abilities, with what each is measured by. */
@Composable
fun SkillsSheet(w: World, nav: Nav) {
    val ru = LocalRu.current
    Sheet(nav::close) {
        app.ranger.ui.art.SheetBanner("rank")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Ranks.all[w.rank].name.of(ru), style = T.Title, modifier = Modifier.weight(1f))
            app.ranger.ui.ShareButton({ nav.share(app.ranger.ui.Share.Ranger) })
        }
        val next = Ranks.all.getOrNull(w.rank + 1)
        Text(if (next == null) t("Выше званий нет.", "There's no higher rank.") else if (ru) "До звания «${next.name.ru}»: ${Fmt.int(next.at - w.xp, true)} доблести." else "To ${next.name.en}: ${Fmt.int(next.at - w.xp, false)} valour.", style = T.Muted)
        Text(t("Доблесть — это тренировочная нагрузка дозора (TRIMP): время, умноженное на то, насколько высоко был пульс. Без пульса она считается по темпу и набору высоты. Так час лёгкого бега и полчаса тяжёлого стоят примерно одинаково. Ходьба тоже в счёт: 3 доблести за каждую тысячу шагов вне пробежек.",
            "Valour is a patrol's training load (TRIMP): time weighted by how high the pulse was. Without a pulse it's worked out from pace and climb. An easy hour and a hard half-hour count about the same. Walking adds 3 valour for every thousand steps outside runs."), style = T.Small)
        Section(t("Звания", "Ranks"), t("доблесть: ${Fmt.int(w.xp, true)}", "valour: ${Fmt.int(w.xp, false)}"))
        Ranks.all.forEachIndexed { i, r ->
            val done = i <= w.rank
            val now = i == w.rank
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                Text(if (done) "✓" else "${i + 1}", style = T.Strong.copy(color = if (done) C.forest else C.soft), modifier = Modifier.width(26.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.name.of(ru) + if (now) t(" — сейчас", " — now") else "", style = if (now) T.Strong.copy(color = C.seal) else if (done) T.Strong else T.Strong.copy(color = C.soft))
                    val whenGot = if (i == 0) null else w.rankDates[i]?.let { if (ru) "получено ${Fmt.date(it, true)}" else "earned ${Fmt.date(it, false)}" }
                    val need = if (done) whenGot else if (ru) "с ${Fmt.int(r.at, true)} доблести, ещё ${Fmt.int(r.at - w.xp, true)}" else "from ${Fmt.int(r.at, false)} valour, ${Fmt.int(r.at - w.xp, false)} to go"
                    Text(listOfNotNull(need, r.builds.of(ru)).joinToString(" · "), style = T.Small)
                }
            }
        }
        val feats = w.feats.values
        Section(t("Подвиги", "Feats"), "${feats.count { it.done }} / ${feats.size}")
        val recent = feats.filter { it.done }.sortedByDescending { it.date }.take(3)
        if (recent.isNotEmpty()) app.ranger.ui.MedalRow(recent, nav)
        Btn(t("Открыть зал подвигов", "Open the hall of feats"), { nav.trophies() }, Modifier.fillMaxWidth(), kind = app.ranger.ui.components.Look.SOFT)
        Section(t("Умения", "Abilities"))
        app.ranger.ui.art.SheetBanner("skills")
        for (sk in Skill.entries) {
            val lv = w.skills[sk] ?: 0; val v = w.skillValues[sk] ?: 0
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(sk.title.of(ru), style = T.Strong, modifier = Modifier.weight(1f))
                    Pips(lv)
                }
                val shown = if (sk == Skill.SPEED) (if (v > 0) Fmt.pace(v.toDouble(), ru, false) else "—") else Fmt.int(v, ru)
                val nextStep = sk.steps.getOrNull(lv)?.let { s -> if (sk == Skill.SPEED) Fmt.pace(s.toDouble(), ru, false) else Fmt.int(s, ru) }
                Text("${sk.about.of(ru)} $shown ${sk.unit.of(ru)}" + (nextStep?.let { if (ru) ", следующий уровень: $it" else ", next level: $it" } ?: ""), style = T.Small)
            }
        }
    }
}
