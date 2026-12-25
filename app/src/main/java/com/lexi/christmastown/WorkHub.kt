package com.lexi.christmastown

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

// MARK: - Work: all of Santa's jobs on one screen, one card each

private class WorkCard(val place: Place, val jobs: List<JobKind>, val opens: Int, val about: String)

@Composable
fun WorkScreen(game: GameState) {
    val s = game.s
    val cards = listOf(
        WorkCard(Place.Bakery, listOf(JobKind.Bake), 1, "Mix, bake and decorate cookies"),
        WorkCard(Place.Workshop, listOf(JobKind.Toys, JobKind.Wrap), 1, "Make toys and wrap presents"),
        WorkCard(Place.Stable, listOf(JobKind.Reindeer), 1, "Feed and brush the reindeer"),
        WorkCard(Place.SantaList, listOf(JobKind.SortList), 2, "Naughty or nice? You decide"),
        WorkCard(Place.Sleigh, listOf(JobKind.Deliver), 3, "Fly the sleigh and drop presents"),
        WorkCard(Place.Park, listOf(JobKind.Tree), 7, "Decorate the big Town Tree"),
        WorkCard(Place.Greenhouse, emptyList(), 1, "Grow wheat, carrots and berries"),
    )
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bob(3f, 900) { Px("santa", 120.dp) }
            Bubble(if (s.paidToday) "Ho ho ho! All done for today! Have fun!" else "Pick a job! Every 2 jobs pays ${money(PAY_PER_TWO_JOBS)}, and the sleigh pays ${money(SLEIGH_BONUS)} extra!", 250.dp)
        }
        Column(Modifier.fillMaxWidth().panel(Color.White, Pal.red, 22.dp).padding(horizontal = 14.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row { Txt("Today's jobs: ${game.jobsDone} of ${s.jobs.size}", 17, modifier = Modifier.weight(1f)); Txt("Earned ${money(s.earnedToday)}", 17, Pal.darkGreen) }
            Box(Modifier.fillMaxWidth().height(14.dp).background(hex(0xF3E2E6), RoundedCornerShape(7.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(if (s.paidToday) 1f else game.jobsDone / s.jobs.size.toFloat()).background(if (s.paidToday) Pal.green else Pal.gold, RoundedCornerShape(7.dp)))
            }
        }
        for (c in cards) JobCard(game, c)
    }
}

@Composable
private fun JobCard(game: GameState, c: WorkCard) {
    val locked = game.level < c.opens
    val jobs = game.s.jobs.filter { it.kind in c.jobs }
    val done = c.jobs.isNotEmpty() && !locked && (game.s.paidToday || (jobs.isNotEmpty() && jobs.all { it.finished }))
    val col = c.place.color
    Row(
        Modifier.fillMaxWidth().squish(enabled = !locked) { game.go(c.place) }
            .panel(if (done) hex(0xE6F8EC) else Color.White, if (locked) hex(0xCDBFC6) else if (done) Pal.green else col, 24.dp).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(86.dp).background(lerp(col, Color.White, 0.75f), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) { Px(if (c.place == Place.Park) "tree" else c.place.sprite, if (c.place == Place.Sleigh) 40.dp else 72.dp) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(if (c.place == Place.Park) "Town Tree" else c.place.title, 20, lerp(col, Pal.ink, 0.35f))
            Txt(c.about, 13, Pal.brown)
            if (locked) Txt("🔒 Opens at Level ${c.opens}", 14, hex(0x9A8790))
            else for (j in jobs) Txt("${j.kind.emoji} ${j.text}: ${if (j.finished || game.s.paidToday) "✅" else "${j.done}/${j.goal}"}", 14)
        }
        if (!locked) Txt(if (done) "✓" else "GO", 18, Color.White, align = TextAlign.Center, modifier = Modifier.width(52.dp).background(if (done) Pal.green else col, RoundedCornerShape(18.dp)).padding(vertical = 10.dp))
    }
}
